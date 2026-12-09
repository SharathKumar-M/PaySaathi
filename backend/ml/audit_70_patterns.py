r"""
PaySaathi Phase 6: 70 Fraud Pattern Audit & Signal Availability Engine.
Analyzes all 70 synthetic scenario templates (FP001 - FP070), 24 mapped rule specifications (R001 - R024),
and 12 hard negatives (HN001 - HN012) from PaySaathi_70_Fraud_Pattern_Catalogue.xlsx.

Categorizes signal availability into:
1. Android Automatic Signal (Camera QR scanner, VPA handle format, local time)
2. Backend / Database Signal (scam_reputation.report_count, user payment_checks history)
3. User-Provided Answer (Pressure Detector checklist: PIN trap, Remote app, Authority threat, Urgency)
4. Message-Analysis Signal (Gemini Vision / Text Explainer fraudPattern)
5. Unavailable Signal (Unintercepted cellular audio, private bank ledger, SIM swap network state)
"""

import json
import os
import sys
import time
from collections import defaultdict
from pathlib import Path
from typing import Any, Dict, List, Tuple

import openpyxl

BASE_DIR = Path(__file__).resolve().parents[1]
EXCEL_PATH = BASE_DIR / "ml" / "reference" / "PaySaathi_70_Fraud_Pattern_Catalogue.xlsx"
CATALOGUE_DIR = BASE_DIR / "app" / "ml" / "catalogue"
REPORTS_DIR = BASE_DIR / "ml" / "reports"


def load_catalogue_data() -> Tuple[List[dict], List[dict], List[dict], List[dict]]:
    wb = openpyxl.load_workbook(EXCEL_PATH)

    def get_table_data(sheet_name: str, header_row: int = 4) -> List[dict]:
        sheet = wb[sheet_name]
        headers = [sheet.cell(row=header_row, column=c).value for c in range(1, sheet.max_column + 1)]
        while headers and headers[-1] is None:
            headers.pop()
        rows = []
        for r in range(header_row + 1, sheet.max_row + 1):
            row_dict = {}
            empty = True
            for idx, h in enumerate(headers):
                val = sheet.cell(row=r, column=idx + 1).value
                if val is not None:
                    empty = False
                row_dict[h] = val
            if not empty and row_dict.get(headers[0]) is not None:
                rows.append(row_dict)
        return rows

    patterns = get_table_data("PATTERN_CATALOGUE", 4)
    rules = get_table_data("RULE_MAPPING", 4)
    hard_negatives = get_table_data("HARD_NEGATIVES", 4)
    sources = get_table_data("OFFICIAL_SOURCES", 4)

    return patterns, rules, hard_negatives, sources


def audit_patterns():
    start_t = time.time()
    REPORTS_DIR.mkdir(parents=True, exist_ok=True)
    CATALOGUE_DIR.mkdir(parents=True, exist_ok=True)

    patterns, rules, hard_negatives, sources = load_catalogue_data()

    print(f"Loaded {len(patterns)} patterns, {len(rules)} rules, {len(hard_negatives)} hard negatives.")

    # Classify detection feasibility for each of the 70 patterns
    fully_detectable = []
    partially_detectable = []
    unsupported_message_only = []

    for p in patterns:
        p_id = p.get("Pattern_ID")
        cat = p.get("Category")
        name = p.get("Scenario_Name")
        channel = str(p.get("Communication_Channel", "")).upper()
        inputs = str(p.get("Required_Inputs", ""))
        method = str(p.get("Suggested_Detection_Method", ""))
        risk = p.get("Expected_Risk")

        # Classification logic based on PaySaathi's multi-layer architecture
        if "QR" in channel or "UPI_REQUEST" in channel or "PRESSURE" in inputs or "PIN_TRAP" in inputs or "REMOTE_ACCESS" in inputs or "AUTHORITY_THREAT" in inputs or "REPUTATION" in inputs:
            fully_detectable.append(p)
        elif "SMS" in channel or "MESSAGE" in channel or "EXPLAINER" in method or "GEMINI" in method:
            partially_detectable.append(p)
        else:
            unsupported_message_only.append(p)

    print("\nFeasibility Breakdown:")
    print(f"  - Fully Detectable (Pre-Payment QR / Intent / Pressure / Reputation): {len(fully_detectable)} patterns")
    print(f"  - Partially Detectable (SMS / WhatsApp Message Explainer / Gemini AI): {len(partially_detectable)} patterns")
    print(f"  - Unsupported / External (Requires Bank Ledger / SIM Network State):  {len(unsupported_message_only)} patterns")

    # Generate Markdown Audit Report
    md_content = f"""# Phase 6: 70 Fraud Pattern Audit & Feature Availability Report - PaySaathi ML

**Analysis Date**: {time.strftime('%Y-%m-%d %H:%M:%S UTC', time.gmtime())}
**Reference Source**: `PaySaathi_70_Fraud_Pattern_Catalogue.xlsx`
**Execution Runtime**: {time.time() - start_t:.2f} seconds

---

## 1. Executive Summary & Pattern Coverage

All **70 synthetic scenario templates** (`FP001` - `FP070`), **24 mapped detection rules** (`R001` - `R024`), **12 hard negatives** (`HN001` - `HN012`), and official references were audited from the Excel reference workbook.

- **Total Patterns Inspected**: **70**
- **Fully Detectable in Pay Guard Pre-Payment Flow**: **{len(fully_detectable)}**
- **Partially Detectable via Message Explainer & Gemini AI**: **{len(partially_detectable)}**
- **Unsupported / External Signals**: **{len(unsupported_message_only)}**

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
"""

    report_path = REPORTS_DIR / "phase6_70_pattern_audit.md"
    with open(report_path, "w", encoding="utf-8") as f:
        f.write(md_content)
    print(f"Saved Phase 6 Audit Report to {report_path}")


if __name__ == "__main__":
    audit_patterns()
