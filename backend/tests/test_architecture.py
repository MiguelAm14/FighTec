"""CA-1 (SETUP-01): paquetes por capa y matriz de importaciones permitidas."""

import ast
from pathlib import Path

import pytest

BACKEND_DIR = Path(__file__).resolve().parents[1]
APP_DIR = BACKEND_DIR / "app"

LAYERS = ("core", "db", "models", "schemas", "repositories", "services", "routers")

# Matriz de be-001 §4, con la capa db de be-002 §4: capas de `app.` que cada capa puede importar.
# Ninguna capa importa db; solo main.py (raíz de composición, fuera de la matriz).
ALLOWED: dict[str, frozenset[str]] = {
    "core": frozenset(),
    "db": frozenset({"core"}),
    "models": frozenset({"core"}),
    "schemas": frozenset({"core"}),
    "repositories": frozenset({"models", "core"}),
    "services": frozenset({"repositories", "models", "schemas", "core"}),
    "routers": frozenset({"services", "schemas", "core"}),
}


def imported_layers(source: str, package: list[str]) -> set[str]:
    """Capas de `app.` que importa `source`, un módulo que vive en el paquete `package`.

    Resuelve imports absolutos y relativos, incluidos `from app import services`
    y `from .. import routers`.
    """
    found: set[str] = set()
    for node in ast.walk(ast.parse(source)):
        if isinstance(node, ast.Import):
            full_names = [alias.name for alias in node.names]
        elif isinstance(node, ast.ImportFrom):
            if node.level:
                base = package[: len(package) - (node.level - 1)]
                module = ".".join(base + ([node.module] if node.module else []))
            else:
                module = node.module or ""
            full_names = [f"{module}.{alias.name}" for alias in node.names]
        else:
            continue
        for full_name in full_names:
            parts = full_name.split(".")
            if len(parts) > 1 and parts[0] == "app" and parts[1] in LAYERS:
                found.add(parts[1])
    return found


def _package_of(path: Path) -> list[str]:
    # Tanto para app/x/mod.py como para app/x/__init__.py, el paquete es app.x
    return list(path.relative_to(BACKEND_DIR).with_suffix("").parts[:-1])


def _layer_modules() -> list[tuple[str, Path]]:
    return [
        (layer, path)
        for layer in LAYERS
        for path in sorted((APP_DIR / layer).rglob("*.py"))
    ]


@pytest.mark.parametrize("layer", LAYERS)
def test_layers_have_docstrings(layer: str) -> None:
    init = APP_DIR / layer / "__init__.py"
    assert init.is_file(), f"falta el paquete app/{layer}"
    docstring = ast.get_docstring(ast.parse(init.read_text(encoding="utf-8")))
    assert docstring, f"app/{layer}/__init__.py debe documentar su responsabilidad"


@pytest.mark.parametrize(
    ("layer", "path"),
    _layer_modules(),
    ids=lambda value: value.relative_to(BACKEND_DIR).as_posix() if isinstance(value, Path) else value,
)
def test_layer_imports_follow_matrix(layer: str, path: Path) -> None:
    imported = imported_layers(path.read_text(encoding="utf-8"), _package_of(path)) - {layer}
    forbidden = imported - ALLOWED[layer]
    assert not forbidden, f"{path.relative_to(BACKEND_DIR)} importa capas no permitidas: {sorted(forbidden)}"


@pytest.mark.parametrize(
    ("source", "package", "expected"),
    [
        ("from app.routers import health", ["app", "services"], {"routers"}),
        ("import app.services.health_service", ["app", "repositories"], {"services"}),
        ("from app import services", ["app", "core"], {"services"}),
        ("from ..routers import health", ["app", "services"], {"routers"}),
        ("from .. import repositories", ["app", "routers"], {"repositories"}),
        ("from . import health", ["app", "routers"], {"routers"}),
        ("import os\nfrom fastapi import APIRouter", ["app", "routers"], set()),
    ],
)
def test_import_checker_detects_layers(source: str, package: list[str], expected: set[str]) -> None:
    # Garantiza que la prueba de la matriz realmente detectaría una violación.
    assert imported_layers(source, package) == expected
