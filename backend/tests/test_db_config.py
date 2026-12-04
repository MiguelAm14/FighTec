"""CA-1 a CA-4, CA-10 y CA-14 (DB-01 a DB-04, DB-12, DB-15): configuración de la BD y del motor."""

import asyncio
import sys
from collections.abc import Callable
from pathlib import Path
from typing import Any

import pytest
from sqlalchemy import event, text
from sqlalchemy.ext.asyncio import AsyncEngine

from app.core.config import InvalidSettingsError, MissingSettingsError, Settings
from app.db.engine import (
    SELECTOR_LOOP_HINT,
    IncompatibleEventLoopError,
    create_engine_from_url,
    ensure_compatible_event_loop,
)
from db_support import check_test_database_name

# Puerto 1 de 127.0.0.1: nunca hay un servidor ahí; nada en estas pruebas llega a conectarse.
UNREACHABLE_POSTGRES = "postgresql+psycopg://user:pw@127.0.0.1:1/fightec"

PASSWORD = "pw-secreto-db"
CLOUD_URLS = {
    "DATABASE_URL": f"postgresql://user:{PASSWORD}@db.example.com/fightec?sslmode=require",
    "MONGODB_URI": f"mongodb+srv://user:{PASSWORD}@cluster.example.com/",
    "RABBITMQ_URL": f"amqps://user:{PASSWORD}@mq.example.com/vhost",
    # AUTH-07 (be-003): también obligatorias en producción.
    "JWT_SECRET": "jwt-secret-de-prueba-con-32-caracteres-o-mas",
    "GOOGLE_CLIENT_ID": "123-abc.apps.googleusercontent.com",
}


def _production(monkeypatch: pytest.MonkeyPatch, **overrides: str) -> None:
    monkeypatch.setenv("ENVIRONMENT", "production")
    for name, value in {**CLOUD_URLS, **overrides}.items():
        monkeypatch.setenv(name, value)


# --- CA-2: normalización de DATABASE_URL ---------------------------------------------------

@pytest.mark.parametrize(
    ("given", "expected"),
    [
        (
            "postgres://u:p@ep-x.neon.tech/db?sslmode=require&channel_binding=require",
            "postgresql+psycopg://u:p@ep-x.neon.tech/db?sslmode=require&channel_binding=require",
        ),
        ("postgresql://u:p@host:5432/db", "postgresql+psycopg://u:p@host:5432/db"),
        ("POSTGRESQL://u:p@host/db", "postgresql+psycopg://u:p@host/db"),
        ("postgresql+psycopg://u:p@host/db", "postgresql+psycopg://u:p@host/db"),
        ("sqlite+aiosqlite:///./test.db", "sqlite+aiosqlite:///./test.db"),
    ],
    ids=["postgres", "postgresql", "uppercase", "already-psycopg", "sqlite-untouched"],
)
def test_database_url_normalization(monkeypatch: pytest.MonkeyPatch, given: str, expected: str) -> None:
    monkeypatch.setenv("DATABASE_URL", given)
    assert Settings().database_url == expected


# --- CA-3: TLS obligatorio en producción ---------------------------------------------------

@pytest.mark.parametrize(
    ("query", "accepted"),
    [
        ("", False),
        ("?sslmode=disable", False),
        ("?sslmode=prefer", False),
        ("?sslmode=require", True),
        ("?sslmode=verify-ca", True),
        ("?channel_binding=require&sslmode=verify-full", True),
    ],
    ids=["no-sslmode", "disable", "prefer", "require", "verify-ca", "verify-full"],
)
def test_production_requires_tls(monkeypatch: pytest.MonkeyPatch, query: str, accepted: bool) -> None:
    _production(monkeypatch, DATABASE_URL=f"postgresql://user:{PASSWORD}@db.example.com/fightec{query}")
    if accepted:
        assert Settings().environment == "production"
    else:
        with pytest.raises(InvalidSettingsError):
            Settings()


def test_tls_error_has_no_url(monkeypatch: pytest.MonkeyPatch) -> None:
    _production(monkeypatch, DATABASE_URL=f"postgresql://user:{PASSWORD}@db.example.com/fightec")
    with pytest.raises(InvalidSettingsError) as error:
        Settings()
    message = str(error.value)
    assert "DATABASE_URL" in message
    assert all(mode in message for mode in ("require", "verify-ca", "verify-full"))
    assert PASSWORD not in message
    assert "db.example.com" not in message
    assert not isinstance(error.value, MissingSettingsError)


