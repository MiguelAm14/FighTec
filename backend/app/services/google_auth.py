"""Verificación del idToken de Google (AUTH-01, AUTH-02).

google-auth es síncrono (descarga los certificados públicos de Google), así que se
ejecuta en un hilo aparte para no bloquear el event loop.
"""

import asyncio
from collections.abc import Awaitable, Callable
from dataclasses import dataclass

from google.auth import exceptions as google_exceptions
from google.auth.transport import requests as google_requests
from google.oauth2 import id_token

# Tolera pequeñas diferencias de reloj entre el servidor y Google.
CLOCK_SKEW_SECONDS = 10


@dataclass(frozen=True)
class GoogleIdentity:
    sub: str
    email: str
    name: str
    picture: str | None


class GoogleTokenError(Exception):
    """El idToken no es válido: firma, audiencia, emisor, expiración o correo sin verificar."""


class GoogleUnavailableError(Exception):
    """No se pudo verificar: Google no responde o el login no está configurado."""


# Firma del verificador: (idToken, Web Client ID) -> identidad. Las pruebas inyectan uno falso.
GoogleVerifier = Callable[[str, str], Awaitable[GoogleIdentity]]


async def verify_google_id_token(token: str, client_id: str) -> GoogleIdentity:
    try:
        claims = await asyncio.to_thread(
            id_token.verify_oauth2_token,
            token,
            google_requests.Request(),
            client_id,
            clock_skew_in_seconds=CLOCK_SKEW_SECONDS,
        )
    except google_exceptions.TransportError:  # subclase de GoogleAuthError: va primero
        raise GoogleUnavailableError("TransportError") from None
    except (ValueError, google_exceptions.GoogleAuthError) as error:
        # ValueError: firma, aud o exp inválidos (incluye MalformedError e InvalidValue).
        # GoogleAuthError: emisor (iss) que no es Google.
        raise GoogleTokenError(type(error).__name__) from None
    return identity_from_claims(claims)


def identity_from_claims(claims: dict) -> GoogleIdentity:
    if claims.get("email_verified") is not True or not claims.get("email") or not claims.get("sub"):
        raise GoogleTokenError("unverified-email")
    email = claims["email"]
    return GoogleIdentity(
        sub=claims["sub"],
        email=email,
        name=claims.get("name") or email,
        picture=claims.get("picture"),
    )
