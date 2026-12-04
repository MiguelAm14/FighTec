"""Acceso a la tabla `fights` (DB-10, FIGHT-04, FIGHT-05).

Nunca hace commit: la transacción la define quien llama (services, desde be-004).
"""

import uuid
from typing import NamedTuple

from sqlalchemy import case, func, select
from sqlalchemy.ext.asyncio import AsyncSession

from app.models import Fight, User


class RankingRow(NamedTuple):
    user_id: int
    name: str
    avatar_url: str | None
    wins: int
    total_fights: int


class FightRepository:
    def __init__(self, session: AsyncSession) -> None:
        self._session = session

    async def add(self, fight: Fight) -> Fight:
        self._session.add(fight)
        await self._session.flush()
        return fight

    async def get_by_id(self, fight_id: uuid.UUID) -> Fight | None:
        return await self._session.get(Fight, fight_id)

    async def list_by_user(self, user_id: int, *, limit: int, offset: int) -> list[Fight]:
        """Historial: más reciente primero; con la misma fecha, por `id` descendente."""
        result = await self._session.scalars(
            select(Fight)
            .where(Fight.user_id == user_id)
            .order_by(Fight.created_at.desc(), Fight.id.desc())
            .limit(limit)
            .offset(offset)
        )
        return list(result)

    async def ranking(self, limit: int) -> list[RankingRow]:
        """Usuarios con al menos una pelea, en el orden del contrato §5.6.

        Con las mismas victorias, más proporción equivale a menos peleas, así que ordenar por
        `total_fights` asc da el mismo orden que `winRate` desc, sin dividir en SQL.
        PostgreSQL no tiene SUM(boolean): las victorias se cuentan con CASE.
        """
        wins = func.sum(case((Fight.player_won, 1), else_=0)).label("wins")
        total_fights = func.count(Fight.id).label("total_fights")
        result = await self._session.execute(
            select(User.id, User.name, User.avatar_url, wins, total_fights)
            .join(Fight, Fight.user_id == User.id)
            .group_by(User.id, User.name, User.avatar_url)
            .order_by(wins.desc(), total_fights.asc(), User.id.asc())
            .limit(limit)
        )
        return [
            RankingRow(user_id, name, avatar_url, int(row_wins), int(row_total))
            for user_id, name, avatar_url, row_wins, row_total in result
        ]