def test_development_allows_no_tls(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv("DATABASE_URL", "postgresql://fightec:fightec@localhost/fightec")
    assert Settings().environment == "development"


def test_missing_settings_reported_before_tls(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv("ENVIRONMENT", "production")
    monkeypatch.setenv("DATABASE_URL", "postgresql://user:pw@db.example.com/fightec")
    with pytest.raises(MissingSettingsError, match="MONGODB_URI"):
        Settings()


def test_invalid_settings_error_is_runtime_error() -> None:
    # Pydantic no envuelve los RuntimeError en ValidationError (no expone valores de entrada).
    assert issubclass(InvalidSettingsError, RuntimeError)
    assert issubclass(MissingSettingsError, InvalidSettingsError)


# --- CA-14: repr(Settings) sin URLs ---------------------------------------------------------

def test_settings_repr_hides_urls(monkeypatch: pytest.MonkeyPatch) -> None:
    _production(monkeypatch)
    settings = Settings()
    for text in (repr(settings), str(settings)):
        assert PASSWORD not in text
        assert "example.com" not in text
    assert settings.database_url == (
        f"postgresql+psycopg://user:{PASSWORD}@db.example.com/fightec?sslmode=require"
    )
    assert settings.mongodb_uri == CLOUD_URLS["MONGODB_URI"]


# --- CA-1: opciones del motor ------------------------------------------------------------

class _StopConnect(Exception):
    """Corta el intento de conexión antes de tocar la red."""


@pytest.mark.anyio
async def test_engine_options_for_postgres() -> None:
    engine = create_engine_from_url(UNREACHABLE_POSTGRES)
    captured: dict[str, Any] = {}

    @event.listens_for(engine.sync_engine, "do_connect")
    def capture(_dialect: Any, _record: Any, _cargs: Any, cparams: dict[str, Any]) -> None:
        captured.update(cparams)
        raise _StopConnect

    try:
        assert engine.sync_engine.echo is False
        assert engine.sync_engine.hide_parameters is True
        pool = engine.pool
        assert pool.size() == 5
        assert pool._max_overflow == 5  # type: ignore[attr-defined]
        assert pool.timeout() == 5  # type: ignore[attr-defined]
        assert pool._recycle == 240
        assert pool._pre_ping is True

        with pytest.raises(_StopConnect):
            async with engine.connect():
                pass
        assert captured["connect_timeout"] == 5
        assert "prepare_threshold" in captured and captured["prepare_threshold"] is None
        assert captured["application_name"] == "fightec-api"
    finally:
        await engine.dispose()


@pytest.mark.anyio
async def test_engine_creation_does_not_connect() -> None:
    engine = create_engine_from_url(UNREACHABLE_POSTGRES)
    try:
        # Si crear el motor intentara conectarse, fallaría: no hay servidor en el puerto 1.
        assert engine.pool.checkedout() == 0
        assert engine.pool.checkedin() == 0  # type: ignore[attr-defined]
    finally:
        await engine.dispose()


@pytest.mark.anyio
async def test_sqlite_engine_enables_foreign_keys(tmp_path: Path) -> None:
    engine = create_engine_from_url(f"sqlite+aiosqlite:///{(tmp_path / 'fk.db').as_posix()}")
    try:
        async with engine.connect() as connection:
            assert (await connection.execute(text("PRAGMA foreign_keys"))).scalar_one() == 1
        assert engine.sync_engine.echo is False
        assert engine.sync_engine.hide_parameters is True
    finally:
        await engine.dispose()


# --- CA-4: guarda del event loop -------------------------------------------------------------

def _run_guard(engine: AsyncEngine, loop_factory: Callable[[], asyncio.AbstractEventLoop]) -> None:
    async def scenario() -> None:
        try:
            ensure_compatible_event_loop(engine)
        finally:
            await engine.dispose()

    with asyncio.Runner(loop_factory=loop_factory) as runner:
        runner.run(scenario())


@pytest.mark.skipif(sys.platform != "win32", reason="ProactorEventLoop solo existe en Windows")
def test_proactor_loop_rejected_on_windows() -> None:
    with pytest.raises(IncompatibleEventLoopError) as error:
        _run_guard(create_engine_from_url(UNREACHABLE_POSTGRES), asyncio.ProactorEventLoop)
    assert SELECTOR_LOOP_HINT in str(error.value)
    assert SELECTOR_LOOP_HINT == "--loop asyncio:SelectorEventLoop"


def test_selector_loop_accepted() -> None:
    _run_guard(create_engine_from_url(UNREACHABLE_POSTGRES), asyncio.SelectorEventLoop)


def test_sqlite_engine_skips_loop_check(tmp_path: Path) -> None:
    # El loop por defecto: ProactorEventLoop en Windows. SQLite no depende de él.
    engine = create_engine_from_url(f"sqlite+aiosqlite:///{(tmp_path / 'loop.db').as_posix()}")
    _run_guard(engine, asyncio.new_event_loop)


# --- CA-10: las pruebas no pueden vaciar una base real -----------------------------------------

@pytest.mark.parametrize("database", ["fightec", "latest", "test_fightec", "fightec_test_backup"])
def test_postgres_fixture_refuses_non_test_database(database: str) -> None:
    # Puerto 1: si la validación intentara conectarse, fallaría de otra forma.
    url = f"postgresql+psycopg://user:pw@127.0.0.1:1/{database}"
    with pytest.raises(pytest.fail.Exception) as error:
        check_test_database_name(url)
    message = str(error.value)
    assert "TEST_DATABASE_URL" in message and "'_test'" in message
    assert "user:pw" not in message and "127.0.0.1" not in message


def test_postgres_fixture_accepts_test_database() -> None:
    check_test_database_name("postgresql+psycopg://fightec:fightec@127.0.0.1:5432/fightec_test")
