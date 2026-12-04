"""CA-8 (DB-10): repositorios sobre el esquema de la migración, en ambos motores."""

import uuid
from datetime import UTC

import pytest
from sqlalchemy import func, select
from sqlalchemy.ext.asyncio import AsyncEngine, AsyncSession

from app.db.engine import create_session_factory
from app.models import Fight, User
from app.repositories.fight_repository import FightRepository
from app.repositories.user_repository import UserRepository

pytestmark = pytest.mark.anyio


def new_user(google_sub: str = "google-sub-1") -> User:
    return User(google_sub=google_sub, email="alumno@escuela.example", name="Alumno", avatar_url=None)


def new_fight(user_id: int, fight_id: uuid.UUID | None = None) -> Fight:
    return Fight(
        id=fight_id,
        user_id=user_id,
        player_char_id=3,
        enemy_char_id=5,
        arena_id=1,
        player_won=False,
        duration_sec=120,
        hp_left=0,
    )


async def test_user_repository_roundtrip(db_engine: AsyncEngine) -> None:
    sessions = create_session_factory(db_engine)
    async with sessions() as session:
        user = await UserRepository(session).add(new_user())
        # Valores asignados por la BD, disponibles justo después del flush.
        assert user.id is not None
        assert user.created_at.tzinfo is UTC
        await session.commit()
        user_id, created_at = user.id, user.created_at

    async with sessions() as session:  # otra sesión: se lee de la BD, no de la caché
        repository = UserRepository(session)
        by_id = await repository.get_by_id(user_id)
        by_sub = await repository.get_by_google_sub("google-sub-1")
        assert by_id is not None and by_sub is not None
        assert by_id.id == by_sub.id == user_id
        assert by_id.email == "alumno@escuela.example"
        assert by_id.created_at == created_at


async def test_fight_repository_keeps_uuid(db_engine: AsyncEngine) -> None:
    fight_id = uuid.uuid4()
    sessions = create_session_factory(db_engine)
    async with sessions() as session:
        user = await UserRepository(session).add(new_user())
        fight = await FightRepository(session).add(new_fight(user.id, fight_id))
        assert fight.id == fight_id
        assert fight.created_at.tzinfo is UTC
        await session.commit()

    async with sessions() as session:
        stored = await FightRepository(session).get_by_id(fight_id)
        assert stored is not None
        assert stored.id == fight_id
        assert (stored.player_char_id, stored.hp_left, stored.player_won) == (3, 0, False)


async def test_fight_id_defaults_to_uuid4(db_session: AsyncSession) -> None:
    user = await UserRepository(db_session).add(new_user())
    fight = await FightRepository(db_session).add(new_fight(user.id))
    assert isinstance(fight.id, uuid.UUID) and fight.id.version == 4


async def test_repositories_do_not_commit(db_engine: AsyncEngine) -> None:
    sessions = create_session_factory(db_engine)
    async with sessions() as session:
        user = await UserRepository(session).add(new_user())
        await FightRepository(session).add(new_fight(user.id))
        await session.rollback()

    async with sessions() as session:
        assert await session.scalar(select(func.count()).select_from(User)) == 0
        assert await session.scalar(select(func.count()).select_from(Fight)) == 0


async def test_get_missing_returns_none(db_session: AsyncSession) -> None:
    assert await UserRepository(db_session).get_by_id(999_999) is None
    assert await UserRepository(db_session).get_by_google_sub("no-existe") is None
    assert await FightRepository(db_session).get_by_id(uuid.uuid4()) is None
