"""
PaySaathi FastAPI Pre-Payment Fraud Risk Assessment Engine.
Integrates the calibrated Scikit-learn Random Forest model (paysim_calibrated_pipeline_v1.joblib)
with deterministic Hard Security Rules, PostgreSQL Scam Reputation DB, and UPI Intent Mismatch checks.

STRICT SAFETY GUARANTEES:
- Hard security rules (RECEIVE_PIN_TRAP, REMOTE_ACCESS_APP, AUTHORITY_THREAT, Community Reports) ALWAYS override low ML scores.
- Merchant payments set ml_applicable = False (PaySim PAYMENT class contained 0 fraud samples).
- Never labels an unreported payee as guaranteed safe.
- Never asks for or logs UPI PINs, banking passwords, or bank OTPs.
"""

import json
import logging
import re
from datetime import datetime, timezone
from pathlib import Path
from typing import Any, Dict, List, Optional

import joblib
import numpy as np
import pandas as pd

logger = logging.getLogger("paysaathi.fraud_model")

UPI_RE = re.compile(r"^[a-zA-Z0-9._\-]{2,256}@[a-zA-Z]{2,64}$")
SUSPICIOUS_KEYWORDS = (
    "kyc", "refund", "cashback", "lottery", "reward", "helpline",
    "support", "electricity", "cbi", "police", "rbi", "pension", "urgent",
)

MERCHANT_HANDLE_PATTERNS = (
    "merchant", "store", "shop", "paytmqr", "phonepeqr", "bhimqr", "googlepayqr",
    "bharatpe", "swiggy", "zomato", "amazon", "flipkart", "uber", "ola",
)


