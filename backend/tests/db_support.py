"""Ayudas para las pruebas de BD (DB-12). Las fixtures que las usan viven en conftest.py.

El esquema de las pruebas siempre lo crea `alembic upgrade head`, nunca `create_all`:
`compare_metadata` no ve CHECK ni valores por defecto, así que solo probando sobre el
esquema de la migración se prueba lo que recibe producción.
"""

import asyncio
from collections import Counter
from collections.abc import Awaitable, Callable, Iterator
from contextlib import contextmanager
from pathlib import Path
from typing import Any

import pytest
from alembic.config import Config
from fastapi.testclient import TestClient
from sqlalchemy import Engine, create_engine, pool, text
from sqlalchemy.engine import make_url
from sqlalchemy.ext.asyncio import AsyncEngine

from app.db.engine import create_engine_from_url, to_sync_url
from app.main import create_app
from app.models import Base
from app.repositories.fight_details_repository import EMPTY_STATS, FightDetailsUnavailableError, StatsRow

BACKEND_DIR = Path(__file__).resolve().parents[1]
ALEMBIC_INI = BACKEND_DIR / "alembic.ini"

TEST_DATABASE_URL_VAR = "TEST_DATABASE_URL"
TEST_MONGODB_URI_VAR = "TEST_MONGODB_URI"
TEST_MONGODB_DB = "fightec_test"
TEST_RABBITMQ_URL_VAR = "TEST_RABBITMQ_URL"
TEST_DATABASE_SUFFIX = "_test"

# Parámetros de las fixtures de BD: la variante postgres lleva el marcador `postgres`.
DB_BACKENDS = ["sqlite", pytest.param("postgres", marks=pytest.mark.postgres)]


def sqlite_url(path: Path) -> str:
    return f"sqlite+aiosqlite:///{path.as_posix()}"


def alembic_config(database_url: str) -> Config:
    """Config de Alembic para usar desde Python, sin tocar el logging de la app (DB-08)."""
    config = Config(str(ALEMBIC_INI))
    config.attributes["database_url"] = database_url
    config.attributes["configure_logger"] = False
    return config


def check_test_database_name(url: str) -> None:
    """Las pruebas vacían la base: se niegan a correr si su nombre no termina en `_test`.

    Solo analiza la URL; no se conecta.
    """
    name = make_url(url).database or ""
    if not name.endswith(TEST_DATABASE_SUFFIX):
        pytest.fail(
            f"{TEST_DATABASE_URL_VAR} debe apuntar a una base cuyo nombre termine en "
            f"'{TEST_DATABASE_SUFFIX}', porque las pruebas la vacían (base recibida: {name!r}).",
            pytrace=False,
        )


def sync_engine(url: str) -> Engine:
    return create_engine(to_sync_url(url), poolclass=pool.NullPool)


def reset_postgres(url: str) -> None:
    """Deja la base de pruebas vacía, incluso si una corrida anterior quedó a medias."""
    engine = sync_engine(url)
    try:
        with engine.begin() as connection:
            Base.metadata.drop_all(connection)
            connection.execute(text("DROP TABLE IF EXISTS alembic_version"))
    finally:
        engine.dispose()


def truncate_postgres(url: str) -> None:
    engine = sync_engine(url)
    try:
        with engine.begin() as connection:
            connection.execute(text("TRUNCATE TABLE fights, users RESTART IDENTITY CASCADE"))
    finally:
        engine.dispose()


# --- Almacén de detalles en memoria (be-005) ----------------------------------------------------

