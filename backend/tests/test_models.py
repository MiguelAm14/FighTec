"""CA-5, CA-6 y CA-13 (DB-05 a DB-07, DB-14): modelos, integridad y errores sin datos personales."""

import uuid
from datetime import UTC, datetime, timedelta, timezone
from typing import Any

import pytest
from sqlalchemy import Boolean, CheckConstraint, ForeignKeyConstraint, Integer, String, Uuid, func, select
from sqlalchemy.dialects import postgresql, sqlite
from sqlalchemy.exc import IntegrityError
from sqlalchemy.ext.asyncio import AsyncSession

from app.models import Base, Fight, User, UTCDateTime

PRIVATE_EMAIL = "alumno.privado@escuela.example"


def make_user(**overrides: Any) -> User:
    values: dict[str, Any] = {
        "google_sub": "google-sub-1",
        "email": PRIVATE_EMAIL,
        "name": "Alumno de prueba",
        "avatar_url": None,
    }
    return User(**{**values, **overrides})


def make_fight(**overrides: Any) -> Fight:
    values: dict[str, Any] = {
        "player_char_id": 1,
        "enemy_char_id": 2,
        "arena_id": 1,
        "player_won": True,
        "duration_sec": 95,
        "hp_left": 40,
    }
    return Fight(**{**values, **overrides})

# --- CA-5: metadatos según be-002 §4 ----------------------------------------------------------

EXPECTED_COLUMNS = {
    "users": {
        "id": (Integer, False),
        "google_sub": ((String, 255), False),
        "email": ((String, 320), False),
        "name": ((String, 255), False),
        "avatar_url": ((String, 2048), True),
        "created_at": (UTCDateTime, False),
    },
    "fights": {
        "id": (Uuid, False),
        "user_id": (Integer, False),
        "player_char_id": (Integer, False),
        "enemy_char_id": (Integer, False),
        "arena_id": (Integer, False),
        "player_won": (Boolean, False),
        "duration_sec": (Integer, False),
        "hp_left": (Integer, False),
        "created_at": (UTCDateTime, False),
    },
}


def test_metadata_matches_spec() -> None:
    tables = Base.metadata.tables
    assert set(tables) == {"users", "fights"}

    for table_name, columns in EXPECTED_COLUMNS.items():
        table = tables[table_name]
        assert set(table.columns.keys()) == set(columns), table_name
        for column_name, (expected_type, nullable) in columns.items():
            column = table.columns[column_name]
            if isinstance(expected_type, tuple):
                expected_type, length = expected_type
                assert column.type.length == length, column_name
            assert isinstance(column.type, expected_type), column_name
            assert column.nullable is nullable, column_name

    users, fights = tables["users"], tables["fights"]
    assert users.primary_key.name == "pk_users"
    assert fights.primary_key.name == "pk_fights"
    assert {c.name for c in users.constraints if c.__class__.__name__ == "UniqueConstraint"} == {
        "uq_users_google_sub"
    }
    assert users.c.created_at.server_default is not None
    assert fights.c.created_at.server_default is not None

    (fk,) = [c for c in fights.constraints if isinstance(c, ForeignKeyConstraint)]
    assert fk.name == "fk_fights_user_id_users"
    assert fk.ondelete == "CASCADE"
    assert [e.target_fullname for e in fk.elements] == ["users.id"]

    checks = {c.name: str(c.sqltext) for c in fights.constraints if isinstance(c, CheckConstraint)}
    assert checks == {
        "ck_fights_player_char_id_min": "player_char_id >= 1",
        "ck_fights_enemy_char_id_min": "enemy_char_id >= 1",
        "ck_fights_arena_id_min": "arena_id >= 1",
        "ck_fights_duration_sec_range": "duration_sec BETWEEN 0 AND 3600",
        "ck_fights_hp_left_range": "hp_left BETWEEN 0 AND 100",
    }

    (index,) = fights.indexes
    assert index.name == "ix_fights_user_id_created_at"
    assert [c.name for c in index.columns] == ["user_id", "created_at"]
    assert not users.indexes  # google_sub ya queda indexado por su restricción única


def test_utc_datetime_is_timestamptz_in_postgres() -> None:
    compiled = UTCDateTime().compile(dialect=postgresql.dialect())
    assert compiled == "TIMESTAMP WITH TIME ZONE"


