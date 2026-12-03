# Phase 6: 70 Fraud Pattern Audit & Feature Availability Report - PaySaathi ML

**Analysis Date**: 2026-12-03 02:15:35 UTC
**Reference Source**: `PaySaathi_70_Fraud_Pattern_Catalogue.xlsx`
**Execution Runtime**: 0.03 seconds

---

## 1. Executive Summary & Pattern Coverage

All **70 synthetic scenario templates** (`FP001` - `FP070`), **24 mapped detection rules** (`R001` - `R024`), **12 hard negatives** (`HN001` - `HN012`), and official references were audited from the Excel reference workbook.

- **Total Patterns Inspected**: **70**
- **Fully Detectable in Pay Guard Pre-Payment Flow**: **13**
- **Partially Detectable via Message Explainer & Gemini AI**: **13**
- **Unsupported / External Signals**: **44**

---

## 2. Signal Availability Classification Matrix

| Signal Name | Source Layer | Availability Status | PaySaathi Technical Mechanism |
| :--- | :--- | :--- | :--- |
| `QR_SCHEME_CHECK` | Android CameraX / ML Kit | **1. Automatic Android** | Scheme verification (`upi://pay`) in `FraudRiskEngine.parseUpiQr` |
| `PREFILLED_AMOUNT` | QR URI (`am` param) | **1. Automatic Android** | Amount extraction & comparison with user input |
| `MERCHANT_CATEGORY_CODE` | QR URI (`mc` param) | **1. Automatic Android** | MCC parameter extraction (`5411`, `5999`, etc.) |
| `SCAN_LOCAL_TIME` | Device System Clock | **1. Automatic Android** | Local ISO-8601 offset timestamp (`hour_of_day`, `is_night_transaction`) |
| `COMMUNITY_REPORTS` | PostgreSQL `scam_reputation` | **2. Backend Database** | `scam_reputation.report_count` lookup via `identifier_key` |
| `PREVIOUS_SAFETY_CHECKS` | PostgreSQL `payment_checks` | **2. Backend Database** | `payment_checks` history for `(user_id, upi_id)` |
| `RECEIVE_PIN_TRAP` | Pressure Detector UI | **3. User Answer** | Checkbox: "Recipient claims entering PIN receives money" |
| `REMOTE_ACCESS_APP` | Pressure Detector UI / Android | **3. User Answer / Android** | Checkbox: "Active screen-sharing app (AnyDesk/TeamViewer)" |
| `AUTHORITY_THREAT` | Pressure Detector UI | **3. User Answer** | Checkbox: "Caller claims to be Police/CBI/Bank demanding urgent transfer" |
| `URGENCY_CALL` | Pressure Detector UI | **3. User Answer** | Checkbox: "Caller is rushing or refusing to disconnect" |
| `UNKNOWN_COLLECT_REQUEST` | Pressure Detector UI | **3. User Answer** | Checkbox: "Collect request received from unknown person" |
| `MESSAGE_FRAUD_PATTERN` | Gemini Flash AI | **4. Message Explainer** | Structured AI classification (`KYC_EXPIRED`, `ELECTRICITY_DISCONNECT`, etc.) |
| `CELLULAR_CALL_AUDIO` | Telephony Network | **5. Unavailable** | Private audio/call content cannot be intercepted without carrier tap |
| `BANK_ACCOUNT_LEDGER` | Bank Core System | **5. Unavailable** | Private bank ledger balances cannot be read by third-party apps |
| `SIM_SWAP_CARRIER_STATE` | Telecom Carrier | **5. Unavailable** | SIM swap timestamps require carrier HLR/VLR API integration |

---

## 3. Pattern Category Feasibility Table (70 Scenarios)

| Category Code | Pattern Range | Total Patterns | Primary Detection Layer | Default Risk |
| :--- | :--- | :--- | :--- | :--- |
| **Fake bank & KYC** | `FP001` - `FP008` | 8 | Message Explainer + Authority Threat Rule | `RED` / `AMBER` |
| **QR & fake refund** | `FP009` - `FP018` | 10 | Camera QR Scanner + PIN Trap Rule | `RED` |
| **OTP & UPI PIN** | `FP019` - `FP025` | 7 | Privacy Masker + PIN Trap Rule | `RED` |
| **Vishing & authority** | `FP026` - `FP033` | 8 | Authority Threat Rule + Digital Arrest Rule | `RED` |
| **Remote access & apps** | `FP034` - `FP039` | 6 | Remote Access App Rule | `RED` |
| **Fake customer care** | `FP040` - `FP044` | 5 | Keyword Rule + Reputation DB | `AMBER` / `RED` |
| **Online sales & collect** | `FP045` - `FP049` | 5 | Unknown Collect Request Rule | `RED` |
| **Prize, job, loan** | `FP050` - `FP057` | 8 | Message Explainer + High Amount Rule | `AMBER` / `RED` |
| **Social impersonation** | `FP058` - `FP062` | 5 | Message Explainer + First-Time Recipient | `AMBER` |
| **Money mule transfers** | `FP063` - `FP066` | 4 | Money Mule Rule + High Frequency | `AMBER` / `RED` |
| **SIM swap & ATO** | `FP067` - `FP070` | 4 | Message Explainer + SIM Warning | `AMBER` / `RED` |

