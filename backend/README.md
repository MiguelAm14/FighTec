# FighTec API (backend)

API REST de FighTec hecha con FastAPI. Guarda el resumen de cada pelea en PostgreSQL (Neon), el detalle en MongoDB (Atlas) y procesa los resultados con una cola de RabbitMQ (CloudAMQP).

- Contrato de la API: [`docs/API_CONTRACT.md`](../docs/API_CONTRACT.md)
- Specs del backend: [`docs/specs/`](../docs/specs/README.md). Base del proyecto: [`be-001`](../docs/specs/be-001-backend-setup.md); base de datos: [`be-002`](../docs/specs/be-002-database.md); inicio de sesión: [`be-003`](../docs/specs/be-003-auth.md); despliegue: [`be-007`](../docs/specs/be-007-deploy.md)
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
- Con `ENVIRONMENT=production`, la app **no arranca** si faltan `DATABASE_URL`, `MONGODB_URI`, `RABBITMQ_URL`, `JWT_SECRET` o `GOOGLE_CLIENT_ID`, ni si `DATABASE_URL` no pide TLS (`sslmode=require`, `verify-ca` o `verify-full`). Las cadenas de Neon ya lo incluyen.
- `MIGRATIONS_DATABASE_URL` es opcional y solo la usa Alembic (§5).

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

Las tablas las crea **Alembic** (carpeta `migrations/`), nunca la app al arrancar. Alembic usa `MIGRATIONS_DATABASE_URL` si está definida y, si no, `DATABASE_URL` (variable de entorno o `backend/.env`). La app siempre usa `DATABASE_URL`.

```bash
alembic upgrade head      # crea o actualiza las tablas
alembic current           # versión aplicada
alembic downgrade base    # borra todas las tablas (solo en local)
```

**Neon:** las migraciones van por la **cadena directa** (host sin `-pooler`); la app, por la del **pooler**. El modo transacción del pooler no es apto para cambios de esquema.
1. En el panel de Neon, copia las dos cadenas (con y sin *Connection pooling*).
2. En `backend/.env`, pon la del **pooler** en `DATABASE_URL` y la **directa** en `MIGRATIONS_DATABASE_URL`.
3. Ejecuta `alembic upgrade head` y arranca la app (§6). `/health` debe mostrar `"postgres": "ok"`.

En Render se hace igual, con las mismas dos variables (§8).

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
- Salud: <http://localhost:8000/health> (con las dependencias) y <http://localhost:8000/health/live> (solo el proceso; es el que consulta Render)

`--factory` hace que uvicorn llame a `create_app()`; así, importar el módulo no lee la configuración.

**¿Por qué `--loop asyncio:SelectorEventLoop` en Windows?** El driver de PostgreSQL (psycopg) no funciona con el *event loop* por defecto de Windows. Sin la opción, la app **no arranca** y muestra un mensaje que indica agregarla. En macOS y Linux no hace falta (tampoco estorba).

La app arranca aunque la BD no responda: en ese caso `/health` responde `503` con `"postgres": "error"`.

### Probar endpoints protegidos (usuario de prueba)

Los endpoints con candado necesitan un token. Sin Google Sign-In, créalo con el script (con las tablas ya creadas, §5):

```bash
python scripts/create_test_user.py --email alumno.prueba@escuela.edu.mx --name "Alumno Prueba"
```

- Imprime el `id` del usuario y un **token válido 7 días**. En Swagger, pulsa **Authorize** y pega el token (sin escribir `Bearer`). En Postman, usa *Auth → Bearer Token*.
- Volver a ejecutarlo con el mismo correo reutiliza el usuario y genera otro token.
- El token solo sirve en un servidor con el **mismo `JWT_SECRET`**. Para la API en Render, ver §8.5.
- El token es una credencial: no lo subas al repositorio ni lo pegues en `docs/PROMPTS.md`.

El login real (`POST /auth/google`) necesita `GOOGLE_CLIENT_ID` (el Web Client ID que entrega Persona C); sin él responde `503`.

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

