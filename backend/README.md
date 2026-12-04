# FighTec API (backend)

API REST de FighTec hecha con FastAPI. Guarda el resumen de cada pelea en PostgreSQL (Neon), el detalle en MongoDB (Atlas) y procesa los resultados con una cola de RabbitMQ (CloudAMQP).

- Contrato de la API: [`docs/API_CONTRACT.md`](../docs/API_CONTRACT.md)
- Specs del backend: [`docs/specs/`](../docs/specs/README.md). Base del proyecto: [`be-001`](../docs/specs/be-001-backend-setup.md); base de datos: [`be-002`](../docs/specs/be-002-database.md)
- Metodología: [`docs/FighTec_SpecDriven.md`](../docs/FighTec_SpecDriven.md)

## Requisitos

- **Python 3.14** (ver `.python-version`).
- **Docker Desktop**, opcional: solo para levantar PostgreSQL, MongoDB y RabbitMQ locales.

Todos los comandos se ejecutan **dentro de `backend/`**.

## 1. Entorno virtual

```powershell
# Windows (PowerShell)
python -m venv .venv
.\.venv\Scripts\Activate.ps1
```
```bash
# macOS / Linux
python3.14 -m venv .venv
source .venv/bin/activate
```

- **Si tu Python no trae `pip`:** no hace falta instalarlo aparte. `venv` lo incluye en el entorno virtual mediante `ensurepip`. Usa siempre `python -m pip` dentro del entorno.
- **Si `venv` falla con "ensurepip is not available"** (Debian/Ubuntu): instala el paquete `python3.14-venv`.
- **Si PowerShell bloquea `Activate.ps1`:** ejecuta `Set-ExecutionPolicy -Scope CurrentUser RemoteSigned`, o usa directamente `.\.venv\Scripts\python.exe` en lugar de `python`.

## 2. Instalación

```bash
python -m pip install -r requirements-dev.txt
```

`requirements.txt` tiene lo que necesita el servidor (lo que instala Render); `requirements-dev.txt` agrega las herramientas de pruebas. Solo se fijan las dependencias directas; el porqué está en `be-001` §4.

## 3. Configuración

```powershell
Copy-Item .env.example .env     # Windows
```
```bash
cp .env.example .env            # macOS / Linux
```

- **La app lee `backend/.env`**, no un `.env` en la raíz del repositorio.
- Las variables de entorno reales tienen prioridad sobre el archivo.
- `backend/.env` está en `.gitignore`: **nunca lo subas**.
- Con `ENVIRONMENT=production`, la app **no arranca** si faltan `DATABASE_URL`, `MONGODB_URI` o `RABBITMQ_URL`, ni si `DATABASE_URL` no pide TLS (`sslmode=require`, `verify-ca` o `verify-full`). Las cadenas de Neon ya lo incluyen.

## 4. Servicios locales (opcional)

```bash
docker compose up -d      # PostgreSQL 17, MongoDB 8 y RabbitMQ 4
docker compose ps         # esperar a que los tres estén "healthy"
docker compose down       # detener (los datos se conservan; "down -v" los borra)
```

- Los puertos solo escuchan en `127.0.0.1`. Las credenciales son `fightec`/`fightec` y coinciden con `.env.example`; **sirven solo en local**.
- **Desde tu equipo, conéctate a `127.0.0.1`, no a `localhost`.** En Windows, `localhost` intenta primero IPv6 (`::1`), donde Docker no publica nada, y cada conexión espera hasta su *timeout* (con la app, `/health` daría `"postgres": "error"`). Si tu `backend/.env` es anterior a `be-002`, cambia `localhost` por `127.0.0.1` en sus URLs.
- Panel de RabbitMQ: <http://localhost:15672>.
- **Si el puerto 5432 ya está ocupado** (por ejemplo, por un PostgreSQL instalado en tu equipo), detén ese servicio o cambia el puerto publicado en `docker-compose.yml` y en tu `.env`.
- Al crear el volumen por primera vez, PostgreSQL crea también la base **`fightec_test`** para las pruebas (§7). **Si el volumen ya existía** (levantaste Docker antes de `be-002`), créala a mano una sola vez:
  ```bash
  docker compose exec postgres psql -U fightec -d fightec -c "CREATE DATABASE fightec_test"
  ```

**Verificar las credenciales** (criterio CA-11 de `be-001`):
```bash
docker compose exec postgres psql "postgresql://fightec:fightec@localhost:5432/fightec" -c "SELECT 1"
docker compose exec mongo mongosh "mongodb://fightec:fightec@localhost:27017/?authSource=admin" --quiet --eval "db.adminCommand('ping')"
curl -u fightec:fightec http://127.0.0.1:15672/api/overview      # en PowerShell: curl.exe
docker compose port postgres 5432                                 # debe mostrar 127.0.0.1:5432
```
`psql` usa `postgresql://`; el prefijo `postgresql+psycopg://` de `.env.example` es solo para SQLAlchemy.

