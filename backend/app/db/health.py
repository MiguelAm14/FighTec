"""Check de salud de PostgreSQL (DB-11).

Cumple el contrato de SETUP-10: async, no bloqueante, termina sin valor si la BD
responde y lanza una excepción si no. No suprime CancelledError, así que el
timeout de HealthService lo interrumpe aunque la BD no conteste.
"""

from collections.abc import Awaitable, Callable

from sqlalchemy import text
from sqlalchemy.ext.asyncio import AsyncEngine


def make_postgres_check(engine: AsyncEngine) -> Callable[[], Awaitable[None]]:
    async def check_postgres() -> None:
        async with engine.connect() as connection:
            await connection.execute(text("SELECT 1"))

    return check_postgres
