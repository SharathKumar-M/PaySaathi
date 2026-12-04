"""Add structured Phase 9 report and evidence OCR metadata columns

Revision ID: 0005_phase9_fields
Revises: 0004_evidence_metadata
Create Date: 2026-12-04 12:15:00
"""

from alembic import op
import sqlalchemy as sa

revision = "0005_phase9_fields"
down_revision = "0004_evidence_metadata"
branch_labels = None
depends_on = None


def upgrade() -> None:
    op.add_column("user_reports", sa.Column("incident_datetime", sa.DateTime(timezone=True), nullable=True))
    op.add_column(
        "user_reports",
        sa.Column("payment_made", sa.Boolean(), nullable=False, server_default=sa.text("false")),
    )
    op.add_column("user_reports", sa.Column("amount_lost_inr", sa.Float(), nullable=True))
    op.add_column("user_reports", sa.Column("transaction_reference", sa.String(length=120), nullable=True))
    op.add_column(
        "user_reports",
        sa.Column("validation_checks_json", sa.Text(), nullable=False, server_default="{}"),
    )

    op.add_column("evidence_metadata", sa.Column("extracted_date", sa.String(length=32), nullable=True))
    op.add_column("evidence_metadata", sa.Column("ocr_confidence", sa.Float(), nullable=True))
    op.add_column("evidence_metadata", sa.Column("ocr_engine", sa.String(length=32), nullable=True))


def downgrade() -> None:
    op.drop_column("evidence_metadata", "ocr_engine")
    op.drop_column("evidence_metadata", "ocr_confidence")
    op.drop_column("evidence_metadata", "extracted_date")

    op.drop_column("user_reports", "validation_checks_json")
    op.drop_column("user_reports", "transaction_reference")
    op.drop_column("user_reports", "amount_lost_inr")
    op.drop_column("user_reports", "payment_made")
    op.drop_column("user_reports", "incident_datetime")
