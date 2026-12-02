# be-001 · Base del proyecto backend (FastAPI)

| Campo | Valor |
|---|---|
| **Estado** | Borrador |
| **Etiqueta** | `SETUP` |
| **Responsable** | Persona A |
| **Revisor** | Persona A (aprobación de la spec) · Persona B o C (PR) |
| **Rama** | `feature/backend-setup` |
| **Rúbrica** | API Cloud & Swagger (15) · base para BD Cloud (10), NoSQL (+3), Colas (+3) y CI/CD (+3) |
| **Relacionado** | `API_CONTRACT.md` §1 (convenciones), §5.7 (`/health`) · `FighTec.pdf`, Persona A, punto 1 |

## 1. Contexto
No existe backend. Antes de conectar bases de datos, autenticación o colas hace falta un esqueleto ordenado por capas que arranque, documente su API en Swagger, tenga configuración por variables de entorno, se pueda probar con un solo comando y se pueda levantar localmente sin cuentas en la nube. Todas las specs siguientes (`be-002` a `be-007`) se construyen sobre esta base.

## 2. Alcance
**Incluye**
- Carpeta `backend/` con la aplicación FastAPI y sus capas.
- Configuración centralizada (`pydantic-settings`) y `backend/.env.example`.
- Metadatos de OpenAPI/Swagger y redirección de `/` a `/docs`.
- `GET /health` con la **regla de estados** del contrato y un mecanismo para registrar *checks* de dependencias. En este lote no hay ningún check registrado.
- `docker-compose.yml` con PostgreSQL, MongoDB y RabbitMQ locales.
- Dependencias fijadas, versión de Python fijada y suite de pruebas mínima.
- `backend/README.md` con instrucciones de uso.

**No incluye**
- Conexión real a PostgreSQL ni Alembic (`be-002`).
- JWT y Google (`be-003`).
- Endpoints de peleas y ranking (`be-004`).
- MongoDB (`be-005`) y RabbitMQ (`be-006`).
- Render y `render.yaml` (`be-007`).
- El workflow de CI (Persona C, `ops-003`). Esta spec solo garantiza que las pruebas corren con `pytest`.
- CORS: la app Android no es un navegador y Swagger se sirve desde el mismo origen.

## 3. Requisitos

| ID | Requisito |
|---|---|
| `SETUP-01` | El backend vive en `backend/` con los paquetes `core/`, `routers/`, `services/`, `repositories/`, `models/` y `schemas/`. Cada paquete documenta su responsabilidad en su `__init__.py`. La dependencia va en un solo sentido: `routers → services → repositories → models`; `schemas` se usa en routers y services. |
| `SETUP-02` | Toda la configuración se lee en `app/core/config.py` desde variables de entorno y, opcionalmente, desde `backend/.env`, sin importar desde qué carpeta se ejecute el servidor. El código no contiene secretos. `backend/.env.example` documenta **todas** las variables con valores de ejemplo, sin secretos reales. |
| `SETUP-03` | OpenAPI expone título, versión, descripción (cómo autenticarse, enlace al contrato) y la descripción de cada *tag* (`auth`, `users`, `fights`, `ranking`, `health`). Swagger UI está en `/docs`, ReDoc en `/redoc`, y Swagger conserva el token entre recargas (`persistAuthorization`). |
| `SETUP-04` | `GET /` redirige a `/docs` y no aparece en el esquema de OpenAPI. |
| `SETUP-05` | `GET /health` responde con la forma del contrato §5.7: `{status, version, checks}`. **Regla de estados:** todos los checks ok → `200` + `"ok"`; falla uno no crítico → `200` + `"degraded"`; falla uno crítico (PostgreSQL) → `503` + `"error"`. Sin checks registrados → `200`, `"ok"`, `checks: {}`. |
| `SETUP-06` | Los checks de `/health` corren en paralelo, cada uno con un tiempo límite de 2 s. Un check que lanza una excepción o se pasa del tiempo cuenta como fallido (`"error"`), y `/health` nunca se queda colgado. |
| `SETUP-07` | `backend/docker-compose.yml` levanta PostgreSQL 17, MongoDB 8 y RabbitMQ 4 con su panel de administración, en volúmenes con nombre. Las URLs por defecto de `.env.example` apuntan a estos servicios. |
| `SETUP-08` | Las dependencias de ejecución están fijadas con `==` en `requirements.txt`, y las de pruebas en `requirements-dev.txt`, que incluye la primera. La versión de Python (3.14) se fija en `backend/.python-version`. |
| `SETUP-09` | `pytest`, ejecutado desde `backend/`, corre toda la suite **sin servicios externos** (ni Docker ni nube). |
| `SETUP-10` | `backend/README.md` explica: requisitos, entorno virtual, instalación, `docker compose`, cómo correr el servidor y las pruebas, y la estructura de capas. |

