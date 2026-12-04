"""Peleas, historial y ranking (contrato §4, §5.4 a §5.6; FIGHT-01, FIGHT-02, FIGHT-04, FIGHT-05)."""

import uuid
from datetime import datetime
from typing import Annotated, Literal

from pydantic import ConfigDict, Field

from app.schemas.base import CamelModel

# Las columnas son Integer (32 bits): un valor mayor pasaría la validación y PostgreSQL lo rechazaría.
INT32_MAX = 2_147_483_647
MAX_DURATION_SEC = 3600
MAX_HP = 100
MAX_COUNTER = 10_000

# strict: cada campo llega con su tipo JSON; no se convierte "35", "yes" ni true (FIGHT-01).
CatalogId = Annotated[int, Field(strict=True, ge=1, le=INT32_MAX)]
Counter = Annotated[int, Field(strict=True, ge=0, le=MAX_COUNTER)]

FIGHT_ID_EXAMPLE = "3f6c2a9e-8b1d-4c7a-9f2e-1a2b3c4d5e6f"

FIGHT_CREATE_EXAMPLE = {
    "playerCharId": 3,
    "enemyCharId": 1,
    "arenaId": 1,
    "playerWon": True,
    "durationSec": 74,
    "hpLeft": 35,
    "punches": 22,
    "kicks": 9,
    "specials": 1,
    "blocks": 4,
}

FIGHT_EXAMPLE = {
    "id": FIGHT_ID_EXAMPLE,
    "playerCharId": 3,
    "enemyCharId": 1,
    "arenaId": 1,
    "playerWon": True,
    "durationSec": 74,
    "hpLeft": 35,
    "createdAt": "2026-12-01T18:42:10Z",
}

RANKING_EXAMPLE = {
    "position": 1,
    "userId": 7,
    "name": "Ana López",
    "avatarUrl": "https://lh3.googleusercontent.com/a/abc123",
    "wins": 15,
    "losses": 3,
    "totalFights": 18,
    "winRate": 0.83,
}


class FightCreate(CamelModel):
    """Cuerpo de `POST /fights`. Un campo de más (p. ej. `userId`) se ignora: el usuario sale del token."""

    model_config = ConfigDict(json_schema_extra={"examples": [FIGHT_CREATE_EXAMPLE]})

    player_char_id: CatalogId
    enemy_char_id: CatalogId
    arena_id: CatalogId
    player_won: Annotated[bool, Field(strict=True)]
    duration_sec: Annotated[int, Field(strict=True, ge=0, le=MAX_DURATION_SEC)]
    hp_left: Annotated[int, Field(strict=True, ge=0, le=MAX_HP)]
    punches: Counter
    kicks: Counter
    specials: Counter
    blocks: Counter


class FightRecord(FightCreate):
    """La pelea completa que procesa el backend: el cuerpo más lo que agrega la API.

    Es lo que `be-006` publicará en la cola y lo que `be-005` guardará en MongoDB.
    """

    fight_id: uuid.UUID
    user_id: int
    created_at: datetime


class FightAccepted(CamelModel):
    """Respuesta `202` de `POST /fights`."""

    model_config = ConfigDict(json_schema_extra={"examples": [{"fightId": FIGHT_ID_EXAMPLE, "status": "processed"}]})

    fight_id: uuid.UUID
    # "queued" llega con la cola (be-006); se declara desde ahora para que Swagger no cambie.
    status: Literal["queued", "processed"]


class FightResponse(CamelModel):
    """Objeto `Fight` del contrato (resumen guardado en PostgreSQL)."""

    model_config = ConfigDict(json_schema_extra={"examples": [FIGHT_EXAMPLE]})

    id: uuid.UUID
    player_char_id: int
    enemy_char_id: int
    arena_id: int
    player_won: bool
    duration_sec: int
    hp_left: int
    created_at: datetime


class RankingEntry(CamelModel):
    model_config = ConfigDict(json_schema_extra={"examples": [RANKING_EXAMPLE]})

    position: int
    user_id: int
    name: str
    avatar_url: str | None
    wins: int
    losses: int
    total_fights: int
    win_rate: float
