"""Raíz de composición de la API FighTec (SETUP-05, SETUP-06, DB-01, DB-04, DB-11, AUTH-01, FIGHT-03, NOSQL-01, NOSQL-06, QUEUE-01, QUEUE-08).

Se arranca en modo fábrica, para que importar este módulo no lea la configuración.
En Windows, psycopg necesita SelectorEventLoop (DB-04):
    uvicorn app.main:create_app --factory --reload --loop asyncio:SelectorEventLoop
"""

import logging
from collections.abc import AsyncIterator
from contextlib import asynccontextmanager

from fastapi import FastAPI
from fastapi.responses import RedirectResponse
from sqlalchemy.ext.asyncio import AsyncEngine

from app.core.config import API_VERSION, get_settings
from app.core.logging import configure_logging
from app.db.engine import create_engine_from_url, create_session_factory, ensure_compatible_event_loop
from app.db.health import make_postgres_check
from app.db.broker import RabbitBroker
from app.db.mongo import create_mongo_client, make_mongo_check
from app.repositories.fight_details_repository import MongoFightDetailsRepository
from app.routers import auth, fights, health, ranking, users
from app.routers.errors import register_error_handlers
from app.services.fight_service import FightBroker, FightDetailsStore, Outcome, handle_fight_message
from app.services.google_auth import GoogleVerifier, verify_google_id_token
from app.services.health_service import HealthService

logger = logging.getLogger(__name__)

CONTRACT_URL = "https://github.com/MiguelAm14/FighTec/blob/main/docs/API_CONTRACT.md"

DESCRIPTION = f"""
API de **FighTec**, la plataforma de torneos escolares. El alumno inicia sesión con Google,
pelea en la app Android y el resultado se guarda en la nube para el **ranking** de la escuela,
su **historial** y sus **estadísticas**.

**Autenticación:** los endpoints con candado requieren el header
`Authorization: Bearer <token>`. El token se obtiene en `POST /auth/google`; para probar sin
Google, `scripts/create_test_user.py` crea un usuario de prueba e imprime su token. Pégalo en el
botón **Authorize**.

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


def create_app(
    *,
    engine: AsyncEngine | None = None,
    health_service: HealthService | None = None,
    google_verifier: GoogleVerifier | None = None,
    fight_details: FightDetailsStore | None = None,
    broker: FightBroker | None = None,
) -> FastAPI:
    """Construye la app.

    - `engine`: motor inyectado (pruebas). Si no se pasa, se crea desde DATABASE_URL, sin
      conectarse; la app lo cierra al apagarse. Un motor inyectado lo cierra quien lo inyectó.
    - `health_service`: si se inyecta, no se registran checks por defecto (DB-11).
    - `google_verifier`: verificador del idToken (las pruebas inyectan uno falso, AUTH-01).
    - `fight_details`: almacén del detalle de las peleas (las pruebas inyectan uno en memoria).
      Si no se pasa, se crea el cliente de MongoDB, sin conectarse, y se registra el check
      `mongo`; la app cierra ese cliente al apagarse (NOSQL-01, NOSQL-06).
    - `broker`: cola de mensajes (las pruebas inyectan uno en memoria). Si no se pasa, se crea el
      de RabbitMQ y se registra el check `rabbitmq` (QUEUE-01, QUEUE-08). La app arranca el
      consumidor de cualquier broker al iniciar y lo cierra al apagarse, antes que las BD.
    """
    settings = get_settings()
    configure_logging(settings.log_level)
    if settings.uses_dev_jwt_secret:
        logger.warning("JWT_SECRET no está definida: se usa el secreto de desarrollo (AUTH-07)")

    owns_engine = engine is None
    db_engine = engine if engine is not None else create_engine_from_url(settings.database_url)

    mongo_client = None
    if fight_details is None:
        mongo_client = create_mongo_client(settings.mongodb_uri)
        fight_details = MongoFightDetailsRepository(mongo_client[settings.mongodb_db])

    rabbit_broker: RabbitBroker | None = None
    if broker is None:
        rabbit_broker = RabbitBroker(settings.rabbitmq_url)
        broker = rabbit_broker
    queue_broker: FightBroker = broker

    @asynccontextmanager
    async def lifespan(app: FastAPI) -> AsyncIterator[None]:
        try:
            ensure_compatible_event_loop(db_engine)  # DB-04: falla al arrancar, no en /health

            async def handler(body: bytes) -> Outcome:
                return await handle_fight_message(
                    body, session_factory=app.state.session_factory, details=app.state.fight_details
                )

            await queue_broker.start(handler)  # no bloquea: conecta en segundo plano
            yield
        finally:
            await queue_broker.close()  # primero la cola: el consumidor deja de usar las BD
            if owns_engine:
                await db_engine.dispose()
            if mongo_client is not None:
                await mongo_client.close()

    app = FastAPI(
        title="FighTec API",
        version=API_VERSION,
        description=DESCRIPTION,
        openapi_tags=OPENAPI_TAGS,
        swagger_ui_parameters={"persistAuthorization": True},
        lifespan=lifespan,
    )

    # be-003 define cómo obtienen los routers una sesión a partir de session_factory.
    app.state.engine = db_engine
    app.state.session_factory = create_session_factory(db_engine)

    if health_service is None:
        health_service = HealthService()
        health_service.register("postgres", make_postgres_check(db_engine))  # crítico
        if mongo_client is not None:
            health_service.register("mongo", make_mongo_check(mongo_client))  # no crítico
        if rabbit_broker is not None:
            health_service.register("rabbitmq", rabbit_broker.check)  # no crítico
    app.state.health_service = health_service
    app.state.google_verifier = google_verifier or verify_google_id_token
    app.state.fight_details = fight_details
    app.state.broker = queue_broker

    app.include_router(auth.router)
    app.include_router(users.router)
    app.include_router(fights.router)
    app.include_router(ranking.router)
    app.include_router(health.router)
    register_error_handlers(app)  # FIGHT-03: BD no disponible → 503

    @app.get("/", include_in_schema=False)
    async def root() -> RedirectResponse:
        return RedirectResponse(url="/docs")

    return app