def test_utc_datetime_converts_to_utc() -> None:
    utc_type = UTCDateTime()
    mexico = timezone(timedelta(hours=-6))
    written = utc_type.process_bind_param(datetime(2026, 12, 3, 10, 0, tzinfo=mexico), sqlite.dialect())
    assert written == datetime(2026, 12, 3, 16, 0, tzinfo=UTC)
    assert written is not None and written.tzinfo is UTC


def test_utc_datetime_rejects_naive() -> None:
    with pytest.raises(ValueError):
        UTCDateTime().process_bind_param(datetime(2026, 12, 3, 10, 0), sqlite.dialect())


def test_utc_datetime_reads_naive_as_utc() -> None:
    read = UTCDateTime().process_result_value(datetime(2026, 12, 3, 10, 0), sqlite.dialect())
    assert read == datetime(2026, 12, 3, 10, 0, tzinfo=UTC)
    assert read is not None and read.tzinfo is UTC


@pytest.mark.anyio
async def test_created_at_is_utc(db_session: AsyncSession) -> None:
    user = make_user()
    db_session.add(user)
    await db_session.flush()
    db_session.add(make_fight(user_id=user.id))
    await db_session.commit()
    db_session.expunge_all()

    stored = (await db_session.execute(select(User))).scalar_one()
    fight = (await db_session.execute(select(Fight))).scalar_one()
    for created_at in (stored.created_at, fight.created_at):
        assert created_at.tzinfo is UTC
        assert abs(datetime.now(UTC) - created_at) < timedelta(minutes=5)


# --- CA-6: integridad en la BD, sobre el esquema de la migración --------------------------------

FIGHT_VIOLATIONS = {
    "player_char_id-0": {"player_char_id": 0},
    "enemy_char_id-0": {"enemy_char_id": 0},
    "arena_id-0": {"arena_id": 0},
    "duration-negative": {"duration_sec": -1},
    "duration-over-3600": {"duration_sec": 3601},
    "hp-negative": {"hp_left": -1},
    "hp-over-100": {"hp_left": 101},
    "player_won-null": {"player_won": None},
    "unknown-user": {"user_id": 999_999},
}


@pytest.mark.anyio
@pytest.mark.parametrize("overrides", FIGHT_VIOLATIONS.values(), ids=FIGHT_VIOLATIONS.keys())
async def test_fight_integrity_violations(db_session: AsyncSession, overrides: dict[str, Any]) -> None:
    user = make_user()
    db_session.add(user)
    await db_session.flush()
    db_session.add(make_fight(**{"user_id": user.id, **overrides}))
    with pytest.raises(IntegrityError):
        await db_session.flush()


@pytest.mark.anyio
@pytest.mark.parametrize("field", ["google_sub", "email", "name"])
async def test_user_required_fields(db_session: AsyncSession, field: str) -> None:
    db_session.add(make_user(**{field: None}))
    with pytest.raises(IntegrityError):
        await db_session.flush()


@pytest.mark.anyio
async def test_fight_limits_are_accepted(db_session: AsyncSession) -> None:
    user = make_user()
    db_session.add(user)
    await db_session.flush()
    db_session.add_all([
        make_fight(user_id=user.id, duration_sec=0, hp_left=0),
        make_fight(user_id=user.id, duration_sec=3600, hp_left=100),
    ])
    await db_session.flush()


@pytest.mark.anyio
async def test_duplicate_google_sub_rejected(db_session: AsyncSession) -> None:
    db_session.add(make_user())
    await db_session.flush()
    db_session.add(make_user(email="otro@escuela.example"))
    with pytest.raises(IntegrityError):
        await db_session.flush()


@pytest.mark.anyio
async def test_delete_user_cascades_fights(db_session: AsyncSession) -> None:
    user = make_user()
    db_session.add(user)
    await db_session.flush()
    db_session.add_all([make_fight(user_id=user.id, id=uuid.uuid4()) for _ in range(3)])
    await db_session.commit()

    await db_session.delete(user)
    await db_session.commit()
    assert await db_session.scalar(select(func.count()).select_from(Fight)) == 0


# --- CA-13: los errores de BD no muestran datos personales ---------------------------------------

@pytest.mark.anyio
async def test_integrity_error_hides_email(db_session: AsyncSession) -> None:
    db_session.add(make_user())
    await db_session.flush()
    db_session.add(make_user())  # mismo google_sub y mismo correo
    with pytest.raises(IntegrityError) as error:
        await db_session.flush()
    assert PRIVATE_EMAIL not in str(error.value)
    assert PRIVATE_EMAIL not in repr(error.value)
