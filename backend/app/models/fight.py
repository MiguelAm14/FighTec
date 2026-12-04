"""Tabla `fights` (API_CONTRACT §7, DB-05 a DB-07)."""

import uuid
from datetime import datetime

from sqlalchemy import Boolean, CheckConstraint, ForeignKey, Index, Integer, Uuid, func
from sqlalchemy.orm import Mapped, mapped_column

from app.models.base import Base, UTCDateTime

MAX_DURATION_SEC = 3600
MAX_HP = 100


class Fight(Base):
    __tablename__ = "fights"
    # DB-06: la BD rechaza datos fuera de rango aunque un bug salte la validación de la API.
    __table_args__ = (
        CheckConstraint("player_char_id >= 1", name="player_char_id_min"),
        CheckConstraint("enemy_char_id >= 1", name="enemy_char_id_min"),
        CheckConstraint("arena_id >= 1", name="arena_id_min"),
        CheckConstraint(f"duration_sec BETWEEN 0 AND {MAX_DURATION_SEC}", name="duration_sec_range"),
        CheckConstraint(f"hp_left BETWEEN 0 AND {MAX_HP}", name="hp_left_range"),
        # DB-07: historial del jugador ordenado por fecha.
        Index("ix_fights_user_id_created_at", "user_id", "created_at"),
    )

    # Lo genera la API (fightId); uuid4 es el valor de respaldo.
    id: Mapped[uuid.UUID] = mapped_column(Uuid, primary_key=True, default=uuid.uuid4)
    user_id: Mapped[int] = mapped_column(Integer, ForeignKey("users.id", ondelete="CASCADE"))
    player_char_id: Mapped[int] = mapped_column(Integer)
    enemy_char_id: Mapped[int] = mapped_column(Integer)
    arena_id: Mapped[int] = mapped_column(Integer)
    player_won: Mapped[bool] = mapped_column(Boolean)
    duration_sec: Mapped[int] = mapped_column(Integer)
    hp_left: Mapped[int] = mapped_column(Integer)
    created_at: Mapped[datetime] = mapped_column(UTCDateTime(), server_default=func.now())