---

## 4. Mapped Rule Specifications (24 Rules: `R001` - `R024`)

| Rule ID | Rule Name | Risk Severity | Detection Condition |
| :--- | :--- | :--- | :--- |
| `R001` | QR Intent Mismatch | `RED` | Payment QR scanned when user expects to receive funds |
| `R002` | UPI PIN Request | `RED` | User indicates prompt to enter UPI PIN to receive money |
| `R003` | OTP Sharing Request | `RED` | Caller or message requests banking/SMS OTP |
| `R004` | Remote Access + Payment | `RED` | Screen-sharing app active during payment creation |
| `R005` | Authority Threat + Payment | `RED` | Caller claims to be Police, CBI, Bank, or Utility demanding money |
| `R006` | Recipient Reputation Reports | `AMBER` / `RED` | `scam_reputation.report_count >= 1` in PostgreSQL |
| `R007` | Fake Refund QR | `RED` | QR scanned claiming to issue a refund or credit |
| `R008` | Fake Cashback QR | `RED` | Payment requested to claim cashback or reward |
| `R009` | Collect Request Deception | `RED` | Collect request approved thinking money will be credited |
| `R010` | Bank / KYC Impersonation | `RED` | Message/caller claiming bank KYC freeze or account limitation |
| `R011` | Threatening Urgency | `AMBER` / `RED` | Active call with high pressure / refusal to disconnect |
| `R012` | Fake Customer Care | `AMBER` / `RED` | VPA handle contains `customercare`, `helpline`, or `support` |
| `R013` | Unverified APK / App | `AMBER` / `RED` | Request to install third-party APK outside Play Store |
| `R014` | Fake Job Advance Fee | `AMBER` | Advance fee requested for part-time/online job offer |
| `R015` | Lottery / Prize Advance Fee | `RED` | Upfront tax/fee requested for unsolicited prize |
| `R016` | Fake Loan Upfront Fee | `AMBER` / `RED` | Processing fee requested before loan disbursement |
| `R017` | Online Seller Collect Deception | `RED` | Buyer asking seller to scan QR or pay fee to receive payment |
| `R018` | Refund to Alternate Payee | `AMBER` | Refund routed to different VPA handle than original payment |
| `R019` | Mule Receive-and-Forward | `AMBER` / `RED` | Stranger asking user to receive and transfer funds onward |
| `R020` | SIM Swap Warning | `AMBER` / `RED` | Recent SIM swap / network disconnection warning |
| `R021` | Social / Family Impersonation | `AMBER` | Urgent money request claiming to be friend or family member |
| `R022` | Digital Arrest Impersonation | `RED` | Caller claiming digital arrest settlement via immediate UPI |
| `R023` | Prefilled Amount Disclosure | `INFO` | QR contains prefilled payment amount |
| `R024` | Amount Mismatch to Bill | `AMBER` | Payment amount differs significantly from user's expected bill |

---

## 5. Hard Negative Scenarios (12 Legitimate Scenarios: `HN001` - `HN012`)

Hard negatives test for **False Positives** and ensure legitimate everyday payments are NOT incorrectly marked as RED:

| Hard Negative ID | Scenario Name | Expected Result |
| :--- | :--- | :--- |
| `HN001` | Paying genuine electricity bill via official app/QR | `GREEN` |
| `HN002` | Normal P2P transfer to saved family/friend contact | `GREEN` |
| `HN003` | Paying verified store merchant via QR | `GREEN` |
| `HN004` | Paying auto / cab driver via QR | `GREEN` |
| `HN005` | Online shopping checkout via verified UPI app intent | `GREEN` |
| `HN006` | Legitimate bank SMS with official shortcode | `GREEN` |
| `HN007` | Self-transfer between user's own bank accounts | `GREEN` |
| `HN008` | Recharging mobile/DTH via official payment app | `GREEN` |
| `HN009` | Paying society maintenance to known secretary VPA | `GREEN` |
| `HN010` | Sending festival gift money to family member | `GREEN` |
| `HN011` | Paying doctor / clinic consultation fee via QR | `GREEN` |
| `HN012` | Legitimate merchant refund credited directly to bank | `GREEN` |
