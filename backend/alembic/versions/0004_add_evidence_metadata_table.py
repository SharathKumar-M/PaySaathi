"""Add evidence_metadata table and validation_passed column to user_reports

Revision ID: 0004_evidence_metadata
Revises: 0003_user_reports
Create Date: 2026-12-02 18:00:00
"""

from alembic import op
import sqlalchemy as sa

revision = "0004_evidence_metadata"
down_revision = "0003_user_reports"
branch_labels = None
depends_on = None


def upgrade() -> None:
    op.add_column(
        "user_reports",
        sa.Column("validation_passed", sa.Boolean(), nullable=False, server_default=sa.text("false"))
    )

    op.create_table(
        "evidence_metadata",
        sa.Column("id", sa.String(length=64), primary_key=True),
        sa.Column("report_id", sa.String(length=64), sa.ForeignKey("user_reports.id", ondelete="CASCADE"), nullable=True),
        sa.Column("uploader_user_id", sa.String(length=64), sa.ForeignKey("users.id", ondelete="CASCADE"), nullable=False),
        sa.Column("file_sha256", sa.String(length=64), nullable=False),
        sa.Column("storage_path", sa.String(length=256), nullable=False),
        sa.Column("file_size_bytes", sa.Integer(), nullable=False),
        sa.Column("mime_type", sa.String(length=64), nullable=False, server_default="image/jpeg"),
        sa.Column("evidence_kind", sa.String(length=64), nullable=False, server_default="OTHER"),
        sa.Column("ocr_text_excerpt", sa.Text(), nullable=True),
        sa.Column("extracted_upi_id", sa.String(length=120), nullable=True),
        sa.Column("extracted_amount", sa.Float(), nullable=True),
        sa.Column("extracted_txn_ref", sa.String(length=120), nullable=True),
        sa.Column("validation_passed", sa.Boolean(), nullable=False, server_default=sa.text("false")),
        sa.Column("created_at", sa.DateTime(timezone=True), nullable=False),
    )
    op.create_index("ix_evidence_metadata_report_id", "evidence_metadata", ["report_id"])
    op.create_index("ix_evidence_metadata_uploader_user_id", "evidence_metadata", ["uploader_user_id"])
    op.create_index("ix_evidence_metadata_file_sha256", "evidence_metadata", ["file_sha256"])


def downgrade() -> None:
    op.drop_index("ix_evidence_metadata_file_sha256", table_name="evidence_metadata")
    op.drop_index("ix_evidence_metadata_uploader_user_id", table_name="evidence_metadata")
    op.drop_index("ix_evidence_metadata_report_id", table_name="evidence_metadata")
    op.drop_table("evidence_metadata")
    op.drop_column("user_reports", "validation_passed")
