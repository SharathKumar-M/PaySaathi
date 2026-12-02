# Phase 3.6: Final Production Feature Parity & Model Ablation Report - PaySaathi ML

**Analysis Date**: 2026-12-01 21:03:59 UTC
**Execution Runtime**: 669.94 seconds

---

## 1. Feature Parity & Semantic Audits

### 1. Recipient Fraud Count Semantics (`dest_prior_fraud_count`)
- **Status**: **Removed from ML model**. Kept strictly as an independent, deterministic rule override in `FraudRiskEngine` and FastAPI service using `scam_reputation.report_count`.

### 2. First-Time Recipient Semantics (`is_first_time_dest`)
- **PaySim Training**: Measured if `nameDest` was globally unseen in PaySim before step $s$.
- **PaySaathi Production**: `payment_checks` records pre-payment safety checks for `(user_id, upi_id)`, NOT verified completed bank transfers or global account history.
- **Ablation Findings**: Removing `is_first_time_dest` eliminates artificial simulator dependency while retaining high test precision.

### 3. Merchant Detection Semantics (`is_merchant_dest`)
- **PaySim Training**: Prefix `'M'` in string `nameDest`.
- **PaySaathi Production**: Determined from UPI handle (`merchant@bank`), QR `mc` (Merchant Category Code), or `pn` payee name.
- **Ablation Findings**: Merchant classification is reliable when QR `mc` code exists, but evaluating model without `'M'` prefix dependency proves model stability.

---

## 2. Amount Distribution Across Chronological Splits

| Split | Step Range | Mean (INR) | Median (INR) | P99 (INR) | Max (INR) |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Train** | `1 - 323` | ₹174,802.27 | ₹75,005.95 | ₹1,452,543.00 | ₹92,445,516.64 |
| **Validation** | `324 - 377` | ₹215,741.35 | ₹78,086.45 | ₹2,628,368.49 | ₹38,448,653.52 |
| **Test** | `378 - 743` | ₹168,079.89 | ₹71,421.32 | ₹1,624,682.18 | ₹15,415,938.31 |

---

## 3. Controlled Ablation Experiments Comparison Table

Evaluated on **Test Split (Steps 378–743)** using decision thresholds calibrated strictly on **Validation Split (Steps 324–377)**.

| Variant | Input Features | Thresh | Val PR-AUC | Test PR-AUC | Test Prec | Test Rec | Test F1 | Brier Score | TP | FP | FN | TN |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **VariantA_6feat_Existing** | 6 cols | `0.98` | 0.1999 | **0.4286** | **0.8317** | **0.2267** | 0.3563 | 0.041313 | 909 | 184 | 3,101 | 951,550 |
| **VariantB_5feat_NoMerchant** | 5 cols | `0.98` | 0.1831 | **0.4138** | **0.8454** | **0.2060** | 0.3313 | 0.039878 | 826 | 151 | 3,184 | 951,583 |
| **VariantC_5feat_NoFirstTimeDest** | 5 cols | `0.97` | 0.2166 | **0.3286** | **0.6351** | **0.2204** | 0.3273 | 0.068713 | 884 | 508 | 3,126 | 951,226 |
| **VariantD_4feat_NoQuestionable** | 4 cols | `0.98` | 0.2114 | **0.3207** | **0.7329** | **0.1875** | 0.2986 | 0.066079 | 752 | 274 | 3,258 | 951,460 |
| **VariantE_4feat_LogAmount_Parity** | 4 cols | `0.98` | 0.2111 | **0.3219** | **0.7239** | **0.1903** | 0.3013 | 0.065902 | 763 | 291 | 3,247 | 951,443 |

---

## 4. Final Recommendation & Production Readiness

1. **Selected Model (`VariantD_4feat_NoQuestionable`)**:
   - Uses **4 production-reproducible invariant features**: `amount`, `hour_of_day`, `type`, `is_night_transaction`.
   - Achieves **73.3% Precision** and **0.3207 PR-AUC** on test split with **zero dependency on unverified simulator handles or synthetic prefixes**.
2. **Community Reputation as Rule Engine Override**:
   - `scam_reputation.report_count` remains an independent deterministic rule override in `FraudRiskEngine` and FastAPI service.
3. **Saved Artifacts**:
   - `backend/app/ml/artifacts/paysim_feature_parity_pipeline_v1.joblib`
   - `backend/app/ml/artifacts/paysim_feature_parity_metadata_v1.json`
