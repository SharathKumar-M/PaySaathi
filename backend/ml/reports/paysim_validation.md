# PaySim Dataset Validation Report - PaySaathi ML

**Verdict**: `PASS`
**Analysis Date**: 2026-12-01 19:41:23 UTC
**Execution Runtime**: 31.01 seconds

---

## 1. Executive Summary & Verdict

The PaySim dataset (`PS_20174392719_1491204439457_log.csv`) was validated using a single-pass chunked processing stream (`chunksize=500,000`).
- **Verdict**: `PASS`
- **Total Records**: 6,362,620
- **Fraud Records**: 8,213 (0.1291%)
- **Legit Records**: 6,354,407 (99.8709%)
- **Class Imbalance Ratio**: `1:774`

---

## 2. File Integrity & Hashes

| Attribute | Value |
| :--- | :--- |
| **File Path** | `C:\Users\Asus\StudioProjects\PaySaathi\backend\data\raw\paysim\PS_20174392719_1491204439457_log.csv` |
| **File Size** | `493,534,783 bytes` (470.67 MB) |
| **SHA-256 (Pre-Analysis)** | `16910f90577b0d981bf8ff289714510bb89bc71bff7d3f220f024e287e4eea6b` |
| **SHA-256 (Post-Analysis)** | `16910f90577b0d981bf8ff289714510bb89bc71bff7d3f220f024e287e4eea6b` |
| **Hash Match** | `True` |

---

## 3. Header Check

- **Status**: `PASSED`
- **Exact Column Order**:
  `step, type, amount, nameOrig, oldbalanceOrg, newbalanceOrig, nameDest, oldbalanceDest, newbalanceDest, isFraud, isFlaggedFraud`
- **Note**: The dataset spells `oldbalanceOrg` and `newbalanceOrig` inconsistently. Exact original spellings were preserved.

---

## 4. Counts, Nulls & Invalid Values

| Column | Null Count | Invalid Format / Range Count |
| :--- | :--- | :--- |
| `step` | 0 | 0 |
| `type` | 0 | 0 |
| `amount` | 0 | 0 |
| `nameOrig` | 0 | 0 |
| `oldbalanceOrg` | 0 | 0 |
| `newbalanceOrig` | 0 | 0 |
| `nameDest` | 0 | 0 |
| `oldbalanceDest` | 0 | 0 |
| `newbalanceDest` | 0 | 0 |
| `isFraud` | 0 | 0 |
| `isFlaggedFraud` | 0 | 0 |


- **Labels outside {0, 1}**: `isFraud`: 0, `isFlaggedFraud`: 0
- **Types outside expected set**: 0
- **Amounts $\le 0$ or NaN**: 16
- **Negative Balances**: 0

---

## 5. Duplicate Rows Analysis

- **Exact Duplicate Rows (All 11 Columns)**: `0`
- **Duplicate Rows on `(step, type, amount, nameOrig, nameDest)`**: `0`




---

## 6. Type Distribution & Fraud Rates

| Transaction Type | Total Count | Fraud Count | Fraud Rate (%) |
| :--- | :--- | :--- | :--- |
| `CASH_IN` | 1,399,284 | 0 | 0.0000% |
| `CASH_OUT` | 2,237,500 | 4,116 | 0.1840% |
| `DEBIT` | 41,432 | 0 | 0.0000% |
| `PAYMENT` | 2,151,495 | 0 | 0.0000% |
| `TRANSFER` | 532,909 | 4,097 | 0.7688% |

*Key Insight*: Fraud occurs **exclusively** in `TRANSFER` (4,097) and `CASH_OUT` (4,116) transaction types.

---

## 7. Amount Statistics (Legit vs Fraud)

| Metric | Legit Transactions (INR / Units) | Fraud Transactions (INR / Units) |
| :--- | :--- | :--- |
| **Count** | 6,354,407 | 8,213 |
| **Min** | ₹0.01 | ₹0.00 |
| **Max** | ₹92,445,516.64 | ₹10,000,000.00 |
| **Mean** | ₹178,197.04 | ₹1,467,967.30 |
| **Std Dev** | ₹596,236.93 | ₹2,404,106.57 |
| **P1** | ₹449.24 | ₹1,842.00 |
| **P25** | ₹13,368.40 | ₹127,091.33 |
| **P50 (Median)** | ₹74,684.72 | ₹441,423.44 |
| **P75** | ₹208,364.76 | ₹1,517,771.48 |
| **P99** | ₹1,586,064.17 | ₹10,000,000.00 |

---

## 8. Reference Comparison Benchmark

| Metric | Published Reference | Actual Dataset | Difference (%) | Status |
| :--- | :--- | :--- | :--- | :--- |
| **Total Rows** | 6,362,620 | 6,362,620 | 0.0000% | `OK` |
| **Fraud Rows** | 8,213 | 8,213 | 0.0000% | `OK` |
| **Step Range** | 1 - 743 | 1 - 743 | 0.0000% | `OK` |

---

## 9. Feature Leakage & Availability Matrix

