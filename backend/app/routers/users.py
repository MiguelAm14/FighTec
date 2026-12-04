"""GET /users/me y GET /users/me/stats (contrato §5.2 y §5.3; AUTH-05, NOSQL-04, NOSQL-05, NOSQL-07)."""

import logging

from fastapi import APIRouter, HTTPException, status

from app.routers.dependencies import UNAUTHORIZED_RESPONSE, CurrentUserDep, FightDetailsDep, SessionDep
from app.routers.errors import DB_UNAVAILABLE_DETAIL, DB_UNAVAILABLE_RESPONSE
from app.schemas.base import ErrorResponse
from app.schemas.stats import UserStats
from app.schemas.user import UserResponse
from app.services.fight_service import FightDetailsUnavailableError, FightService

logger = logging.getLogger(__name__)

router = APIRouter(prefix="/users", tags=["users"])

STATS_UNAVAILABLE_DETAIL = "Estadísticas no disponibles"

STATS_UNAVAILABLE_RESPONSE = {
    status.HTTP_503_SERVICE_UNAVAILABLE: {
        "model": ErrorResponse,
        "description": "MongoDB o la base de datos no están disponibles; se puede reintentar.",
        "content": {
            "application/json": {
                "examples": {
                    "mongo": {"summary": "MongoDB no disponible", "value": {"detail": STATS_UNAVAILABLE_DETAIL}},
                    "database": {"summary": "BD no disponible", "value": {"detail": DB_UNAVAILABLE_DETAIL}},
                }
            }
        },
    }
}


@router.get(
    "/me",
    response_model=UserResponse,
    summary="Perfil del usuario autenticado",
    responses={**UNAUTHORIZED_RESPONSE, **DB_UNAVAILABLE_RESPONSE},
)
async def read_me(user: CurrentUserDep) -> UserResponse:
    return UserResponse.model_validate(user)


@router.get(
    "/me/stats",
    response_model=UserStats,
    summary="Estadísticas del usuario autenticado",
    description=(
        "Totales, promedios por pelea, `winRate` y personaje favorito, calculados con un "
        "*aggregation pipeline* sobre la colección `fight_details` de **MongoDB**. "
        "Sin peleas, todo vale `0` y `favoriteCharacterId` es `null`."
    ),
    responses={**UNAUTHORIZED_RESPONSE, **STATS_UNAVAILABLE_RESPONSE},
)
async def read_my_stats(user: CurrentUserDep, session: SessionDep, details: FightDetailsDep) -> UserStats:
    try:
        return await FightService(session, details).stats(user.id)
    except FightDetailsUnavailableError as error:
        logger.warning("Estadísticas no disponibles (%s)", error)
        raise HTTPException(status.HTTP_503_SERVICE_UNAVAILABLE, detail=STATS_UNAVAILABLE_DETAIL) from None
