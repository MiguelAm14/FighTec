"""create users and fights (be-002: DB-05 a DB-08)

Revision ID: 0001
Revises:
Create Date: 2026-12-03

Escrita a mano a partir de --autogenerate:
- `DateTime(timezone=True)` en lugar de `UTCDateTime`: la migración no depende del código de la app
  (la conversión a UTC es de Python; en la BD ambas son `timestamptz`).
- `sa.func.now()` como valor por defecto: `now()` en PostgreSQL y `CURRENT_TIMESTAMP` en SQLite.
"""

from collections.abc import Sequence

import sqlalchemy as sa
from alembic import op

revision: str = "0001"
down_revision: str | Sequence[str] | None = None
branch_labels: str | Sequence[str] | None = None
depends_on: str | Sequence[str] | None = None


def upgrade() -> None:
    op.create_table(
        "users",
        sa.Column("id", sa.Integer(), nullable=False),
        sa.Column("google_sub", sa.String(length=255), nullable=False),
        sa.Column("email", sa.String(length=320), nullable=False),
        sa.Column("name", sa.String(length=255), nullable=False),
        sa.Column("avatar_url", sa.String(length=2048), nullable=True),
        sa.Column("created_at", sa.DateTime(timezone=True), server_default=sa.func.now(), nullable=False),
        sa.PrimaryKeyConstraint("id", name=op.f("pk_users")),
        sa.UniqueConstraint("google_sub", name=op.f("uq_users_google_sub")),
    )
    op.create_table(
        "fights",
        sa.Column("id", sa.Uuid(), nullable=False),
        sa.Column("user_id", sa.Integer(), nullable=False),
        sa.Column("player_char_id", sa.Integer(), nullable=False),
        sa.Column("enemy_char_id", sa.Integer(), nullable=False),
        sa.Column("arena_id", sa.Integer(), nullable=False),
        sa.Column("player_won", sa.Boolean(), nullable=False),
        sa.Column("duration_sec", sa.Integer(), nullable=False),
        sa.Column("hp_left", sa.Integer(), nullable=False),
        sa.Column("created_at", sa.DateTime(timezone=True), server_default=sa.func.now(), nullable=False),
        sa.CheckConstraint("player_char_id >= 1", name=op.f("ck_fights_player_char_id_min")),
        sa.CheckConstraint("enemy_char_id >= 1", name=op.f("ck_fights_enemy_char_id_min")),
        sa.CheckConstraint("arena_id >= 1", name=op.f("ck_fights_arena_id_min")),
        sa.CheckConstraint("duration_sec BETWEEN 0 AND 3600", name=op.f("ck_fights_duration_sec_range")),
        sa.CheckConstraint("hp_left BETWEEN 0 AND 100", name=op.f("ck_fights_hp_left_range")),
        sa.ForeignKeyConstraint(
            ["user_id"], ["users.id"], name=op.f("fk_fights_user_id_users"), ondelete="CASCADE"
        ),
        sa.PrimaryKeyConstraint("id", name=op.f("pk_fights")),
    )
    op.create_index("ix_fights_user_id_created_at", "fights", ["user_id", "created_at"], unique=False)


def downgrade() -> None:
    op.drop_index("ix_fights_user_id_created_at", table_name="fights")
    op.drop_table("fights")
    op.drop_table("users")