class PaySaathiFraudEngine:
    """
    Production-ready fraud risk engine combining:
    1. Calibrated Random Forest model (for P2P transfers)
    2. Deterministic Hard Security Rules (PIN trap, Remote app, Authority threat)
    3. PostgreSQL Scam Reputation Database counts
    4. Merchant safety restrictions
    """

    def __init__(self):
        self.is_available: bool = False
        self.model_version: str = "PaySim-Calibrated-v1.0"
        self.calibrated_threshold: float = 0.13
        self.preprocessor: Any = None
        self.calibrated_classifier: Any = None
        self.feature_columns: List[str] = [
            "log_amount",
            "hour_of_day",
            "type",
            "is_night_transaction",
        ]
        self._load_saved_artifact()

    def _load_saved_artifact(self) -> None:
        artifact_path = Path(__file__).resolve().parent / "artifacts" / "paysim_calibrated_pipeline_v1.joblib"
        metadata_path = Path(__file__).resolve().parent / "artifacts" / "paysim_calibrated_metadata_v1.json"

        if not artifact_path.exists():
            logger.warning("Saved model artifact not found at %s. Running in Rule-Only mode.", artifact_path)
            return

        try:
            data = joblib.load(artifact_path)
            self.preprocessor = data["preprocessor"]
            self.calibrated_classifier = data["calibrated_classifier"]
            self.feature_columns = data.get("feature_columns", self.feature_columns)
            self.calibrated_threshold = data.get("calibrated_threshold", 0.13)

            if metadata_path.exists():
                with open(metadata_path, "r", encoding="utf-8") as f:
                    meta = json.load(f)
                    self.model_version = meta.get("model_version", self.model_version)

            self.is_available = True
            logger.info(
                "Loaded Calibrated Fraud Model Pipeline successfully (%s, threshold=%.2f).",
                self.model_version,
                self.calibrated_threshold,
            )
        except Exception as e:
            logger.error("Failed to load saved model artifact at %s: %s", artifact_path, e)
            self.is_available = False

    def predict(
        self,
        upi_id: str,
        payee_name: str,
        amount_inr: float,
        pressure_flags: List[str],
        community_reports: int = 0,
        unique_reporters: int = 0,
        input_mode: str = "MANUAL",
        scan_time: Optional[datetime] = None,
    ) -> Dict[str, Any]:
        """
        Evaluates pre-payment fraud risk for a UPI transaction.
        """
        clean_upi = upi_id.strip().lower()
        clean_name = payee_name.strip().lower()
        flags = set(pressure_flags)

        now = scan_time or datetime.now(timezone.utc)
        hour_of_day = now.hour
        is_night = 1 if (hour_of_day >= 23 or hour_of_day < 6) else 0

        has_kw = int(any(k in clean_upi or k in clean_name for k in SUSPICIOUS_KEYWORDS))
        invalid_fmt = int(not bool(UPI_RE.match(clean_upi)))
        is_merchant = any(m in clean_upi or m in clean_name for m in MERCHANT_HANDLE_PATTERNS)

        # Determine transaction type: TRANSFER (P2P) vs PAYMENT (Merchant)
        txn_type = "PAYMENT" if is_merchant else "TRANSFER"

        # Merchant Safety Restriction:
        # PaySim PAYMENT transactions contained 0 fraud samples. Therefore, ML is NOT_APPLICABLE for merchant payments.
        ml_applicable = self.is_available and (txn_type == "TRANSFER")
        ml_probability: Optional[float] = None
        ml_score = 0

        if ml_applicable:
            try:
                log_amt = float(np.log1p(max(0.0, amount_inr)))
                sample_df = pd.DataFrame(
                    [
                        {
                            "log_amount": log_amt,
                            "hour_of_day": hour_of_day,
                            "type": "TRANSFER",
                            "is_night_transaction": is_night,
                        }
                    ]
                )[self.feature_columns]

                proc = self.preprocessor.transform(sample_df)
                prob = float(self.calibrated_classifier.predict_proba(proc)[:, 1][0])
                ml_probability = round(prob, 4)
                ml_score = int(round(prob * 100))
            except Exception as e:
                logger.error("ML model inference failed: %s. Falling back gracefully.", e)
                ml_applicable = False
                ml_probability = None

        reasons: List[str] = []

        # Centralized Report Risk Thresholds (Phase 8 Policy):
        # 0: NO_REPORTS, 1-2: LOW_REPORTS, 3-4: CAUTION, >= 5: HIGH_REPORT_BASED_RISK
        effective_reporters = max(unique_reporters, community_reports)
        if effective_reporters >= 5:
            report_risk_level = "HIGH_REPORT_BASED_RISK"
        elif effective_reporters >= 3:
            report_risk_level = "CAUTION"
        elif effective_reporters >= 1:
            report_risk_level = "LOW_REPORTS"
        else:
            report_risk_level = "NO_REPORTS"

        if effective_reporters >= 5:
            reasons.append(f"High risk: Reported by {effective_reporters} distinct users in PaySaathi Community Reputation DB.")
        elif effective_reporters >= 1:
            reasons.append(f"Reported by {effective_reporters} user(s) in PaySaathi Community Reputation DB.")

        # Hard Security Rules (Override low ML probabilities)
        receive_pin_trap = "RECEIVE_PIN_TRAP" in flags
        remote_access_app = "REMOTE_ACCESS_APP" in flags
        authority_threat = "AUTHORITY_THREAT" in flags
        urgency_call = "URGENCY_CALL" in flags
        unknown_collect = "UNKNOWN_COLLECT_REQUEST" in flags

        if receive_pin_trap:
            reasons.append("Critical Scam Rule: You NEVER enter a UPI PIN or scan a QR code to RECEIVE money.")
        if remote_access_app:
            reasons.append("Remote screen-sharing apps (e.g. AnyDesk, TeamViewer) expose your OTPs and banking apps.")
        if authority_threat:
            reasons.append("Police, CBI, Banks, and Utilities never demand urgent UPI transfers on phone calls.")
        if urgency_call:
            reasons.append("Rushing on a phone call is a high-risk pressure scam indicator.")
        if unknown_collect:
            reasons.append("Collect requests demand money from you. Only approve if you are paying an expected bill.")
        if has_kw:
            reasons.append("Payee handle or name contains high-risk impersonation keywords.")
        if invalid_fmt:
            reasons.append("UPI ID does not match a standard VPA format.")
        if is_night:
            reasons.append("Late-night transaction (11 PM - 6 AM) carries elevated fraud activity risk.")

        if ml_applicable and ml_probability is not None and ml_probability >= self.calibrated_threshold:
            reasons.append(f"Transaction pattern flags high transfer risk (ML Fraud Score: {ml_score}/100).")

        # Determine Risk Level & Score
        unreported = effective_reporters == 0
        if unreported:
            reasons.append("No community reports found yet. Unreported does NOT mean safe.")

        # Hard Rule RED Triggers (5 or more distinct reporters force RED risk)
        is_red = (
            effective_reporters >= 5
            or receive_pin_trap
            or remote_access_app
            or authority_threat
            or (ml_applicable and ml_probability is not None and ml_probability >= 0.50)
        )

        # Hard Rule AMBER Triggers (1 to 4 distinct reporters force AMBER risk)
        is_amber = (
            effective_reporters >= 1
            or urgency_call
            or unknown_collect
            or has_kw
            or invalid_fmt
            or amount_inr >= 10000.0
            or (ml_applicable and ml_probability is not None and ml_probability >= self.calibrated_threshold)
        )

        if is_red:
            risk_level = "RED"
            guidance = "STOP immediately. Do NOT enter your UPI PIN and hang up the call."
            final_score = max(85, ml_score)
        elif is_amber:
            risk_level = "AMBER"
            guidance = "Pause and verify via an official phone number or family before paying."
            final_score = max(45, ml_score)
        else:
            risk_level = "GREEN"
            guidance = "Lower detected risk signals. Still verify the exact recipient name before paying."
            final_score = max(5, ml_score)

        return {
            "risk_level": risk_level,
            "risk_score": max(5, min(99, final_score)),
            "model_version": self.model_version,
            "ml_applicable": ml_applicable,
            "ml_probability": ml_probability,
            "community_reports": community_reports,
            "unique_reporters": effective_reporters,
            "report_risk_level": report_risk_level,
            "unreported_payee": unreported,
            "reasons": reasons,
            "guidance": guidance,
        }


fraud_engine = PaySaathiFraudEngine()
