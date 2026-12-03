"""Aislamiento de las pruebas (SETUP-14).

Ninguna prueba lee backend/.env ni las variables de la app que existan en la máquina,
y la caché de get_settings() se limpia antes y después de cada prueba.
"""

import logging
from collections.abc import Iterator

import pytest
from fastapi.testclient import TestClient

from app.core import config
from app.core.logging import APP_LOGGER
from app.main import create_app

APP_ENV_VARS = tuple(name.upper() for name in config.Settings.model_fields)


@pytest.fixture(autouse=True)
def isolated_settings(monkeypatch: pytest.MonkeyPatch) -> Iterator[None]:
    for name in APP_ENV_VARS:
        monkeypatch.delenv(name, raising=False)
        monkeypatch.delenv(name.lower(), raising=False)
    monkeypatch.setitem(config.Settings.model_config, "env_file", None)
    config.get_settings.cache_clear()

    logger = logging.getLogger(APP_LOGGER)
    saved_level, saved_handlers = logger.level, list(logger.handlers)

    yield

    config.get_settings.cache_clear()
    logger.setLevel(saved_level)
    logger.handlers[:] = saved_handlers


@pytest.fixture
def client() -> Iterator[TestClient]:
    """Cliente sobre una app creada después de aislar la configuración."""
    with TestClient(create_app()) as test_client:
        yield test_client
