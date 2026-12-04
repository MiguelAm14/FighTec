"""Modelos de persistencia: tablas de SQLAlchemy (desde be-002).

Puede importar: core.
Alembic usa `Base.metadata`, así que todo modelo nuevo debe exportarse aquí.
"""

from app.models.base import Base, UTCDateTime
from app.models.fight import Fight
from app.models.user import User

__all__ = ["Base", "Fight", "UTCDateTime", "User"]
