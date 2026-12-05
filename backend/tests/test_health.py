"""CA-7 a CA-10 (SETUP-07 a SETUP-11): GET /health y HealthService. be-007 CA-1 (DEPLOY-05): GET /health/live."""

import asyncio
import logging
import time
from pathlib import Path

import pytest
from fastapi.testclient import TestClient

from app.services.health_service import DEFAULT_TIMEOUT_SECONDS, HealthReport, HealthService
from db_support import sqlite_app_client

SECRET_DETAIL = "postgresql://user:pw-secreto@db.example.com/fightec"


async def ok() -> None:
    return None


async def fails() -> None:
    raise ConnectionError(f"no conecta a {SECRET_DETAIL}")


async def slow() -> None:
    await asyncio.sleep(5)


async def ignores_cancellation() -> None:
    # Infringe SETUP-10 a propósito: sigue trabajando después de que lo cancelan.
    try:
        await asyncio.sleep(5)
    except asyncio.CancelledError:
        await asyncio.sleep(1)


def not_async() -> None:  # infringe SETUP-10: no es una corrutina
    return None


def run_checks(service: HealthService) -> tuple[HealthReport, float]:
    async def measure() -> tuple[HealthReport, float]:
        start = time.perf_counter()
        report = await service.check_all()
        return report, time.perf_counter() - start

    return asyncio.run(measure())


# --- CA-7 ------------------------------------------------------------------------------

def test_health_without_checks(tmp_path: Path) -> None:
    # Desde be-002 la app registra "postgres" por defecto; un HealthService vacío no tiene checks.
    with sqlite_app_client(tmp_path, health_service=HealthService()) as client:
        response = client.get("/health")
    assert response.status_code == 200
    assert response.json() == {"status": "ok", "version": "1.0.0", "checks": {}}


def test_default_timeout_is_two_seconds() -> None:
    assert DEFAULT_TIMEOUT_SECONDS == 2.0
    assert HealthService().timeout == 2.0


@pytest.mark.parametrize("timeout", [0, -1])
def test_non_positive_timeout_rejected(timeout: float) -> None:
    with pytest.raises(ValueError):
        HealthService(timeout=timeout)


# --- CA-8: regla de estados -------------------------------------------------------------

@pytest.mark.parametrize(
    ("checks", "expected"),
    [
        ({"postgres": ok, "mongo": ok, "rabbitmq": ok}, "ok"),
        ({"postgres": ok, "mongo": fails, "rabbitmq": ok}, "degraded"),
        ({"postgres": fails, "mongo": ok, "rabbitmq": ok}, "error"),
        ({"postgres": fails, "mongo": fails, "rabbitmq": ok}, "error"),
    ],
    ids=["all-ok", "non-critical-fails", "critical-fails", "critical-and-non-critical-fail"],
)
def test_health_status_rules(checks: dict, expected: str) -> None:
    report, _ = run_checks(HealthService(checks, timeout=1))
    assert report.status == expected
    assert report.checks == {name: "error" if check is fails else "ok" for name, check in checks.items()}


@pytest.mark.parametrize(
    ("checks", "http_status", "status"),
    [
        ({"postgres": ok, "mongo": ok}, 200, "ok"),
        ({"postgres": ok, "mongo": fails}, 200, "degraded"),
        ({"postgres": fails, "mongo": fails}, 503, "error"),
    ],
    ids=["ok-200", "degraded-200", "error-503"],
)
def test_health_endpoint_maps_status_to_http(
    tmp_path: Path, checks: dict, http_status: int, status: str
) -> None:
    with sqlite_app_client(tmp_path, health_service=HealthService(checks, timeout=0.5)) as test_client:
        response = test_client.get("/health")
    assert response.status_code == http_status
    body = response.json()
    assert body["status"] == status
    assert set(body["checks"]) == set(checks)
    assert SECRET_DETAIL not in response.text


# --- CA-9: timeout, excepciones, cancelación ignorada y logging seguro ----------------

