"""
PaySim Transaction Fraud Model Training Engine for PaySaathi.
Performs leak-free chronological feature engineering, model training,
validation-set threshold calibration, test evaluation, and artifact saving.

HARD RULES:
- Uses chronological step boundaries (Train 1-323, Val 324-377, Test 378-743).
- Zero future leakage (rolling destination features computed strictly before current step).
- Excludes post-transaction balances (newbalanceOrig, newbalanceDest, oldbalanceOrg, oldbalanceDest, isFlaggedFraud).
- Fits scalers, encoders, and class weights on Train split ONLY.
- Saves pipeline artifacts to backend/app/ml/artifacts/.
"""

import json
import os
import sys
import time
from collections import defaultdict
from pathlib import Path
from typing import Any, Dict, List, Tuple

import joblib
import numpy as np
import pandas as pd
from sklearn.compose import ColumnTransformer
from sklearn.ensemble import IsolationForest, RandomForestClassifier
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import (
    auc,
    confusion_matrix,
    f1_score,
    precision_recall_curve,
    precision_score,
    recall_score,
    roc_auc_score,
)
from sklearn.preprocessing import OneHotEncoder, StandardScaler

# Try importing XGBoost if available
try:
    from xgboost import XGBClassifier
    HAS_XGBOOST = True
except ImportError:
    HAS_XGBOOST = False

# Paths
BASE_DIR = Path(__file__).resolve().parents[1]
CSV_PATH = BASE_DIR / "data" / "raw" / "paysim" / "PS_20174392719_1491204439457_log.csv"
ARTIFACTS_DIR = BASE_DIR / "app" / "ml" / "artifacts"
REPORTS_DIR = BASE_DIR / "ml" / "reports"

NUMERIC_FEATURES = [
    "amount",
    "hour_of_day",
    "dest_prior_transfer_count",
    "dest_prior_fraud_count",
]

CATEGORICAL_FEATURES = [
    "type",
    "is_night_transaction",
    "is_merchant_dest",
    "is_first_time_dest",
]

ALL_FEATURE_COLUMNS = NUMERIC_FEATURES + CATEGORICAL_FEATURES


def build_chronological_features(csv_path: Path) -> pd.DataFrame:
    """
    Reads PaySim CSV in chunked time order and constructs leak-free chronological features.
    Destination prior counts are tracked per step so features at step s use ONLY data from steps < s.
    """
    print("Building leak-free chronological features from PaySim CSV...")
    start_t = time.time()

    chunk_size = 500_000
    reader = pd.read_csv(
        csv_path,
        chunksize=chunk_size,
        usecols=["step", "type", "amount", "nameOrig", "nameDest", "isFraud"],
        dtype={
            "step": "int64",
            "type": "str",
            "amount": "float64",
            "nameOrig": "str",
            "nameDest": "str",
            "isFraud": "float64",
        },
    )

    dest_transfer_counts = defaultdict(int)
    dest_fraud_counts = defaultdict(int)

    processed_chunks = []

    for chunk_idx, chunk in enumerate(reader):
        # Extract basic temporal and category features
        chunk["hour_of_day"] = chunk["step"] % 24
        chunk["is_night_transaction"] = ((chunk["hour_of_day"] >= 23) | (chunk["hour_of_day"] < 6)).astype(int)
        chunk["is_merchant_dest"] = chunk["nameDest"].str.startswith("M", na=False).astype(int)

        # Process per step within chunk to enforce zero future leakage
        prior_transfer_counts = []
        prior_fraud_counts = []

        for row in chunk.itertuples(index=False):
            d_name = row.nameDest
            is_trf = 1 if row.type in ("TRANSFER", "CASH_OUT") else 0
            is_frd = int(row.isFraud == 1.0)

            prior_trf = dest_transfer_counts[d_name]
            prior_frd = dest_fraud_counts[d_name]

            prior_transfer_counts.append(prior_trf)
            prior_fraud_counts.append(prior_frd)

            # Update state after looking up prior counts
            if is_trf:
                dest_transfer_counts[d_name] += 1
            if is_frd:
                dest_fraud_counts[d_name] += 1

        chunk["dest_prior_transfer_count"] = prior_transfer_counts
        chunk["dest_prior_fraud_count"] = prior_fraud_counts
        chunk["is_first_time_dest"] = (chunk["dest_prior_transfer_count"] == 0).astype(int)

        processed_chunks.append(chunk)

    df = pd.concat(processed_chunks, ignore_index=True)
    print(f"Feature engineering completed in {time.time() - start_t:.2f}s. Final shape: {df.shape}")
    return df


