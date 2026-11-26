"""Initial PaySaathi phone OTP auth and anti-fraud schema

Revision ID: 0001_initial_phone_auth
Revises:
Create Date: 2026-11-25 18:05:00
"""

from alembic import op
import sqlalchemy as sa

revision = "0001_initial_phone_auth"
down_revision = None
branch_labels = None
depends_on = None


def upgrade() -> None:
    op.create_table(
        "users",
        sa.Column("id", sa.String(length=64), primary_key=True),
        sa.Column("phone_e164", sa.String(length=24), nullable=False),
        sa.Column("country_iso", sa.String(length=4), nullable=False, server_default="IN"),
        sa.Column("display_name", sa.String(length=120), nullable=False, server_default="PaySaathi Member"),
        sa.Column("preferred_language", sa.String(length=8), nullable=False, server_default="en"),
        sa.Column("is_phone_verified", sa.Boolean(), nullable=False, server_default=sa.text("true")),
        sa.Column("created_at", sa.DateTime(timezone=True), nullable=False),
        sa.Column("updated_at", sa.DateTime(timezone=True), nullable=False),
        sa.Column("last_login_at", sa.DateTime(timezone=True), nullable=False),
    )
    op.create_index("ix_users_phone_e164", "users", ["phone_e164"], unique=True)

    op.create_table(
        "otp_challenges",
        sa.Column("id", sa.String(length=64), primary_key=True),
        sa.Column("phone_e164", sa.String(length=24), nullable=False),
        sa.Column("country_iso", sa.String(length=4), nullable=False, server_default="IN"),
        sa.Column("otp_hash", sa.String(length=128), nullable=False),
        sa.Column("salt", sa.String(length=64), nullable=False),
        sa.Column("expires_at", sa.DateTime(timezone=True), nullable=False),
        sa.Column("resend_available_at", sa.DateTime(timezone=True), nullable=False),
        sa.Column("attempt_count", sa.Integer(), nullable=False, server_default="0"),
        sa.Column("max_attempts", sa.Integer(), nullable=False, server_default="5"),
        sa.Column("consumed_at", sa.DateTime(timezone=True), nullable=True),
        sa.Column("locked_at", sa.DateTime(timezone=True), nullable=True),
        sa.Column("request_ip", sa.String(length=64), nullable=False, server_default="unknown"),
        sa.Column("provider_name", sa.String(length=32), nullable=False, server_default="twilio"),
        sa.Column("provider_message_id", sa.String(length=128), nullable=True),
        sa.Column("created_at", sa.DateTime(timezone=True), nullable=False),
    )
    op.create_index("ix_otp_challenges_phone_e164", "otp_challenges", ["phone_e164"])
    op.create_index("ix_otp_challenges_request_ip", "otp_challenges", ["request_ip"])
    op.create_index("ix_otp_challenges_created_at", "otp_challenges", ["created_at"])

    op.create_table(
        "refresh_sessions",
        sa.Column("id", sa.String(length=64), primary_key=True),
        sa.Column("user_id", sa.String(length=64), sa.ForeignKey("users.id", ondelete="CASCADE"), nullable=False),
        sa.Column("token_hash", sa.String(length=128), nullable=False),
        sa.Column("device_label", sa.String(length=120), nullable=False, server_default="Android Device"),
        sa.Column("expires_at", sa.DateTime(timezone=True), nullable=False),
        sa.Column("revoked_at", sa.DateTime(timezone=True), nullable=True),
        sa.Column("created_at", sa.DateTime(timezone=True), nullable=False),
    )
    op.create_index("ix_refresh_sessions_user_id", "refresh_sessions", ["user_id"])
    op.create_index("ix_refresh_sessions_token_hash", "refresh_sessions", ["token_hash"], unique=True)

    op.create_table(
        "scam_reputation",
        sa.Column("identifier_key", sa.String(length=64), primary_key=True),
        sa.Column("identifier_display", sa.String(length=120), nullable=False),
        sa.Column("identifier_type", sa.String(length=16), nullable=False, server_default="UPI"),
        sa.Column("primary_category", sa.String(length=64), nullable=False, server_default="OTHER"),
        sa.Column("report_count", sa.Integer(), nullable=False, server_default="1"),
        sa.Column("created_at", sa.DateTime(timezone=True), nullable=False),
        sa.Column("updated_at", sa.DateTime(timezone=True), nullable=False),
    )

    op.create_table(
        "payment_checks",
        sa.Column("id", sa.String(length=64), primary_key=True),
        sa.Column("user_id", sa.String(length=64), sa.ForeignKey("users.id", ondelete="CASCADE"), nullable=False),
        sa.Column("upi_id", sa.String(length=120), nullable=False),
        sa.Column("payee_name", sa.String(length=120), nullable=False, server_default=""),
        sa.Column("amount_inr", sa.Float(), nullable=False, server_default="0"),
        sa.Column("input_mode", sa.String(length=16), nullable=False, server_default="MANUAL"),
        sa.Column("pressure_flags_json", sa.Text(), nullable=False, server_default="[]"),
        sa.Column("risk_level", sa.String(length=16), nullable=False),
        sa.Column("risk_score", sa.Integer(), nullable=False),
        sa.Column("reasons_json", sa.Text(), nullable=False, server_default="[]"),
        sa.Column("created_at", sa.DateTime(timezone=True), nullable=False),
    )
    op.create_index("ix_payment_checks_user_id", "payment_checks", ["user_id"])
    op.create_index("ix_payment_checks_upi_id", "payment_checks", ["upi_id"])

    op.create_table(
        "message_analyses",
        sa.Column("id", sa.String(length=64), primary_key=True),
        sa.Column("user_id", sa.String(length=64), sa.ForeignKey("users.id", ondelete="CASCADE"), nullable=False),
        sa.Column("masked_excerpt", sa.Text(), nullable=False),
        sa.Column("source_type", sa.String(length=16), nullable=False, server_default="TEXT"),
        sa.Column("risk_level", sa.String(length=16), nullable=False, server_default="AMBER"),
        sa.Column("fraud_pattern", sa.String(length=64), nullable=False, server_default="NONE"),
        sa.Column("summary", sa.Text(), nullable=False),
        sa.Column("red_flags_json", sa.Text(), nullable=False, server_default="[]"),
        sa.Column("recommended_action", sa.Text(), nullable=False, server_default=""),
        sa.Column("masked_count", sa.Integer(), nullable=False, server_default="0"),
        sa.Column("created_at", sa.DateTime(timezone=True), nullable=False),
    )
    op.create_index("ix_message_analyses_user_id", "message_analyses", ["user_id"])

    op.create_table(
        "incident_reports",
        sa.Column("id", sa.String(length=64), primary_key=True),
        sa.Column("user_id", sa.String(length=64), sa.ForeignKey("users.id", ondelete="CASCADE"), nullable=False),
        sa.Column("reputation_key", sa.String(length=64), sa.ForeignKey("scam_reputation.identifier_key"), nullable=True),
        sa.Column("suspect_identifier", sa.String(length=120), nullable=False),
        sa.Column("identifier_type", sa.String(length=16), nullable=False, server_default="UPI"),
        sa.Column("scam_category", sa.String(length=64), nullable=False),
        sa.Column("masked_description", sa.Text(), nullable=False),
        sa.Column("amount_lost_inr", sa.Float(), nullable=False, server_default="0"),
        sa.Column("shared_to_reputation", sa.Boolean(), nullable=False, server_default=sa.text("true")),
        sa.Column("status", sa.String(length=32), nullable=False, server_default="SUBMITTED"),
        sa.Column("created_at", sa.DateTime(timezone=True), nullable=False),
        sa.Column("updated_at", sa.DateTime(timezone=True), nullable=False),
    )
    op.create_index("ix_incident_reports_user_id", "incident_reports", ["user_id"])

    op.create_table(
        "scam_gym_progress",
        sa.Column("id", sa.String(length=64), primary_key=True),
        sa.Column("user_id", sa.String(length=64), sa.ForeignKey("users.id", ondelete="CASCADE"), nullable=False),
        sa.Column("scenario_id", sa.String(length=64), nullable=False),
        sa.Column("selected_choice", sa.String(length=64), nullable=False),
        sa.Column("correct", sa.Boolean(), nullable=False, server_default=sa.text("false")),
        sa.Column("is_synthetic_practice", sa.Boolean(), nullable=False, server_default=sa.text("true")),
        sa.Column("completed_at", sa.DateTime(timezone=True), nullable=False),
        sa.UniqueConstraint("user_id", "scenario_id", name="uq_scam_gym_user_scenario"),
    )
    op.create_index("ix_scam_gym_progress_user_id", "scam_gym_progress", ["user_id"])


def downgrade() -> None:
    op.drop_table("scam_gym_progress")
    op.drop_table("incident_reports")
    op.drop_table("message_analyses")
    op.drop_table("payment_checks")
    op.drop_table("scam_reputation")
    op.drop_table("refresh_sessions")
    op.drop_table("otp_challenges")
    op.drop_table("users")
