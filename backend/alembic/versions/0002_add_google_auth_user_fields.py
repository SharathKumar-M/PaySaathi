"""Add firebase_uid and email columns to users table and make phone_e164 nullable

Revision ID: 0002_google_auth
Revises: 0001_initial_phone_auth
Create Date: 2026-11-25 20:00:00
"""

from alembic import op
import sqlalchemy as sa

revision = "0002_google_auth"
down_revision = "0001_initial_phone_auth"
branch_labels = None
depends_on = None


def upgrade() -> None:
    op.add_column("users", sa.Column("firebase_uid", sa.String(length=128), nullable=True))
    op.add_column("users", sa.Column("email", sa.String(length=120), nullable=True))
    op.alter_column("users", "phone_e164", existing_type=sa.String(length=24), nullable=True)
    op.create_index("ix_users_firebase_uid", "users", ["firebase_uid"], unique=True)
    op.create_index("ix_users_email", "users", ["email"], unique=True)


def downgrade() -> None:
    op.drop_index("ix_users_email", table_name="users")
    op.drop_index("ix_users_firebase_uid", table_name="users")
    op.alter_column("users", "phone_e164", existing_type=sa.String(length=24), nullable=False)
    op.drop_column("users", "email")
    op.drop_column("users", "firebase_uid")
