"""Configuración centralizada (SETUP-02, SETUP-03, SETUP-04, DB-02, DB-03, DB-15).

Prioridad: variables de entorno > backend/.env > defaults de desarrollo.
Los defaults apuntan a los servicios de docker-compose.yml y solo valen en desarrollo:
en producción, las URLs de conexión deben definirse explícitamente.
"""

from functools import lru_cache
from pathlib import Path
from typing import Any, Literal, Self
from urllib.parse import parse_qs, urlsplit

from pydantic import Field, SecretStr, field_validator, model_validator
from pydantic_settings import BaseSettings, SettingsConfigDict

API_VERSION = "1.0.0"

# Se resuelve relativo a backend/, no a la carpeta desde donde se arranca el servidor.
BACKEND_DIR = Path(__file__).resolve().parents[2]
ENV_FILE = BACKEND_DIR / ".env"

# Campos sin respaldo a localhost en producción (SETUP-03).
PRODUCTION_REQUIRED: tuple[str, ...] = ("database_url", "mongodb_uri", "rabbitmq_url")

# Valores de sslmode que cifran la conexión (DB-03).
TLS_SSLMODES: tuple[str, ...] = ("require", "verify-ca", "verify-full")

# Esquemas que entrega Neon (y otros proveedores) y que se normalizan al driver psycopg (DB-02).
_POSTGRES_SCHEMES = ("postgres", "postgresql")
_PSYCOPG_SCHEME = "postgresql+psycopg"


class InvalidSettingsError(RuntimeError):
    """Configuración inválida. El mensaje solo nombra variables, nunca valores.

    Es un RuntimeError a propósito: Pydantic no lo envuelve en un ValidationError,
    cuyo texto incluiría los valores de entrada (URLs con credenciales, secretos).
    """


class MissingSettingsError(InvalidSettingsError):
    """Faltan variables obligatorias (SETUP-03)."""


def normalize_database_url(url: str) -> str:
    """`postgres://` y `postgresql://` pasan a `postgresql+psycopg://`; el resto no cambia."""
    scheme, separator, rest = url.partition("://")
    if separator and scheme.lower() in _POSTGRES_SCHEMES:
        return f"{_PSYCOPG_SCHEME}://{rest}"
    return url


def requests_tls(url: str) -> bool:
    """True si la URL pide una conexión cifrada (`sslmode` en TLS_SSLMODES)."""
    sslmodes = parse_qs(urlsplit(url).query).get("sslmode", [])
    return bool(sslmodes) and sslmodes[-1].strip().lower() in TLS_SSLMODES


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_file=ENV_FILE,
        env_file_encoding="utf-8",
        env_ignore_empty=True,  # "JWT_SECRET=" en .env equivale a no definirla
        extra="ignore",
        case_sensitive=False,
    )

    environment: Literal["development", "production"] = "development"
    log_level: Literal["DEBUG", "INFO", "WARNING", "ERROR"] = "INFO"

    # repr=False: en la nube llevan contraseñas, y repr()/str() no deben mostrarlas (DB-15).
    database_url: str = Field(
        default="postgresql+psycopg://fightec:fightec@127.0.0.1:5432/fightec", repr=False
    )
    mongodb_uri: str = Field(
        default="mongodb://fightec:fightec@127.0.0.1:27017/?authSource=admin", repr=False
    )
    mongodb_db: str = "fightec"
    rabbitmq_url: str = Field(default="amqp://fightec:fightec@127.0.0.1:5672/", repr=False)

    # Opcionales en be-001; be-003 los vuelve obligatorios.
    jwt_secret: SecretStr | None = None
    jwt_expire_minutes: int = Field(default=10080, gt=0)
    google_client_id: str | None = None

    @field_validator("environment", mode="before")
    @classmethod
    def _normalize_environment(cls, value: Any) -> Any:
        return value.strip().lower() if isinstance(value, str) else value

    @field_validator("log_level", mode="before")
    @classmethod
    def _normalize_log_level(cls, value: Any) -> Any:
        return value.strip().upper() if isinstance(value, str) else value

    @field_validator("database_url", mode="after")
    @classmethod
    def _normalize_database_url(cls, value: str) -> str:
        return normalize_database_url(value)

    @model_validator(mode="after")
    def _validate_production(self) -> Self:
        if self.environment != "production":
            return self
        missing = [
            name.upper()
            for name in PRODUCTION_REQUIRED
            # model_fields_set solo contiene lo que vino del entorno o de .env, no los defaults.
            if name not in self.model_fields_set or not getattr(self, name)
        ]
        if missing:
            raise MissingSettingsError(
                "ENVIRONMENT=production requiere definir: " + ", ".join(missing)
            )
        # DB-03: se valida después de las faltantes, para reportar primero lo que no existe.
        if not requests_tls(self.database_url):
            raise InvalidSettingsError(
                "ENVIRONMENT=production requiere que DATABASE_URL pida TLS: sslmode="
                + ", ".join(TLS_SSLMODES)
            )
        return self


@lru_cache
def get_settings() -> Settings:
    """Settings con caché.

    `app.dependency_overrides` solo afecta a lo que se lee con `Depends(get_settings)`.
    Para lecturas directas (create_app, logging), cambiar el entorno y llamar a
    `get_settings.cache_clear()`.
    """
    return Settings()
