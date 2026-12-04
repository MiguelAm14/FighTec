"""CA-1 a CA-6 (FIGHT-01 a FIGHT-06): POST /fights, GET /fights/me, GET /ranking y BD no disponible."""

import logging
import re
import shutil
import uuid
from collections.abc import Iterator
from datetime import UTC, datetime, timedelta
from pathlib import Path

import pytest
from fastapi.testclient import TestClient
from sqlalchemy import exc, func, select
from sqlalchemy.ext.asyncio import AsyncSession

from app.core.config import get_settings
from app.core.security import create_access_token
from app.db.engine import create_engine_from_url
from app.models import Fight, User
from app.repositories.fight_repository import FightRepository
from app.services.auth_service import AuthService
from app.services.fight_service import FightService
from app.services.google_auth import GoogleIdentity
from db_support import InMemoryFightDetails, app_client, sqlite_url

UTC_Z = re.compile(r"^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d+)?Z$")
INT32_MAX = 2_147_483_647
DB_DOWN = {"detail": "Base de datos no disponible"}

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


@pytest.fixture
def api(tmp_path: Path, sqlite_template: Path) -> Iterator[TestClient]:
    path = tmp_path / "fights.db"
    shutil.copyfile(sqlite_template, path)
    with app_client(create_engine_from_url(sqlite_url(path))) as client:
        yield client


def make_user(client: TestClient, email: str) -> tuple[int, dict[str, str]]:
    """Usuario de prueba (be-003) y su header Authorization. Su nombre es la parte local del correo."""

    async def create() -> tuple[str, int]:
        async with client.app.state.session_factory() as session:  # type: ignore[attr-defined]
            token, user = await AuthService(session, get_settings()).get_or_create_test_user(email, email.split("@")[0])
            return token, user.id

    token, user_id = client.portal.call(create)
    return user_id, {"Authorization": f"Bearer {token}"}


def stored_fights(client: TestClient) -> list[Fight]:
    async def query() -> list[Fight]:
        async with client.app.state.session_factory() as session:  # type: ignore[attr-defined]
            return list(await session.scalars(select(Fight)))

    return client.portal.call(query)


def new_fight(user_id: int, created_at: datetime, *, won: bool = True, fight_id: uuid.UUID | None = None) -> Fight:
    return Fight(
        id=fight_id or uuid.uuid4(),
        user_id=user_id,
        player_char_id=3,
        enemy_char_id=1,
        arena_id=1,
        player_won=won,
        duration_sec=60,
        hp_left=50 if won else 0,
        created_at=created_at,
    )


# --- CA-1: guardar la pelea ------------------------------------------------------------------------

def test_submit_fight_saves_and_returns_202(api: TestClient) -> None:
    user_id, headers = make_user(api, "ana@escuela.edu.mx")
    response = api.post("/fights", json=FIGHT, headers=headers)

    assert response.status_code == 202
    body = response.json()
    assert set(body) == {"fightId", "status"}
    assert body["status"] == "processed"
    fight_id = uuid.UUID(body["fightId"])
    assert fight_id.version == 4

    [fight] = stored_fights(api)
    assert (fight.id, fight.user_id, fight.player_char_id, fight.hp_left) == (fight_id, user_id, 3, 35)
    assert fight.created_at.tzinfo is UTC


def test_submit_fight_ignores_user_id_in_body(api: TestClient) -> None:
    ana_id, ana = make_user(api, "ana@escuela.edu.mx")
    luis_id, luis = make_user(api, "luis@escuela.edu.mx")

    assert api.post("/fights", json={**FIGHT, "userId": luis_id}, headers=ana).status_code == 202
    assert [fight.user_id for fight in stored_fights(api)] == [ana_id]
    assert api.get("/fights/me", headers=luis).json() == []


# --- CA-2: validación y token ----------------------------------------------------------------------

@pytest.mark.parametrize(
    "change",
    [
        {"hpLeft": 101},
        {"arenaId": 0},
        {"arenaId": INT32_MAX + 1},
        {"durationSec": 3601},
        {"punches": -1},
        {"blocks": 10001},
        {"playerWon": "yes"},
        {"playerWon": 1},
        {"hpLeft": "35"},
        {"arenaId": True},
        {"hpLeft": 35.5},
        {"playerWon": None},
    ],
    ids=lambda change: "-".join(f"{k}={v!r}" for k, v in change.items()),
)
def test_submit_fight_validation_and_auth(api: TestClient, change: dict) -> None:
    _, headers = make_user(api, "ana@escuela.edu.mx")
    response = api.post("/fights", json={**FIGHT, **change}, headers=headers)
    assert response.status_code == 422
    assert stored_fights(api) == []


@pytest.mark.parametrize("missing", ["playerWon", "blocks"])
def test_submit_fight_missing_field(api: TestClient, missing: str) -> None:
    _, headers = make_user(api, "ana@escuela.edu.mx")
    body = {k: v for k, v in FIGHT.items() if k != missing}
    assert api.post("/fights", json=body, headers=headers).status_code == 422
    assert stored_fights(api) == []


