"""CA-5 (AUTH-07) y token propio (AUTH-03)."""

from datetime import UTC, datetime, timedelta

import jwt
import pytest

from app.core import config
from app.core.config import InvalidSettingsError, MissingSettingsError, Settings
from app.core.security import ALGORITHM, InvalidTokenError, create_access_token, decode_access_token

SECRET = "jwt-secret-de-prueba-con-32-caracteres-o-mas"
PRODUCTION = {
    "ENVIRONMENT": "production",
    "DATABASE_URL": "postgresql://user:pw@db.example.com/fightec?sslmode=require",
    "MONGODB_URI": "mongodb+srv://user:pw@cluster.example.com/",
    "RABBITMQ_URL": "amqps://user:pw@mq.example.com/vhost",
    "JWT_SECRET": SECRET,
    "GOOGLE_CLIENT_ID": "123-abc.apps.googleusercontent.com",
}


def _env(monkeypatch: pytest.MonkeyPatch, values: dict[str, str]) -> None:
    for name, value in values.items():
        monkeypatch.setenv(name, value)


# --- CA-5: configuración ----------------------------------------------------------------------

@pytest.mark.parametrize("missing", ["JWT_SECRET", "GOOGLE_CLIENT_ID"])
def test_production_requires_auth_settings(monkeypatch: pytest.MonkeyPatch, missing: str) -> None:
    _env(monkeypatch, {k: v for k, v in PRODUCTION.items() if k != missing})
    with pytest.raises(MissingSettingsError, match=missing):
        Settings()


def test_production_loads_with_auth_settings(monkeypatch: pytest.MonkeyPatch) -> None:
    _env(monkeypatch, PRODUCTION)
    settings = Settings()
    assert settings.jwt_signing_key == SECRET
    assert not settings.uses_dev_jwt_secret


@pytest.mark.parametrize("environment", ["development", "production"])
def test_short_jwt_secret_rejected_without_value(monkeypatch: pytest.MonkeyPatch, environment: str) -> None:
    _env(monkeypatch, {**PRODUCTION, "ENVIRONMENT": environment, "JWT_SECRET": "corto-123"})
    with pytest.raises(InvalidSettingsError) as error:
        Settings()
    assert "JWT_SECRET" in str(error.value) and "32" in str(error.value)
    assert "corto-123" not in str(error.value)


def test_development_jwt_secret_fallback() -> None:
    settings = Settings()
    assert settings.uses_dev_jwt_secret
    assert settings.jwt_signing_key == config.DEV_JWT_SECRET
    assert len(config.DEV_JWT_SECRET) >= config.JWT_SECRET_MIN_LENGTH


# --- AUTH-03: token -----------------------------------------------------------------------------

@pytest.fixture
def settings(monkeypatch: pytest.MonkeyPatch) -> Settings:
    monkeypatch.setenv("JWT_SECRET", SECRET)
    return Settings()


def test_token_roundtrip_and_claims(settings: Settings) -> None:
    token = create_access_token(42, settings)
    assert decode_access_token(token, settings) == 42

    claims = jwt.decode(token, SECRET, algorithms=[ALGORITHM])
    assert claims["sub"] == "42"
    lifetime = claims["exp"] - claims["iat"]
    assert lifetime == settings.jwt_expire_minutes * 60 == 7 * 24 * 3600


def _forged(payload: dict, key: str = SECRET) -> str:
    return jwt.encode(payload, key, algorithm=ALGORITHM)


@pytest.mark.parametrize(
    "token",
    [
        "no-es-un-jwt",
        _forged({"sub": "1", "iat": datetime.now(UTC), "exp": datetime.now(UTC) + timedelta(hours=1)},
                key="otra-clave-distinta-de-al-menos-32-caracteres"),
        _forged({"sub": "1", "iat": datetime.now(UTC)}),  # sin exp
        _forged({"sub": "no-numero", "iat": datetime.now(UTC), "exp": datetime.now(UTC) + timedelta(hours=1)}),
    ],
    ids=["malformed", "wrong-key", "missing-exp", "non-numeric-sub"],
)
def test_invalid_tokens_rejected(settings: Settings, token: str) -> None:
    with pytest.raises(InvalidTokenError):
        decode_access_token(token, settings)


def test_expired_token_rejected(settings: Settings) -> None:
    token = create_access_token(1, settings, expires_in=timedelta(seconds=-1))
    with pytest.raises(InvalidTokenError):
        decode_access_token(token, settings)


def test_none_algorithm_rejected(settings: Settings) -> None:
    unsigned = jwt.encode(
        {"sub": "1", "iat": datetime.now(UTC), "exp": datetime.now(UTC) + timedelta(hours=1)},
        None,
        algorithm="none",
    )
    with pytest.raises(InvalidTokenError):
        decode_access_token(unsigned, settings)
