"""Aislamiento de las pruebas (SETUP-14) y BD de prueba (DB-12).

Ninguna prueba lee backend/.env ni las variables de la app que existan en la máquina,
y la caché de get_settings() se limpia antes y después de cada prueba.

BD: las pruebas de integración reciben `db_engine` / `db_session`, parametrizadas en
[sqlite, postgres]. Ambas usan el esquema de `alembic upgrade head`. La variante postgres
necesita TEST_DATABASE_URL (si no existe, se omite) con una base terminada en `_test`.
"""

import asyncio
import logging
import os
import shutil
from collections.abc import AsyncIterator, Iterator
from pathlib import Path
from typing import Any

import pytest
from alembic import command
from fastapi.testclient import TestClient
from sqlalchemy.ext.asyncio import AsyncEngine, AsyncSession

from app.core import config
from app.core.config import normalize_database_url
from app.core.logging import APP_LOGGER
from app.db.engine import create_engine_from_url, create_session_factory
from app.db.mongo import create_mongo_client
from app.repositories.fight_details_repository import COLLECTION, MongoFightDetailsRepository
from db_support import (
    DB_BACKENDS,
    TEST_DATABASE_URL_VAR,
    TEST_MONGODB_DB,
    TEST_MONGODB_URI_VAR,
    TEST_RABBITMQ_URL_VAR,
    InMemoryFightDetails,
    alembic_config,
    check_test_database_name,
    reset_postgres,
    sqlite_app_client,
    sqlite_url,
    truncate_postgres,
)

APP_ENV_VARS = tuple(name.upper() for name in config.Settings.model_fields)


@pytest.fixture(scope="session")
def anyio_backend() -> tuple[str, dict[str, Any]]:
    """Pruebas async (@pytest.mark.anyio) sobre SelectorEventLoop: psycopg no funciona con Proactor (DB-12)."""
    return "asyncio", {"loop_factory": asyncio.SelectorEventLoop}


@pytest.fixture(autouse=True)
def isolated_settings(monkeypatch: pytest.MonkeyPatch) -> Iterator[None]:
    for name in APP_ENV_VARS:
        monkeypatch.delenv(name, raising=False)
        monkeypatch.delenv(name.lower(), raising=False)
    monkeypatch.setitem(config.Settings.model_config, "env_file", None)
    config.get_settings.cache_clear()

    logger = logging.getLogger(APP_LOGGER)
    saved_level, saved_handlers = logger.level, list(logger.handlers)

    yield

    config.get_settings.cache_clear()
    logger.setLevel(saved_level)
    logger.handlers[:] = saved_handlers


@pytest.fixture
def client(tmp_path: Path) -> Iterator[TestClient]:
    """Cliente sobre una app creada después de aislar la configuración, con un motor SQLite (DB-12)."""
    with sqlite_app_client(tmp_path) as test_client:
        yield test_client


# --- BD de prueba (DB-12) ----------------------------------------------------------------------


@pytest.fixture(scope="session")
def sqlite_template(tmp_path_factory: pytest.TempPathFactory) -> Path:
    """Archivo SQLite migrado una sola vez; cada prueba trabaja sobre una copia."""
    path = tmp_path_factory.mktemp("sqlite-template") / "template.db"
    command.upgrade(alembic_config(sqlite_url(path)), "head")
    return path


@pytest.fixture(scope="session")
def postgres_url() -> str:
    """Base de TEST_DATABASE_URL, vaciada y migrada una vez por sesión."""
    raw = os.environ.get(TEST_DATABASE_URL_VAR)
    if not raw:
        pytest.skip(f"{TEST_DATABASE_URL_VAR} no está definida")
    url = normalize_database_url(raw)
    check_test_database_name(url)  # antes de conectarse
    reset_postgres(url)
    command.upgrade(alembic_config(url), "head")
    return url


@pytest.fixture(params=DB_BACKENDS)
def migrated_db_url(request: pytest.FixtureRequest, tmp_path: Path) -> Iterator[str]:
    """URL de una BD con el esquema de la migración y sin datos."""
    if request.param == "sqlite":
        path = tmp_path / "test.db"
        shutil.copyfile(request.getfixturevalue("sqlite_template"), path)
        yield sqlite_url(path)
    else:
        url = request.getfixturevalue("postgres_url")
        yield url
        truncate_postgres(url)


@pytest.fixture
async def db_engine(migrated_db_url: str) -> AsyncIterator[AsyncEngine]:
    """Motor creado con la misma función que usa la app, cerrado al terminar."""
    engine = create_engine_from_url(migrated_db_url)
    yield engine
    await engine.dispose()


@pytest.fixture
async def db_session(db_engine: AsyncEngine) -> AsyncIterator[AsyncSession]:
    async with create_session_factory(db_engine)() as session:
        yield session


# --- MongoDB de prueba (be-005) ------------------------------------------------------------------

@pytest.fixture(scope="session")
def mongo_uri() -> str:
    """URI de TEST_MONGODB_URI; las pruebas usan siempre la base `fightec_test`."""
    uri = os.environ.get(TEST_MONGODB_URI_VAR)
    if not uri:
        pytest.skip(f"{TEST_MONGODB_URI_VAR} no está definida")
    return uri


@pytest.fixture(params=["memory", pytest.param("mongo", marks=pytest.mark.mongo)])
async def details_store(request: pytest.FixtureRequest) -> AsyncIterator[Any]:
    """Almacén de detalles en memoria y, con TEST_MONGODB_URI, el repositorio sobre MongoDB real."""
    if request.param == "memory":
        yield InMemoryFightDetails()
        return
    client = create_mongo_client(request.getfixturevalue("mongo_uri"))
    database = client[TEST_MONGODB_DB]
    await database.drop_collection(COLLECTION)
    try:
        yield MongoFightDetailsRepository(database)
    finally:
        await database.drop_collection(COLLECTION)
        await client.close()


# --- RabbitMQ de prueba (be-006) -----------------------------------------------------------------

@pytest.fixture(scope="session")
def rabbitmq_url() -> str:
    """URL de TEST_RABBITMQ_URL. Las pruebas usan colas con nombre único y las borran al terminar."""
    url = os.environ.get(TEST_RABBITMQ_URL_VAR)
    if not url:
        pytest.skip(f"{TEST_RABBITMQ_URL_VAR} no está definida")
    return url