## 5. Base de datos y migraciones

Las tablas las crea **Alembic** (carpeta `migrations/`), nunca la app al arrancar. La URL sale de `DATABASE_URL` (variable de entorno o `backend/.env`).

```bash
alembic upgrade head      # crea o actualiza las tablas
alembic current           # versión aplicada
alembic downgrade base    # borra todas las tablas (solo en local)
```

**Neon:** las migraciones van por la **cadena directa** (host sin `-pooler`); la app, por la del **pooler**. El modo transacción del pooler no es apto para cambios de esquema.
1. En el panel de Neon, copia las dos cadenas (con y sin *Connection pooling*).
2. En `backend/.env`, pon la cadena **directa** en `DATABASE_URL` y ejecuta `alembic upgrade head`.
3. Cambia `DATABASE_URL` a la cadena **del pooler** y arranca la app (§6). `/health` debe mostrar `"postgres": "ok"`.

Las cadenas de Neon llevan la contraseña: van solo en `backend/.env`, nunca en archivos versionados, capturas ni `docs/PROMPTS.md`.

**Nueva migración** (cuando cambie un modelo):
```bash
alembic revision --autogenerate -m "describe el cambio"
```
Revisa siempre el archivo generado: *autogenerate* no detecta cambios en los `CHECK` ni en los valores por defecto. Las pruebas corren sobre el esquema que crea la migración, así que un `CHECK` olvidado hace fallar `tests/test_models.py`.

## 6. Correr el servidor

```powershell
# Windows
uvicorn app.main:create_app --factory --reload --loop asyncio:SelectorEventLoop
```
```bash
# macOS / Linux
uvicorn app.main:create_app --factory --reload
```

- Swagger: <http://localhost:8000/docs> (la raíz `/` redirige ahí)
- ReDoc: <http://localhost:8000/redoc>
- Salud: <http://localhost:8000/health>

`--factory` hace que uvicorn llame a `create_app()`; así, importar el módulo no lee la configuración.

**¿Por qué `--loop asyncio:SelectorEventLoop` en Windows?** El driver de PostgreSQL (psycopg) no funciona con el *event loop* por defecto de Windows. Sin la opción, la app **no arranca** y muestra un mensaje que indica agregarla. En macOS y Linux no hace falta (tampoco estorba).

La app arranca aunque la BD no responda: en ese caso `/health` responde `503` con `"postgres": "error"`.

## 7. Pruebas

```bash
pytest
```

- La suite **no necesita Docker ni red**. Solo `pip install` necesita conexión.
- Las pruebas ignoran `backend/.env` y las variables de entorno de la app.
- Las advertencias se tratan como **errores**.
- Las pruebas de BD corren sobre **SQLite** (archivo temporal) con el esquema de `alembic upgrade head`.
- El CI (Persona C) solo tiene que ejecutar `pip install -r requirements-dev.txt` y `pytest` dentro de `backend/`.

**Contra PostgreSQL real** (Docker levantado y base `fightec_test`, ver §4): define `TEST_DATABASE_URL` y las mismas pruebas corren también sobre PostgreSQL. Sin la variable, esas variantes aparecen como *skipped*.

```powershell
# Windows (PowerShell)
$env:TEST_DATABASE_URL = "postgresql+psycopg://fightec:fightec@127.0.0.1:5432/fightec_test"
pytest                    # todo, en SQLite y PostgreSQL
pytest -m postgres        # solo las variantes PostgreSQL
Remove-Item Env:TEST_DATABASE_URL
```
```bash
# macOS / Linux
TEST_DATABASE_URL=postgresql+psycopg://fightec:fightec@127.0.0.1:5432/fightec_test pytest
```

Las pruebas **vacían** esa base. Por seguridad, se niegan a correr si su nombre no termina en `_test`.

## Estructura

```
app/
├── main.py          raíz de composición: create_app(), OpenAPI, routers, motor de BD
├── core/            configuración y logging (sin dependencias de otras capas)
├── db/              motor de SQLAlchemy, sesiones y check de salud de PostgreSQL
├── routers/         endpoints HTTP
├── services/        lógica de negocio
├── repositories/    acceso a datos (desde be-002)
├── models/          tablas SQLAlchemy (desde be-002)
└── schemas/         modelos Pydantic de la API (lo que muestra Swagger)
migrations/          migraciones de Alembic (versions/0001_… crea users y fights)
```

Importaciones permitidas entre capas (`tests/test_architecture.py` lo verifica en cada ejecución):

| Capa | Puede importar |
|---|---|
| `routers` | `services`, `schemas`, `core` |
| `services` | `repositories`, `models`, `schemas`, `core` |
| `repositories` | `models`, `core` |
| `models`, `schemas`, `db` | `core` |
| `core` | — |

`db` solo lo importa `main.py`. Cómo obtienen una sesión los routers se define en `be-003`.
