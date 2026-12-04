"""CA-7 (DB-08, DB-09): migraciones de Alembic y ausencia de diferencias con los modelos."""

import logging
from collections.abc import Iterator
from pathlib import Path

import pytest
from alembic import command
from alembic.autogenerate import compare_metadata
from alembic.runtime.migration import MigrationContext
from sqlalchemy import inspect

from app.core.logging import APP_LOGGER, configure_logging
from app.models import Base
from db_support import DB_BACKENDS, alembic_config, sqlite_url, sync_engine


@pytest.fixture(params=DB_BACKENDS)
def empty_db_url(request: pytest.FixtureRequest, tmp_path: Path) -> Iterator[str]:
    """BD vacía. En PostgreSQL, la deja de nuevo en `head` al terminar."""
    if request.param == "sqlite":
        yield sqlite_url(tmp_path / "migrations.db")
        return
    url = request.getfixturevalue("postgres_url")
    config = alembic_config(url)
    command.downgrade(config, "base")
    try:
        yield url
    finally:
        command.upgrade(config, "head")


def _tables(url: str) -> set[str]:
    engine = sync_engine(url)
    try:
        with engine.connect() as connection:
            return set(inspect(connection).get_table_names())
    finally:
        engine.dispose()


def test_upgrade_downgrade_and_no_drift(empty_db_url: str) -> None:
    config = alembic_config(empty_db_url)
    assert _tables(empty_db_url) <= {"alembic_version"}

    command.upgrade(config, "head")
    assert _tables(empty_db_url) == {"users", "fights", "alembic_version"}

    engine = sync_engine(empty_db_url)
    try:
        with engine.connect() as connection:
            context = MigrationContext.configure(connection, opts={"compare_type": True})
            diff = compare_metadata(context, Base.metadata)
    finally:
        engine.dispose()
    assert diff == [], f"la migración y los modelos difieren: {diff}"

    command.downgrade(config, "base")
    assert _tables(empty_db_url) == {"alembic_version"}


def test_migration_keeps_app_logging(tmp_path: Path) -> None:
    app_logger = configure_logging("DEBUG")
    root = logging.getLogger()
    before = (app_logger.level, list(app_logger.handlers), root.level, list(root.handlers))

    command.upgrade(alembic_config(sqlite_url(tmp_path / "logging.db")), "head")

    assert not app_logger.disabled
    assert logging.getLogger(f"{APP_LOGGER}.services.health_service").disabled is False
    assert (app_logger.level, list(app_logger.handlers), root.level, list(root.handlers)) == before
