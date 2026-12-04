"""CA-1 a CA-6 (NOSQL-01 a NOSQL-07): detalle en MongoDB, GET /users/me/stats y check `mongo`.

Las pruebas con `details_store` corren con el almacén en memoria y, si TEST_MONGODB_URI está
definida, también con MongoDB real: así se comprueba que ambos dan el mismo resultado.
"""

import gc
import logging
import shutil
import socket
import uuid
import warnings
from collections.abc import Iterator
from datetime import UTC, datetime
from pathlib import Path
from typing import Any

import pytest
from fastapi.testclient import TestClient

from app.core.config import get_settings
from app.db.engine import create_engine_from_url
from app.db.mongo import create_mongo_client
from app.repositories.fight_details_repository import (
    COLLECTION,
    EMPTY_STATS,
    FightDetailsUnavailableError,
    MongoFightDetailsRepository,
    StatsRow,
)
from app.services.auth_service import AuthService
from db_support import TEST_MONGODB_DB, InMemoryFightDetails, app_client, sqlite_url

FIGHT = {
    "playerCharId": 3,
    "enemyCharId": 1,
    "arenaId": 1,
    "playerWon": True,
    "durationSec": 74,
    "hpLeft": 35,
    "punches": 22,
    "kicks": 9,
    "specials": 1,
    "blocks": 4,
}
DOCUMENT_FIELDS = {
    "fightId", "userId", "playerCharId", "enemyCharId", "arenaId", "playerWon",
    "durationSec", "hpLeft", "punches", "kicks", "specials", "blocks", "createdAt",
}


@pytest.fixture
def store() -> InMemoryFightDetails:
    return InMemoryFightDetails()


@pytest.fixture
def api(tmp_path: Path, sqlite_template: Path, store: InMemoryFightDetails) -> Iterator[TestClient]:
    path = tmp_path / "stats.db"
    shutil.copyfile(sqlite_template, path)
    with app_client(create_engine_from_url(sqlite_url(path)), fight_details=store) as client:
        yield client


def make_user(client: TestClient, email: str) -> tuple[int, dict[str, str]]:
    async def create() -> tuple[str, int]:
        async with client.app.state.session_factory() as session:  # type: ignore[attr-defined]
            token, user = await AuthService(session, get_settings()).get_or_create_test_user(email, "Alumno")
            return token, user.id

    token, user_id = client.portal.call(create)
    return user_id, {"Authorization": f"Bearer {token}"}


@pytest.fixture
def mongo_down() -> Iterator[str]:
    """URI de MongoDB en un puerto cerrado.

    En Windows, un puerto cerrado tarda ~2 s en rechazar la conexión. Si el cliente se cierra
    antes, cancela la conexión en curso, y PyMongo 4.20.2 no cierra el socket ante
    CancelledError (solo ante OSError y TimeoutError). El socket vive mientras la prueba tenga
    referencias al cliente; al terminar, se recolecta aquí ignorando solo esa ResourceWarning.
    """
    yield f"mongodb://127.0.0.1:{closed_port()}/"
    with warnings.catch_warnings():
        warnings.simplefilter("ignore", ResourceWarning)
        gc.collect()


def closed_port() -> int:
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        return sock.getsockname()[1]


def document(user_id: int, char_id: int, won: bool, **counters: int) -> dict[str, Any]:
    return {
        "fightId": str(uuid.uuid4()),
        "userId": user_id,
        "playerCharId": char_id,
        "enemyCharId": 1,
        "arenaId": 1,
        "playerWon": won,
        "durationSec": counters.pop("durationSec", 60),
        "hpLeft": 50 if won else 0,
        "punches": 0,
        "kicks": 0,
        "specials": 0,
        "blocks": 0,
        **counters,
        "createdAt": datetime.now(UTC),
    }


# --- CA-1: el detalle llega a fight_details ----------------------------------------------------------

def test_submit_fight_writes_details(api: TestClient, store: InMemoryFightDetails) -> None:
    user_id, headers = make_user(api, "ana@escuela.edu.mx")
    response = api.post("/fights", json=FIGHT, headers=headers)
    assert response.status_code == 202

    [doc] = store.documents
    assert set(doc) == DOCUMENT_FIELDS
    assert doc["fightId"] == response.json()["fightId"]  # texto, igual al de la respuesta
    assert doc["userId"] == user_id
    assert {k: doc[k] for k in FIGHT} == FIGHT
    assert isinstance(doc["createdAt"], datetime) and doc["createdAt"].tzinfo is UTC


