"""GET /ranking (contrato §5.6; FIGHT-05, FIGHT-06). Público: no requiere token."""

from typing import Annotated

from fastapi import APIRouter, Query

from app.routers.dependencies import FightDetailsDep, SessionDep
from app.routers.errors import DB_UNAVAILABLE_RESPONSE
from app.schemas.fight import RankingEntry
from app.services.fight_service import FightService

router = APIRouter(prefix="/ranking", tags=["ranking"])


@router.get(
    "",
    response_model=list[RankingEntry],
    summary="Ranking de la escuela",
    description=(
        "Usuarios con al menos una pelea. Orden: `wins` desc → `winRate` desc → `totalFights` asc → "
        "`userId` asc. `winRate` es una fracción entre 0 y 1, redondeada a 2 decimales."
    ),
    responses=DB_UNAVAILABLE_RESPONSE,
)
async def read_ranking(
    session: SessionDep,
    details: FightDetailsDep,
    limit: Annotated[int, Query(ge=1, le=100, description="Cuántos jugadores devolver.")] = 20,
) -> list[RankingEntry]:
    return await FightService(session, details).ranking(limit)
