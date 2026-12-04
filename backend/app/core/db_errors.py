"""Errores de SQLAlchemy que significan "la BD no está disponible" (FIGHT-03, QUEUE-06, QUEUE-07).

Conexión fallida o perdida, y pool agotado. `IntegrityError` y `DataError` no están aquí:
indican datos rechazados o un bug, no una caída.
"""

from sqlalchemy import exc

DB_UNAVAILABLE_ERRORS: tuple[type[Exception], ...] = (exc.OperationalError, exc.InterfaceError, exc.TimeoutError)
