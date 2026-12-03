"""Raíz de composición de la API FighTec (SETUP-05, SETUP-06).

Se arranca en modo fábrica, para que importar este módulo no lea la configuración:
    uvicorn app.main:create_app --factory --reload
"""

from fastapi import FastAPI
from fastapi.responses import RedirectResponse

from app.core.config import API_VERSION, get_settings
from app.core.logging import configure_logging
from app.routers import health
from app.services.health_service import HealthService

CONTRACT_URL = "https://github.com/AngelLira11/FighTec/blob/main/docs/API_CONTRACT.md"

DESCRIPTION = f"""
API de **FighTec**, la plataforma de torneos escolares. El alumno inicia sesión con Google,
pelea en la app Android y el resultado se guarda en la nube para el **ranking** de la escuela,
su **historial** y sus **estadísticas**.

**Autenticación:** los endpoints con candado requieren el header
`Authorization: Bearer <token>`. El token se obtiene en `POST /auth/google`, disponible a partir
de la spec `be-003`; en ese momento aparece aquí el botón **Authorize**.

**Contrato completo** (ejemplos, reglas de validación, flujo de la cola de mensajes):
[docs/API_CONTRACT.md]({CONTRACT_URL})
""".strip()

OPENAPI_TAGS = [
    {"name": "auth", "description": "Inicio de sesión con Google: intercambia el idToken por un token propio."},
    {"name": "users", "description": "Perfil y estadísticas del jugador autenticado."},
    {"name": "fights", "description": "Registro de peleas (vía cola de mensajes) e historial del jugador."},
    {"name": "ranking", "description": "Ranking público de la escuela por victorias."},
    {"name": "health", "description": "Estado del servicio y de sus dependencias (PostgreSQL, MongoDB, RabbitMQ)."},
]


def create_app(health_service: HealthService | None = None) -> FastAPI:
    """Construye la app. `health_service` permite inyectar checks en las pruebas."""
    settings = get_settings()
    configure_logging(settings.log_level)

    app = FastAPI(
        title="FighTec API",
        version=API_VERSION,
        description=DESCRIPTION,
        openapi_tags=OPENAPI_TAGS,
        swagger_ui_parameters={"persistAuthorization": True},
    )

    # Sin checks en be-001; be-002/005/006 registran postgres, mongo y rabbitmq.
    app.state.health_service = health_service or HealthService()
    app.include_router(health.router)

    @app.get("/", include_in_schema=False)
    async def root() -> RedirectResponse:
        return RedirectResponse(url="/docs")

    return app