def test_submit_fight_without_token(api: TestClient) -> None:
    response = api.post("/fights", json=FIGHT)
    assert response.status_code == 401
    assert response.headers["www-authenticate"] == "Bearer"
    assert stored_fights(api) == []


@pytest.mark.parametrize(
    "limits",
    [
        {"playerCharId": 1, "enemyCharId": 1, "arenaId": 1, "durationSec": 0, "hpLeft": 0,
         "punches": 0, "kicks": 0, "specials": 0, "blocks": 0, "playerWon": False},
        {"playerCharId": INT32_MAX, "enemyCharId": INT32_MAX, "arenaId": INT32_MAX, "durationSec": 3600,
         "hpLeft": 100, "punches": 10000, "kicks": 10000, "specials": 10000, "blocks": 10000},
    ],
    ids=["min", "max"],
)
def test_submit_fight_accepts_limits(api: TestClient, limits: dict) -> None:
    _, headers = make_user(api, "ana@escuela.edu.mx")
    assert api.post("/fights", json={**FIGHT, **limits}, headers=headers).status_code == 202


# --- CA-3: BD no disponible --------------------------------------------------------------------------

class GoogleOk:
    async def __call__(self, token: str, client_id: str) -> GoogleIdentity:
        return GoogleIdentity(sub="1001", email="ana@escuela.edu.mx", name="Ana", picture=None)


@pytest.mark.parametrize(
    ("method", "path", "body"),
    [
        ("POST", "/fights", FIGHT),
        ("GET", "/fights/me", None),
        ("GET", "/users/me", None),
        ("GET", "/ranking", None),
        ("POST", "/auth/google", {"idToken": "token-ana"}),
    ],
    ids=["submit", "history", "users-me", "ranking", "google-login"],
)
def test_db_unavailable_returns_503(
    tmp_path: Path,
    monkeypatch: pytest.MonkeyPatch,
    caplog: pytest.LogCaptureFixture,
    method: str,
    path: str,
    body: dict | None,
) -> None:
    monkeypatch.setenv("GOOGLE_CLIENT_ID", "123-abc.apps.googleusercontent.com")
    # SQLite no puede abrir un archivo en una carpeta que no existe: OperationalError al conectar.
    engine = create_engine_from_url(sqlite_url(tmp_path / "no-existe" / "app.db"))
    caplog.set_level(logging.WARNING, logger="app")
    with app_client(engine, google_verifier=GoogleOk()) as client:
        headers = {"Authorization": f"Bearer {create_access_token(1, get_settings())}"}
        response = client.request(method, path, json=body, headers=headers)

    assert response.status_code == 503
    assert response.json() == DB_DOWN
    assert "Base de datos no disponible (OperationalError)" in caplog.text
    assert "unable to open" not in caplog.text


def test_submit_fight_save_failure_returns_503(
    api: TestClient, monkeypatch: pytest.MonkeyPatch, caplog: pytest.LogCaptureFixture
) -> None:
    _, headers = make_user(api, "ana@escuela.edu.mx")

    async def broken_add(self: FightRepository, fight: Fight) -> Fight:
        raise exc.OperationalError("INSERT INTO fights ...", {}, Exception("server closed the connection"))

    monkeypatch.setattr(FightRepository, "add", broken_add)
    caplog.set_level(logging.WARNING, logger="app")
    response = api.post("/fights", json=FIGHT, headers=headers)

    assert response.status_code == 503
    assert response.json() == DB_DOWN
    assert "OperationalError" in caplog.text and "server closed" not in caplog.text
    monkeypatch.undo()
    assert stored_fights(api) == []


# --- CA-4: historial ---------------------------------------------------------------------------------

def test_fight_history_order_and_pagination(api: TestClient) -> None:
    ana_id, ana = make_user(api, "ana@escuela.edu.mx")
    luis_id, luis = make_user(api, "luis@escuela.edu.mx")
    now = datetime.now(UTC)
    ana_fights = [new_fight(ana_id, now - timedelta(minutes=minutes)) for minutes in (3, 1, 2)]

    async def seed() -> None:
        async with api.app.state.session_factory() as session:  # type: ignore[attr-defined]
            for fight in [*ana_fights, new_fight(luis_id, now)]:
                session.add(fight)
            await session.commit()

    api.portal.call(seed)
    newest_first = [str(f.id) for f in sorted(ana_fights, key=lambda f: f.created_at, reverse=True)]

    page = api.get("/fights/me", params={"limit": 2}, headers=ana)
    assert page.status_code == 200
    assert [f["id"] for f in page.json()] == newest_first[:2]
    first = page.json()[0]
    assert set(first) == {"id", "playerCharId", "enemyCharId", "arenaId", "playerWon", "durationSec", "hpLeft", "createdAt"}
    assert UTC_Z.match(first["createdAt"])

    rest = api.get("/fights/me", params={"offset": 2}, headers=ana).json()
    assert [f["id"] for f in rest] == newest_first[2:]

    assert len(api.get("/fights/me", headers=luis).json()) == 1
    _, nadie = make_user(api, "nadie@escuela.edu.mx")
    assert api.get("/fights/me", headers=nadie).json() == []

    for params in ({"limit": 0}, {"limit": 101}, {"offset": -1}, {"offset": INT32_MAX + 1}):
        assert api.get("/fights/me", params=params, headers=ana).status_code == 422, params


