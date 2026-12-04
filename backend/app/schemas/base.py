"""Base de los esquemas de la API: JSON en camelCase (contrato §1)."""

from pydantic import BaseModel, ConfigDict
from pydantic.alias_generators import to_camel


class CamelModel(BaseModel):
    """Campos en snake_case en Python y en camelCase en el JSON."""

    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True, from_attributes=True)


class ErrorResponse(BaseModel):
    """Error con el formato estándar de FastAPI."""

    detail: str
