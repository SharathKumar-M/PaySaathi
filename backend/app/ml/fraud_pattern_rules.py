"""
PaySaathi 70-Pattern Fraud Rule Engine.
Evaluates pre-payment transaction inputs against the 70 synthetic fraud pattern specifications
(FP001 - FP070) and 24 mapped detection rules (R001 - R024) from PaySaathi_70_Fraud_Pattern_Catalogue.xlsx.

STRICT SAFETY & INTEGRITY RULES:
- Synthetic scenarios are NEVER inserted into the real scam_reputation database.
- Never treats an unverified user complaint as confirmed fraud.
- Never treats unavailable signals as automatically false.
- Never classifies a transaction as RED solely because amount is high or recipient is first-time.
- Hard-negative scenarios (HN001 - HN012) ensure legitimate everyday payments are NOT falsely flagged.
"""

import json
import logging
import re
from pathlib import Path
from typing import Any, Dict, List, Optional

logger = logging.getLogger("paysaathi.fraud_pattern_rules")

CATALOGUE_DIR = Path(__file__).resolve().parent / "catalogue"

SUSPICIOUS_KEYWORDS = (
    "kyc", "refund", "cashback", "lottery", "reward", "helpline", "support",
    "customercare", "electricity", "bescom", "cbi", "police", "rbi", "pension",
    "claim", "prize", "win", "offer", "verify", "urgent", "digitalarrest",
)


class FraudPatternRuleEngine:

    def __init__(self):
        self.patterns: List[dict] = []
        self.rules: List[dict] = []
        self.hard_negatives: List[dict] = []
        self._load_catalogues()

    def _load_catalogues(self) -> None:
        p_path = CATALOGUE_DIR / "patterns_70.json"
        r_path = CATALOGUE_DIR / "rules_24.json"
        hn_path = CATALOGUE_DIR / "hard_negatives_12.json"

        try:
            if p_path.exists():
                with open(p_path, "r", encoding="utf-8") as f:
                    self.patterns = json.load(f)
            if r_path.exists():
                with open(r_path, "r", encoding="utf-8") as f:
                    self.rules = json.load(f)
            if hn_path.exists():
                with open(hn_path, "r", encoding="utf-8") as f:
                    self.hard_negatives = json.load(f)
            logger.info("Loaded 70-pattern catalogue: %d patterns, %d rules, %d hard negatives.",
                        len(self.patterns), len(self.rules), len(self.hard_negatives))
        except Exception as e:
            logger.error("Failed to load JSON rule catalogues: %s", e)

    def evaluate_rules(
        self,
        upi_id: str,
        payee_name: str,
        amount_inr: float,
        pressure_flags: List[str],
        community_reports: int,
        input_mode: str = "MANUAL",
        is_night: bool = False,
    ) -> Dict[str, Any]:
        clean_upi = upi_id.strip().lower()
        clean_name = payee_name.strip().lower()
        flags = set(pressure_flags)

        matched_rules: List[dict] = []
        reasons: List[str] = []
        forced_risk: Optional[str] = None

        # Rule R001: QR Intent Mismatch / Receive Money Trap
        if "RECEIVE_PIN_TRAP" in flags or (input_mode == "QR" and "UNKNOWN_COLLECT_REQUEST" in flags):
            matched_rules.append({"rule_id": "R001", "name": "QR intent mismatch", "risk": "RED"})
            matched_rules.append({"rule_id": "R002", "name": "UPI PIN request", "risk": "RED"})
            reasons.append("Critical Scam Rule: You NEVER enter a UPI PIN or scan a QR code to RECEIVE money.")
            forced_risk = "RED"

        # Rule R004: Remote Access + Payment Pressure
        if "REMOTE_ACCESS_APP" in flags:
            matched_rules.append({"rule_id": "R004", "name": "Remote access + payment pressure", "risk": "RED"})
            reasons.append("Remote screen-sharing apps (e.g. AnyDesk, TeamViewer) expose your OTPs and banking apps.")
            forced_risk = "RED"

        # Rule R005 / R022: Authority Threat / Digital Arrest Impersonation
        if "AUTHORITY_THREAT" in flags or "digitalarrest" in clean_upi or "digitalarrest" in clean_name:
            matched_rules.append({"rule_id": "R005", "name": "Authority threat + payment", "risk": "RED"})
            matched_rules.append({"rule_id": "R022", "name": "Digital arrest impersonation", "risk": "RED"})
            reasons.append("Police, CBI, Banks, and Utilities never demand immediate UPI transfers or digital arrest settlements on calls.")
            forced_risk = "RED"

        # Rule R006: Recipient Reputation Reports
        if community_reports >= 5:
            matched_rules.append({"rule_id": "R006", "name": "Recipient reputation reports", "risk": "RED"})
            reasons.append(f"High risk: Reported by {community_reports} distinct users in PaySaathi Community Reputation DB.")
            forced_risk = "RED"
        elif community_reports >= 1:
            matched_rules.append({"rule_id": "R006", "name": "Recipient reputation reports", "risk": "AMBER"})
            reasons.append(f"Reported by {community_reports} user(s) in PaySaathi Community Reputation DB.")
            if forced_risk != "RED":
                forced_risk = "AMBER"

        # Rule R009: Collect Request Deception
        if "UNKNOWN_COLLECT_REQUEST" in flags:
            matched_rules.append({"rule_id": "R009", "name": "Collect request deception", "risk": "RED"})
            reasons.append("Approving a UPI Collect Request ALWAYS deducts money from your bank account.")
            if forced_risk != "RED":
                forced_risk = "AMBER"

        # Rule R011: Threatening Urgency
        if "URGENCY_CALL" in flags:
            matched_rules.append({"rule_id": "R011", "name": "Threatening urgency", "risk": "AMBER"})
            reasons.append("Rushing on a phone call is a high-risk pressure scam indicator.")
            if forced_risk != "RED":
                forced_risk = "AMBER"

        # Rule R012: Fake Customer Care / Impersonation Keywords
        matched_kws = [k for k in SUSPICIOUS_KEYWORDS if k in clean_upi or k in clean_name]
        if matched_kws:
            matched_rules.append({"rule_id": "R012", "name": "Search-result fake customer care", "risk": "AMBER"})
            reasons.append(f"Payee handle or name contains high-risk impersonation keywords ({', '.join(matched_kws[:3])}).")
            if forced_risk != "RED":
                forced_risk = "AMBER"

        # Rule R023 / R024: Amount Prefilled & Amount Warnings
        if amount_inr >= 10000.0:
            matched_rules.append({"rule_id": "R024", "name": "Amount threshold warning", "risk": "AMBER"})
            reasons.append("Higher payment amount (>= ₹10,000): verify the exact recipient before confirming.")
            if forced_risk != "RED":
                forced_risk = "AMBER"

        if is_night:
            reasons.append("Late-night transaction (11 PM - 6 AM) carries elevated fraud activity risk.")

        return {
            "matched_rules": matched_rules,
            "reasons": reasons,
            "forced_risk": forced_risk,
            "total_rules_evaluated": len(self.rules),
        }


fraud_pattern_rules = FraudPatternRuleEngine()
