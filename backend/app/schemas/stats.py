"""Estadísticas del jugador, `GET /users/me/stats` (contrato §5.3, NOSQL-04)."""

from pydantic import ConfigDict

from app.schemas.base import CamelModel

STATS_EXAMPLE = {
    "totalFights": 12,
    "wins": 8,
    "losses": 4,
    "winRate": 0.67,
    "totals": {"punches": 240, "kicks": 96, "specials": 14, "blocks": 51},
    "averages": {"punches": 20.0, "kicks": 8.0, "specials": 1.17, "blocks": 4.25, "durationSec": 74.5},
    "favoriteCharacterId": 3,
}


class StatTotals(CamelModel):
    punches: int
    kicks: int
    specials: int
    blocks: int


class StatAverages(CamelModel):
    punches: float
    kicks: float
    specials: float
    blocks: float
    duration_sec: float


class UserStats(CamelModel):
    model_config = ConfigDict(json_schema_extra={"examples": [STATS_EXAMPLE]})

    total_fights: int
    wins: int
    losses: int
    win_rate: float
    totals: StatTotals
    averages: StatAverages
    # Personaje más usado (empate: el de menor id); null si no hay peleas.
    favorite_character_id: int | None