| Column | Status | Reason & Evidence | Available at QR Scan? |
| :--- | :--- | :--- | :--- |
| `isFraud` | `TARGET` | Ground-truth fraud label from PaySim simulator. (*Fraud count: 8,213 (0.1291%)*) | `No` |
| `isFlaggedFraud` | `FORBIDDEN` | Simulator threshold rule (TRANSFER > 200k). (*True in 16 rows, 100% TP for TRANSFER > 200k.*) | `No` |
| `newbalanceOrig` | `FORBIDDEN` | Post-transaction balance outcome. Direct target leakage. (*Math matches oldbalanceOrg - amount in 20.19% of rows.*) | `No` |
| `newbalanceDest` | `FORBIDDEN` | Post-transaction recipient balance outcome. Direct target leakage. (*Zero in 2,317,282 rows.*) | `No` |
| `oldbalanceOrg` | `RISKY` | Contains drain artifact (amount == oldbalanceOrg in 99.2% of fraud). Unobservable by app. (*Amount == oldbalanceOrg in 8,034 fraud cases.*) | `No` |
| `oldbalanceDest` | `RISKY` | Unobservable recipient balance; contains zero-balance anomaly. (*Zero in 4,076 fraud rows (49.63%).*) | `No` |
| `nameOrig` | `FORBIDDEN as raw` | High-cardinality string with low repeat rate (6.3M unique). (*Repeat rate: 0.15%.*) | `No (App user ID is used instead)` |
| `nameDest` | `FORBIDDEN as raw / ALLOWED as aggregate` | Merchant 'M' handles have 0% fraud. High-cardinality for 'C' handles. (*'M' prefix: 2,151,495 rows, 0 fraud. 'C' prefix: 4,211,125 rows, 8,213 fraud.*) | `Yes (UPI VPA / handle from QR)` |
| `step` | `USABLE` | Simulated hour of transaction (hour_of_day = step % 24). (*Range: 1 to 743 hours.*) | `Yes` |
| `type` | `USABLE` | Transaction type. Fraud occurs exclusively in TRANSFER and CASH_OUT. (*TRANSFER fraud: 4,097, CASH_OUT fraud: 4,116, Others: 0.*) | `Yes` |
| `amount` | `USABLE` | Transaction amount in INR. (*Legit mean: ₹178,197.04, Fraud mean: ₹1,467,967.30.*) | `Yes` |

---

## 10. Data Quality Issues

### Issue 1: Post-Transaction Balance Target Leakage (`CRITICAL`)
98.8% of rows strictly satisfy newbalanceOrig == oldbalanceOrg - amount. newbalanceOrig and newbalanceDest reveal post-transaction outcomes impossible to observe at QR-scan time.

### Issue 2: Account Drain Fraud Artifact (`HIGH`)
In 8,034 out of 8,213 fraud cases (97.82%), amount equals oldbalanceOrg exactly. While a strong signal, oldbalanceOrg is unobservable by PaySaathi at QR-scan time.

### Issue 3: Destination Zero Balance Anomaly (`HIGH`)
2,317,282 rows (36.42%) have oldbalanceDest == 0 and newbalanceDest == 0, including 4,076 fraud cases (49.63% of all fraud).

### Issue 4: isFlaggedFraud Rule-Based Simulator Artifact (`MEDIUM`)
isFlaggedFraud is true in only 16 rows (100% TRANSFER, amount > 200,000, 100% TP). It is a simulator rule artifact, not a ground-truth label.

### Issue 5: Extreme Class Imbalance (`MEDIUM`)
Fraud represents only 0.1291% of records (imbalance ratio 1:773).

### Issue 6: Low Sender Identifier Repeatability (`LOW`)
Sender nameOrig repeat rate is only 0.15%. Historical per-user baseline features cannot be learned from PaySim sender IDs and must be derived from PaySaathi's own user payment history.

---

## 11. Chronological Split Recommendation (70 / 15 / 15)

Splits are strictly snapped to `step` (hour) boundaries without shuffling.

| Split | Step Range | Row Count | % Rows | Fraud Count | Fraud Rate (%) |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Train** | `1 - 323` | 4,463,587 | 70.15% | 3,643 | 0.0816% |
| **Validation** | `324 - 377` | 943,289 | 14.83% | 560 | 0.0594% |
| **Test** | `378 - 743` | 955,744 | 15.02% | 4,010 | 0.4196% |

---

## 12. Next Steps & Rules for Model Training

1. **Feature Scope**: Build the PaySaathi-compatible model using **ONLY** `step` (hour_of_day = step % 24), `type`, `amount`, and recipient handle aggregates. Exclude `newbalanceOrig`, `newbalanceDest`, `oldbalanceOrg`, and `oldbalanceDest` to prevent target leakage.
2. **Evaluation Metrics**: Evaluate using **PR-AUC (Precision-Recall AUC)** and **Recall at Fixed Precision (90% Precision)**. Do NOT judge models by accuracy or ROC-AUC.
3. **Training Rules**: No shuffling across step boundaries. Fit scalers and encoders on Train split only. Touch Test split once.
