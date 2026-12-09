import uuid
from datetime import datetime, timezone
from sqlalchemy import (
    Boolean,
    Column,
    DateTime,
    Float,
    ForeignKey,
    Integer,
    String,
    Text,
    UniqueConstraint,
)
from sqlalchemy.orm import relationship
from .database import Base


def utcnow():
    return datetime.now(timezone.utc)


class User(Base):
    __tablename__ = "users"

    id = Column(String(64), primary_key=True, default=lambda: str(uuid.uuid4()))
    firebase_uid = Column(String(128), unique=True, nullable=True, index=True)
    email = Column(String(120), unique=True, nullable=True, index=True)
    phone_e164 = Column(String(24), unique=True, nullable=True, index=True)
    country_iso = Column(String(4), nullable=False, default="IN")
    display_name = Column(String(120), nullable=False, default="PaySaathi Member")
    preferred_language = Column(String(8), nullable=False, default="en")
    is_phone_verified = Column(Boolean, nullable=False, default=True)
    created_at = Column(DateTime(timezone=True), default=utcnow, nullable=False)
    updated_at = Column(DateTime(timezone=True), default=utcnow, onupdate=utcnow, nullable=False)
    last_login_at = Column(DateTime(timezone=True), default=utcnow, nullable=False)

    refresh_sessions = relationship(
        "RefreshSession", back_populates="user", cascade="all, delete-orphan"
    )
    payment_checks = relationship("PaymentCheck", back_populates="user")
    message_analyses = relationship("MessageAnalysis", back_populates="user")
    incidents = relationship("IncidentReport", back_populates="user")
    scam_gym_progress = relationship("ScamGymProgress", back_populates="user")


class OtpChallenge(Base):
    __tablename__ = "otp_challenges"

    id = Column(String(64), primary_key=True, default=lambda: str(uuid.uuid4()))
    phone_e164 = Column(String(24), nullable=True, index=True)
    email = Column(String(120), nullable=True, index=True)
    country_iso = Column(String(4), nullable=False, default="IN")
    otp_hash = Column(String(128), nullable=False)
    salt = Column(String(64), nullable=False)
    expires_at = Column(DateTime(timezone=True), nullable=False)
    resend_available_at = Column(DateTime(timezone=True), nullable=False)
    attempt_count = Column(Integer, nullable=False, default=0)
    max_attempts = Column(Integer, nullable=False, default=5)
    consumed_at = Column(DateTime(timezone=True), nullable=True)
    locked_at = Column(DateTime(timezone=True), nullable=True)
    request_ip = Column(String(64), nullable=False, default="unknown", index=True)
    provider_name = Column(String(32), nullable=False, default="twilio")
    provider_message_id = Column(String(128), nullable=True)
    created_at = Column(DateTime(timezone=True), default=utcnow, nullable=False, index=True)


class RefreshSession(Base):
    __tablename__ = "refresh_sessions"

    id = Column(String(64), primary_key=True, default=lambda: str(uuid.uuid4()))
    user_id = Column(String(64), ForeignKey("users.id", ondelete="CASCADE"), nullable=False, index=True)
    token_hash = Column(String(128), unique=True, nullable=False, index=True)
    device_label = Column(String(120), nullable=False, default="Android Device")
    expires_at = Column(DateTime(timezone=True), nullable=False)
    revoked_at = Column(DateTime(timezone=True), nullable=True)
    created_at = Column(DateTime(timezone=True), default=utcnow, nullable=False)

    user = relationship("User", back_populates="refresh_sessions")


class ScamReputation(Base):
    __tablename__ = "scam_reputation"

    identifier_key = Column(String(64), primary_key=True)
    identifier_display = Column(String(120), nullable=False)
    identifier_type = Column(String(16), nullable=False, default="UPI")
    primary_category = Column(String(64), nullable=False, default="OTHER")
    report_count = Column(Integer, nullable=False, default=1)
    unique_reporters_count = Column(Integer, nullable=False, default=1)
    created_at = Column(DateTime(timezone=True), default=utcnow, nullable=False)
    updated_at = Column(DateTime(timezone=True), default=utcnow, onupdate=utcnow, nullable=False)


class UserReport(Base):
    __tablename__ = "user_reports"
    __table_args__ = (
        UniqueConstraint("reporter_user_id", "identifier_key", name="uq_reporter_identifier"),
    )

    id = Column(String(64), primary_key=True, default=lambda: str(uuid.uuid4()))
    reporter_user_id = Column(String(64), ForeignKey("users.id", ondelete="CASCADE"), nullable=False, index=True)
    identifier_key = Column(String(64), ForeignKey("scam_reputation.identifier_key", ondelete="CASCADE"), nullable=False, index=True)
    identifier_type = Column(String(16), nullable=False, default="UPI")
    report_category = Column(String(64), nullable=False, default="OTHER")
    explanation = Column(Text, nullable=False, default="")
    incident_datetime = Column(DateTime(timezone=True), nullable=True)
    payment_made = Column(Boolean, nullable=False, default=False)
    amount_lost_inr = Column(Float, nullable=True)
    transaction_reference = Column(String(120), nullable=True)
    validation_checks_json = Column(Text, nullable=False, default="{}")
    status = Column(String(32), nullable=False, default="VALIDATED")
    validation_passed = Column(Boolean, nullable=False, default=False)
    created_at = Column(DateTime(timezone=True), default=utcnow, nullable=False)
    updated_at = Column(DateTime(timezone=True), default=utcnow, onupdate=utcnow, nullable=False)

    reporter = relationship("User", backref="user_reports")
    reputation = relationship("ScamReputation", backref="reports")


