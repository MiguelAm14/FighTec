"""CA-1 a CA-8 (QUEUE-01 a QUEUE-08): publicación, respaldo, consumidor, idempotencia y RabbitMQ real.

Sin TEST_RABBITMQ_URL, el broker es `InMemoryBroker` y los mensajes se entregan a mano al
consumidor de la app. Con la variable, las pruebas [rabbitmq] usan colas con nombre único.
"""

import asyncio
import json
import shutil
import time
import uuid
from collections.abc import Iterator
from datetime import UTC, datetime
from pathlib import Path
from typing import Any

import aio_pika
import pytest
from fastapi.testclient import TestClient
from sqlalchemy import delete, func, select
from sqlalchemy.ext.asyncio import AsyncEngine

from app.core.config import get_settings
from app.core.security import create_access_token
from app.db.broker import RabbitBroker
from app.db.engine import create_engine_from_url, create_session_factory
from app.models import Fight, User
from app.repositories.fight_repository import FightRepository
from app.routers import dependencies
from app.schemas.fight import FightRecord
from app.services.auth_service import AuthService
from app.services.fight_service import FightService, handle_fight_message
from db_support import InMemoryBroker, InMemoryFightDetails, app_client, sqlite_url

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
def store() -> InMemoryFightDetails:
    return InMemoryFightDetails()


@pytest.fixture
def broker() -> InMemoryBroker:
    return InMemoryBroker(available=True)


@pytest.fixture
def api(
    tmp_path: Path, sqlite_template: Path, store: InMemoryFightDetails, broker: InMemoryBroker
) -> Iterator[TestClient]:
    path = tmp_path / "queue.db"
    shutil.copyfile(sqlite_template, path)
    with app_client(create_engine_from_url(sqlite_url(path)), fight_details=store, broker=broker) as client:
        yield client


def make_user(client: TestClient, email: str = "ana@escuela.edu.mx") -> tuple[int, dict[str, str]]:
    async def create() -> tuple[str, int]:
        async with client.app.state.session_factory() as session:  # type: ignore[attr-defined]
            token, user = await AuthService(session, get_settings()).get_or_create_test_user(email, "Ana")
            return token, user.id

    token, user_id = client.portal.call(create)
    return user_id, {"Authorization": f"Bearer {token}"}


def count_fights(client: TestClient) -> int:
    async def count() -> int:
        async with client.app.state.session_factory() as session:  # type: ignore[attr-defined]
            return await session.scalar(select(func.count()).select_from(Fight)) or 0

    return client.portal.call(count)


def record_body(user_id: int, fight_id: uuid.UUID | None = None) -> bytes:
    record = FightRecord.model_validate(
        {**FIGHT, "fightId": fight_id or uuid.uuid4(), "userId": user_id, "createdAt": datetime.now(UTC)}
    )
    return record.model_dump_json(by_alias=True).encode()


def deliver(client: TestClient, broker: InMemoryBroker, body: bytes) -> str:
    return client.portal.call(broker.deliver, body)


# --- CA-1: publicar y consumir ------------------------------------------------------------------------

def test_submit_fight_publishes_message(api: TestClient, broker: InMemoryBroker, store: InMemoryFightDetails) -> None:
    user_id, headers = make_user(api)
    response = api.post("/fights", json=FIGHT, headers=headers)

    assert response.status_code == 202
    assert response.json()["status"] == "queued"
    fight_id = response.json()["fightId"]
    [(body, message_id)] = broker.messages
    assert message_id == fight_id
    message = json.loads(body)
    assert (message["fightId"], message["userId"], message["punches"]) == (fight_id, user_id, 22)
    assert count_fights(api) == 0  # todavía en la cola

    assert deliver(api, broker, body) == "ack"
    assert [f["id"] for f in api.get("/fights/me", headers=headers).json()] == [fight_id]
    assert [doc["fightId"] for doc in store.documents] == [fight_id]


# --- CA-2: respaldo en línea ---------------------------------------------------------------------------

def test_submit_fight_falls_back_inline(api: TestClient, broker: InMemoryBroker) -> None:
    _, headers = make_user(api)
    broker.available = False
    response = api.post("/fights", json=FIGHT, headers=headers)
    assert response.status_code == 202
    assert response.json()["status"] == "processed"
    assert count_fights(api) == 1


