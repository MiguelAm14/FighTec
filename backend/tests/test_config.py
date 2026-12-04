"""CA-2, CA-3, CA-4 (SETUP-02, SETUP-03, SETUP-04, SETUP-14): configuración."""

import asyncio
import logging
from pathlib import Path

import pytest
from pydantic import ValidationError

from app.core import config
from app.core.config import MissingSettingsError, Settings, get_settings
from app.core.logging import APP_LOGGER, configure_logging

CLOUD_URLS = {
    # sslmode=require: DB-03 exige TLS en producción.
    "DATABASE_URL": "postgresql+psycopg://user:pw@db.example.com/fightec?sslmode=require",
    "MONGODB_URI": "mongodb+srv://user:pw@cluster.example.com/",
    "RABBITMQ_URL": "amqps://user:pw@mq.example.com/vhost",
}


def _write_env(path: Path, **values: str) -> Path:
    path.write_text("".join(f"{key}={value}\n" for key, value in values.items()), encoding="utf-8")
    return path


# --- CA-2: prioridad y ubicación de .env --------------------------------------------

def test_env_var_overrides_env_file(tmp_path: Path, monkeypatch: pytest.MonkeyPatch) -> None:
    env_file = _write_env(tmp_path / ".env", DATABASE_URL="postgresql+psycopg://from-file/db")
    monkeypatch.setenv("DATABASE_URL", "postgresql+psycopg://from-env/db")
    assert Settings(_env_file=env_file).database_url == "postgresql+psycopg://from-env/db"


def test_env_file_used_when_no_env_var(tmp_path: Path) -> None:
    env_file = _write_env(tmp_path / ".env", DATABASE_URL="postgresql+psycopg://from-file/db")
    assert Settings(_env_file=env_file).database_url == "postgresql+psycopg://from-file/db"


def test_env_file_path_is_absolute_inside_backend() -> None:
    # Se lee backend/.env sin importar la carpeta desde donde se arranque el servidor.
    assert config.ENV_FILE.is_absolute()
    assert config.ENV_FILE.parent == config.BACKEND_DIR
    assert (config.BACKEND_DIR / "app" / "core" / "config.py").is_file()


def test_empty_values_are_ignored(tmp_path: Path) -> None:
    env_file = _write_env(tmp_path / ".env", JWT_SECRET="", GOOGLE_CLIENT_ID="", LOG_LEVEL="")
    settings = Settings(_env_file=env_file)
    assert settings.jwt_secret is None
    assert settings.google_client_id is None
    assert settings.log_level == "INFO"


# --- CA-3: validación de producción ---------------------------------------------------

