"""Entrada y salida de POST /auth/google (contrato §5.1, AUTH-01)."""

from pydantic import ConfigDict, Field

from app.schemas.base import CamelModel
from app.schemas.user import USER_EXAMPLE, UserResponse


class GoogleLoginRequest(CamelModel):
    model_config = ConfigDict(json_schema_extra={"examples": [{"idToken": "eyJhbGciOiJSUzI1NiIsImtpZCI6Ij..."}]})

    id_token: str = Field(min_length=1, description="idToken de Google obtenido en la app con el Web Client ID.")


class AuthResponse(CamelModel):
    model_config = ConfigDict(
        json_schema_extra={"examples": [{"token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...", "user": USER_EXAMPLE}]}
    )

    token: str = Field(description="Token del backend. Va en el header `Authorization: Bearer <token>`.")
    user: UserResponse
