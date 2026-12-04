"""BD no disponible → `503` en cualquier endpoint (FIGHT-03).

Incluye la búsqueda del usuario del token, que consulta la BD antes que el endpoint.
`IntegrityError` y `DataError` no están aquí: indican un bug y siguen siendo `500`.
"""

import logging

from fastapi import FastAPI, Request, status
from fastapi.responses import JSONResponse
from sqlalchemy import exc

from app.schemas.base import ErrorResponse

logger = logging.getLogger(__name__)

DB_UNAVAILABLE_DETAIL = "Base de datos no disponible"

# Conexión fallida o perdida, y pool agotado.
DB_UNAVAILABLE_ERRORS: tuple[type[Exception], ...] = (exc.OperationalError, exc.InterfaceError, exc.TimeoutError)

DB_UNAVAILABLE_RESPONSE = {
    status.HTTP_503_SERVICE_UNAVAILABLE: {
        "model": ErrorResponse,
        "description": "La base de datos no está disponible; se puede reintentar.",
        "content": {"application/json": {"example": {"detail": DB_UNAVAILABLE_DETAIL}}},
    }
}


async def db_unavailable_handler(_request: Request, error: Exception) -> JSONResponse:
    # Solo el tipo: el mensaje puede traer valores o datos de conexión (DB-14).
    logger.warning("Base de datos no disponible (%s)", type(error).__name__)
    return JSONResponse(status_code=status.HTTP_503_SERVICE_UNAVAILABLE, content={"detail": DB_UNAVAILABLE_DETAIL})


def register_error_handlers(app: FastAPI) -> None:
    for error_type in DB_UNAVAILABLE_ERRORS:
        app.add_exception_handler(error_type, db_unavailable_handler)
