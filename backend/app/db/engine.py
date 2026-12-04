"""Motor asíncrono y sesiones de SQLAlchemy (DB-01, DB-04, DB-14).

Crear el motor no abre conexiones: la app arranca aunque la BD no responda,
y /health informa la falla.
"""

import asyncio
from typing import Any

from sqlalchemy import event
from sqlalchemy.engine import URL, make_url
from sqlalchemy.ext.asyncio import AsyncEngine, AsyncSession, async_sessionmaker, create_async_engine

from app.core.config import normalize_database_url

# DB-14: sin eco de SQL y sin parámetros en los mensajes de error (pueden llevar correos).
COMMON_ENGINE_OPTIONS: dict[str, Any] = {"echo": False, "hide_parameters": True}

# DB-01: opciones del pool para PostgreSQL (Neon suspende la base tras 5 min sin actividad).
POSTGRES_ENGINE_OPTIONS: dict[str, Any] = {
    "pool_pre_ping": True,
    "pool_recycle": 240,
    "pool_size": 5,
    "max_overflow": 5,
    "pool_timeout": 5,
}

# DB-01: parámetros que recibe psycopg al conectarse.
POSTGRES_CONNECT_ARGS: dict[str, Any] = {
    "connect_timeout": 5,
    # Sin prepared statements: funciona igual con la cadena directa y con el pooler de Neon.
    "prepare_threshold": None,
    "application_name": "fightec-api",
}

SELECTOR_LOOP_HINT = "--loop asyncio:SelectorEventLoop"

# Drivers async y su variante síncrona, para Alembic (DB-08). psycopg funciona en ambos modos.
_SYNC_DRIVERS = {"sqlite+aiosqlite": "sqlite"}


class IncompatibleEventLoopError(RuntimeError):
    """psycopg async no funciona con el event loop en ejecución (DB-04)."""


def create_engine_from_url(url: str) -> AsyncEngine:
    """Crea el motor de la app. Las pruebas también lo usan, para probar la misma configuración."""
    backend = make_url(url).get_backend_name()
    options = dict(COMMON_ENGINE_OPTIONS)
    if backend == "postgresql":
        options.update(POSTGRES_ENGINE_OPTIONS, connect_args=dict(POSTGRES_CONNECT_ARGS))

    engine = create_async_engine(url, **options)
    if backend == "sqlite":
        # SQLite no aplica las FK (ni ON DELETE CASCADE) sin esta instrucción en cada conexión.
        event.listen(engine.sync_engine, "connect", _enable_sqlite_foreign_keys)
    return engine


def create_session_factory(engine: AsyncEngine) -> async_sessionmaker[AsyncSession]:
    # expire_on_commit=False: los objetos siguen legibles después del commit (sin E/S implícita).
    return async_sessionmaker(engine, expire_on_commit=False)


def to_sync_url(url: str) -> URL:
    """URL equivalente para un motor síncrono (Alembic).

    Devuelve un objeto URL y no un str: `str(URL)` oculta la contraseña con `***`.
    """
    parsed = make_url(normalize_database_url(url))
    sync_driver = _SYNC_DRIVERS.get(parsed.drivername)
    return parsed.set(drivername=sync_driver) if sync_driver else parsed


def ensure_compatible_event_loop(engine: AsyncEngine) -> None:
    """DB-04: falla al arrancar si psycopg correría sobre ProactorEventLoop (Windows).

    Debe llamarse con el loop ya en ejecución (en el lifespan de la app).
    """
    if not engine.dialect.driver.startswith("psycopg"):
        return
    proactor = getattr(asyncio, "ProactorEventLoop", None)  # solo existe en Windows
    if proactor is not None and isinstance(asyncio.get_running_loop(), proactor):
        raise IncompatibleEventLoopError(
            "psycopg no funciona con ProactorEventLoop (el loop por defecto en Windows). "
            f"Arranca uvicorn con {SELECTOR_LOOP_HINT}; ver backend/README.md."
        )


def _enable_sqlite_foreign_keys(dbapi_connection: Any, _connection_record: Any) -> None:
    cursor = dbapi_connection.cursor()
    cursor.execute("PRAGMA foreign_keys=ON")
    cursor.close()
