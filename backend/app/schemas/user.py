"""Objeto `User` del contrato (§4, AUTH-05)."""

from datetime import datetime

from pydantic import ConfigDict

from app.schemas.base import CamelModel

USER_EXAMPLE = {
    "id": 7,
    "email": "alumno@escuela.edu.mx",
    "name": "Ana López",
    "avatarUrl": "https://lh3.googleusercontent.com/a/abc123",
    "createdAt": "2026-12-01T18:30:00Z",
}


class UserResponse(CamelModel):
    model_config = ConfigDict(json_schema_extra={"examples": [USER_EXAMPLE]})

    id: int
    email: str
    name: str
    avatar_url: str | None
    # Siempre con zona UTC (UTCDateTime, be-002): Pydantic la serializa como "...Z".
    created_at: datetime