**Contra MongoDB real** (`be-005`): sin configuración, las pruebas usan un almacén en memoria en lugar de MongoDB. Con `TEST_MONGODB_URI`, las pruebas del detalle de peleas y de las estadísticas corren también contra MongoDB, en la base `fightec_test` (se vacía en cada prueba):

```powershell
$env:TEST_MONGODB_URI = "mongodb://fightec:fightec@127.0.0.1:27017/?authSource=admin"
pytest -m mongo           # solo las variantes MongoDB
```

**Contra RabbitMQ real** (`be-006`): sin configuración, las pruebas usan un broker en memoria "caído" (`POST /fights` procesa en línea). Con `TEST_RABBITMQ_URL`, las pruebas de la cola corren también contra RabbitMQ, en colas con nombre único que borran al terminar (no tocan `fight_results`):

```powershell
$env:TEST_RABBITMQ_URL = "amqp://fightec:fightec@127.0.0.1:5672/"
pytest -m rabbitmq        # solo las variantes RabbitMQ
```

## 8. Despliegue (Render)

La API se publica en Render desde [`render.yaml`](../render.yaml) (Blueprint), en la región `ohio`, junto a Neon. Spec: [`be-007`](../docs/specs/be-007-deploy.md).

**Orden de los pasos** (la primera vez):
1. Persona C aprueba el cambio de `.github/workflows/ci.yml` en el PR, y el PR se fusiona en `main`.
2. El dueño del repositorio instala la app de Render (§8.1, paso 1).
3. Persona A crea el servicio y el *deploy hook* (§8.2).
4. El dueño del repositorio crea el secreto con el *hook* (§8.1, paso 2).

Hasta el paso 4, el trabajo `deploy` del CI termina en verde con un aviso ("Falta el secreto…") y no despliega.

### 8.1 Guía para el dueño del repositorio (MiguelAm14)

Son dos pasos en GitHub. No hace falta una cuenta de Render ni compartir ningún acceso.

1. **Instalar la app de Render solo en este repositorio** (antes de que Persona A cree el servicio):
   1. Abre <https://github.com/apps/render/installations/new> (la app *Render*, de `renderinc`; es el enlace de la documentación de Render).
   2. Elige tu cuenta (`MiguelAm14`).
   3. En **Repository access**, marca **Only select repositories** y selecciona solo `FighTec`.
   4. Pulsa **Install** (o **Save**, si ya estaba instalada).
   5. Avisa a Persona A.
2. **Crear el secreto del despliegue** (cuando Persona A te pase el *deploy hook* por mensaje privado):
   1. En el repositorio, ve a **Settings → Secrets and variables → Actions → New repository secret**.
   2. **Name:** `RENDER_DEPLOY_HOOK_URL`. **Secret:** la URL completa que te pasó Persona A.
   3. Pulsa **Add secret** y borra el mensaje donde recibiste la URL.

La URL es una credencial: quien la tenga puede disparar despliegues. No la pegues en el chat del grupo, un *issue*, un PR ni una captura. Si se filtra, Persona A la regenera en Render y repites el paso 2 con la nueva.

### 8.2 Crear el servicio (Persona A)

1. En Render: **New → Blueprint**. Conecta tu cuenta de GitHub, elige `MiguelAm14/FighTec` y la rama `main`. Render lee `render.yaml`.
2. Render pide los valores marcados con `sync: false`. Solo los pide al crear el servicio; después se cambian en **Environment**.

   | Variable | Valor |
   |---|---|
   | `DATABASE_URL` | Cadena de Neon **con** *Connection pooling* (host con `-pooler`, `sslmode=require`) |
   | `MIGRATIONS_DATABASE_URL` | Cadena de Neon **sin** *Connection pooling* (directa) |
   | `MONGODB_URI` | Cadena de Atlas (`mongodb+srv://…`) |
   | `RABBITMQ_URL` | URL AMQPS de CloudAMQP (`amqps://…`) |
   | `GOOGLE_CLIENT_ID` | El Web Client ID de Google |

   `JWT_SECRET` lo genera Render. Las demás variables vienen fijas en `render.yaml`.