class InMemoryFightDetails:
    """Sustituto de MongoDB en las pruebas: mismo comportamiento que MongoFightDetailsRepository.

    Con `fail = True`, simula que MongoDB no responde. `test_stats.py` comprueba que da los
    mismos resultados que el repositorio real cuando hay TEST_MONGODB_URI.
    """

    def __init__(self) -> None:
        self.documents: list[dict[str, Any]] = []
        self.fail = False

    def _check(self) -> None:
        if self.fail:
            raise FightDetailsUnavailableError("ServerSelectionTimeoutError")

    async def insert(self, document: dict[str, Any]) -> None:
        self._check()
        if all(stored["fightId"] != document["fightId"] for stored in self.documents):
            self.documents.append(dict(document))

    async def user_stats(self, user_id: int) -> StatsRow:
        self._check()
        docs = [doc for doc in self.documents if doc["userId"] == user_id]
        if not docs:
            return EMPTY_STATS
        uses = Counter(doc["playerCharId"] for doc in docs)
        favorite = min(uses, key=lambda char_id: (-uses[char_id], char_id))
        return StatsRow(
            total_fights=len(docs),
            wins=sum(1 for doc in docs if doc["playerWon"]),
            punches=sum(doc["punches"] for doc in docs),
            kicks=sum(doc["kicks"] for doc in docs),
            specials=sum(doc["specials"] for doc in docs),
            blocks=sum(doc["blocks"] for doc in docs),
            duration_sec=sum(doc["durationSec"] for doc in docs),
            favorite_character_id=favorite,
        )


# --- Broker en memoria (be-006) ------------------------------------------------------------------

class InMemoryBroker:
    """Sustituto de RabbitMQ en las pruebas.

    `available=False` (por defecto) simula RabbitMQ caído: `publish()` devuelve False y la API
    procesa en línea ("processed"), como antes de be-006. Con `available=True` guarda los
    mensajes; las pruebas los entregan al consumidor con `deliver()`.
    """

    def __init__(self, *, available: bool = False) -> None:
        self.available = available
        self.messages: list[tuple[bytes, str]] = []
        self.handler: Callable[[bytes], Awaitable[str]] | None = None
        self.closed = False

    async def start(self, handler: Callable[[bytes], Awaitable[str]]) -> None:
        self.handler = handler

    async def close(self) -> None:
        self.closed = True

    async def publish(self, body: bytes, message_id: str) -> bool:
        if not self.available:
            return False
        self.messages.append((body, message_id))
        return True

    async def deliver(self, body: bytes) -> str:
        assert self.handler is not None, "la app no arrancó el consumidor"
        return await self.handler(body)


# --- App en pruebas (DB-12) -----------------------------------------------------------------------

@contextmanager
def app_client(
    engine: AsyncEngine, *, selector_loop: bool = False, **create_app_kwargs: Any
) -> Iterator[TestClient]:
    """TestClient sobre `create_app(engine=engine, ...)`, que cierra el motor al terminar.

    El motor se cierra dentro del loop del TestClient, donde se abrieron sus conexiones.
    Por defecto inyecta un `InMemoryFightDetails` en lugar de MongoDB (be-005) y un
    `InMemoryBroker` caído en lugar de RabbitMQ (be-006).
    En Windows, el TestClient usa ProactorEventLoop: para un motor psycopg hay que pedir
    `selector_loop=True` (DB-04).
    """
    backend_options = {"loop_factory": asyncio.SelectorEventLoop} if selector_loop else {}
    # be-005: ninguna prueba se conecta a MongoDB salvo que pase fight_details=None a propósito.
    create_app_kwargs.setdefault("fight_details", InMemoryFightDetails())
    # be-006: ni RabbitMQ; el broker en memoria está "caído", así que POST /fights procesa en línea.
    create_app_kwargs.setdefault("broker", InMemoryBroker())
    with TestClient(create_app(engine=engine, **create_app_kwargs), backend_options=backend_options) as client:
        try:
            yield client
        finally:
            client.portal.call(engine.dispose)


@contextmanager
def sqlite_app_client(tmp_path: Path, **create_app_kwargs: Any) -> Iterator[TestClient]:
    """La forma por defecto de crear la app en pruebas: con un motor SQLite inyectado."""
    engine = create_engine_from_url(sqlite_url(tmp_path / "app.db"))
    with app_client(engine, **create_app_kwargs) as client:
        yield client
