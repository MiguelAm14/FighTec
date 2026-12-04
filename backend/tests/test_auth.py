"""CA-1 a CA-5 (AUTH-01 a AUTH-07): POST /auth/google, GET /users/me y Swagger.

El verificador de Google es falso: las pruebas no necesitan red ni una cuenta de Google.
"""

import logging
import re
import shutil
from collections.abc import Iterator
from datetime import timedelta
from pathlib import Path

import pytest
from fastapi.testclient import TestClient
from sqlalchemy import delete

from app.core.config import get_settings
from app.core.security import create_access_token
from app.db.engine import create_engine_from_url
from app.models import User
from app.services import google_auth
from app.services.google_auth import (
    GoogleIdentity,
    GoogleTokenError,
    GoogleUnavailableError,
    identity_from_claims,
    verify_google_id_token,
)
from db_support import app_client, sqlite_app_client, sqlite_url

CLIENT_ID = "123-abc.apps.googleusercontent.com"
SECRET = "jwt-secret-de-prueba-con-32-caracteres-o-mas"
ANA = GoogleIdentity(sub="1001", email="ana@escuela.edu.mx", name="Ana López", picture="https://lh3.example/a")
ANA_RENAMED = GoogleIdentity(sub="1001", email="ana@escuela.edu.mx", name="Ana L.", picture=None)
UTC_Z = re.compile(r"^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d+)?Z$")


class FakeGoogleVerifier:
    """idToken → identidad. Un token desconocido es inválido; "google-down" simula una caída."""

    def __init__(self) -> None:
        self.identities = {"token-ana": ANA, "token-ana-renamed": ANA_RENAMED}
        self.client_ids: list[str] = []

    async def __call__(self, token: str, client_id: str) -> GoogleIdentity:
        self.client_ids.append(client_id)
        if token == "google-down":
            raise GoogleUnavailableError("TransportError")
        if token not in self.identities:
            raise GoogleTokenError("InvalidValue")
        return self.identities[token]


@pytest.fixture
def verifier() -> FakeGoogleVerifier:
    return FakeGoogleVerifier()


@pytest.fixture
def api(
    tmp_path: Path, sqlite_template: Path, monkeypatch: pytest.MonkeyPatch, verifier: FakeGoogleVerifier
) -> Iterator[TestClient]:
    """App sobre una copia de la BD migrada, con Google configurado y el verificador falso."""
    monkeypatch.setenv("GOOGLE_CLIENT_ID", CLIENT_ID)
    monkeypatch.setenv("JWT_SECRET", SECRET)
    path = tmp_path / "auth.db"
    shutil.copyfile(sqlite_template, path)
    with app_client(create_engine_from_url(sqlite_url(path)), google_verifier=verifier) as client:
        yield client


def login(client: TestClient, id_token: str = "token-ana") -> dict:
    response = client.post("/auth/google", json={"idToken": id_token})
    assert response.status_code == 200, response.text
    return response.json()


def bearer(token: str) -> dict[str, str]:
    return {"Authorization": f"Bearer {token}"}


# --- CA-1: login crea y luego actualiza ----------------------------------------------------------

def test_google_login_creates_then_updates_user(api: TestClient, verifier: FakeGoogleVerifier) -> None:
    first = login(api)
    assert set(first) == {"token", "user"}
    user = first["user"]
    assert set(user) == {"id", "email", "name", "avatarUrl", "createdAt"}
    assert (user["email"], user["name"], user["avatarUrl"]) == (ANA.email, ANA.name, ANA.picture)
    assert UTC_Z.match(user["createdAt"])
    assert verifier.client_ids == [CLIENT_ID]  # se verifica contra el Web Client ID configurado

    me = api.get("/users/me", headers=bearer(first["token"]))
    assert me.status_code == 200
    assert me.json() == user

    second = login(api, "token-ana-renamed")
    assert second["user"]["id"] == user["id"]
    assert second["user"]["name"] == "Ana L."
    assert second["user"]["avatarUrl"] is None
    assert second["user"]["createdAt"] == user["createdAt"]


# --- CA-2: errores del login ----------------------------------------------------------------------

@pytest.mark.parametrize(
    ("body", "status_code", "detail"),
    [
        ({"idToken": "token-falso"}, 401, "idToken de Google inválido"),
        ({"idToken": "google-down"}, 503, "El inicio de sesión con Google no está disponible"),
        ({}, 422, None),
        ({"idToken": ""}, 422, None),
    ],
    ids=["invalid", "google-down", "missing", "empty"],
)
def test_google_login_errors(api: TestClient, body: dict, status_code: int, detail: str | None) -> None:
    response = api.post("/auth/google", json=body)
    assert response.status_code == status_code
    if detail is not None:
        assert response.json() == {"detail": detail}