3. Aplica el Blueprint. Render hace el primer despliegue. Comprueba que:
   - el log muestra la migración de Alembic y "RabbitMQ conectado";
   - `https://<servicio>.onrender.com/docs` abre Swagger;
   - `/health` responde con los tres checks en `ok`.
4. **Deploy hook:** en el servicio, ve a **Settings → Deploy Hook** y copia la URL. Pásala por mensaje privado al dueño del repositorio (§8.1, paso 2).

**Plan B**, si el repositorio no aparece en Render:
1. Ve a **New → Web Service → Public Git Repository**, con `https://github.com/MiguelAm14/FighTec`.
2. Copia a mano los valores de `render.yaml`:
   - nombre, región *Ohio*, *Root Directory* `backend`;
   - *Build Command*, *Start Command* y *Health Check Path*;
   - plan *Free* y *Auto-Deploy* desactivado;
   - todas las variables.
3. `JWT_SECRET` tiene que generarlo uno mismo:
   ```powershell
   python -c "import secrets; print(secrets.token_urlsafe(48))"
   ```

### 8.3 Despliegue continuo

- En cada *push* a `main`, el CI corre las pruebas del backend. Si pasan, el trabajo `deploy` llama al *deploy hook* y Render despliega ese commit.
- En los PR, `deploy` aparece como omitido.
- Render no despliega por su cuenta (`autoDeployTrigger: "off"`): un commit con pruebas fallidas nunca llega a producción.
- Cada arranque ejecuta `alembic upgrade head` con `MIGRATIONS_DATABASE_URL`. Si no hay migraciones nuevas, no hace nada.
- **Despliegue manual:** en Render, **Manual Deploy → Deploy latest commit**, o vuelve a ejecutar el último CI de `main` en GitHub Actions.

### 8.4 Health checks

- Render consulta `GET /health/live`, que no toca ninguna dependencia. Así no mantiene despierta a Neon, y una BD caída no provoca reinicios inútiles.
- `GET /health` sigue informando PostgreSQL, MongoDB y RabbitMQ.

### 8.5 Usuario de prueba en producción

El token tiene que firmarse con el `JWT_SECRET` de Render (en el servicio: **Environment → JWT_SECRET**). Ejecuta el script en tu equipo apuntando a Neon:

```powershell
$env:DATABASE_URL = "<cadena del pooler de Neon>"
$env:JWT_SECRET = "<JWT_SECRET de Render>"
python scripts/create_test_user.py --email alumno.prueba@escuela.edu.mx --name "Alumno Prueba"
Remove-Item Env:DATABASE_URL, Env:JWT_SECRET
```

Usa el token en **Authorize** de `https://<servicio>.onrender.com/docs`. Las mismas reglas de §6 aplican: el token es una credencial.

### 8.6 Antes de la demo

El plan gratuito de Render apaga el servicio tras unos minutos sin peticiones, y la primera petición tarda alrededor de un minuto en despertarlo. Neon también se suspende sin uso.

**Unos minutos antes de la demo:** abre `https://<servicio>.onrender.com/health` hasta que responda con los tres checks en `ok`.

## Estructura

```
app/
├── main.py          raíz de composición: create_app(), OpenAPI, routers, motor de BD
├── core/            configuración, logging y token propio (JWT); sin dependencias de otras capas
├── db/              motor de SQLAlchemy, sesiones y check de salud de PostgreSQL
├── routers/         endpoints HTTP
├── services/        lógica de negocio
├── repositories/    acceso a datos (desde be-002)
├── models/          tablas SQLAlchemy (desde be-002)
└── schemas/         modelos Pydantic de la API (lo que muestra Swagger)
migrations/          migraciones de Alembic (versions/0001_… crea users y fights)
scripts/             create_test_user.py: usuario de prueba con token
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
