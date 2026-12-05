"""Entorno de Alembic (DB-08).

- La URL sale de `config.attributes["database_url"]` (pruebas) o de
  `Settings.alembic_database_url`: MIGRATIONS_DATABASE_URL si está definida (la conexión directa
  de Neon, DEPLOY-07) y si no DATABASE_URL. Nunca de alembic.ini. Se pasa directo al motor: `config.set_main_option` interpreta el `%`
  de las contraseñas codificadas y su error mostraría la URL.
- Motor síncrono: no depende del event loop (psycopg síncrono funciona también en Windows).
- El logging de alembic.ini solo se aplica desde la CLI, sin desactivar los loggers existentes.
  Las pruebas pasan `configure_logger=False` y el logging de la app queda intacto.
"""

from logging.config import fileConfig

from alembic import context
from sqlalchemy import create_engine, pool
from sqlalchemy.engine import URL

from app.core.config import get_settings
from app.db.engine import to_sync_url
from app.models import Base

config = context.config

if config.config_file_name is not None and config.attributes.get("configure_logger", True):
    fileConfig(config.config_file_name, disable_existing_loggers=False)

target_metadata = Base.metadata


def _database_url() -> URL:
    return to_sync_url(config.attributes.get("database_url") or get_settings().alembic_database_url)


def run_migrations_offline() -> None:
    """Modo `--sql`: genera el SQL sin conectarse."""
    context.configure(
        url=_database_url(),
        target_metadata=target_metadata,
        literal_binds=True,
        dialect_opts={"paramstyle": "named"},
        compare_type=True,
    )
    with context.begin_transaction():
        context.run_migrations()


def run_migrations_online() -> None:
    url = _database_url()
    connect_args = {"connect_timeout": 10} if url.get_backend_name() == "postgresql" else {}
    engine = create_engine(
        url, poolclass=pool.NullPool, hide_parameters=True, connect_args=connect_args
    )
    try:
        with engine.connect() as connection:
            context.configure(
                connection=connection,
                target_metadata=target_metadata,
                compare_type=True,
                # SQLite no soporta la mayoría de los ALTER: Alembic recrea la tabla.
                render_as_batch=connection.dialect.name == "sqlite",
            )
            with context.begin_transaction():
                context.run_migrations()
    finally:
        engine.dispose()


if context.is_offline_mode():
    run_migrations_offline()
else:
    run_migrations_online()
