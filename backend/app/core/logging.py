"""Loggers de la aplicación (SETUP-04, SETUP-11).

LOG_LEVEL fija el nivel del logger raíz de la app (`app`); los módulos usan
`logging.getLogger(__name__)`, así que heredan ese nivel y ese handler.
Regla: nunca registrar valores de configuración, URLs ni mensajes de excepción
de dependencias externas, porque pueden contener credenciales.
"""

import logging

APP_LOGGER = "app"
_HANDLER_NAME = "fightec-stderr"


def configure_logging(level: str) -> logging.Logger:
    """Fija el nivel de `app.*` y agrega (una sola vez) un handler a stderr."""
    logger = logging.getLogger(APP_LOGGER)
    logger.setLevel(level)
    if not any(handler.get_name() == _HANDLER_NAME for handler in logger.handlers):
        handler = logging.StreamHandler()  # stderr
        handler.set_name(_HANDLER_NAME)
        handler.setFormatter(logging.Formatter("%(asctime)s %(levelname)s %(name)s: %(message)s"))
        logger.addHandler(handler)
    return logger