class EvidenceMetadata(Base):
    __tablename__ = "evidence_metadata"

    id = Column(String(64), primary_key=True, default=lambda: str(uuid.uuid4()))
    report_id = Column(String(64), ForeignKey("user_reports.id", ondelete="CASCADE"), nullable=True, index=True)
    uploader_user_id = Column(String(64), ForeignKey("users.id", ondelete="CASCADE"), nullable=False, index=True)
    file_sha256 = Column(String(64), nullable=False, index=True)
    storage_path = Column(String(256), nullable=False)
    file_size_bytes = Column(Integer, nullable=False)
    mime_type = Column(String(64), nullable=False, default="image/jpeg")
    evidence_kind = Column(String(64), nullable=False, default="OTHER")
    ocr_text_excerpt = Column(Text, nullable=True)
    extracted_upi_id = Column(String(120), nullable=True)
    extracted_amount = Column(Float, nullable=True)
    extracted_txn_ref = Column(String(120), nullable=True)
    extracted_date = Column(String(32), nullable=True)
    ocr_confidence = Column(Float, nullable=True)
    ocr_engine = Column(String(32), nullable=True)
    validation_passed = Column(Boolean, nullable=False, default=False)
    created_at = Column(DateTime(timezone=True), default=utcnow, nullable=False)

    report = relationship("UserReport", backref="evidence")
    uploader = relationship("User", backref="uploaded_evidence")


class PaymentCheck(Base):
    __tablename__ = "payment_checks"

    id = Column(String(64), primary_key=True, default=lambda: str(uuid.uuid4()))
    user_id = Column(String(64), ForeignKey("users.id", ondelete="CASCADE"), nullable=False, index=True)
    upi_id = Column(String(120), nullable=False, index=True)
    payee_name = Column(String(120), nullable=False, default="")
    amount_inr = Column(Float, nullable=False, default=0.0)
    input_mode = Column(String(16), nullable=False, default="MANUAL")
    pressure_flags_json = Column(Text, nullable=False, default="[]")
    risk_level = Column(String(16), nullable=False)
    risk_score = Column(Integer, nullable=False)
    reasons_json = Column(Text, nullable=False, default="[]")
    created_at = Column(DateTime(timezone=True), default=utcnow, nullable=False)

    user = relationship("User", back_populates="payment_checks")


class MessageAnalysis(Base):
    __tablename__ = "message_analyses"

    id = Column(String(64), primary_key=True, default=lambda: str(uuid.uuid4()))
    user_id = Column(String(64), ForeignKey("users.id", ondelete="CASCADE"), nullable=False, index=True)
    masked_excerpt = Column(Text, nullable=False)
    source_type = Column(String(16), nullable=False, default="TEXT")
    risk_level = Column(String(16), nullable=False, default="AMBER")
    fraud_pattern = Column(String(64), nullable=False, default="NONE")
    summary = Column(Text, nullable=False)
    red_flags_json = Column(Text, nullable=False, default="[]")
    recommended_action = Column(Text, nullable=False, default="")
    masked_count = Column(Integer, nullable=False, default=0)
    created_at = Column(DateTime(timezone=True), default=utcnow, nullable=False)

    user = relationship("User", back_populates="message_analyses")


class IncidentReport(Base):
    __tablename__ = "incident_reports"

    id = Column(String(64), primary_key=True, default=lambda: str(uuid.uuid4()))
    user_id = Column(String(64), ForeignKey("users.id", ondelete="CASCADE"), nullable=False, index=True)
    reputation_key = Column(String(64), ForeignKey("scam_reputation.identifier_key"), nullable=True)
    suspect_identifier = Column(String(120), nullable=False)
    identifier_type = Column(String(16), nullable=False, default="UPI")
    scam_category = Column(String(64), nullable=False)
    masked_description = Column(Text, nullable=False)
    amount_lost_inr = Column(Float, nullable=False, default=0.0)
    shared_to_reputation = Column(Boolean, nullable=False, default=True)
    status = Column(String(32), nullable=False, default="SUBMITTED")
    created_at = Column(DateTime(timezone=True), default=utcnow, nullable=False)
    updated_at = Column(DateTime(timezone=True), default=utcnow, onupdate=utcnow, nullable=False)

    user = relationship("User", back_populates="incidents")


class ScamGymProgress(Base):
    """Isolated synthetic training progress table (never mixed with production fraud stats)."""
    __tablename__ = "scam_gym_progress"
    __table_args__ = (
        UniqueConstraint("user_id", "scenario_id", name="uq_scam_gym_user_scenario"),
    )

    id = Column(String(64), primary_key=True, default=lambda: str(uuid.uuid4()))
    user_id = Column(String(64), ForeignKey("users.id", ondelete="CASCADE"), nullable=False, index=True)
    scenario_id = Column(String(64), nullable=False)
    selected_choice = Column(String(64), nullable=False)
    correct = Column(Boolean, nullable=False, default=False)
    is_synthetic_practice = Column(Boolean, nullable=False, default=True)
    completed_at = Column(DateTime(timezone=True), default=utcnow, nullable=False)

    user = relationship("User", back_populates="scam_gym_progress")