## 4. Diseño

### Estructura
```
backend/
├── app/
│   ├── __init__.py
│   ├── main.py              # create_app(): FastAPI, metadatos OpenAPI, routers, redirección "/"
│   ├── core/
│   │   ├── __init__.py
│   │   └── config.py        # Settings (pydantic-settings) + get_settings() con caché
│   ├── routers/
│   │   ├── __init__.py
│   │   └── health.py        # GET /health
│   ├── services/
│   │   ├── __init__.py
│   │   └── health_service.py  # registro de checks + regla de estados
│   ├── schemas/
│   │   ├── __init__.py
│   │   └── health.py        # HealthResponse con ejemplo para Swagger
│   ├── repositories/__init__.py   # (vacío hasta be-002)
│   └── models/__init__.py         # (vacío hasta be-002)
├── tests/
│   ├── conftest.py          # fixture del cliente de pruebas
│   ├── test_app.py          # CA-1, CA-2, CA-3
│   └── test_health.py       # CA-4, CA-5, CA-6
├── .env.example
├── .python-version          # 3.14
├── docker-compose.yml
├── pyproject.toml           # solo configuración de pytest
├── requirements.txt
├── requirements-dev.txt
└── README.md
```
Las carpetas `db/` (conexiones) y `consumers/` (cola) se crean en `be-002` y `be-006`, cuando hagan falta.

### Configuración (`Settings`)
Se definen desde ahora **todas** las variables del proyecto, para que `.env.example` quede completo y se puedan ir creando las cuentas en la nube en paralelo. Cada spec posterior empieza a usar la suya.

| Variable | Default local | La usa |
|---|---|---|
| `ENVIRONMENT` | `development` | todas (`production` en Render) |
| `LOG_LEVEL` | `INFO` | todas |
| `DATABASE_URL` | `postgresql+psycopg://fightec:fightec@localhost:5432/fightec` | be-002 |
| `MONGODB_URI` | `mongodb://localhost:27017` | be-005 |
| `MONGODB_DB` | `fightec` | be-005 |
| `RABBITMQ_URL` | `amqp://guest:guest@localhost:5672/` | be-006 |
| `JWT_SECRET` | *(sin default seguro; ver be-003)* | be-003 |
| `JWT_EXPIRE_MINUTES` | `10080` (7 días) | be-003 |
| `GOOGLE_CLIENT_ID` | *(vacío)* | be-003 |

- `env_file` se resuelve **relativo a `backend/`**, no a la carpeta actual. El archivo que se lee es `backend/.env`.
- Las variables de entorno reales (las de Render) tienen prioridad sobre `.env`.
- Variables desconocidas se ignoran.
- `get_settings()` usa `lru_cache`, y las pruebas la reemplazan con `app.dependency_overrides`.
- Las credenciales por defecto (`fightec`/`fightec`, `guest`/`guest`) son **solo para Docker local**. En la nube todas vienen de variables de entorno.

### `/health`
- `HealthService` recibe un diccionario `nombre → check`, donde un check es una función `async` que devuelve `None` si está bien y lanza una excepción si falla, más el conjunto de nombres **críticos** (`{"postgres"}`).
- Ejecuta los checks con `asyncio.gather` y `asyncio.wait_for(timeout=2)`, y aplica la regla de `SETUP-05`.
- En este lote el registro está vacío. `be-002`, `be-005` y `be-006` agregan `postgres`, `mongo` y `rabbitmq`.
- Valores posibles de cada check: `"ok"` o `"error"`.

### OpenAPI
- `title="FighTec API"` y `version` igual a la del contrato (`1.0.0`).
- La descripción, en markdown y en español: qué es FighTec, cómo obtener y usar el token (`Authorize`), enlace a `docs/API_CONTRACT.md`.
- `openapi_tags` con una descripción por grupo, y `swagger_ui_parameters={"persistAuthorization": True}`.

### Dependencias (versiones vigentes en PyPI al 2026-12-01, todas compatibles con Python 3.14)

| Archivo | Paquete | Versión |
|---|---|---|
| `requirements.txt` | `fastapi` | 0.165.0 |
| | `uvicorn[standard]` | 0.55.0 |
| | `pydantic-settings` | 2.16.3 |
| `requirements-dev.txt` | `-r requirements.txt` | — |
| | `pytest` | 9.2.0 |
| | `httpx` | 0.29.0 |

Las dependencias de BD, Google, JWT, Mongo y la cola se agregan en sus specs.

## 5. Criterios de aceptación

