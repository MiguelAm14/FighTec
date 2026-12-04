"""POST /fights y GET /fights/me (contrato §5.4 y §5.5; FIGHT-01 a FIGHT-04, FIGHT-06)."""

from typing import Annotated

from fastapi import APIRouter, Query, status

from app.routers.dependencies import UNAUTHORIZED_RESPONSE, CurrentUserDep, SessionDep
from app.routers.errors import DB_UNAVAILABLE_RESPONSE
from app.schemas.fight import INT32_MAX, FightAccepted, FightCreate, FightResponse
from app.services.fight_service import FightService

router = APIRouter(prefix="/fights", tags=["fights"])

RESPONSES = {**UNAUTHORIZED_RESPONSE, **DB_UNAVAILABLE_RESPONSE}


@router.post(
    "",
    status_code=status.HTTP_202_ACCEPTED,
    response_model=FightAccepted,
    summary="Registrar el resultado de una pelea",
    description=(
        "Guarda la pelea **del usuario autenticado**: el usuario sale del token, nunca del cuerpo.\n\n"
        "`status` es `processed` (guardada) o `queued` (en la cola, a partir de be-006). "
        "La app trata ambos como éxito. Los contadores (`punches`, `kicks`, `specials`, `blocks`) "
        "se validan; se guardan en MongoDB a partir de be-005."
    ),
    responses=RESPONSES,
)
async def submit_fight(body: FightCreate, user: CurrentUserDep, session: SessionDep) -> FightAccepted:
    return await FightService(session).submit(user.id, body)


@router.get(
    "/me",
    response_model=list[FightResponse],
    summary="Historial del usuario autenticado",
    description="Peleas del usuario, de la más reciente a la más antigua.",
    responses=RESPONSES,
)
async def read_my_fights(
    user: CurrentUserDep,
    session: SessionDep,
    limit: Annotated[int, Query(ge=1, le=100, description="Cuántas peleas devolver.")] = 20,
    offset: Annotated[int, Query(ge=0, le=INT32_MAX, description="Cuántas peleas saltar.")] = 0,
) -> list[FightResponse]:
    return await FightService(session).history(user.id, limit=limit, offset=offset)
