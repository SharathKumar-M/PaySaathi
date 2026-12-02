# PaySim Model Training & Evaluation Report - PaySaathi ML

**Model Version**: `PaySim-v1.0`
**Best Selected Model**: `RandomForest`
**Calibrated Decision Threshold**: `0.97`
**Execution Runtime**: 193.46 seconds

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
| **Train** | `1 - 323` | 4,463,587 | 3,643 | 0.0816% |
| **Validation** | `324 - 377` | 943,289 | 560 | 0.0594% |
| **Test** | `378 - 743` | 955,744 | 4,010 | 0.4196% |

---

## 3. Model Comparison & Threshold Calibration

Decision thresholds calibrated on **Validation Split** to maximize F1 / PR-AUC.

| Model | Calibrated Threshold | Val PR-AUC | Val F1 | Test PR-AUC | Test F1 | Test Precision | Test Recall |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Baseline Rule** | `N/A` | 0.1677 | 0.0056 | 0.1828 | 0.0412 | 0.0219 | 0.3409 |
| **LogisticRegression** | `0.99` | **0.0159** | 0.0569 | **0.2762** | **0.3424** | 0.4617 | 0.2721 |
| **RandomForest** | `0.97` | **0.1469** | 0.151 | **0.4082** | **0.3695** | 0.7091 | 0.2499 |

---

## 4. Isolation Forest Anomaly Detection Experiment

Evaluated as an independent unsupervised experiment:
- **Validation PR-AUC**: `0.0292` | **ROC-AUC**: `0.7958`
- **Test PR-AUC**: `0.0868` | **ROC-AUC**: `0.7994`

*Conclusion*: Isolation Forest captures general high-amount outliers, but supervised ensemble (`RandomForest`) achieves significantly higher PR-AUC (`0.4082`) on specific transfer/cash-out fraud patterns.

---

## 5. Test Confusion Matrix (`RandomForest`)

- **True Positives (TP)**: `1,002`
- **False Positives (FP)**: `411`
- **False Negatives (FN)**: `3,008`
- **True Negatives (TN)**: `951,323`

---

## 6. Limitations & Disclaimer

1. **PaySim Simulator Scope**: PaySim represents a simulated mobile money environment. Performance metrics on PaySim do **NOT** guarantee identical accuracy on live Indian UPI networks.
2. **Sender Repeatability**: Sender IDs (`nameOrig`) have only a 0.15% repeat rate in PaySim. Per-user behavioral baselines must be learned in production from PaySaathi's own user payment history (`payment_checks`).
