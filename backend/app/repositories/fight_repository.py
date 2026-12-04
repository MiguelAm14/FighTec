"""Acceso a la tabla `fights` (DB-10).

Nunca hace commit: la transacción la define quien llama (services, desde be-004).
"""

import uuid

from sqlalchemy.ext.asyncio import AsyncSession

from app.models import Fight


class FightRepository:
    def __init__(self, session: AsyncSession) -> None:
        self._session = session

    async def add(self, fight: Fight) -> Fight:
        self._session.add(fight)
        await self._session.flush()
        return fight

    async def get_by_id(self, fight_id: uuid.UUID) -> Fight | None:
        return await self._session.get(Fight, fight_id)