- **CA-1** (`SETUP-01`): **Dado** el repositorio, **cuando** se revisa `backend/app/`, **entonces** existen los paquetes `core`, `routers`, `services`, `repositories`, `models` y `schemas`, cada uno con un docstring de responsabilidad, y ningún router importa un repositorio directamente.
- **CA-2** (`SETUP-03`): **Dado** el servidor corriendo, **cuando** se pide `/openapi.json`, **entonces** contiene título, versión `1.0.0`, la descripción y los tags `auth`, `users`, `fights`, `ranking` y `health` con su descripción. `/docs` y `/redoc` responden `200`.
- **CA-3** (`SETUP-04`): **Dado** el servidor, **cuando** se pide `GET /`, **entonces** responde una redirección a `/docs`, y `/` no aparece en `paths` de OpenAPI.
- **CA-4** (`SETUP-05`): **Dado** que no hay checks registrados, **cuando** se pide `GET /health`, **entonces** responde `200` con `{"status": "ok", "version": "1.0.0", "checks": {}}`.
- **CA-5** (`SETUP-05`): **Dado** un check crítico fallando, **cuando** se calcula la salud, **entonces** el resultado es `503` y `"error"`. **Dado** solo un check no crítico fallando, **entonces** el resultado es `200` y `"degraded"`. **Dado** que todos pasan, **entonces** el resultado es `200` y `"ok"`.
- **CA-6** (`SETUP-06`): **Dado** un check que tarda más de 2 s o lanza una excepción, **cuando** se calcula la salud, **entonces** ese check aparece como `"error"` y la respuesta llega en poco más de 2 s.
- **CA-7** (`SETUP-02`): **Dado** `DATABASE_URL` definida como variable de entorno y también en `backend/.env`, **cuando** se cargan los settings, **entonces** gana la variable de entorno. Y `git grep` no encuentra secretos reales en `backend/`.
- **CA-8** (`SETUP-07`): **Dado** Docker instalado, **cuando** se ejecuta `docker compose up -d` en `backend/`, **entonces** los tres servicios quedan corriendo y el panel de RabbitMQ abre en `http://localhost:15672`. *(Verificación manual.)*
- **CA-9** (`SETUP-08`, `SETUP-09`): **Dado** un entorno virtual nuevo con Python 3.14, **cuando** se ejecuta `pip install -r requirements-dev.txt` y luego `pytest` en `backend/`, **entonces** todas las pruebas pasan sin Docker ni red.
- **CA-10** (`SETUP-10`): **Dado** el `README.md` del backend, **cuando** alguien del equipo sigue sus pasos desde cero, **entonces** llega a ver Swagger en `http://localhost:8000/docs`. *(Verificación manual.)*

## 6. Seguridad y no funcionales
- `.env` sigue ignorado por git (ya está en el `.gitignore` raíz) y solo se versiona `.env.example`.
- No se registran valores de configuración en los logs: los URLs llevan credenciales.
- `/health` no revela detalles internos (ni mensajes de excepción ni URLs); solo `"ok"` o `"error"` por dependencia.
- Los checks tienen límite de tiempo, así que el health check de Render nunca se queda esperando.

## 7. Plan de pruebas

| Prueba | Tipo | Criterio |
|---|---|---|
| `test_layers_have_docstrings` | unitaria | CA-1 |
| `test_routers_do_not_import_repositories` | unitaria (análisis de imports) | CA-1 |
| `test_openapi_metadata_and_tags` | integración (TestClient) | CA-2 |
| `test_docs_and_redoc_available` | integración | CA-2 |
| `test_root_redirects_to_docs` | integración | CA-3 |
| `test_health_without_checks` | integración | CA-4 |
| `test_health_status_rules` (parametrizada: ok / degraded / error) | unitaria | CA-5 |
| `test_health_check_timeout_and_exception` | unitaria | CA-6 |
| `test_env_var_overrides_env_file` | unitaria | CA-7 |
| `docker compose up -d` y abrir el panel de RabbitMQ | manual | CA-8 |
| `pytest` en un entorno virtual nuevo | manual / CI | CA-9 |
| Seguir el README desde cero | manual | CA-10 |

## 8. Tareas
- [ ] Estructura de paquetes con docstrings (`SETUP-01`)
- [ ] `core/config.py` y `.env.example` (`SETUP-02`)
- [ ] `main.py` con metadatos OpenAPI y redirección (`SETUP-03`, `SETUP-04`)
- [ ] `HealthService`, esquema y router de `/health` (`SETUP-05`, `SETUP-06`)
- [ ] `docker-compose.yml` (`SETUP-07`)
- [ ] `requirements*.txt`, `.python-version`, `pyproject.toml` (`SETUP-08`)
- [ ] Pruebas en verde (`SETUP-09`)
- [ ] `backend/README.md` (`SETUP-10`)
- [ ] Entrada A-003 en `docs/PROMPTS.md`
- [ ] Estado de la spec e índice actualizados

## 9. Notas de implementación
*(Se llena al terminar el lote.)*
