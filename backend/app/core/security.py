"""Token propio del backend: JWT HS256 (AUTH-03).

Nunca registrar el token ni la clave: identifican al usuario durante 7 días.
"""

from datetime import UTC, datetime, timedelta

import jwt

from app.core.config import Settings

ALGORITHM = "HS256"


class InvalidTokenError(Exception):
    """El token falta, está mal formado, no tiene firma válida o expiró."""


def create_access_token(
    user_id: int, settings: Settings, *, expires_in: timedelta | None = None
) -> str:
    now = datetime.now(UTC)
    lifetime = expires_in if expires_in is not None else timedelta(minutes=settings.jwt_expire_minutes)
    payload = {"sub": str(user_id), "iat": now, "exp": now + lifetime}
    return jwt.encode(payload, settings.jwt_signing_key, algorithm=ALGORITHM)


def decode_access_token(token: str, settings: Settings) -> int:
    """Devuelve el id del usuario del token o lanza InvalidTokenError."""
    try:
        payload = jwt.decode(
            token,
            settings.jwt_signing_key,
            algorithms=[ALGORITHM],
            options={"require": ["sub", "iat", "exp"]},
        )
        return int(payload["sub"])
    except (jwt.InvalidTokenError, ValueError) as error:
        raise InvalidTokenError(type(error).__name__) from None
