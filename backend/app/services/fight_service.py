"""Peleas, historial, ranking y estadísticas (FIGHT-01, FIGHT-02, FIGHT-04, FIGHT-05; NOSQL-02 a NOSQL-05).

`submit()` recibe la pelea de la API; `process()` la guarda en PostgreSQL y luego su detalle
en MongoDB. En be-006, `submit()` publicará el `FightRecord` en la cola y el consumidor
llamará a `process()`.
"""

import logging
import uuid
from datetime import UTC, datetime
from typing import Any, Protocol

from sqlalchemy.ext.asyncio import AsyncSession

from app.models import Fight
from app.repositories.fight_details_repository import FightDetailsUnavailableError, StatsRow
from app.repositories.fight_repository import FightRepository
from app.schemas.fight import FightAccepted, FightCreate, FightRecord, FightResponse, RankingEntry
from app.schemas.stats import StatAverages, StatTotals, UserStats

__all__ = ["FightDetailsStore", "FightDetailsUnavailableError", "FightService", "win_rate"]

logger = logging.getLogger(__name__)


class FightDetailsStore(Protocol):
    """Almacén del detalle de las peleas: MongoDB en la app, en memoria en las pruebas.

    Ambos métodos lanzan FightDetailsUnavailableError si el almacén no responde.
    """

    async def insert(self, document: dict[str, Any]) -> None: ...

    async def user_stats(self, user_id: int) -> StatsRow: ...


def win_rate(wins: int, total_fights: int) -> float:
    """Fracción de victorias redondeada a 2 decimales; la usan el ranking y las estadísticas."""
    return round(wins / total_fights, 2) if total_fights else 0.0


def average(total: int, count: int) -> float:
    return round(total / count, 2) if count else 0.0


def details_document(record: FightRecord) -> dict[str, Any]:
    """Documento de `fight_details` (contrato §7): camelCase, `fightId` como texto."""
    document = record.model_dump(by_alias=True)
    document["fightId"] = str(record.fight_id)
    return document


class FightService:
    def __init__(self, session: AsyncSession, details: FightDetailsStore) -> None:
        self._session = session
        self._fights = FightRepository(session)
        self._details = details

    async def submit(self, user_id: int, data: FightCreate) -> FightAccepted:
        # La API fija el id y la fecha: en be-006 la fecha es la de envío, no la de proceso.
        record = FightRecord(
            **data.model_dump(),
            fight_id=uuid.uuid4(),
            user_id=user_id,
            created_at=datetime.now(UTC),
        )
        await self.process(record)
        return FightAccepted(fight_id=record.fight_id, status="processed")

    async def process(self, record: FightRecord) -> None:
        await self._fights.add(
            Fight(
                id=record.fight_id,
                user_id=record.user_id,
                player_char_id=record.player_char_id,
                enemy_char_id=record.enemy_char_id,
                arena_id=record.arena_id,
                player_won=record.player_won,
                duration_sec=record.duration_sec,
                hp_left=record.hp_left,
                created_at=record.created_at,
            )
        )
        await self._session.commit()
        # Después de PostgreSQL: si Mongo falla, la pelea sigue en el historial y el ranking (NOSQL-03).
        try:
            await self._details.insert(details_document(record))
        except FightDetailsUnavailableError as error:
            logger.warning("Detalle de la pelea no guardado en MongoDB (%s)", error)

    async def history(self, user_id: int, *, limit: int, offset: int) -> list[FightResponse]:
        fights = await self._fights.list_by_user(user_id, limit=limit, offset=offset)
        return [FightResponse.model_validate(fight) for fight in fights]

    async def ranking(self, limit: int) -> list[RankingEntry]:
        rows = await self._fights.ranking(limit)
        return [
            RankingEntry(
                position=position,
                user_id=row.user_id,
                name=row.name,
                avatar_url=row.avatar_url,
                wins=row.wins,
                losses=row.total_fights - row.wins,
                total_fights=row.total_fights,
                win_rate=win_rate(row.wins, row.total_fights),
            )
            for position, row in enumerate(rows, start=1)
        ]

    async def stats(self, user_id: int) -> UserStats:
        """NOSQL-04. Lanza FightDetailsUnavailableError si MongoDB no responde."""
        row = await self._details.user_stats(user_id)
        count = row.total_fights
        return UserStats(
            total_fights=count,
            wins=row.wins,
            losses=count - row.wins,
            win_rate=win_rate(row.wins, count),
            totals=StatTotals(punches=row.punches, kicks=row.kicks, specials=row.specials, blocks=row.blocks),
            averages=StatAverages(
                punches=average(row.punches, count),
                kicks=average(row.kicks, count),
                specials=average(row.specials, count),
                blocks=average(row.blocks, count),
                duration_sec=average(row.duration_sec, count),
            ),
            favorite_character_id=row.favorite_character_id,
        )