def test_submit_fight_db_and_broker_down_returns_503(tmp_path: Path) -> None:
    engine = create_engine_from_url(sqlite_url(tmp_path / "no-existe" / "app.db"))
    with app_client(engine, broker=InMemoryBroker(available=False)) as client:
        token = create_access_token(1, get_settings())
        response = client.post("/fights", json=FIGHT, headers={"Authorization": f"Bearer {token}"})
    assert response.status_code == 503


class FakeExchange:
    def __init__(self, behavior: str) -> None:
        self.behavior = behavior

    async def publish(self, *_args: Any, **_kwargs: Any) -> None:
        if self.behavior == "error":
            raise aio_pika.exceptions.PublishError("returned", None)  # p. ej. mensaje devuelto
        if self.behavior == "hang":
            await asyncio.sleep(10)


class FakeChannel:
    is_closed = False

    def __init__(self, behavior: str) -> None:
        self.default_exchange = FakeExchange(behavior)


@pytest.mark.anyio
@pytest.mark.parametrize("behavior", ["not-connected", "error", "hang", "ok"])
async def test_rabbit_publish_reports_failures(behavior: str) -> None:
    broker = RabbitBroker("amqp://127.0.0.1:1/", publish_timeout=0.05)
    if behavior != "not-connected":
        broker._channel = FakeChannel(behavior)  # type: ignore[assignment]
    started = time.perf_counter()
    assert await broker.publish(b"{}", "id") is (behavior == "ok")
    assert time.perf_counter() - started < 1


# --- CA-3: idempotencia ----------------------------------------------------------------------------------

def test_duplicate_message_processed_once(api: TestClient, broker: InMemoryBroker, store: InMemoryFightDetails) -> None:
    user_id, _ = make_user(api)
    body = record_body(user_id)
    assert deliver(api, broker, body) == "ack"
    assert deliver(api, broker, body) == "ack"
    assert count_fights(api) == 1
    assert len(store.documents) == 1


@pytest.mark.anyio
async def test_concurrent_process_keeps_one_fight(db_engine: AsyncEngine, monkeypatch: pytest.MonkeyPatch) -> None:
    """Dos procesos con el mismo fightId: el segundo no vio la fila al buscarla y choca al insertar."""
    sessions = create_session_factory(db_engine)
    async with sessions() as session:
        session.add(User(google_sub="s1", email="a@escuela.edu.mx", name="A", avatar_url=None))
        await session.commit()
        user_id = await session.scalar(select(User.id))
    record = FightRecord.model_validate_json(record_body(user_id))
    store = InMemoryFightDetails()

    async with sessions() as session:
        assert await FightService(session, store).process(record) is True  # el primero

    real_get = FightRepository.get_by_id
    calls = {"n": 0}

    async def stale_first_lookup(self: FightRepository, fight_id: uuid.UUID) -> Fight | None:
        calls["n"] += 1
        return None if calls["n"] == 1 else await real_get(self, fight_id)

    monkeypatch.setattr(FightRepository, "get_by_id", stale_first_lookup)
    async with sessions() as session:
        assert await FightService(session, store).process(record) is True  # IntegrityError → ya existe

    async with sessions() as session:
        assert await session.scalar(select(func.count()).select_from(Fight)) == 1
    assert len(store.documents) == 1


# --- CA-4: resultados del consumidor ------------------------------------------------------------------------

def test_consumer_outcomes(
    api: TestClient, broker: InMemoryBroker, store: InMemoryFightDetails, monkeypatch: pytest.MonkeyPatch
) -> None:
    user_id, _ = make_user(api)

    assert deliver(api, broker, b"no es json") == "dead"
    assert deliver(api, broker, b'{"fightId": "x"}') == "dead"
    assert deliver(api, broker, record_body(user_id=999_999)) == "dead"  # FK: el usuario no existe

    # Mongo caído: PostgreSQL la guarda y el mensaje se reintenta; al volver Mongo, solo falta el detalle.
    body = record_body(user_id)
    store.fail = True
    assert deliver(api, broker, body) == "retry"
    assert count_fights(api) == 1 and store.documents == []
    store.fail = False
    assert deliver(api, broker, body) == "ack"
    assert count_fights(api) == 1 and len(store.documents) == 1

    async def boom(*_args: Any, **_kwargs: Any) -> bool:
        raise RuntimeError("inesperado")

    monkeypatch.setattr(FightService, "process", boom)
    assert deliver(api, broker, record_body(user_id)) == "dead"


