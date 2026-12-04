"""Ayudas para las pruebas de BD (DB-12). Las fixtures que las usan viven en conftest.py.

El esquema de las pruebas siempre lo crea `alembic upgrade head`, nunca `create_all`:
`compare_metadata` no ve CHECK ni valores por defecto, así que solo probando sobre el
esquema de la migración se prueba lo que recibe producción.
"""

import asyncio
from collections.abc import Iterator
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

BACKEND_DIR = Path(__file__).resolve().parents[1]
ALEMBIC_INI = BACKEND_DIR / "alembic.ini"

TEST_DATABASE_URL_VAR = "TEST_DATABASE_URL"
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


# --- App en pruebas (DB-12) -----------------------------------------------------------------------

@contextmanager
def app_client(
    engine: AsyncEngine, *, selector_loop: bool = False, **create_app_kwargs: Any
) -> Iterator[TestClient]:
    """TestClient sobre `create_app(engine=engine, ...)`, que cierra el motor al terminar.

    El motor se cierra dentro del loop del TestClient, donde se abrieron sus conexiones.
    En Windows, el TestClient usa ProactorEventLoop: para un motor psycopg hay que pedir
    `selector_loop=True` (DB-04).
    """
    backend_options = {"loop_factory": asyncio.SelectorEventLoop} if selector_loop else {}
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
