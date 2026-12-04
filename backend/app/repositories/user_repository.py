"""Acceso a la tabla `users` (DB-10).

Nunca hace commit: la transacción la define quien llama (services, desde be-003).
`flush` envía el INSERT para obtener el id y los valores de la BD, o hacer aparecer
los errores de integridad en este punto.
"""

from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession

from app.models import User


class UserRepository:
    def __init__(self, session: AsyncSession) -> None:
        self._session = session

    async def add(self, user: User) -> User:
        self._session.add(user)
        await self._session.flush()
        return user

    async def get_by_id(self, user_id: int) -> User | None:
        return await self._session.get(User, user_id)

    async def get_by_google_sub(self, google_sub: str) -> User | None:
        result = await self._session.execute(select(User).where(User.google_sub == google_sub))
        return result.scalar_one_or_none()

    async def update_profile(self, user: User, *, name: str, avatar_url: str | None) -> User:
        """be-003: datos que pueden cambiar en Google entre un login y otro."""
        user.name = name
        user.avatar_url = avatar_url
        await self._session.flush()
        return user
