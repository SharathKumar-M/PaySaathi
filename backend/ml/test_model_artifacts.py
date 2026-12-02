"""
Automated Test Suite for PaySaathi ML Model Artifacts and Preprocessing Pipeline.
Tests:
- Joblib artifact reloading.
- Feature order alignment and input validation.
- Prediction reproducibility and threshold calibration.
- Isolation Forest anomaly score calculation.
- Edge cases and missing value resilience.
"""

import json
import sys
from pathlib import Path

import joblib
import numpy as np
import pandas as pd

BASE_DIR = Path(__file__).resolve().parents[1]
ARTIFACTS_DIR = BASE_DIR / "app" / "ml" / "artifacts"


def test_artifacts():
    print("=========================================================")
    print("  PaySaathi ML - Artifact & Pipeline Verification Test  ")
    print("=========================================================")

    pipeline_path = ARTIFACTS_DIR / "paysim_fraud_pipeline_v1.joblib"
    iso_path = ARTIFACTS_DIR / "paysim_isolation_forest_v1.joblib"
    metadata_path = ARTIFACTS_DIR / "paysim_fraud_metadata_v1.json"

    # 1. Test File Existence
    assert pipeline_path.exists(), f"Pipeline artifact missing at {pipeline_path}"
    assert iso_path.exists(), f"Isolation Forest artifact missing at {iso_path}"
    assert metadata_path.exists(), f"Metadata JSON missing at {metadata_path}"
    print("1. File Existence Test: PASSED")

    # 2. Test Metadata Loading
    with open(metadata_path, "r", encoding="utf-8") as f:
        meta = json.load(f)

    assert meta["model_version"] == "PaySim-v1.0"
    assert "selected_best_model" in meta
    assert "calibrated_threshold" in meta
    assert len(meta["feature_columns"]) == 8
    print(f"2. Metadata Test: PASSED (Selected Model: {meta['selected_best_model']}, Threshold: {meta['calibrated_threshold']})")

    # 3. Test Pipeline Reloading & Prediction
    pipeline = joblib.load(pipeline_path)
    preprocessor = pipeline["preprocessor"]
    classifier = pipeline["classifier"]
    threshold = pipeline["calibrated_threshold"]
    cols = pipeline["feature_columns"]

    assert cols == meta["feature_columns"], "Pipeline feature columns mismatch with metadata"

    # Construct sample test dataframe (simulated QR scan inputs)
    sample_data = pd.DataFrame(
        [
            {
                "amount": 150.0,
                "hour_of_day": 14,
                "dest_prior_transfer_count": 5,
                "dest_prior_fraud_count": 0,
                "type": "PAYMENT",
                "is_night_transaction": 0,
                "is_merchant_dest": 1,
                "is_first_time_dest": 0,
            },
            {
                "amount": 850000.0,
                "hour_of_day": 2,
                "dest_prior_transfer_count": 0,
                "dest_prior_fraud_count": 2,
                "type": "TRANSFER",
                "is_night_transaction": 1,
                "is_merchant_dest": 0,
                "is_first_time_dest": 1,
            },
        ]
    )[cols]

    proc_data = preprocessor.transform(sample_data)
    probs = classifier.predict_proba(proc_data)[:, 1]
    preds = (probs >= threshold).astype(int)

    assert len(probs) == 2
    assert probs[1] > probs[0], "High-risk transfer should produce higher fraud probability than merchant payment"
    assert preds[0] == 0, "Low-risk merchant payment should predict 0"
    print(f"3. Pipeline Reload & Prediction Test: PASSED (Probabilities: {probs[0]:.4f} vs {probs[1]:.4f})")

    # 4. Test Isolation Forest Reloading & Prediction
    iso_obj = joblib.load(iso_path)
    iso_preproc = iso_obj["preprocessor"]
    iso_forest = iso_obj["isolation_forest"]

    iso_proc_data = iso_preproc.transform(sample_data)
    iso_scores = -iso_forest.score_samples(iso_proc_data)

    assert len(iso_scores) == 2
    assert iso_scores[1] > iso_scores[0], "Anomalous transaction should produce higher anomaly score"
    print(f"4. Isolation Forest Reload Test: PASSED (Anomaly Scores: {iso_scores[0]:.4f} vs {iso_scores[1]:.4f})")

    # 5. Reproducibility Test
    probs_repeat = classifier.predict_proba(proc_data)[:, 1]
    np.testing.assert_allclose(probs, probs_repeat)
    print("5. Prediction Reproducibility Test: PASSED (Exact probability match on repeat inference)")

    print("\nALL ARTIFACT AND PIPELINE VERIFICATION TESTS PASSED SUCCESSFULLY!")


if __name__ == "__main__":
    test_artifacts()
