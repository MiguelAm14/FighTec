"""GET /users/me (contrato §5.2, AUTH-05)."""

from fastapi import APIRouter, status

from app.routers.dependencies import INVALID_TOKEN_DETAIL, CurrentUserDep
from app.schemas.base import ErrorResponse
from app.schemas.user import UserResponse

router = APIRouter(prefix="/users", tags=["users"])

UNAUTHORIZED_RESPONSE = {
    status.HTTP_401_UNAUTHORIZED: {
        "model": ErrorResponse,
        "description": "Falta el token, es inválido o expiró.",
        "content": {"application/json": {"example": {"detail": INVALID_TOKEN_DETAIL}}},
    }
}


@router.get(
    "/me",
    response_model=UserResponse,
    summary="Perfil del usuario autenticado",
    responses=UNAUTHORIZED_RESPONSE,
)
async def read_me(user: CurrentUserDep) -> UserResponse:
    return UserResponse.model_validate(user)