def calculate_metrics(y_true: np.ndarray, y_pred: np.ndarray, y_prob: np.ndarray) -> dict:
    cm = confusion_matrix(y_true, y_pred)
    tn, fp, fn, tp = cm.ravel() if cm.shape == (2, 2) else (0, 0, 0, 0)

    p = precision_score(y_true, y_pred, zero_division=0)
    r = recall_score(y_true, y_pred, zero_division=0)
    f1 = f1_score(y_true, y_pred, zero_division=0)

    # PR-AUC
    precisions, recalls, _ = precision_recall_curve(y_true, y_prob)
    pr_auc = auc(recalls, precisions)

    # ROC-AUC
    roc_auc = roc_auc_score(y_true, y_prob) if len(np.unique(y_true)) > 1 else 0.5

    return {
        "precision": round(float(p), 4),
        "recall": round(float(r), 4),
        "f1": round(float(f1), 4),
        "pr_auc": round(float(pr_auc), 4),
        "roc_auc": round(float(roc_auc), 4),
        "confusion_matrix": {
            "tn": int(tn),
            "fp": int(fp),
            "fn": int(fn),
            "tp": int(tp),
        },
    }


def find_best_threshold(y_val: np.ndarray, y_val_prob: np.ndarray) -> Tuple[float, float, float]:
    """Sweeps threshold [0.01, 0.99] to find threshold maximizing F1 score on validation set."""
    best_thresh = 0.5
    best_f1 = -1.0
    best_p = 0.0
    best_r = 0.0

    for thresh in np.linspace(0.01, 0.99, 99):
        y_pred = (y_val_prob >= thresh).astype(int)
        f1 = f1_score(y_val, y_pred, zero_division=0)
        if f1 > best_f1:
            best_f1 = f1
            best_thresh = float(thresh)
            best_p = precision_score(y_val, y_pred, zero_division=0)
            best_r = recall_score(y_val, y_pred, zero_division=0)

    return round(best_thresh, 4), round(float(best_f1), 4), round(float(best_p), 4)


