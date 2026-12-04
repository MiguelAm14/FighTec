"""Peleas, historial y ranking (FIGHT-01, FIGHT-02, FIGHT-04, FIGHT-05).

`submit()` recibe la pelea de la API; `process()` la guarda. En be-005, `process()` también
escribirá el detalle en MongoDB; en be-006, `submit()` publicará el `FightRecord` en la cola
y el consumidor llamará a `process()`.
"""

import uuid
from datetime import UTC, datetime

from sqlalchemy.ext.asyncio import AsyncSession

from app.models import Fight
from app.repositories.fight_repository import FightRepository
from app.schemas.fight import FightAccepted, FightCreate, FightRecord, FightResponse, RankingEntry


def win_rate(wins: int, total_fights: int) -> float:
    """Fracción de victorias redondeada a 2 decimales; be-005 la reusa para las estadísticas."""
    return round(wins / total_fights, 2) if total_fights else 0.0


class FightService:
    def __init__(self, session: AsyncSession) -> None:
        self._session = session
        self._fights = FightRepository(session)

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
