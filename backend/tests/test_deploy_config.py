"""be-007 CA-2 y CA-3 (DEPLOY-01 a DEPLOY-04): render.yaml y el trabajo deploy de ci.yml.

Comprueban lo que, si se rompe, solo se notaría al desplegar.
"""

from pathlib import Path
from typing import Any

import yaml
from fastapi.testclient import TestClient

from app.core.config import PRODUCTION_REQUIRED

BACKEND_DIR = Path(__file__).resolve().parents[1]
REPO_DIR = BACKEND_DIR.parent
RENDER_YAML = REPO_DIR / "render.yaml"
CI_YAML = REPO_DIR / ".github" / "workflows" / "ci.yml"

# Variables con valor en render.yaml (DEPLOY-03). Cualquier otra debe ser secreta.
FIXED_VARS = {"ENVIRONMENT", "PYTHON_VERSION", "MONGODB_DB", "LOG_LEVEL"}
SECRET_VARS = {name.upper() for name in PRODUCTION_REQUIRED} | {"MIGRATIONS_DATABASE_URL"}


def _load(path: Path) -> Any:
    return yaml.safe_load(path.read_text(encoding="utf-8"))


def _render_service() -> dict[str, Any]:
    services = _load(RENDER_YAML)["services"]
    assert len(services) == 1
    return services[0]


# --- CA-2: render.yaml ---------------------------------------------------------------------

def test_render_blueprint(client: TestClient) -> None:
    service = _render_service()
    assert service["type"] == "web"
    assert service["name"] == "fightec-api"
    assert service["runtime"] == "python"
    assert service["plan"] == "free"
    assert service["region"] == "ohio"
    assert service["rootDir"] == "backend"
    assert service["buildCommand"] == "pip install -r requirements.txt"
    assert service["autoDeployTrigger"] == "off"  # despliega el trabajo deploy de ci.yml
    assert "autoDeploy" not in service  # obsoleto en Render

    # El health check apunta a una ruta que existe en la app.
    paths = client.get("/openapi.json").json()["paths"]
    assert service["healthCheckPath"] == "/health/live"
    assert service["healthCheckPath"] in paths


def test_render_start_command_migrates_first() -> None:
    command = _render_service()["startCommand"]
    migrate, separator, start = command.partition("&&")
    assert separator, "el arranque debe migrar y luego iniciar uvicorn"
    assert migrate.strip() == "alembic upgrade head"
    start = start.strip()
    assert start.startswith("uvicorn app.main:create_app --factory")
    for flag in ("--host 0.0.0.0", "--port $PORT", "--loop asyncio", "--proxy-headers"):
        assert flag in start
    assert "--loop asyncio:" not in start  # SelectorEventLoop es solo para Windows


def test_render_env_vars_have_no_secret_values() -> None:
    env_vars = {item["key"]: item for item in _render_service()["envVars"]}
    assert set(env_vars) == FIXED_VARS | SECRET_VARS

    for name in FIXED_VARS:
        assert "value" in env_vars[name], name
    assert env_vars["ENVIRONMENT"]["value"] == "production"
    assert env_vars["MONGODB_DB"]["value"] == "fightec"

    for name in SECRET_VARS:
        item = env_vars[name]
        assert "value" not in item, f"{name} no puede tener valor en el repositorio"
        assert item.get("sync") is False or item.get("generateValue") is True, name
    assert env_vars["JWT_SECRET"].get("generateValue") is True


def test_render_python_version_matches_python_version_file() -> None:
    expected = (BACKEND_DIR / ".python-version").read_text(encoding="utf-8").strip()
    python_version = str(
        next(item["value"] for item in _render_service()["envVars"] if item["key"] == "PYTHON_VERSION")
    )
    # Render necesita la versión completa (con el parche); .python-version solo fija menor.
    assert python_version.startswith(expected + ".")
    assert python_version.count(".") == 2


# --- CA-3: trabajo deploy de ci.yml --------------------------------------------------------

def test_ci_deploy_job() -> None:
    workflow = _load(CI_YAML)
    # PyYAML (YAML 1.1) lee la clave "on" como el booleano True.
    triggers = workflow.get("on", workflow.get(True))
    assert triggers["push"]["branches"] == ["main"]
    assert workflow["permissions"] == {"contents": "read"}

    jobs = workflow["jobs"]
    assert {"android", "backend", "deploy"} <= set(jobs)
    deploy = jobs["deploy"]
    assert deploy["needs"] == "backend"
    condition = deploy["if"].replace('"', "'")
    assert "github.event_name == 'push'" in condition
    assert "github.ref == 'refs/heads/main'" in condition

    steps = deploy["steps"]
    assert len(steps) == 1
    step = steps[0]
    # El hook llega por env, nunca escrito dentro del comando.
    assert step["env"] == {"RENDER_DEPLOY_HOOK_URL": "${{ secrets.RENDER_DEPLOY_HOOK_URL }}"}
    script = step["run"]
    assert "secrets." not in script
    assert "--fail" in script and "--silent" in script
    # Ningún echo imprime el valor del hook (nombrar la variable sí se permite).
    for line in script.splitlines():
        if line.strip().startswith("echo"):
            assert "$RENDER_DEPLOY_HOOK_URL" not in line and "${RENDER_DEPLOY_HOOK_URL}" not in line
