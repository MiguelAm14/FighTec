"""Peleas, historial, ranking y estadísticas (FIGHT-*, NOSQL-02 a NOSQL-05, QUEUE-02 a QUEUE-06).

`submit()` recibe la pelea de la API y la publica en la cola; si no puede, la procesa en línea.
`process()` la guarda en PostgreSQL y luego su detalle en MongoDB; es idempotente por `fightId`.
`handle_fight_message()` es el consumidor: decide "ack", "retry" o "dead" para cada mensaje.
"""

import logging
import uuid
from collections.abc import Awaitable, Callable
from datetime import UTC, datetime
from typing import Any, Literal, Protocol

from pydantic import ValidationError
from sqlalchemy.exc import IntegrityError
from sqlalchemy.ext.asyncio import AsyncSession, async_sessionmaker

from app.core.db_errors import DB_UNAVAILABLE_ERRORS

from app.models import Fight
from app.repositories.fight_details_repository import FightDetailsUnavailableError, StatsRow
from app.repositories.fight_repository import FightRepository
from app.schemas.fight import FightAccepted, FightCreate, FightRecord, FightResponse, RankingEntry
from app.schemas.stats import StatAverages, StatTotals, UserStats

__all__ = [
    "FightBroker",
    "FightDetailsStore",
    "FightDetailsUnavailableError",
    "FightPublisher",
    "FightService",
    "handle_fight_message",
    "win_rate",
]

Outcome = Literal["ack", "retry", "dead"]

logger = logging.getLogger(__name__)


class FightDetailsStore(Protocol):
    """Almacén del detalle de las peleas: MongoDB en la app, en memoria en las pruebas.

    Ambos métodos lanzan FightDetailsUnavailableError si el almacén no responde.
    """

    async def insert(self, document: dict[str, Any]) -> None: ...

    async def user_stats(self, user_id: int) -> StatsRow: ...


class FightPublisher(Protocol):
    """Publica en la cola `fight_results`. Devuelve False si el mensaje no quedó confirmado."""

    async def publish(self, body: bytes, message_id: str) -> bool: ...


class FightBroker(FightPublisher, Protocol):
    """Publicador más el ciclo de vida que maneja `main.py` (RabbitMQ en la app, en memoria en pruebas)."""

    async def start(self, handler: Callable[[bytes], Awaitable[Outcome]]) -> None: ...

    async def close(self) -> None: ...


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
    def __init__(
        self, session: AsyncSession, details: FightDetailsStore, publisher: FightPublisher | None = None
    ) -> None:
        self._session = session
        self._fights = FightRepository(session)
        self._details = details
        self._publisher = publisher

    async def submit(self, user_id: int, data: FightCreate) -> FightAccepted:
        # La API fija el id y la fecha: en be-006 la fecha es la de envío, no la de proceso.
        record = FightRecord(
            **data.model_dump(),
            fight_id=uuid.uuid4(),
            user_id=user_id,
            created_at=datetime.now(UTC),
        )
        body = record.model_dump_json(by_alias=True).encode()
        if self._publisher is not None and await self._publisher.publish(body, str(record.fight_id)):
            return FightAccepted(fight_id=record.fight_id, status="queued")
        # Respaldo (QUEUE-03): la cola no confirmó; se guarda en línea.
        await self.process(record)
        return FightAccepted(fight_id=record.fight_id, status="processed")

    async def process(self, record: FightRecord) -> bool:
        """Guarda la pelea; devuelve True si el detalle también quedó en MongoDB.

        Idempotente por `fightId` (QUEUE-05), también si dos procesos coinciden: ante un
        IntegrityError, si la pelea ya existe cuenta como guardada.
        """
        if await self._fights.get_by_id(record.fight_id) is None:
            try:
                await self._insert(record)
            except IntegrityError:
                await self._session.rollback()
                if await self._fights.get_by_id(record.fight_id) is None:
                    raise  # otro rechazo de la BD, p. ej. un usuario que no existe
        # Después de PostgreSQL: si Mongo falla, la pelea sigue en el historial y el ranking (NOSQL-03).
        try:
            await self._details.insert(details_document(record))
        except FightDetailsUnavailableError as error:
            logger.warning("Detalle de la pelea %s no guardado en MongoDB (%s)", record.fight_id, error)
            return False
        return True

    async def _insert(self, record: FightRecord) -> None:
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


async def handle_fight_message(
    body: bytes, *, session_factory: async_sessionmaker[AsyncSession], details: FightDetailsStore
) -> Outcome:
    """Consumidor de `fight_results` (QUEUE-04, QUEUE-06). Nunca lanza.

    - "ack": la pelea está en PostgreSQL y en MongoDB.
    - "retry": una BD no respondió; el mensaje vuelve en unos segundos, al final de la cola.
    - "dead": mensaje inválido, rechazado por la BD o error inesperado; va a la DLQ.
    """
    try:
        record = FightRecord.model_validate_json(body)
    except ValidationError:
        logger.error("Mensaje inválido enviado a la DLQ (ValidationError)")
        return "dead"
    try:
        async with session_factory() as session:
            details_saved = await FightService(session, details).process(record)
    except DB_UNAVAILABLE_ERRORS as error:
        logger.warning("Pelea %s pendiente: PostgreSQL no disponible (%s)", record.fight_id, type(error).__name__)
        return "retry"
    except Exception as error:
        logger.error("Pelea %s enviada a la DLQ (%s)", record.fight_id, type(error).__name__)
        return "dead"
    if not details_saved:
        return "retry"  # PostgreSQL ya la tiene; al reintentar solo se escribe el detalle
    return "ack"
