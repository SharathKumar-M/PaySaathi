"""
Scikit-learn Logistic Regression + Random Forest ensemble risk model for PaySaathi.
Uses deterministic behavioral fraud features + live Scam Reputation Database lookups.
Never labels an unreported payee as guaranteed safe.
"""
import re
from typing import List, Tuple
import pandas as pd
from sklearn.ensemble import RandomForestClassifier
from sklearn.linear_model import LogisticRegression

UPI_RE = re.compile(r"^[a-zA-Z0-9._\-]{2,256}@[a-zA-Z]{2,64}$")
SUSPICIOUS_KEYWORDS = (
    "kyc", "refund", "cashback", "lottery", "reward", "helpline",
    "support", "electricity", "cbi", "police", "rbi", "pension", "urgent",
)

FEATURE_COLUMNS = [
    "community_reports",
    "urgency_call",
    "receive_pin_trap",
    "authority_threat",
    "remote_access_app",
    "unknown_collect",
    "suspicious_keyword",
    "invalid_upi_format",
    "high_amount",
]


def _build_training_dataframe() -> Tuple[pd.DataFrame, pd.Series]:
    # Synthetic behavioral feature patterns for model fitting (not production user records)
    rows = [
        # [reports, urgent, pin_trap, authority, remote, collect, kw, invalid, high_amt, label]
        [0, 0, 0, 0, 0, 0, 0, 0, 0, 0],
        [0, 0, 0, 0, 0, 0, 0, 0, 1, 0],
        [0, 1, 0, 0, 0, 0, 0, 0, 0, 1],
        [0, 0, 1, 0, 0, 0, 0, 0, 0, 1],
        [0, 0, 0, 1, 0, 0, 1, 0, 1, 1],
        [0, 0, 0, 0, 1, 0, 0, 0, 0, 1],
        [0, 1, 0, 0, 0, 1, 0, 0, 0, 1],
        [1, 0, 0, 0, 0, 0, 0, 0, 0, 1],
        [3, 0, 0, 0, 0, 0, 1, 0, 1, 1],
        [0, 0, 0, 0, 0, 0, 1, 1, 0, 1],
        [0, 0, 0, 0, 0, 0, 0, 0, 0, 0],
        [0, 0, 0, 0, 0, 0, 0, 0, 0, 0],
    ]
    df = pd.DataFrame(rows, columns=FEATURE_COLUMNS + ["is_fraud"])
    return df[FEATURE_COLUMNS], df["is_fraud"]


class PaySaathiFraudEnsemble:
    def __init__(self):
        X, y = _build_training_dataframe()
        self.lr_model = LogisticRegression(random_state=42)
        self.rf_model = RandomForestClassifier(n_estimators=40, max_depth=4, random_state=42)
        self.lr_model.fit(X, y)
        self.rf_model.fit(X, y)

    def predict(
        self,
        upi_id: str,
        payee_name: str,
        amount_inr: float,
        pressure_flags: List[str],
        community_reports: int,
    ) -> dict:
        clean_upi = upi_id.strip().lower()
        flags = set(pressure_flags)
        has_kw = int(any(k in clean_upi or k in payee_name.lower() for k in SUSPICIOUS_KEYWORDS))
        invalid_fmt = int(not bool(UPI_RE.match(clean_upi)))
        high_amt = int(amount_inr >= 10000.0)

        features = pd.DataFrame(
            [
                {
                    "community_reports": min(community_reports, 10),
                    "urgency_call": int("URGENCY_CALL" in flags),
                    "receive_pin_trap": int("RECEIVE_PIN_TRAP" in flags),
                    "authority_threat": int("AUTHORITY_THREAT" in flags),
                    "remote_access_app": int("REMOTE_ACCESS_APP" in flags),
                    "unknown_collect": int("UNKNOWN_COLLECT_REQUEST" in flags),
                    "suspicious_keyword": has_kw,
                    "invalid_upi_format": invalid_fmt,
                    "high_amount": high_amt,
                }
            ]
        )

        p_lr = float(self.lr_model.predict_proba(features)[0][1])
        p_rf = float(self.rf_model.predict_proba(features)[0][1])
        blended_score = int(round(((0.55 * p_lr) + (0.45 * p_rf)) * 100))

        reasons: List[str] = []
        if community_reports >= 1:
            reasons.append(f"Reported {community_reports} time(s) in PaySaathi Community Reputation DB.")
        if "RECEIVE_PIN_TRAP" in flags:
            reasons.append("You NEVER enter a UPI PIN or scan a QR code to receive money.")
        if "REMOTE_ACCESS_APP" in flags:
            reasons.append("Remote screen-sharing apps expose your OTPs and banking apps.")
        if "AUTHORITY_THREAT" in flags:
            reasons.append("Police, CBI, Banks, and Utilities never demand urgent UPI transfers on calls.")
        if "URGENCY_CALL" in flags:
            reasons.append("Rushing on a phone call is a high-risk pressure scam indicator.")
        if has_kw:
            reasons.append("Payee handle or name contains high-risk impersonation keywords.")
        if invalid_fmt:
            reasons.append("UPI ID does not match a standard VPA format.")

        unreported = community_reports == 0
        if (
            community_reports >= 1
            or "RECEIVE_PIN_TRAP" in flags
            or "REMOTE_ACCESS_APP" in flags
            or "AUTHORITY_THREAT" in flags
            or blended_score >= 65
        ):
            risk_level = "RED"
            guidance = "STOP immediately. Do NOT enter your UPI PIN and hang up the call."
        elif flags or has_kw or invalid_fmt or amount_inr >= 5000.0 or blended_score >= 35:
            risk_level = "AMBER"
            guidance = "Pause and verify via an official or saved family phone number before paying."
        else:
            risk_level = "GREEN"
            guidance = "Lower detected risk signals. Still verify the exact recipient name before paying."

        if unreported:
            reasons.append("No community reports found yet. Unreported does NOT mean safe.")

        return {
            "risk_level": risk_level,
            "risk_score": max(5, min(99, blended_score)),
            "community_reports": community_reports,
            "unreported_payee": unreported,
            "reasons": reasons,
            "guidance": guidance,
            "model_version": "LR+RF-v1.0",
        }


fraud_ensemble = PaySaathiFraudEnsemble()
