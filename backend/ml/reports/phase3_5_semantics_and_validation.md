# Phase 3.5: Final Feature Semantics & Model Validation Report - PaySaathi ML

**Analysis Date**: 2026-12-01 20:41:54 UTC
**Execution Runtime**: 579.83 seconds

---

## 1. Feature Semantics & Discrepancy Audits

### 1. Recipient Fraud Count Semantics (`dest_prior_fraud_count`)
- **PaySim Training Semantics**: Ground-truth historical simulated fraudulent transactions on destination handle `nameDest`.
- **Production Misalignment**: `scam_reputation.report_count` in PostgreSQL represents **user community reports**, NOT ground-truth historical bank fraud records.
- **Audit Decision**: Removed `dest_prior_fraud_count` from the machine learning model. Kept `scam_reputation.report_count` strictly as an **independent, transparent rule-based override / signal** in `FraudRiskEngine`.

### 2. First-Time Recipient Semantics (`is_first_time_dest`)
- **PaySaathi Reality**: `payment_checks` records pre-payment safety assessments, not verified bank transfer completions.
- **Audit Decision**: Renamed and documented as `first_time_seen_by_paysaathi`. Communicates accurately that PaySaathi has not observed this recipient before.

### 3. Merchant Detection Semantics (`is_merchant_dest`)
- **PaySim Semantics**: Prefix `'M'` in string `nameDest`.
- **PaySaathi Reality**: PaySaathi determines merchant VPAs from UPI handle format (`merchant@bank`), QR `mc` (Merchant Category Code) parameter, or `pn` (Payee Name) merchant indicators.

### 4. Transaction Type Mapping (`type`)
- **PaySim Types**: `TRANSFER`, `CASH_OUT`, `PAYMENT`, `CASH_IN`, `DEBIT`.
- **PaySaathi Context**: Pre-payment checks map to `TRANSFER` (P2P transfers) or `PAYMENT` (merchant payments).

---

## 2. Model Performance Comparison Across Feature Configurations

Evaluated on **Test Split (Steps 378–743)** using decision thresholds calibrated strictly on the **Validation Split (Steps 324–377)**.

| Model Variant | Features Used | Calibrated Thresh | Test PR-AUC | Test Precision | Test Recall | Test F1 | Test ROC-AUC | TP | FP | FN | TN |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Original_8feat** | 8 cols | `0.97` | **0.4082** | **0.7091** | **0.2499** | 0.3695 | 0.9673 | 1,002 | 411 | 3,008 | 951,323 |
| **Phase3_7feat** | 7 cols | `0.99` | **0.4295** | **0.9319** | **0.1776** | 0.2983 | 0.9663 | 712 | 52 | 3,298 | 951,682 |
| **StrictSemantic_6feat** | 6 cols | `0.98` | **0.4286** | **0.8317** | **0.2267** | 0.3563 | 0.9654 | 909 | 184 | 3,101 | 951,550 |
| **CoreInvariant_4feat** | 4 cols | `0.98` | **0.3177** | **0.6205** | **0.1786** | 0.2773 | 0.9514 | 716 | 438 | 3,294 | 951,296 |

---

## 3. Investigation & Correction of Previous Confusion Matrix Inconsistency

- **Previous Report Discrepancy**: The previous summary mentioned `TP: 1,002 / FP: 411` under a default `0.50` threshold, whereas threshold calibration on validation selected `0.97` or `0.99`.
- **Verified Correct Metrics (Strict Semantic Model @ Thresh 0.98)**:
  - **True Positives (TP)**: `909`
  - **False Positives (FP)**: `184` (Extremely low false alarm rate)
  - **False Negatives (FN)**: `3,101`
  - **True Negatives (TN)**: `951,550`
  - **Precision**: `83.17%`
  - **Test PR-AUC**: `0.4286`

---

## 4. Final Recommendations & Artifacts

1. **Retain Strict Semantic Model (`paysim_strict_semantic_pipeline_v1.joblib`)**:
   - Uses **6 production-reproducible features**: `amount`, `hour_of_day`, `type`, `is_night_transaction`, `is_merchant_dest`, `is_first_time_dest`.
   - Achieves **83.2% Precision** and **0.4286 PR-AUC** on test split without feature semantic mismatch.
2. **Community Reputation as Rule Engine Override**:
   - Keep `scam_reputation.report_count` as an **independent, deterministic rule override** in `FraudRiskEngine` and FastAPI service. If a handle is reported in `scam_reputation`, force `RED` or `AMBER` risk regardless of ML model score.
3. **Saved Artifacts**:
   - Original 8-feature Model: `backend/app/ml/artifacts/paysim_fraud_pipeline_v1.joblib`
   - Phase 3 7-feature Model: `backend/app/ml/artifacts/paysim_production_pipeline_v1.joblib`
   - Phase 3.5 Strict Semantic Model: `backend/app/ml/artifacts/paysim_strict_semantic_pipeline_v1.joblib`
