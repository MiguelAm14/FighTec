"""CA-6 (AUTH-08): scripts/create_test_user.py."""

import importlib.util
import shutil
from pathlib import Path
from types import ModuleType

import pytest

from app.db.engine import create_engine_from_url
from db_support import BACKEND_DIR, app_client, sqlite_url

SECRET = "jwt-secret-de-prueba-con-32-caracteres-o-mas"


def load_script() -> ModuleType:
    path = BACKEND_DIR / "scripts" / "create_test_user.py"
    spec = importlib.util.spec_from_file_location("create_test_user", path)
    assert spec is not None and spec.loader is not None
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def test_create_test_user_script(
    tmp_path: Path, sqlite_template: Path, monkeypatch: pytest.MonkeyPatch, capsys: pytest.CaptureFixture[str]
) -> None:
    db_path = tmp_path / "script.db"
    shutil.copyfile(sqlite_template, db_path)
    monkeypatch.setenv("DATABASE_URL", sqlite_url(db_path))
    monkeypatch.setenv("JWT_SECRET", SECRET)
    script = load_script()

    tokens = []
    for name in ("Alumno Prueba", "Alumno Prueba 2"):
        assert script.main(["--email", "Alumno.Prueba@escuela.edu.mx", "--name", name]) == 0
        output = capsys.readouterr().out.strip().splitlines()
        assert output[0].startswith("Usuario de prueba: id=1 ")  # el mismo usuario las dos veces
        tokens.append(output[-1])

    with app_client(create_engine_from_url(sqlite_url(db_path))) as client:
        for token in tokens:
            response = client.get("/users/me", headers={"Authorization": f"Bearer {token}"})
            assert response.status_code == 200
            assert response.json()["id"] == 1
        assert response.json()["name"] == "Alumno Prueba 2"
