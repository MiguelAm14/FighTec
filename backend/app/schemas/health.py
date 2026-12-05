"""Esquemas de GET /health y GET /health/live (contrato §5.7, SETUP-07, SETUP-08, DEPLOY-05)."""

from typing import Literal

from pydantic import BaseModel, ConfigDict, Field

HealthStatus = Literal["ok", "degraded", "error"]
CheckStatus = Literal["ok", "error"]

HEALTH_EXAMPLE_OK = {
    "status": "ok",
    "version": "1.0.0",
    "checks": {"postgres": "ok", "mongo": "ok", "rabbitmq": "ok"},
}
HEALTH_EXAMPLE_DEGRADED = {
    "status": "degraded",
    "version": "1.0.0",
    "checks": {"postgres": "ok", "mongo": "error", "rabbitmq": "ok"},
}
HEALTH_EXAMPLE_ERROR = {
    "status": "error",
    "version": "1.0.0",
    "checks": {"postgres": "error", "mongo": "ok", "rabbitmq": "ok"},
}


class HealthResponse(BaseModel):
    """Estado del servicio y de cada dependencia registrada."""

    model_config = ConfigDict(json_schema_extra={"examples": [HEALTH_EXAMPLE_OK]})

    status: HealthStatus = Field(
        description=(
            "`ok`: todo responde · `degraded`: falla una dependencia no crítica "
            "(MongoDB o RabbitMQ) · `error`: falla PostgreSQL."
        ),
    )
    version: str = Field(description="Versión de la API.", examples=["1.0.0"])
    checks: dict[str, CheckStatus] = Field(
        description="Resultado por dependencia: `ok` o `error`. Vacío si aún no hay dependencias registradas.",
        examples=[{"postgres": "ok", "mongo": "ok", "rabbitmq": "ok"}],
    )


class LiveResponse(BaseModel):
    """El proceso responde. No consulta ninguna dependencia (DEPLOY-05)."""

    status: Literal["ok"] = Field(description="Siempre `ok` si el proceso responde.")
