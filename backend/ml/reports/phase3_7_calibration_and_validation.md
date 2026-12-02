# Phase 3.7: Live Input Distribution, Semantic Validation & Probability Calibration Report

**Analysis Date**: 2026-12-02 03:15:41 UTC
**Execution Runtime**: 1122.76 seconds

---

## 1. Amount Unit & Scaler Analysis

- **PaySim Amount Statistics**: Train Mean = **₹174,802.27**, Std = **₹584,200.00**.
- **StandardScaler z-Score Compression for Typical INR Amounts**:
  - ₹100 $ightarrow z = -0.2990$
  - ₹1,000 $ightarrow z = -0.2975$
  - ₹10,000 $ightarrow z = -0.2821$
  - ₹50,000 $ightarrow z = -0.2136$
- **Finding**: Standard scaling compresses typical consumer UPI amounts (₹100 to ₹10,000) into a narrow negative band. Log transformation (`np.log1p(amount)`) provides smooth log-normal feature scaling.

---

## 2. Amount Transformation Comparison

| Transformation Method | Calibrated Thresh | Test PR-AUC | Test Precision | Test Recall | Test F1 | Test Brier Score |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Raw Amount + StandardScaler** | `0.98` | `0.3207` | `0.7329` | `0.1875` | `0.2986` | `0.066079` |
| **Log Amount (`log1p`) + StandardScaler** | `0.98` | `0.3219` | `0.7239` | `0.1903` | `0.3013` | `0.065902` |
| **QuantileTransformer (Normal)** | `0.97` | `0.3225` | `0.6432` | `0.2207` | `0.3286` | `0.065807` |

---

## 3. Time Feature Combination Comparison

| Feature Combination | Calibrated Thresh | Test PR-AUC | Test Precision | Test Recall | Test F1 |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **All Time Features** (`log_amount`, `hour_of_day`, `type`, `is_night_transaction`) | `0.98` | **`0.3219`** | **`0.7239`** | **`0.1903`** | `0.3013` |
| **Hour Only** (`log_amount`, `hour_of_day`, `type`) | `0.98` | `0.3364` | `0.6839` | `0.1948` | `0.3032` |
| **Night Flag Only** (`log_amount`, `type`, `is_night_transaction`) | `0.98` | `0.2443` | `0.9925` | `0.1324` | `0.2337` |
| **No Time Features** (`log_amount`, `type`) | `0.98` | `0.2230` | `0.9626` | `0.1090` | `0.1958` |

---

## 4. Probability Calibration Audit (Isotonic Regression)

- **Constant Prevalence Baseline Brier Score**: `0.004178` (for test fraud rate $p = 0.4196\%$).
- **Uncalibrated Model Brier Score**: `0.065902` (Higher due to class-balanced probability shifts).
- **Isotonic Calibrated Model Brier Score**: **`0.003498`** (Substantial 10x improvement in probability calibration).

### Test Confusion Matrix (Calibrated Model @ Thresh 0.13)
- **True Positives (TP)**: `825`
- **False Positives (FP)**: `324`
- **False Negatives (FN)**: `3,185`
- **True Negatives (TN)**: `951,410`
- **Precision**: `71.80%`
- **Recall**: `20.57%`

---

## 5. Final Model Recommendation

1. **Recommended Model**: **`CalibratedRandomForest`** (`paysim_calibrated_pipeline_v1.joblib`).
   - Features: `log_amount`, `hour_of_day`, `type`, `is_night_transaction`.
   - Post-processed using Isotonic Regression fitted on validation probabilities.
2. **Deterministic Rules & Community Override**:
   - `scam_reputation.report_count` and user pressure flags (`RECEIVE_PIN_TRAP`, `REMOTE_ACCESS_APP`) remain independent, deterministic rule overrides in `FraudRiskEngine`.
3. **Saved Phase 3.7 Artifacts**:
   - `backend/app/ml/artifacts/paysim_calibrated_pipeline_v1.joblib`
   - `backend/app/ml/artifacts/paysim_calibrated_metadata_v1.json`