def test_google_login_without_client_id_returns_503(
    tmp_path: Path, sqlite_template: Path, verifier: FakeGoogleVerifier
) -> None:
    path = tmp_path / "auth.db"
    shutil.copyfile(sqlite_template, path)
    with app_client(create_engine_from_url(sqlite_url(path)), google_verifier=verifier) as client:
        response = client.post("/auth/google", json={"idToken": "token-ana"})
    assert response.status_code == 503
    assert verifier.client_ids == []  # ni siquiera se intenta verificar


def test_unverified_email_is_rejected() -> None:
    claims = {"sub": "1001", "email": "ana@escuela.edu.mx", "email_verified": False}
    with pytest.raises(GoogleTokenError):
        identity_from_claims(claims)
    assert identity_from_claims({**claims, "email_verified": True}).name == "ana@escuela.edu.mx"


@pytest.mark.anyio
@pytest.mark.parametrize(
    ("raised", "expected"),
    [
        (ValueError("Token expired"), GoogleTokenError),
        (google_auth.google_exceptions.GoogleAuthError("Wrong issuer"), GoogleTokenError),
        (google_auth.google_exceptions.TransportError("no network"), GoogleUnavailableError),
    ],
    ids=["invalid-token", "wrong-issuer", "google-unreachable"],
)
async def test_real_verifier_maps_google_errors(
    monkeypatch: pytest.MonkeyPatch, raised: Exception, expected: type[Exception]
) -> None:
    def fake_verify(*_args: object, **_kwargs: object) -> dict:
        raise raised

    monkeypatch.setattr(google_auth.id_token, "verify_oauth2_token", fake_verify)
    with pytest.raises(expected) as error:
        await verify_google_id_token("token", CLIENT_ID)
    assert "no network" not in str(error.value) and "issuer" not in str(error.value)


# --- CA-3: GET /users/me sin un token válido ---------------------------------------------------------

def test_users_me_unauthorized(api: TestClient) -> None:
    session = login(api)
    settings = get_settings()
    user_id = session["user"]["id"]
    expired = create_access_token(user_id, settings, expires_in=timedelta(seconds=-1))

    cases = {
        "no-token": {},
        "not-bearer": {"Authorization": f"Basic {session['token']}"},
        "invalid": bearer("no-es-un-jwt"),
        "expired": bearer(expired),
    }
    for name, headers in cases.items():
        response = api.get("/users/me", headers=headers)
        assert response.status_code == 401, name
        assert response.json() == {"detail": "Token inválido o expirado"}, name
        assert response.headers["www-authenticate"] == "Bearer", name


def test_users_me_after_user_deleted(api: TestClient) -> None:
    session = login(api)

    async def delete_user() -> None:
        async with api.app.state.session_factory() as db:  # type: ignore[attr-defined]
            await db.execute(delete(User).where(User.id == session["user"]["id"]))
            await db.commit()

    api.portal.call(delete_user)
    response = api.get("/users/me", headers=bearer(session["token"]))
    assert response.status_code == 401
    assert response.headers["www-authenticate"] == "Bearer"


# --- CA-4: Swagger ----------------------------------------------------------------------------------

def test_openapi_bearer_security(api: TestClient) -> None:
    schema = api.get("/openapi.json").json()
    schemes = schema["components"]["securitySchemes"]
    assert schemes == {"HTTPBearer": {"type": "http", "scheme": "bearer", "description": schemes["HTTPBearer"]["description"]}}

    me = schema["paths"]["/users/me"]["get"]
    assert me["security"] == [{"HTTPBearer": []}]
    assert {"200", "401"} <= set(me["responses"])

    google = schema["paths"]["/auth/google"]["post"]
    assert "security" not in google
    assert {"200", "401", "422", "503"} <= set(google["responses"])
    request_schema = schema["components"]["schemas"]["GoogleLoginRequest"]
    assert "idToken" in request_schema["properties"]


# --- CA-5: advertencia del secreto de desarrollo -------------------------------------------------------

def test_dev_jwt_secret_warning_on_startup(tmp_path: Path, caplog: pytest.LogCaptureFixture) -> None:
    caplog.set_level(logging.WARNING, logger="app")
    with sqlite_app_client(tmp_path):
        pass
    assert "JWT_SECRET no está definida" in caplog.text
