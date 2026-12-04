"""GET /users/me (contrato §5.2, AUTH-05)."""

from fastapi import APIRouter

from app.routers.dependencies import UNAUTHORIZED_RESPONSE, CurrentUserDep
from app.routers.errors import DB_UNAVAILABLE_RESPONSE
from app.schemas.user import UserResponse

router = APIRouter(prefix="/users", tags=["users"])


@router.get(
    "/me",
    response_model=UserResponse,
    summary="Perfil del usuario autenticado",
    responses={**UNAUTHORIZED_RESPONSE, **DB_UNAVAILABLE_RESPONSE},
)
async def read_me(user: CurrentUserDep) -> UserResponse:
    return UserResponse.model_validate(user)