@pytest.mark.anyio
async def test_history_same_date_order(db_session: AsyncSession) -> None:
    db_session.add(User(google_sub="s1", email="a@escuela.edu.mx", name="A", avatar_url=None))
    await db_session.flush()
    user_id = (await db_session.scalars(select(User.id))).one()
    same_date = datetime(2026, 12, 1, 18, 42, 10, tzinfo=UTC)
    low, high = uuid.UUID(int=1), uuid.UUID(int=2)
    for fight_id in (low, high):
        db_session.add(new_fight(user_id, same_date, fight_id=fight_id))
    await db_session.commit()

    history = await FightService(db_session, InMemoryFightDetails()).history(user_id, limit=20, offset=0)
    assert [fight.id for fight in history] == [high, low]


# --- CA-5: ranking -----------------------------------------------------------------------------------

@pytest.mark.anyio
async def test_ranking_order_and_values(db_session: AsyncSession) -> None:
    # (victorias, derrotas) por usuario; "g" no tiene peleas.
    records = {"a": (2, 1), "b": (2, 0), "c": (2, 0), "d": (0, 1), "e": (0, 3), "f": (3, 2), "g": (0, 0)}
    ids: dict[str, int] = {}
    for key in records:  # en este orden: los ids crecen de "a" a "g"
        user = User(google_sub=f"sub-{key}", email=f"{key}@escuela.edu.mx", name=key.upper(), avatar_url=None)
        db_session.add(user)
        await db_session.flush()
        ids[key] = user.id
    now = datetime.now(UTC)
    for key, (wins, losses) in records.items():
        for won in [True] * wins + [False] * losses:
            db_session.add(new_fight(ids[key], now, won=won))
    await db_session.commit()

    ranking = await FightService(db_session, InMemoryFightDetails()).ranking(limit=20)

    # wins desc → winRate desc (= menos peleas con las mismas wins) → totalFights asc → userId asc
    assert [entry.user_id for entry in ranking] == [ids[k] for k in ("f", "b", "c", "a", "d", "e")]
    assert [entry.position for entry in ranking] == [1, 2, 3, 4, 5, 6]
    by_user = {entry.user_id: entry for entry in ranking}
    a = by_user[ids["a"]]
    assert (a.name, a.wins, a.losses, a.total_fights, a.win_rate) == ("A", 2, 1, 3, 0.67)
    assert by_user[ids["f"]].win_rate == 0.6
    assert by_user[ids["e"]].win_rate == 0.0

    top = await FightService(db_session, InMemoryFightDetails()).ranking(limit=3)
    assert [entry.user_id for entry in top] == [ids[k] for k in ("f", "b", "c")]


def test_ranking_endpoint(api: TestClient) -> None:
    assert api.get("/ranking").json() == []

    ana_id, ana = make_user(api, "ana@escuela.edu.mx")
    make_user(api, "sin.peleas@escuela.edu.mx")
    api.post("/fights", json=FIGHT, headers=ana)
    api.post("/fights", json={**FIGHT, "playerWon": False, "hpLeft": 0}, headers=ana)

    response = api.get("/ranking")  # sin token
    assert response.status_code == 200
    assert response.json() == [
        {"position": 1, "userId": ana_id, "name": "ana", "avatarUrl": None,
         "wins": 1, "losses": 1, "totalFights": 2, "winRate": 0.5}
    ]
    assert "escuela.edu.mx" not in response.text and "test:" not in response.text  # ni correo ni google_sub

    for limit in (0, 101):
        assert api.get("/ranking", params={"limit": limit}).status_code == 422


# --- CA-6: Swagger -----------------------------------------------------------------------------------

def test_openapi_fights_and_ranking(api: TestClient) -> None:
    schema = api.get("/openapi.json").json()
    paths = schema["paths"]
    expected = {
        ("/fights", "post"): {"202", "401", "422", "503"},
        ("/fights/me", "get"): {"200", "401", "422", "503"},
        ("/ranking", "get"): {"200", "422", "503"},
        ("/users/me", "get"): {"200", "401", "503"},
        ("/auth/google", "post"): {"200", "401", "422", "503"},
    }
    for (path, method), codes in expected.items():
        assert set(paths[path][method]["responses"]) == codes, path

    assert paths["/fights"]["post"]["security"] == [{"HTTPBearer": []}]
    assert paths["/fights/me"]["get"]["security"] == [{"HTTPBearer": []}]
    assert "security" not in paths["/ranking"]["get"]
    assert schema["components"]["schemas"]["FightAccepted"]["properties"]["status"]["enum"] == ["queued", "processed"]