@pytest.mark.anyio
async def test_insert_twice_keeps_one_document(details_store: Any) -> None:
    doc = document(1, 3, True, punches=5)
    await details_store.insert(doc)
    await details_store.insert(doc)  # p. ej. un mensaje repetido de la cola (be-006)
    stats = await details_store.user_stats(1)
    assert (stats.total_fights, stats.punches) == (1, 5)


# --- CA-2: MongoDB falla al escribir ------------------------------------------------------------------

def test_submit_fight_when_mongo_fails(
    api: TestClient, store: InMemoryFightDetails, caplog: pytest.LogCaptureFixture
) -> None:
    _, headers = make_user(api, "ana@escuela.edu.mx")
    store.fail = True
    caplog.set_level(logging.WARNING, logger="app")

    response = api.post("/fights", json=FIGHT, headers=headers)

    assert response.status_code == 202
    assert len(api.get("/fights/me", headers=headers).json()) == 1  # está en PostgreSQL
    fight_id = response.json()["fightId"]
    assert f"Detalle de la pelea {fight_id} no guardado en MongoDB (ServerSelectionTimeoutError)" in caplog.text


@pytest.mark.anyio
async def test_repository_reports_only_error_type(mongo_down: str) -> None:
    """Con MongoDB inalcanzable, el repositorio real lanza su error, sin host ni puerto."""
    client = create_mongo_client(mongo_down, server_selection_timeout_ms=200)
    repository = MongoFightDetailsRepository(client[TEST_MONGODB_DB])
    try:
        for operation in (repository.insert(document(1, 3, True)), repository.user_stats(1)):
            with pytest.raises(FightDetailsUnavailableError) as error:
                await operation
            assert str(error.value) == "ServerSelectionTimeoutError"
    finally:
        await client.close()


# --- CA-3: estadísticas ---------------------------------------------------------------------------------

@pytest.mark.anyio
async def test_user_stats_values(details_store: Any) -> None:
    # Usuario 1: personajes 3 y 1 con 2 usos cada uno (empate → el 1) y el 5 con uno.
    for doc in [
        document(1, 3, True, punches=10, kicks=2, specials=1, blocks=4, durationSec=70),
        document(1, 3, False, punches=20, kicks=4, specials=0, blocks=1, durationSec=80),
        document(1, 1, True, punches=5, kicks=1, specials=2, blocks=0, durationSec=60),
        document(1, 1, False, punches=0, kicks=0, specials=0, blocks=0, durationSec=30),
        document(1, 5, True, punches=1, kicks=1, specials=1, blocks=1, durationSec=91),
        document(2, 4, True, punches=99, kicks=99, specials=99, blocks=99),  # otro usuario
    ]:
        await details_store.insert(doc)

    assert await details_store.user_stats(1) == StatsRow(
        total_fights=5, wins=3, punches=36, kicks=8, specials=4, blocks=6, duration_sec=331, favorite_character_id=1
    )
    assert (await details_store.user_stats(2)).favorite_character_id == 4
    assert await details_store.user_stats(3) == EMPTY_STATS


def test_stats_endpoint(api: TestClient) -> None:
    _, ana = make_user(api, "ana@escuela.edu.mx")
    for change in (
        {"punches": 10, "kicks": 3, "specials": 1, "blocks": 2, "durationSec": 60},
        {"punches": 20, "kicks": 3, "specials": 1, "blocks": 0, "durationSec": 75, "playerWon": False, "hpLeft": 0},
        {"punches": 5, "kicks": 2, "specials": 2, "blocks": 1, "durationSec": 90, "playerCharId": 2},
    ):
        assert api.post("/fights", json={**FIGHT, **change}, headers=ana).status_code == 202

    response = api.get("/users/me/stats", headers=ana)
    assert response.status_code == 200
    assert response.json() == {
        "totalFights": 3,
        "wins": 2,
        "losses": 1,
        "winRate": 0.67,
        "totals": {"punches": 35, "kicks": 8, "specials": 4, "blocks": 3},
        "averages": {"punches": 11.67, "kicks": 2.67, "specials": 1.33, "blocks": 1.0, "durationSec": 75.0},
        "favoriteCharacterId": 3,
    }

    _, nadie = make_user(api, "nadie@escuela.edu.mx")
    assert api.get("/users/me/stats", headers=nadie).json() == {
        "totalFights": 0,
        "wins": 0,
        "losses": 0,
        "winRate": 0.0,
        "totals": {"punches": 0, "kicks": 0, "specials": 0, "blocks": 0},
        "averages": {"punches": 0.0, "kicks": 0.0, "specials": 0.0, "blocks": 0.0, "durationSec": 0.0},
        "favoriteCharacterId": None,
    }


