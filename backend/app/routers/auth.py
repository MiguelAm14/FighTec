"""POST /auth/google (contrato §5.1, AUTH-01, AUTH-02)."""

import logging
from typing import Annotated

from fastapi import APIRouter, Depends, HTTPException, Request, status

from app.routers.dependencies import SessionDep, SettingsDep
from app.routers.errors import DB_UNAVAILABLE_DETAIL
from app.schemas.auth import AuthResponse, GoogleLoginRequest
from app.schemas.base import ErrorResponse
from app.schemas.user import UserResponse
from app.services.auth_service import AuthService
from app.services.google_auth import GoogleTokenError, GoogleUnavailableError, GoogleVerifier

logger = logging.getLogger(__name__)

router = APIRouter(prefix="/auth", tags=["auth"])

INVALID_ID_TOKEN_DETAIL = "idToken de Google inválido"
GOOGLE_UNAVAILABLE_DETAIL = "El inicio de sesión con Google no está disponible"


def get_google_verifier(request: Request) -> GoogleVerifier:
    return request.app.state.google_verifier


@router.post(
    "/google",
    response_model=AuthResponse,
    summary="Iniciar sesión con Google",
    description=(
        "Intercambia el **idToken de Google** (obtenido en la app con el Web Client ID) por el token "
        "del backend. Crea al usuario la primera vez; después actualiza su nombre y foto.\n\n"
        "El token se usa en el header `Authorization: Bearer <token>` (botón **Authorize**) y expira a los 7 días."
    ),
    responses={
        status.HTTP_401_UNAUTHORIZED: {
            "model": ErrorResponse,
            "description": "El idToken no es válido, expiró o el correo no está verificado.",
            "content": {"application/json": {"example": {"detail": INVALID_ID_TOKEN_DETAIL}}},
        },
        status.HTTP_503_SERVICE_UNAVAILABLE: {
            "model": ErrorResponse,
            "description": (
                "Google no responde, el servidor no tiene configurado `GOOGLE_CLIENT_ID` "
                "o la base de datos no está disponible."
            ),
            "content": {
                "application/json": {
                    "examples": {
                        "google": {"summary": "Google no disponible", "value": {"detail": GOOGLE_UNAVAILABLE_DETAIL}},
                        "database": {"summary": "BD no disponible", "value": {"detail": DB_UNAVAILABLE_DETAIL}},
                    }
                }
            },
        },
    },
)
async def login_with_google(
    body: GoogleLoginRequest,
    session: SessionDep,
    settings: SettingsDep,
    verifier: Annotated[GoogleVerifier, Depends(get_google_verifier)],
) -> AuthResponse:
    try:
        token, user = await AuthService(session, settings).login_with_google(body.id_token, verifier)
    except GoogleTokenError as error:
        logger.info("idToken de Google rechazado (%s)", error)
        raise HTTPException(status.HTTP_401_UNAUTHORIZED, detail=INVALID_ID_TOKEN_DETAIL) from None
    except GoogleUnavailableError as error:
        logger.warning("Login con Google no disponible (%s)", error)
        raise HTTPException(status.HTTP_503_SERVICE_UNAVAILABLE, detail=GOOGLE_UNAVAILABLE_DETAIL) from None
    return AuthResponse(token=token, user=UserResponse.model_validate(user))