@pytest.mark.anyio
async def test_consumer_retries_when_postgres_down(tmp_path: Path) -> None:
    engine = create_engine_from_url(sqlite_url(tmp_path / "no-existe" / "app.db"))
    try:
        outcome = await handle_fight_message(
            record_body(1), session_factory=create_session_factory(engine), details=InMemoryFightDetails()
        )
    finally:
        await engine.dispose()
    assert outcome == "retry"


# --- CA-5: usuario de POST /fights -------------------------------------------------------------------------

def test_submit_fight_queued_with_db_down(tmp_path: Path) -> None:
    engine = create_engine_from_url(sqlite_url(tmp_path / "no-existe" / "app.db"))
    broker = InMemoryBroker(available=True)
    with app_client(engine, broker=broker) as client:
        token = create_access_token(1, get_settings())
        response = client.post("/fights", json=FIGHT, headers={"Authorization": f"Bearer {token}"})
        assert client.post("/fights", json=FIGHT).status_code == 401
        assert client.post("/fights", json=FIGHT, headers={"Authorization": "Bearer x"}).status_code == 401
    assert response.status_code == 202
    assert response.json()["status"] == "queued"
    assert len(broker.messages) == 1


def test_submit_fight_queued_when_db_hangs(
    api: TestClient, broker: InMemoryBroker, monkeypatch: pytest.MonkeyPatch
) -> None:
    _, headers = make_user(api)

    async def slow_lookup(*_args: Any) -> bool:
        await asyncio.sleep(5)
        return True

    monkeypatch.setattr(dependencies, "USER_LOOKUP_TIMEOUT_SECONDS", 0.1)
    monkeypatch.setattr(AuthService, "user_exists", slow_lookup)
    started = time.perf_counter()
    response = api.post("/fights", json=FIGHT, headers=headers)
    assert time.perf_counter() - started < 2
    assert response.json()["status"] == "queued"


@pytest.mark.parametrize("available", [True, False], ids=["broker-up", "broker-down"])
def test_submit_fight_deleted_user_gets_401(api: TestClient, broker: InMemoryBroker, available: bool) -> None:
    user_id, headers = make_user(api)
    broker.available = available

    async def delete_user() -> None:
        async with api.app.state.session_factory() as session:  # type: ignore[attr-defined]
            await session.execute(delete(User).where(User.id == user_id))
            await session.commit()

    api.portal.call(delete_user)
    response = api.post("/fights", json=FIGHT, headers=headers)
    assert response.status_code == 401
    assert response.headers["www-authenticate"] == "Bearer"
    assert broker.messages == [] and count_fights(api) == 0


# --- CA-6: RabbitMQ caído ------------------------------------------------------------------------------------

