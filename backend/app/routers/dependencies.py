"""Dependencias compartidas de los routers: sesión de BD, settings y usuario actual (AUTH-04).

be-004 y be-005 protegen sus endpoints con `CurrentUserDep`; be-005 agrega `FightDetailsDep`.
"""

import logging
from collections.abc import AsyncIterator
from typing import Annotated

from fastapi import Depends, HTTPException, Request, Security, status
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
from sqlalchemy.ext.asyncio import AsyncSession

from app.core.config import Settings, get_settings
from app.core.security import InvalidTokenError
from app.schemas.base import ErrorResponse
from app.services.auth_service import AuthService, CurrentUser
from app.services.fight_service import FightDetailsStore

logger = logging.getLogger(__name__)

INVALID_TOKEN_DETAIL = "Token inválido o expirado"

bearer_scheme = HTTPBearer(
    auto_error=False,
    description="Token obtenido en `POST /auth/google` (o con `scripts/create_test_user.py`).",
)


async def get_session(request: Request) -> AsyncIterator[AsyncSession]:
    """Una sesión por petición, a partir de `app.state.session_factory` (be-002)."""
    async with request.app.state.session_factory() as session:
        yield session


def get_fight_details(request: Request) -> FightDetailsStore:
    """Almacén del detalle de las peleas (be-005): MongoDB, o el que inyecten las pruebas."""
    return request.app.state.fight_details


SessionDep = Annotated[AsyncSession, Depends(get_session)]
SettingsDep = Annotated[Settings, Depends(get_settings)]
FightDetailsDep = Annotated[FightDetailsStore, Depends(get_fight_details)]


UNAUTHORIZED_RESPONSE = {
    status.HTTP_401_UNAUTHORIZED: {
        "model": ErrorResponse,
        "description": "Falta el token, es inválido o expiró.",
        "content": {"application/json": {"example": {"detail": INVALID_TOKEN_DETAIL}}},
    }
}


def unauthorized() -> HTTPException:
    return HTTPException(
        status_code=status.HTTP_401_UNAUTHORIZED,
        detail=INVALID_TOKEN_DETAIL,
        headers={"WWW-Authenticate": "Bearer"},
    )


async def get_current_user(
    credentials: Annotated[HTTPAuthorizationCredentials | None, Security(bearer_scheme)],
    session: SessionDep,
    settings: SettingsDep,
) -> CurrentUser:
    if credentials is None:
        raise unauthorized()
    try:
        return await AuthService(session, settings).get_user_from_token(credentials.credentials)
    except InvalidTokenError as error:
        # Solo el motivo genérico; nunca el token (AUTH-04, §6 de be-003).
        logger.info("Token rechazado (%s)", error)
        raise unauthorized() from None


CurrentUserDep = Annotated[CurrentUser, Depends(get_current_user)]
