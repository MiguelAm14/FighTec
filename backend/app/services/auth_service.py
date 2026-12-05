"""Inicio de sesión con Google y usuario actual (AUTH-01 a AUTH-04, AUTH-08).

El service define la transacción: los repositorios hacen flush y aquí se hace commit.
"""

from sqlalchemy.ext.asyncio import AsyncSession

from app.core.config import Settings
from app.core.security import InvalidTokenError, create_access_token, decode_access_token
from app.models import User
from app.repositories.user_repository import UserRepository
from app.services.google_auth import GoogleUnavailableError, GoogleVerifier

# Tipo del usuario autenticado que reciben los routers (no importan models directamente).
CurrentUser = User

# Prefijo del google_sub de los usuarios de prueba: nunca choca con un sub real de Google (numérico).
TEST_USER_SUB_PREFIX = "test:"


class AuthService:
    def __init__(self, session: AsyncSession, settings: Settings) -> None:
        self._session = session
        self._settings = settings
        self._users = UserRepository(session)

    async def login_with_google(self, id_token: str, verifier: GoogleVerifier) -> tuple[str, User]:
        """Verifica el idToken, crea o actualiza al usuario y devuelve (token, usuario)."""
        client_id = self._settings.google_client_id
        if not client_id:
            raise GoogleUnavailableError("GOOGLE_CLIENT_ID")
        identity = await verifier(id_token, client_id)

        user = await self._users.get_by_google_sub(identity.sub)
        if user is None:
            user = await self._users.add(
                User(
                    google_sub=identity.sub,
                    email=identity.email,
                    name=identity.name,
                    avatar_url=identity.picture,
                )
            )
        else:
            await self._users.update_profile(user, name=identity.name, avatar_url=identity.picture)
        await self._session.commit()
        return create_access_token(user.id, self._settings), user

    async def get_user_from_token(self, token: str) -> User:
        """Usuario del token, o InvalidTokenError si el token no sirve o el usuario ya no existe."""
        user_id = decode_access_token(token, self._settings)
        user = await self._users.get_by_id(user_id)
        if user is None:
            raise InvalidTokenError("user-not-found")
        return user

    async def user_exists(self, user_id: int) -> bool:
        """QUEUE-07: lo usa POST /fights, que ya decodificó el token por su cuenta."""
        return await self._users.get_by_id(user_id) is not None

    async def get_or_create_test_user(self, email: str, name: str) -> tuple[str, User]:
        """AUTH-08: usuario de prueba (sin Google) y un token para él."""
        google_sub = f"{TEST_USER_SUB_PREFIX}{email.strip().lower()}"
        user = await self._users.get_by_google_sub(google_sub)
        if user is None:
            user = await self._users.add(User(google_sub=google_sub, email=email, name=name, avatar_url=None))
        else:
            await self._users.update_profile(user, name=name, avatar_url=None)
        await self._session.commit()
        return create_access_token(user.id, self._settings), user
