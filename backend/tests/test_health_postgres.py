"""CA-9 (DB-11) y ciclo de vida del motor en la app (DB-01, DB-04).

Las pruebas con un motor psycopg lo inyectan a propósito y corren el TestClient sobre
SelectorEventLoop (en Windows, el TestClient usa ProactorEventLoop por defecto).
"""

import asyncio
import logging
import socket
import sys
import time
from collections.abc import Iterator
from pathlib import Path

import pytest
from fastapi.testclient import TestClient

from app.db.engine import IncompatibleEventLoopError, create_engine_from_url
from app.db.health import make_postgres_check
from app.main import create_app
from app.services.health_service import HealthService
from db_support import InMemoryBroker, InMemoryFightDetails, app_client, sqlite_app_client, sqlite_url

HEALTH_TIMEOUT = 0.3
PASSWORD = "pw-secreto-health"


def _postgres_url(port: int) -> str:
    return f"postgresql+psycopg://fightec:{PASSWORD}@127.0.0.1:{port}/fightec"


@pytest.fixture
def closed_port() -> int:
    """Un puerto de 127.0.0.1 sin nadie escuchando."""
    with socket.socket() as probe:
        probe.bind(("127.0.0.1", 0))
        return probe.getsockname()[1]


@pytest.fixture
def silent_server_port() -> Iterator[int]:
    """Servidor que acepta la conexión TCP y nunca responde.

    Con `listen()` y sin `accept()`, el sistema operativo completa la conexión y la deja
    en espera: psycopg queda esperando la respuesta del servidor.
    """
    with socket.socket() as server:
        server.bind(("127.0.0.1", 0))
        server.listen(8)
        yield server.getsockname()[1]


def _get_health_with_postgres_at(port: int) -> tuple[int, dict, float]:
    engine = create_engine_from_url(_postgres_url(port))  # connect_timeout=5 (DB-01)
    service = HealthService(timeout=HEALTH_TIMEOUT)
    service.register("postgres", make_postgres_check(engine))
    with app_client(engine, selector_loop=True, health_service=service) as client:
        start = time.perf_counter()
        response = client.get("/health")
        elapsed = time.perf_counter() - start
    return response.status_code, response.json(), elapsed


# --- CA-9 ------------------------------------------------------------------------------------

def test_health_postgres_ok(tmp_path: Path) -> None:
    with sqlite_app_client(tmp_path) as client:  # la app registra el check por defecto
        response = client.get("/health")
    assert response.status_code == 200
    assert response.json() == {"status": "ok", "version": "1.0.0", "checks": {"postgres": "ok"}}


def test_health_postgres_closed_port_returns_503(closed_port: int) -> None:
    status_code, body, _ = _get_health_with_postgres_at(closed_port)
    assert status_code == 503
    assert body["status"] == "error"
    assert body["checks"] == {"postgres": "error"}


def test_health_postgres_silent_server_times_out(
    silent_server_port: int, caplog: pytest.LogCaptureFixture
) -> None:
    caplog.set_level(logging.WARNING, logger="app")
    status_code, body, elapsed = _get_health_with_postgres_at(silent_server_port)

    assert status_code == 503
    assert body["checks"] == {"postgres": "error"}
    assert elapsed < 0.8, f"/health tardó {elapsed:.2f} s"
    assert "postgres (TimeoutError)" in caplog.text
    assert PASSWORD not in caplog.text
    assert "127.0.0.1" not in caplog.text


def test_injected_health_service_has_no_default_checks(tmp_path: Path) -> None:
    service = HealthService()
    with sqlite_app_client(tmp_path, health_service=service) as client:
        assert client.app.state.health_service is service  # type: ignore[attr-defined]
        assert client.get("/health").json()["checks"] == {}


# --- Ciclo de vida del motor (DB-01) ---------------------------------------------------------

def test_app_disposes_only_the_engine_it_created(
    tmp_path: Path, monkeypatch: pytest.MonkeyPatch
) -> None:
    # Sin motor inyectado: la app lo crea desde DATABASE_URL (aquí, SQLite) y lo cierra al apagarse.
    monkeypatch.setenv("DATABASE_URL", sqlite_url(tmp_path / "owned.db"))
    app = create_app(fight_details=InMemoryFightDetails(), broker=InMemoryBroker())  # be-005: sin MongoDB
    owned = app.state.engine
    with TestClient(app) as client:
        assert client.get("/health").json()["checks"] == {"postgres": "ok"}
        assert owned.pool.checkedin() == 1
    assert owned.pool.checkedin() == 0  # dispose() vació el pool

    # Motor inyectado: la app no lo cierra; lo cierra quien lo inyectó.
    injected = create_engine_from_url(sqlite_url(tmp_path / "injected.db"))
    try:
        with TestClient(create_app(engine=injected, fight_details=InMemoryFightDetails(), broker=InMemoryBroker())) as client:
            client.get("/health")
            assert client.app.state.engine is injected  # type: ignore[attr-defined]
            assert client.app.state.session_factory.kw["bind"] is injected  # type: ignore[attr-defined]
        assert injected.pool.checkedin() == 1  # sigue abierto tras apagar la app
    finally:
        asyncio.run(injected.dispose())
    assert injected.pool.checkedin() == 0


@pytest.mark.skipif(sys.platform != "win32", reason="ProactorEventLoop solo existe en Windows")
def test_app_startup_fails_on_proactor_with_psycopg(closed_port: int) -> None:
    engine = create_engine_from_url(_postgres_url(closed_port))
    try:
        with pytest.raises(IncompatibleEventLoopError, match="--loop asyncio:SelectorEventLoop"):
            with TestClient(create_app(engine=engine, fight_details=InMemoryFightDetails(), broker=InMemoryBroker())):  # TestClient: ProactorEventLoop en Windows
                pass
    finally:
        asyncio.run(engine.dispose())
