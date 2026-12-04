"""Cliente de MongoDB y su check de salud (NOSQL-01, NOSQL-06).

Crear el cliente no abre conexiones: la app arranca aunque MongoDB no responda.
El check cumple el contrato de SETUP-10 (async, lanza si la dependencia no responde).
"""

from collections.abc import Awaitable, Callable
from typing import Any

from pymongo import AsyncMongoClient

SERVER_SELECTION_TIMEOUT_MS = 3000


def create_mongo_client(
    uri: str, *, server_selection_timeout_ms: int = SERVER_SELECTION_TIMEOUT_MS
) -> AsyncMongoClient[dict[str, Any]]:
    return AsyncMongoClient(
        uri,
        serverSelectionTimeoutMS=server_selection_timeout_ms,
        appname="fightec-api",
        tz_aware=True,  # las fechas se leen con zona UTC, como en PostgreSQL
    )


def make_mongo_check(client: AsyncMongoClient[dict[str, Any]]) -> Callable[[], Awaitable[None]]:
    async def check_mongo() -> None:
        await client.admin.command("ping")

    return check_mongo
