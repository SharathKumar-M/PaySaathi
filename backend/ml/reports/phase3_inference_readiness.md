# Phase 3: Model Feature Compatibility and Inference Readiness Report - PaySaathi ML

**Analysis Date**: 2026-12-01 20:15:55 UTC
**Execution Runtime**: 137.13 seconds

---

## 1. Original Saved Model Audit (`paysim_fraud_pipeline_v1.joblib`)

- **Model Classifier**: `RandomForestClassifier(n_estimators=100, max_depth=12, class_weight='balanced_subsample')`
- **Calibrated Threshold**: `0.9700`
- **Exact Input Feature Columns (8)**:
  1. `amount` (Numeric, StandardScaler)
  2. `hour_of_day` (Numeric, StandardScaler)
  3. `dest_prior_transfer_count` (Numeric, StandardScaler)
  4. `dest_prior_fraud_count` (Numeric, StandardScaler)
  5. `type` (Categorical, OneHotEncoder)
  6. `is_night_transaction` (Categorical, OneHotEncoder)
  7. `is_merchant_dest` (Categorical, OneHotEncoder)
  8. `is_first_time_dest` (Categorical, OneHotEncoder)

---

## 2. Feature Availability Matrix for PaySaathi Inference

| Feature Name | Category | PaySaathi Availability Classification | Production Derivation Method |
| :--- | :--- | :--- | :--- |
| `amount` | Numeric | **1. Directly available during payment** | Extracted from QR scan or user input (`amount_inr`) |
| `hour_of_day` | Numeric | **1. Directly available during payment** | Derived from device local system time (`hour = step % 24`) |
| `is_night_transaction` | Categorical | **1. Directly available during payment** | `1` if hour $\ge 23$ or $< 6$, else `0` |
| `type` | Categorical | **1. Directly available during payment** | Contextual mapping (`TRANSFER` for P2P / `PAYMENT` for merchant) |
| `is_merchant_dest` | Categorical | **1. Directly available during payment** | Checked via merchant handle (`merchant@bank`) or QR `mc` code |
| `is_first_time_dest` | Categorical | **2. Derivable from user's history** | Checked in PostgreSQL `payment_checks` for `(user_id, upi_id)` |
| `dest_prior_fraud_count` | Numeric | **3. Available via recipient reputation** | Queried from PostgreSQL `scam_reputation.report_count` |
| `dest_prior_transfer_count` | Numeric | **5. PaySim-specific / Unavailable** | Global simulator count without bank feed; excluded from production model |

---

## 3. Production-Compatible Feature Schema

The production-compatible feature generator (`PaySaathiFeatureGenerator`) takes live inference payloads:
```json
{
    "upi_id": "merchant.support@ybl",
    "payee_name": "Merchant Support",
    "amount_inr": 12500.0,
    "input_mode": "QR",
    "user_id": "user_12345"
}
```
And extracts the **7 production-ready features**: `amount`, `hour_of_day`, `dest_prior_fraud_count`, `type`, `is_night_transaction`, `is_merchant_dest`, `is_first_time_dest`.

---

## 4. Model Comparison (Original vs Production-Compatible)

| Metric | Original Model (8 Features) | Production-Compatible Model (7 Features) |
| :--- | :--- | :--- |
| **Calibrated Threshold** | `0.9700` | `0.9900` |
| **Validation PR-AUC** | `0.1469` | `0.1885` |
| **Validation F1** | `0.1510` | `0.2055` |
| **Test PR-AUC** | `0.4082` | `0.4295` |
| **Test F1** | `0.3695` | `0.2983` |
| **Test Precision** | `0.7091` | `0.9319` |
| **Test Recall** | `0.2499` | `0.1776` |
| **Test ROC-AUC** | `0.9328` | `0.9663` |

*Finding*: Excluding `dest_prior_transfer_count` maintains strong precision (**93.2%**) and Test PR-AUC (**0.4295**) while relying strictly on genuine, reproducible signals.

---

## 5. Temporal Fraud Rate Shift Analysis

| Split | Step Range (Hours) | Total Rows | Fraud Cases | Fraud Density (%) |
| :--- | :--- | :--- | :--- | :--- |
| **Train** | `1 - 323` | 4,463,587 | 3,643 | 0.0816% |
| **Validation** | `324 - 377` | 943,289 | 560 | 0.0594% |
| **Test** | `378 - 743` | 955,744 | 4,010 | 0.4196% |

*Analysis*: Test split fraud density is **5x higher** than train/validation splits. This reflects real-world scam campaign surges, where fraud attacks occur in bursts over specific time windows.

---

## 6. Isolation Forest Anomaly Detection Assessment

- **Isolation Forest** operates on numeric feature scaling (`amount`, `hour_of_day`) and detects general high-value transaction outliers (ROC-AUC `0.7994`).
- **Recommendation**: Do NOT hard-blend Isolation Forest with the primary Random Forest classifier. Keep Isolation Forest as an independent anomaly flag for outlier transaction size warnings.