# --- CA-4: MongoDB no responde --------------------------------------------------------------------------

def test_stats_mongo_unavailable_returns_503(
    api: TestClient, store: InMemoryFightDetails, caplog: pytest.LogCaptureFixture
) -> None:
    _, headers = make_user(api, "ana@escuela.edu.mx")
    store.fail = True
    caplog.set_level(logging.WARNING, logger="app")

    response = api.get("/users/me/stats", headers=headers)
    assert response.status_code == 503
    assert response.json() == {"detail": "Estadísticas no disponibles"}
    assert "Estadísticas no disponibles (ServerSelectionTimeoutError)" in caplog.text

    assert api.get("/users/me/stats").status_code == 401


# --- CA-5: arranque y /health con el cliente real ----------------------------------------------------------

def test_health_mongo_down(
    tmp_path: Path, sqlite_template: Path, monkeypatch: pytest.MonkeyPatch, mongo_down: str
) -> None:
    """La app arranca con MongoDB caído y /health queda "degraded" (tarda el timeout del check, 2 s)."""
    monkeypatch.setenv("MONGODB_URI", mongo_down)
    path = tmp_path / "app.db"
    shutil.copyfile(sqlite_template, path)
    with app_client(create_engine_from_url(sqlite_url(path)), fight_details=None) as client:
        response = client.get("/health")
    assert response.status_code == 200
    assert response.json()["status"] == "degraded"
    assert response.json()["checks"] == {"postgres": "ok", "mongo": "error"}


@pytest.mark.mongo
def test_app_with_real_mongo(
    tmp_path: Path, sqlite_template: Path, monkeypatch: pytest.MonkeyPatch, mongo_uri: str
) -> None:
    """De punta a punta con MongoDB real: /health, POST /fights y GET /users/me/stats."""
    monkeypatch.setenv("MONGODB_URI", mongo_uri)
    monkeypatch.setenv("MONGODB_DB", TEST_MONGODB_DB)
    path = tmp_path / "app.db"
    shutil.copyfile(sqlite_template, path)
    with app_client(create_engine_from_url(sqlite_url(path)), fight_details=None) as client:
        repository = client.app.state.fight_details  # type: ignore[attr-defined]
        collection = repository._collection
        try:
            client.portal.call(collection.drop)
            assert client.get("/health").json() == {
                "status": "ok", "version": client.app.version, "checks": {"postgres": "ok", "mongo": "ok"}  # type: ignore[attr-defined]
            }
            _, headers = make_user(client, "ana@escuela.edu.mx")
            fight_id = client.post("/fights", json=FIGHT, headers=headers).json()["fightId"]

            stored = client.portal.call(collection.find_one, {"fightId": fight_id})
            assert stored is not None and set(stored) - {"_id"} == DOCUMENT_FIELDS
            assert client.get("/users/me/stats", headers=headers).json()["totals"]["punches"] == 22
            index_keys = client.portal.call(collection.index_information)
            assert index_keys["fightId_1"]["unique"] is True and "userId_1" in index_keys
        finally:
            client.portal.call(client.app.state.fight_details._collection.database.drop_collection, COLLECTION)  # type: ignore[attr-defined]


# --- CA-6: Swagger ------------------------------------------------------------------------------------------

def test_openapi_stats(api: TestClient) -> None:
    schema = api.get("/openapi.json").json()
    stats = schema["paths"]["/users/me/stats"]["get"]
    assert stats["security"] == [{"HTTPBearer": []}]
    assert set(stats["responses"]) == {"200", "401", "503"}
    assert "UserStats" in schema["components"]["schemas"]