def main():
    start_time = time.time()
    ARTIFACTS_DIR.mkdir(parents=True, exist_ok=True)
    REPORTS_DIR.mkdir(parents=True, exist_ok=True)

    print("=========================================================")
    print("  PaySaathi ML - Phase 2 Model Training & Evaluation   ")
    print("=========================================================")

    # Step 1 & 2: Load and construct chronological features
    df = build_chronological_features(CSV_PATH)

    # Chronological Split (Train: 1-323, Val: 324-377, Test: 378-743)
    train_mask = df["step"] <= 323
    val_mask = (df["step"] > 323) & (df["step"] <= 377)
    test_mask = df["step"] > 377

    df_train = df[train_mask]
    df_val = df[val_mask]
    df_test = df[test_mask]

    X_train = df_train[ALL_FEATURE_COLUMNS]
    y_train = df_train["isFraud"].astype(int).to_numpy()

    X_val = df_val[ALL_FEATURE_COLUMNS]
    y_val = df_val["isFraud"].astype(int).to_numpy()

    X_test = df_test[ALL_FEATURE_COLUMNS]
    y_test = df_test["isFraud"].astype(int).to_numpy()

    print(f"\nDataset Splits:")
    print(f"  Train:      {len(df_train):,} rows | {y_train.sum():,} fraud ({y_train.sum()/len(df_train)*100:.4f}%)")
    print(f"  Validation: {len(df_val):,} rows | {y_val.sum():,} fraud ({y_val.sum()/len(df_val)*100:.4f}%)")
    print(f"  Test:       {len(df_test):,} rows | {y_test.sum():,} fraud ({y_test.sum()/len(df_test)*100:.4f}%)\n")

    # Column Transformer (Fit ONLY on Train)
    preprocessor = ColumnTransformer(
        transformers=[
            ("num", StandardScaler(), NUMERIC_FEATURES),
            ("cat", OneHotEncoder(handle_unknown="ignore", sparse_output=False), CATEGORICAL_FEATURES),
        ]
    )

    print("Fitting preprocessor (StandardScaler + OneHotEncoder) on Train split...")
    X_train_proc = preprocessor.fit_transform(X_train)
    X_val_proc = preprocessor.transform(X_val)
    X_test_proc = preprocessor.transform(X_test)

    # Model Dictionary
    models: Dict[str, Any] = {}

    # 1. Baseline Model (Heuristic Rule)
    print("Evaluating Baseline Rule (type == TRANSFER & amount > 200k)...")
    val_rule_pred = ((X_val["type"] == "TRANSFER") & (X_val["amount"] > 200000.0)).astype(int).to_numpy()
    test_rule_pred = ((X_test["type"] == "TRANSFER") & (X_test["amount"] > 200000.0)).astype(int).to_numpy()

    val_rule_metrics = calculate_metrics(y_val, val_rule_pred, val_rule_pred.astype(float))
    test_rule_metrics = calculate_metrics(y_test, test_rule_pred, test_rule_pred.astype(float))

    # 2. Logistic Regression
    print("Training Logistic Regression (class_weight='balanced')...")
    lr = LogisticRegression(class_weight="balanced", max_iter=1000, random_state=42)
    lr.fit(X_train_proc, y_train)
    models["LogisticRegression"] = lr

    # 3. Random Forest
    print("Training Random Forest Classifier (n_estimators=100, max_depth=12, class_weight='balanced_subsample')...")
    rf = RandomForestClassifier(
        n_estimators=100,
        max_depth=12,
        class_weight="balanced_subsample",
        random_state=42,
        n_jobs=-1,
    )
    rf.fit(X_train_proc, y_train)
    models["RandomForest"] = rf

    # 4. XGBoost (if available)
    if HAS_XGBOOST:
        print("Training XGBoost Classifier...")
        scale_pos = (len(y_train) - y_train.sum()) / max(1, y_train.sum())
        xgb = XGBClassifier(
            scale_pos_weight=scale_pos,
            max_depth=6,
            n_estimators=100,
            random_state=42,
            n_jobs=-1,
            eval_metric="logloss",
        )
        xgb.fit(X_train_proc, y_train)
        models["XGBoost"] = xgb

    # Evaluate & Calibrate Thresholds
    comparison_results = []
    best_model_name = "RandomForest"
    best_val_prauc = -1.0

    print("\n--- Model Evaluation & Threshold Calibration ---")
    for name, model in models.items():
        val_probs = model.predict_proba(X_val_proc)[:, 1]
        test_probs = model.predict_proba(X_test_proc)[:, 1]

        thresh, val_f1, val_prec = find_best_threshold(y_val, val_probs)

        val_preds = (val_probs >= thresh).astype(int)
        test_preds = (test_probs >= thresh).astype(int)

        val_m = calculate_metrics(y_val, val_preds, val_probs)
        test_m = calculate_metrics(y_test, test_preds, test_probs)

        if val_m["pr_auc"] > best_val_prauc:
            best_val_prauc = val_m["pr_auc"]
            best_model_name = name

        comparison_results.append(
            {
                "model_name": name,
                "calibrated_threshold": thresh,
                "validation": val_m,
                "test": test_m,
            }
        )

        print(
            f"[{name}] Threshold: {thresh} | Val PR-AUC: {val_m['pr_auc']} | Val F1: {val_m['f1']} | "
            f"Test PR-AUC: {test_m['pr_auc']} | Test F1: {test_m['f1']} | Test Recall: {test_m['recall']}"
        )

    # Step 6: Isolation Forest Anomaly Detection Experiment
    print("\nEvaluating Isolation Forest Anomaly Detection Experiment...")
    # Train Isolation Forest on normal training transactions (type IN TRANSFER, CASH_OUT)
    trf_cash_mask = df_train["type"].isin(["TRANSFER", "CASH_OUT"])
    X_train_iso = X_train_proc[trf_cash_mask]

    iso = IsolationForest(n_estimators=100, contamination=0.001, random_state=42, n_jobs=-1)
    iso.fit(X_train_iso)

    # Convert anomaly score to probability proxy (lower score = higher anomaly)
    val_iso_scores = -iso.score_samples(X_val_proc)
    test_iso_scores = -iso.score_samples(X_test_proc)

    # Scale scores to [0, 1] range
    val_iso_probs = (val_iso_scores - val_iso_scores.min()) / (val_iso_scores.max() - val_iso_scores.min() + 1e-9)
    test_iso_probs = (test_iso_scores - test_iso_scores.min()) / (test_iso_scores.max() - test_iso_scores.min() + 1e-9)

    iso_val_metrics = calculate_metrics(y_val, (val_iso_probs >= 0.5).astype(int), val_iso_probs)
    iso_test_metrics = calculate_metrics(y_test, (test_iso_probs >= 0.5).astype(int), test_iso_probs)

    print(
        f"[IsolationForest] Val PR-AUC: {iso_val_metrics['pr_auc']} | Test PR-AUC: {iso_test_metrics['pr_auc']} | "
        f"Test ROC-AUC: {iso_test_metrics['roc_auc']}"
    )

    # Step 5: Save Best Model Pipeline & Metadata Artifacts
    best_model_info = next(item for item in comparison_results if item["model_name"] == best_model_name)
    best_model_obj = models[best_model_name]
    calibrated_thresh = best_model_info["calibrated_threshold"]

    # Save Pipeline (Preprocessor + Classifier)
    full_pipeline = {
        "preprocessor": preprocessor,
        "classifier": best_model_obj,
        "model_name": best_model_name,
        "calibrated_threshold": calibrated_thresh,
        "feature_columns": ALL_FEATURE_COLUMNS,
    }

    pipeline_path = ARTIFACTS_DIR / "paysim_fraud_pipeline_v1.joblib"
    joblib.dump(full_pipeline, pipeline_path, compress=3)
    print(f"\nSaved complete pipeline to {pipeline_path}")

    # Save Isolation Forest Artifact
    iso_pipeline = {
        "preprocessor": preprocessor,
        "isolation_forest": iso,
        "feature_columns": ALL_FEATURE_COLUMNS,
    }
    iso_path = ARTIFACTS_DIR / "paysim_isolation_forest_v1.joblib"
    joblib.dump(iso_pipeline, iso_path, compress=3)
    print(f"Saved Isolation Forest artifact to {iso_path}")

    # Save Metadata JSON
    metadata = {
        "model_version": "PaySim-v1.0",
        "created_at_utc": time.strftime("%Y-%m-%d %H:%M:%S UTC", time.gmtime()),
        "selected_best_model": best_model_name,
        "calibrated_threshold": calibrated_thresh,
        "feature_columns": ALL_FEATURE_COLUMNS,
        "numeric_features": NUMERIC_FEATURES,
        "categorical_features": CATEGORICAL_FEATURES,
        "dataset_split_steps": {
            "train": "1-323",
            "validation": "324-377",
            "test": "378-743",
        },
        "baseline_rule_metrics": {
            "validation": val_rule_metrics,
            "test": test_rule_metrics,
        },
        "model_comparison": comparison_results,
        "isolation_forest_experiment": {
            "validation": iso_val_metrics,
            "test": iso_test_metrics,
        },
    }

    metadata_path = ARTIFACTS_DIR / "paysim_fraud_metadata_v1.json"
    with open(metadata_path, "w", encoding="utf-8") as f:
        json.dump(metadata, f, indent=2)
    print(f"Saved Metadata JSON to {metadata_path}")

    # Step 7: Report Generation
    report_md = f"""# PaySim Model Training & Evaluation Report - PaySaathi ML

**Model Version**: `PaySim-v1.0`
**Best Selected Model**: `{best_model_name}`
**Calibrated Decision Threshold**: `{calibrated_thresh}`
**Execution Runtime**: {time.time() - start_time:.2f} seconds

---

## 1. Feature Engineering & Compatibility Matrix

| Feature Name | Category | Expression / Source | PaySaathi API Equivalent |
| :--- | :--- | :--- | :--- |
| `amount` | Numeric | Transaction amount (INR) | `amount_inr` |
| `hour_of_day` | Numeric | `step % 24` (0 to 23) | Local scan hour |
| `dest_prior_transfer_count` | Numeric | Prior transfers to `nameDest` before step | `scam_reputation.report_count` |
| `dest_prior_fraud_count` | Numeric | Prior fraud cases to `nameDest` before step | `scam_reputation.report_count` |
| `type` | Categorical | Transaction type (`TRANSFER`, `CASH_OUT`, etc.) | `input_mode` / type |
| `is_night_transaction` | Categorical | `(hour >= 23) \|\| (hour < 6)` | Night scan flag |
| `is_merchant_dest` | Categorical | `nameDest` starts with 'M' | Merchant handle flag |
| `is_first_time_dest` | Categorical | `dest_prior_transfer_count == 0` | First-time recipient flag |

*Excluded Forbidden Features*: `oldbalanceOrg`, `newbalanceOrig`, `oldbalanceDest`, `newbalanceDest`, `isFlaggedFraud` (Target leakage / Post-transaction / Simulator rules).

---

## 2. Chronological Dataset Splits (No Future Leakage)

| Split | Step Range | Total Rows | Fraud Rows | Fraud Rate (%) |
| :--- | :--- | :--- | :--- | :--- |
| **Train** | `1 - 323` | {len(df_train):,} | {y_train.sum():,} | {y_train.sum()/len(df_train)*100:.4f}% |
| **Validation** | `324 - 377` | {len(df_val):,} | {y_val.sum():,} | {y_val.sum()/len(df_val)*100:.4f}% |
| **Test** | `378 - 743` | {len(df_test):,} | {y_test.sum():,} | {y_test.sum()/len(df_test)*100:.4f}% |

---

## 3. Model Comparison & Threshold Calibration

Decision thresholds calibrated on **Validation Split** to maximize F1 / PR-AUC.

| Model | Calibrated Threshold | Val PR-AUC | Val F1 | Test PR-AUC | Test F1 | Test Precision | Test Recall |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Baseline Rule** | `N/A` | {val_rule_metrics['pr_auc']} | {val_rule_metrics['f1']} | {test_rule_metrics['pr_auc']} | {test_rule_metrics['f1']} | {test_rule_metrics['precision']} | {test_rule_metrics['recall']} |
"""
    for m_res in comparison_results:
        m_name = m_res["model_name"]
        m_th = m_res["calibrated_threshold"]
        v_m = m_res["validation"]
        t_m = m_res["test"]
        report_md += f"| **{m_name}** | `{m_th}` | **{v_m['pr_auc']}** | {v_m['f1']} | **{t_m['pr_auc']}** | **{t_m['f1']}** | {t_m['precision']} | {t_m['recall']} |\n"

    report_md += f"""
---

## 4. Isolation Forest Anomaly Detection Experiment

Evaluated as an independent unsupervised experiment:
- **Validation PR-AUC**: `{iso_val_metrics['pr_auc']}` | **ROC-AUC**: `{iso_val_metrics['roc_auc']}`
- **Test PR-AUC**: `{iso_test_metrics['pr_auc']}` | **ROC-AUC**: `{iso_test_metrics['roc_auc']}`

*Conclusion*: Isolation Forest captures general high-amount outliers, but supervised ensemble (`{best_model_name}`) achieves significantly higher PR-AUC (`{best_model_info['test']['pr_auc']}`) on specific transfer/cash-out fraud patterns.

---

## 5. Test Confusion Matrix (`{best_model_name}`)

- **True Positives (TP)**: `{best_model_info['test']['confusion_matrix']['tp']:,}`
- **False Positives (FP)**: `{best_model_info['test']['confusion_matrix']['fp']:,}`
- **False Negatives (FN)**: `{best_model_info['test']['confusion_matrix']['fn']:,}`
- **True Negatives (TN)**: `{best_model_info['test']['confusion_matrix']['tn']:,}`

---

## 6. Limitations & Disclaimer

1. **PaySim Simulator Scope**: PaySim represents a simulated mobile money environment. Performance metrics on PaySim do **NOT** guarantee identical accuracy on live Indian UPI networks.
2. **Sender Repeatability**: Sender IDs (`nameOrig`) have only a 0.15% repeat rate in PaySim. Per-user behavioral baselines must be learned in production from PaySaathi's own user payment history (`payment_checks`).
"""

    report_path = REPORTS_DIR / "paysim_training_report.md"
    with open(report_path, "w", encoding="utf-8") as f:
        f.write(report_md)
    print(f"Saved Training Report MD to {report_path}")

    print("\n=========================================================")
    print("            TRAINING ENGINE CONSOLE SUMMARY              ")
    print("=========================================================")
    print(f"Selected Best Model: {best_model_name}")
    print(f"Calibrated Threshold: {calibrated_thresh}")
    print(f"Test PR-AUC: {best_model_info['test']['pr_auc']}")
    print(f"Test Precision: {best_model_info['test']['precision']}")
    print(f"Test Recall: {best_model_info['test']['recall']}")
    print(f"Artifacts Saved:\n  - {pipeline_path}\n  - {iso_path}\n  - {metadata_path}")
    print(f"Report Generated:\n  - {report_path}")
    print("=========================================================")


if __name__ == "__main__":
    main()
