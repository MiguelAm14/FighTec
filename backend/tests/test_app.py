"""CA-5, CA-6 (SETUP-05, SETUP-06): metadatos de OpenAPI y redirección de la raíz."""

from fastapi.testclient import TestClient

from app.main import CONTRACT_URL

EXPECTED_TAGS = {"auth", "users", "fights", "ranking", "health"}


def test_openapi_metadata_and_tags(client: TestClient) -> None:
    schema = client.get("/openapi.json").json()
    info = schema["info"]
    assert info["title"] == "FighTec API"
    assert info["version"] == "1.0.0"
    assert CONTRACT_URL in info["description"]
    assert CONTRACT_URL.startswith("https://github.com/")

    tags = {tag["name"]: tag.get("description") for tag in schema["tags"]}
    assert set(tags) == EXPECTED_TAGS
    assert all(tags.values()), "cada tag necesita descripción"


def test_docs_and_redoc_available(client: TestClient) -> None:
    assert client.get("/docs").status_code == 200
    assert client.get("/redoc").status_code == 200


def test_swagger_persists_authorization(client: TestClient) -> None:
    assert '"persistAuthorization": true' in client.get("/docs").text


def test_root_redirects_to_docs(client: TestClient) -> None:
    response = client.get("/", follow_redirects=False)
    assert response.status_code in (302, 307)
    assert response.headers["location"] == "/docs"
    assert "/" not in client.get("/openapi.json").json()["paths"]
