# FighTec API (backend)

API REST de FighTec hecha con FastAPI. Guarda el resumen de cada pelea en PostgreSQL (Neon), el detalle en MongoDB (Atlas) y procesa los resultados con una cola de RabbitMQ (CloudAMQP).

- Contrato de la API: [`docs/API_CONTRACT.md`](../docs/API_CONTRACT.md)
- Specs del backend: [`docs/specs/`](../docs/specs/README.md); esta base corresponde a [`be-001`](../docs/specs/be-001-backend-setup.md)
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
- Con `ENVIRONMENT=production`, la app **no arranca** si faltan `DATABASE_URL`, `MONGODB_URI` o `RABBITMQ_URL`.

## 4. Servicios locales (opcional)

```bash
docker compose up -d      # PostgreSQL 17, MongoDB 8 y RabbitMQ 4
docker compose ps         # esperar a que los tres estén "healthy"
docker compose down       # detener (los datos se conservan; "down -v" los borra)
```

- Los puertos solo escuchan en `127.0.0.1`. Las credenciales son `fightec`/`fightec` y coinciden con `.env.example`; **sirven solo en local**.
- Panel de RabbitMQ: <http://localhost:15672>.
- **Si el puerto 5432 ya está ocupado** (por ejemplo, por un PostgreSQL instalado en tu equipo), detén ese servicio o cambia el puerto publicado en `docker-compose.yml` y en tu `.env`.

**Verificar las credenciales** (criterio CA-11 de `be-001`):
```bash
docker compose exec postgres psql "postgresql://fightec:fightec@localhost:5432/fightec" -c "SELECT 1"
docker compose exec mongo mongosh "mongodb://fightec:fightec@localhost:27017/?authSource=admin" --quiet --eval "db.adminCommand('ping')"
curl -u fightec:fightec http://127.0.0.1:15672/api/overview      # en PowerShell: curl.exe
docker compose port postgres 5432                                 # debe mostrar 127.0.0.1:5432
```
`psql` usa `postgresql://`; el prefijo `postgresql+psycopg://` de `.env.example` es solo para SQLAlchemy.

## 5. Correr el servidor

```bash
uvicorn app.main:create_app --factory --reload
```

- Swagger: <http://localhost:8000/docs> (la raíz `/` redirige ahí)
- ReDoc: <http://localhost:8000/redoc>
- Salud: <http://localhost:8000/health>

`--factory` hace que uvicorn llame a `create_app()`; así, importar el módulo no lee la configuración.

## 6. Pruebas

```bash
pytest
```

- La suite **no necesita Docker ni red**. Solo `pip install` necesita conexión.
- Las pruebas ignoran `backend/.env` y las variables de entorno de la app.
- Las advertencias se tratan como **errores**.
- El CI (Persona C) solo tiene que ejecutar `pip install -r requirements-dev.txt` y `pytest` dentro de `backend/`.

## Estructura

```
app/
├── main.py          raíz de composición: create_app(), OpenAPI, routers
├── core/            configuración y logging (sin dependencias de otras capas)
├── routers/         endpoints HTTP
├── services/        lógica de negocio
├── repositories/    acceso a datos (desde be-002)
├── models/          tablas SQLAlchemy (desde be-002)
└── schemas/         modelos Pydantic de la API (lo que muestra Swagger)
```

Importaciones permitidas entre capas (`tests/test_architecture.py` lo verifica en cada ejecución):

| Capa | Puede importar |
|---|---|
| `routers` | `services`, `schemas`, `core` |
| `services` | `repositories`, `models`, `schemas`, `core` |
| `repositories` | `models`, `core` |
| `models`, `schemas` | `core` |
| `core` | — |
