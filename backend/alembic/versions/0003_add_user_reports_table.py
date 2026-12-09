"""Add user_reports table and unique_reporters_count column to scam_reputation

Revision ID: 0003_user_reports
Revises: 0002_google_auth
Create Date: 2026-12-02 12:00:00
"""

from alembic import op
import sqlalchemy as sa

revision = "0003_user_reports"
down_revision = "0002_google_auth"
branch_labels = None
depends_on = None


def upgrade() -> None:
    op.add_column(
        "scam_reputation",
        sa.Column("unique_reporters_count", sa.Integer(), nullable=False, server_default="1")
    )

    op.create_table(
        "user_reports",
        sa.Column("id", sa.String(length=64), primary_key=True),
        sa.Column("reporter_user_id", sa.String(length=64), sa.ForeignKey("users.id", ondelete="CASCADE"), nullable=False),
        sa.Column("identifier_key", sa.String(length=64), sa.ForeignKey("scam_reputation.identifier_key", ondelete="CASCADE"), nullable=False),
        sa.Column("identifier_type", sa.String(length=16), nullable=False, server_default="UPI"),
        sa.Column("report_category", sa.String(length=64), nullable=False, server_default="OTHER"),
        sa.Column("explanation", sa.Text(), nullable=False, server_default=""),
        sa.Column("status", sa.String(length=32), nullable=False, server_default="PENDING"),
        sa.Column("created_at", sa.DateTime(timezone=True), nullable=False),
        sa.Column("updated_at", sa.DateTime(timezone=True), nullable=False),
        sa.UniqueConstraint("reporter_user_id", "identifier_key", name="uq_reporter_identifier")
    )
    op.create_index("ix_user_reports_reporter_user_id", "user_reports", ["reporter_user_id"])
    op.create_index("ix_user_reports_identifier_key", "user_reports", ["identifier_key"])


def downgrade() -> None:
    op.drop_index("ix_user_reports_identifier_key", table_name="user_reports")
    op.drop_index("ix_user_reports_reporter_user_id", table_name="user_reports")
    op.drop_table("user_reports")
    op.drop_column("scam_reputation", "unique_reporters_count")
