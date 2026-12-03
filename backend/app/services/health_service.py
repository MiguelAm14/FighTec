"""Salud del servicio: ejecuta los checks de dependencias y aplica la regla de estados.

Requisitos: SETUP-07 (regla de estados), SETUP-09 (paralelo + timeout inyectable),
SETUP-10 (contrato de los checks), SETUP-11 (logging seguro).

Contrato de un check (SETUP-10): función `async` sin argumentos, NO bloqueante, que
termina sin devolver nada si la dependencia responde y lanza una excepción si no.
No debe hacer E/S síncrona en el event loop (usar drivers async o asyncio.to_thread)
ni suprimir asyncio.CancelledError. Ningún timeout puede interrumpir un check que
bloquea el event loop: bloquearía todo el servidor, no solo /health.
"""

import asyncio
import logging
from collections.abc import Awaitable, Callable, Iterable, Mapping
from dataclasses import dataclass

from app.schemas.health import CheckStatus, HealthStatus

logger = logging.getLogger(__name__)

HealthCheck = Callable[[], Awaitable[None]]

DEFAULT_TIMEOUT_SECONDS = 2.0
DEFAULT_CRITICAL_CHECKS = frozenset({"postgres"})


@dataclass(frozen=True)
class HealthReport:
    status: HealthStatus
    checks: dict[str, CheckStatus]


def compute_status(checks: Mapping[str, CheckStatus], critical: frozenset[str]) -> HealthStatus:
    """Precedencia: error (falla un crítico) > degraded (falla un no crítico) > ok."""
    failed = {name for name, result in checks.items() if result == "error"}
    if failed & critical:
        return "error"
    if failed:
        return "degraded"
    return "ok"


class HealthService:
    def __init__(
        self,
        checks: Mapping[str, HealthCheck] | None = None,
        *,
        critical: Iterable[str] = DEFAULT_CRITICAL_CHECKS,
        timeout: float = DEFAULT_TIMEOUT_SECONDS,
    ) -> None:
        if timeout <= 0:
            raise ValueError("timeout debe ser mayor que 0")
        self._checks: dict[str, HealthCheck] = dict(checks or {})
        self._critical = frozenset(critical)
        self._timeout = timeout
        # Referencias a checks cancelados que aún no terminan (evita que el GC los destruya).
        self._abandoned: set[asyncio.Task[None]] = set()

    @property
    def timeout(self) -> float:
        return self._timeout

    def register(self, name: str, check: HealthCheck) -> None:
        """be-002, be-005 y be-006 registran aquí postgres, mongo y rabbitmq."""
        self._checks[name] = check

    async def check_all(self) -> HealthReport:
        if not self._checks:
            return HealthReport(status="ok", checks={})

        tasks = {
            name: asyncio.create_task(_invoke(check), name=f"health-check:{name}")
            for name, check in self._checks.items()
        }
        try:
            # asyncio.wait no espera a que los pendientes se cancelen: un check que
            # ignora la cancelación no retrasa la respuesta.
            _, pending = await asyncio.wait(tasks.values(), timeout=self._timeout)
        except asyncio.CancelledError:
            # Se canceló la petición (p. ej. el cliente cerró la conexión).
            for task in tasks.values():
                self._abandon(task)
            raise

        results: dict[str, CheckStatus] = {}
        for name, task in tasks.items():
            if task in pending:
                self._abandon(task)
                results[name] = _failed(name, "TimeoutError")
            elif task.cancelled():
                results[name] = _failed(name, "CancelledError")
            elif (error := task.exception()) is not None:
                results[name] = _failed(name, type(error).__name__)
            else:
                results[name] = "ok"
        return HealthReport(status=compute_status(results, self._critical), checks=results)

    def _abandon(self, task: asyncio.Task[None]) -> None:
        """Cancela sin esperar y conserva la referencia hasta que la tarea termine."""
        task.cancel()
        self._abandoned.add(task)
        task.add_done_callback(self._forget)

    def _forget(self, task: asyncio.Task[None]) -> None:
        self._abandoned.discard(task)
        if not task.cancelled():
            task.exception()  # marca la excepción como leída ("never retrieved")


async def _invoke(check: HealthCheck) -> None:
    # Envolver la llamada hace que cualquier fallo (incluso un check no async)
    # ocurra dentro de la tarea y se reporte como "error".
    await check()


def _failed(name: str, error_type: str) -> CheckStatus:
    # SETUP-11: solo nombre y tipo; nunca el mensaje ni la traza (pueden llevar credenciales).
    logger.warning("Check de salud fallido: %s (%s)", name, error_type)
    return "error"
