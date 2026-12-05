"""GET /health y GET /health/live (contrato §5.7, SETUP-07, SETUP-08, DEPLOY-05)."""

from typing import Annotated

from fastapi import APIRouter, Depends, Request, Response, status

from app.core.config import API_VERSION
from app.schemas.health import (
    HEALTH_EXAMPLE_DEGRADED,
    HEALTH_EXAMPLE_ERROR,
    HEALTH_EXAMPLE_OK,
    HealthResponse,
    LiveResponse,
)
from app.services.health_service import HealthService

router = APIRouter(tags=["health"])

HEALTH_DESCRIPTION = """
Revisa en paralelo cada dependencia registrada (PostgreSQL, MongoDB y RabbitMQ, a medida
que se integran), con un tiempo límite por revisión.

**Regla de estados** (precedencia `error` > `degraded` > `ok`):
- **200 · `ok`**: todas las dependencias responden.
- **200 · `degraded`**: falla MongoDB o RabbitMQ; la API sigue funcionando.
- **503 · `error`**: falla PostgreSQL, la dependencia crítica.

Sirve para despertar el servicio antes de una demo; Render no lo consulta (usa `/health/live`).
No revela detalles internos: solo `ok` o `error` por dependencia.
""".strip()


def get_health_service(request: Request) -> HealthService:
    return request.app.state.health_service


@router.get(
    "/health",
    response_model=HealthResponse,
    summary="Estado del servicio y sus dependencias",
    description=HEALTH_DESCRIPTION,
    responses={
        status.HTTP_200_OK: {
            "description": "El servicio responde (`ok` o `degraded`).",
            "content": {
                "application/json": {
                    "examples": {
                        "ok": {"summary": "Todo responde", "value": HEALTH_EXAMPLE_OK},
                        "degraded": {"summary": "Falla una dependencia no crítica", "value": HEALTH_EXAMPLE_DEGRADED},
                    }
                }
            },
        },
        status.HTTP_503_SERVICE_UNAVAILABLE: {
            "model": HealthResponse,
            "description": "Falla la dependencia crítica (PostgreSQL).",
            "content": {
                "application/json": {
                    "examples": {
                        "error": {"summary": "PostgreSQL no responde", "value": HEALTH_EXAMPLE_ERROR},
                    }
                }
            },
        },
    },
)
async def health(
    response: Response,
    service: Annotated[HealthService, Depends(get_health_service)],
) -> HealthResponse:
    report = await service.check_all()
    if report.status == "error":
        response.status_code = status.HTTP_503_SERVICE_UNAVAILABLE
    return HealthResponse(status=report.status, version=API_VERSION, checks=report.checks)


LIVE_DESCRIPTION = """
*Liveness*: responde `200` si el proceso de la API está vivo, **sin consultar ninguna
dependencia**. Es el *health check* de Render: así sus consultas frecuentes no mantienen
despierta a Neon, y una BD caída no hace que Render reinicie la API. Para el estado de las
dependencias, usar `GET /health`.
""".strip()


@router.get(
    "/health/live",
    response_model=LiveResponse,
    summary="El proceso responde (health check de Render)",
    description=LIVE_DESCRIPTION,
)
async def health_live() -> LiveResponse:
    return LiveResponse(status="ok")