def test_health_rabbitmq_down(tmp_path: Path, sqlite_template: Path, monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv("RABBITMQ_URL", "amqp://fightec:fightec@127.0.0.1:1/")
    path = tmp_path / "app.db"
    shutil.copyfile(sqlite_template, path)
    with app_client(create_engine_from_url(sqlite_url(path)), broker=None) as client:
        response = client.get("/health")
        assert response.status_code == 200
        assert response.json()["status"] == "degraded"
        assert response.json()["checks"] == {"postgres": "ok", "rabbitmq": "error"}
        # Sin cola, POST /fights procesa en línea.
        _, headers = make_user(client)
        assert client.post("/fights", json=FIGHT, headers=headers).json()["status"] == "processed"
        started = time.perf_counter()
    assert time.perf_counter() - started < 3  # se apaga sin quedarse esperando la conexión


# --- CA-7 y CA-8: RabbitMQ real -------------------------------------------------------------------------------

async def delete_queues(url: str, broker: RabbitBroker) -> None:
    connection = await aio_pika.connect(url)
    async with connection:
        channel = await connection.channel()
        for name in (broker.queue, broker.retry_queue, broker.dead_letter_queue):
            await channel.queue_delete(name)


async def queue_size(url: str, name: str) -> int:
    connection = await aio_pika.connect(url)
    async with connection:
        channel = await connection.channel()
        queue = await channel.declare_queue(name, passive=True)
        return queue.declaration_result.message_count or 0


async def wait_for(condition: Any, timeout: float = 10.0) -> None:
    deadline = time.monotonic() + timeout
    while not await condition():
        assert time.monotonic() < deadline, "tiempo agotado"
        await asyncio.sleep(0.05)


def unique_broker(url: str) -> RabbitBroker:
    return RabbitBroker(url, queue=f"test_fights_{uuid.uuid4().hex[:8]}", retry_delay_ms=300)


@pytest.mark.rabbitmq
def test_queue_end_to_end(tmp_path: Path, sqlite_template: Path, rabbitmq_url: str) -> None:
    path = tmp_path / "app.db"
    shutil.copyfile(sqlite_template, path)
    rabbit = unique_broker(rabbitmq_url)

    async def ready() -> bool:
        return rabbit.is_ready

    with app_client(create_engine_from_url(sqlite_url(path)), broker=rabbit) as client:
        try:
            client.portal.call(wait_for, ready)
            _, headers = make_user(client)
            response = client.post("/fights", json=FIGHT, headers=headers)
            assert response.json()["status"] == "queued"

            started = time.monotonic()
            while count_fights(client) == 0:
                assert time.monotonic() - started < 5, "la pelea no llegó en 5 s"
                time.sleep(0.05)
            assert api_ids(client, headers) == [response.json()["fightId"]]

            assert client.portal.call(rabbit.publish, b"no es json", "poison") is True

            async def in_dlq() -> bool:
                return await queue_size(rabbitmq_url, rabbit.dead_letter_queue) == 1

            client.portal.call(wait_for, in_dlq)
        finally:
            client.portal.call(delete_queues, rabbitmq_url, rabbit)


def api_ids(client: TestClient, headers: dict[str, str]) -> list[str]:
    return [fight["id"] for fight in client.get("/fights/me", headers=headers).json()]


@pytest.mark.rabbitmq
@pytest.mark.anyio
async def test_retry_queue_does_not_block(rabbitmq_url: str) -> None:
    """30 mensajes que fallan: llegan los 30 (no solo los 10 del prefetch) y luego todos reciben ack."""
    rabbit = unique_broker(rabbitmq_url)
    seen: set[str] = set()
    acked: set[str] = set()

    async def handler(body: bytes) -> str:
        message_id = json.loads(body)["n"]
        if len(seen) < 30:
            seen.add(message_id)
            return "retry"
        acked.add(message_id)
        return "ack"

    await rabbit.start(handler)
    try:
        async def ready() -> bool:
            return rabbit.is_ready

        await wait_for(ready)
        for n in range(30):
            assert await rabbit.publish(json.dumps({"n": str(n)}).encode(), str(n))

        async def all_acked() -> bool:
            return len(acked) == 30

        await wait_for(all_acked, timeout=20)
        assert len(seen) == 30
    finally:
        await rabbit.close()
        await delete_queues(rabbitmq_url, rabbit)


@pytest.mark.rabbitmq
@pytest.mark.anyio
async def test_publish_to_missing_queue_fails(rabbitmq_url: str) -> None:
    rabbit = unique_broker(rabbitmq_url)

    async def handler(_body: bytes) -> str:
        return "ack"

    await rabbit.start(handler)
    try:
        async def ready() -> bool:
            return rabbit.is_ready

        await wait_for(ready)
        connection = await aio_pika.connect(rabbitmq_url)
        async with connection:
            channel = await connection.channel()
            await channel.queue_delete(rabbit.queue)
        assert await rabbit.publish(b"{}", "id") is False  # el broker devuelve el mensaje
    finally:
        await rabbit.close()
        await delete_queues(rabbitmq_url, rabbit)