def test_health_timeout_exception_and_ignored_cancellation() -> None:
    timeout = 0.2
    service = HealthService(
        {"postgres": slow, "mongo": fails, "rabbitmq": ignores_cancellation},
        timeout=timeout,
    )
    report, elapsed = run_checks(service)
    assert report.checks == {"postgres": "error", "mongo": "error", "rabbitmq": "error"}
    assert report.status == "error"
    assert elapsed < timeout + 0.5


def test_failed_check_logging_is_safe(caplog: pytest.LogCaptureFixture) -> None:
    caplog.set_level(logging.WARNING, logger="app")
    service = HealthService(
        {"postgres": slow, "mongo": fails, "rabbitmq": ignores_cancellation},
        timeout=0.2,
    )
    run_checks(service)

    records = [r for r in caplog.records if r.name == "app.services.health_service"]
    assert len(records) == 3
    assert all(r.levelno == logging.WARNING and r.exc_info is None for r in records)
    messages = [r.getMessage() for r in records]
    assert any("postgres" in m and "TimeoutError" in m for m in messages)
    assert any("mongo" in m and "ConnectionError" in m for m in messages)
    assert any("rabbitmq" in m and "TimeoutError" in m for m in messages)
    assert "pw-secreto" not in caplog.text
    assert "db.example.com" not in caplog.text


def test_non_async_check_counts_as_error(caplog: pytest.LogCaptureFixture) -> None:
    caplog.set_level(logging.WARNING, logger="app")
    report, _ = run_checks(HealthService({"mongo": not_async}, timeout=0.5))
    assert report.checks == {"mongo": "error"}
    assert report.status == "degraded"
    assert "TypeError" in caplog.text


def test_cancelled_request_cancels_running_checks() -> None:
    async def scenario() -> bool:
        started, cancelled = asyncio.Event(), asyncio.Event()

        async def blocker() -> None:
            started.set()
            try:
                await asyncio.sleep(5)
            except asyncio.CancelledError:
                cancelled.set()
                raise

        service = HealthService({"postgres": blocker}, timeout=5)
        request = asyncio.create_task(service.check_all())
        await started.wait()
        request.cancel()
        with pytest.raises(asyncio.CancelledError):
            await request
        await asyncio.wait_for(cancelled.wait(), timeout=1)
        return cancelled.is_set()

    assert asyncio.run(scenario())


# --- CA-10: documentación en OpenAPI ------------------------------------------------------

def test_health_openapi_documents_200_and_503(client: TestClient) -> None:
    operation = client.get("/openapi.json").json()["paths"]["/health"]["get"]
    assert operation["summary"]
    assert "503" in operation["description"] and "degraded" in operation["description"]
    assert operation["tags"] == ["health"]

    ok_content = operation["responses"]["200"]["content"]["application/json"]
    assert set(ok_content["examples"]) == {"ok", "degraded"}
    assert ok_content["schema"]["$ref"].endswith("/HealthResponse")

    error_content = operation["responses"]["503"]["content"]["application/json"]
    assert set(error_content["examples"]) == {"error"}
    assert error_content["schema"]["$ref"].endswith("/HealthResponse")


# --- be-007 CA-1: GET /health/live (DEPLOY-05) ---------------------------------------------

def test_health_live_ignores_dependencies(tmp_path: Path) -> None:
    called: list[str] = []

    def failing(name: str):
        async def check() -> None:
            called.append(name)
            raise ConnectionError("caído")

        return check

    service = HealthService({name: failing(name) for name in ("postgres", "mongo", "rabbitmq")})
    with sqlite_app_client(tmp_path, health_service=service) as client:
        live = client.get("/health/live")
        assert called == []  # /health/live no ejecutó ningún check
        full = client.get("/health")

    assert live.status_code == 200
    assert live.json() == {"status": "ok"}
    assert full.status_code == 503
    assert sorted(called) == ["mongo", "postgres", "rabbitmq"]


def test_health_live_documented_in_openapi(client: TestClient) -> None:
    operation = client.get("/openapi.json").json()["paths"]["/health/live"]["get"]
    assert operation["tags"] == ["health"]
    assert "Render" in operation["description"]
