"""Raíz de composición de la API FighTec (SETUP-05, SETUP-06).

Se arranca en modo fábrica, para que importar este módulo no lea la configuración:
    uvicorn app.main:create_app --factory --reload
"""

from fastapi import FastAPI
from fastapi.responses import RedirectResponse

from app.core.config import API_VERSION, get_settings
from app.core.logging import configure_logging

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


def create_app() -> FastAPI:
    settings = get_settings()
    configure_logging(settings.log_level)

    app = FastAPI(
        title="FighTec API",
        version=API_VERSION,
        description=DESCRIPTION,
        openapi_tags=OPENAPI_TAGS,
        swagger_ui_parameters={"persistAuthorization": True},
    )

    @app.get("/", include_in_schema=False)
    async def root() -> RedirectResponse:
        return RedirectResponse(url="/docs")

    return app
