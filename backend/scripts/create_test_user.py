"""Crea (o reutiliza) un usuario de prueba e imprime su token (be-003, AUTH-08).

Uso, desde backend/:
    python scripts/create_test_user.py --email alumno.prueba@escuela.edu.mx --name "Alumno Prueba"

Usa DATABASE_URL y JWT_SECRET de backend/.env (o del entorno). El token solo sirve en un
servidor con el mismo JWT_SECRET. Es una credencial: no lo subas al repositorio ni lo pegues
en docs/PROMPTS.md.
"""

import argparse
import asyncio
import sys
from pathlib import Path

BACKEND_DIR = Path(__file__).resolve().parents[1]
if str(BACKEND_DIR) not in sys.path:  # permite `python scripts/create_test_user.py` sin instalar nada
    sys.path.insert(0, str(BACKEND_DIR))

from app.core.config import Settings, get_settings  # noqa: E402
from app.db.engine import create_engine_from_url, create_session_factory  # noqa: E402
from app.services.auth_service import AuthService  # noqa: E402


async def create_test_user(email: str, name: str, settings: Settings) -> tuple[int, str]:
    engine = create_engine_from_url(settings.database_url)
    try:
        async with create_session_factory(engine)() as session:
            token, user = await AuthService(session, settings).get_or_create_test_user(email, name)
            return user.id, token
    finally:
        await engine.dispose()


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Crea un usuario de prueba de FighTec e imprime su token.")
    parser.add_argument("--email", required=True, help="Correo del usuario de prueba")
    parser.add_argument("--name", required=True, help="Nombre que se mostrará en la app")
    args = parser.parse_args(argv)
    if hasattr(sys.stdout, "reconfigure"):
        # Git Bash y otras terminales no-consola de Windows esperan UTF-8 (sin esto, los acentos salen mal).
        sys.stdout.reconfigure(encoding="utf-8")

    settings = get_settings()
    # SelectorEventLoop: psycopg async no funciona con el loop por defecto de Windows (DB-04).
    user_id, token = asyncio.run(
        create_test_user(args.email, args.name, settings), loop_factory=asyncio.SelectorEventLoop
    )
    print(f"Usuario de prueba: id={user_id} email={args.email}")
    print(f"Token (válido {settings.jwt_expire_minutes // 1440} días; úsalo en Authorize de Swagger o en Postman):")
    print(token)
    if settings.uses_dev_jwt_secret:
        print("Aviso: firmado con el secreto de desarrollo; solo sirve en servidores sin JWT_SECRET.", file=sys.stderr)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