def test_production_requires_connection_urls(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv("ENVIRONMENT", "production")
    with pytest.raises(MissingSettingsError) as error:
        Settings()
    for name in CLOUD_URLS:
        assert name in str(error.value)


def test_production_error_has_no_values(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv("ENVIRONMENT", "production")
    monkeypatch.setenv("DATABASE_URL", "postgresql+psycopg://user:supersecret-db@host/db")
    monkeypatch.setenv("JWT_SECRET", "supersecret-jwt")
    with pytest.raises(MissingSettingsError) as error:
        Settings()
    message = str(error.value)
    assert "MONGODB_URI" in message and "RABBITMQ_URL" in message
    assert "DATABASE_URL" not in message  # sí estaba definida
    assert "supersecret" not in message
    assert "127.0.0.1" not in message


def test_production_from_env_file_counts_as_defined(tmp_path: Path, monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv("ENVIRONMENT", "production")
    env_file = _write_env(tmp_path / ".env", **CLOUD_URLS)
    assert Settings(_env_file=env_file).database_url == CLOUD_URLS["DATABASE_URL"]


def test_production_loads_when_urls_defined(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv("ENVIRONMENT", "Production")  # se normaliza
    for name, value in CLOUD_URLS.items():
        monkeypatch.setenv(name, value)
    settings = Settings()
    assert settings.environment == "production"
    assert settings.rabbitmq_url == CLOUD_URLS["RABBITMQ_URL"]


def test_production_rejects_empty_url(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv("ENVIRONMENT", "production")
    for name, value in CLOUD_URLS.items():
        monkeypatch.setenv(name, value)
    monkeypatch.setenv("MONGODB_URI", "")
    with pytest.raises(MissingSettingsError, match="MONGODB_URI"):
        Settings()


def test_development_uses_local_defaults() -> None:
    settings = Settings()
    assert settings.environment == "development"
    assert "127.0.0.1" in settings.database_url
    assert "127.0.0.1" in settings.mongodb_uri
    assert "127.0.0.1" in settings.rabbitmq_url


@pytest.mark.parametrize("environment", ["development", "production"])
def test_jwt_secret_optional(environment: str, monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv("ENVIRONMENT", environment)
    for name, value in CLOUD_URLS.items():
        monkeypatch.setenv(name, value)
    assert Settings().jwt_secret is None


def test_jwt_secret_is_masked(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv("JWT_SECRET", "s3cr3t-value")
    settings = Settings()
    assert settings.jwt_secret is not None
    assert settings.jwt_secret.get_secret_value() == "s3cr3t-value"
    assert "s3cr3t-value" not in repr(settings)
    assert "s3cr3t-value" not in str(settings)


def test_invalid_jwt_expire_minutes_rejected(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv("JWT_EXPIRE_MINUTES", "0")
    with pytest.raises(ValidationError):
        Settings()


# --- CA-4: LOG_LEVEL y aislamiento de las pruebas -------------------------------------

def test_log_level_is_normalized(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv("LOG_LEVEL", "debug")
    assert Settings().log_level == "DEBUG"


def test_invalid_log_level_rejected(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv("LOG_LEVEL", "VERBOSE")
    with pytest.raises(ValidationError):
        Settings()


def test_log_level_applied_by_create_app(monkeypatch: pytest.MonkeyPatch, tmp_path: Path) -> None:
    from app.db.engine import create_engine_from_url
    from app.main import create_app

    monkeypatch.setenv("LOG_LEVEL", "DEBUG")
    # Motor SQLite inyectado (DB-12): ninguna prueba construye un motor psycopg por accidente.
    engine = create_engine_from_url(f"sqlite+aiosqlite:///{(tmp_path / 'app.db').as_posix()}")
    try:
        create_app(engine=engine)
    finally:
        asyncio.run(engine.dispose())
    assert logging.getLogger(APP_LOGGER).level == logging.DEBUG


def test_configure_logging_sets_level_once() -> None:
    logger = configure_logging("WARNING")
    configure_logging("WARNING")
    assert logger is logging.getLogger(APP_LOGGER)
    assert logger.level == logging.WARNING
    assert len([h for h in logger.handlers if h.get_name() == "fightec-stderr"]) == 1


def test_tests_ignore_real_env_file(tmp_path: Path, monkeypatch: pytest.MonkeyPatch) -> None:
    # Aunque exista un .env (en backend/ o en la carpeta actual), las pruebas no lo leen.
    assert config.Settings.model_config["env_file"] is None
    _write_env(tmp_path / ".env", DATABASE_URL="postgresql+psycopg://should-not-load/db", LOG_LEVEL="ERROR")
    monkeypatch.chdir(tmp_path)
    settings = get_settings()
    assert settings.database_url == Settings.model_fields["database_url"].default
    assert settings.log_level == "INFO"


def test_get_settings_cache_and_cache_clear(monkeypatch: pytest.MonkeyPatch) -> None:
    assert get_settings() is get_settings()
    monkeypatch.setenv("LOG_LEVEL", "ERROR")
    assert get_settings().log_level == "INFO"  # sigue en caché
    get_settings.cache_clear()
    assert get_settings().log_level == "ERROR"
