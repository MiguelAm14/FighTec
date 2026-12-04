# be-001 · Base del proyecto backend (FastAPI)

| Campo | Valor |
|---|---|
| **Estado** | Verificada (v0.3) |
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
- Configuración centralizada (`pydantic-settings`), `backend/.env.example` y validación de arranque en producción.
- Metadatos de OpenAPI/Swagger y redirección de `/` a `/docs`.
- `GET /health` con la **regla de estados** del contrato y un mecanismo para registrar *checks* de dependencias. En este lote no hay ningún check registrado.
- `docker-compose.yml` con PostgreSQL, MongoDB y RabbitMQ locales, con *healthchecks*.
- Dependencias directas fijadas, versión de Python fijada para uso local y suite de pruebas aislada.
- `backend/README.md` con instrucciones de uso.

**No incluye**
- Conexión real a PostgreSQL ni Alembic (`be-002`).
- JWT y Google (`be-003`). `JWT_SECRET` y `GOOGLE_CLIENT_ID` se vuelven **obligatorios** en `be-003`.
- El botón **Authorize** de Swagger: aparece en `be-003`, cuando exista el primer endpoint protegido.
- Endpoints de peleas y ranking (`be-004`).
- MongoDB (`be-005`) y RabbitMQ (`be-006`). Las pruebas de conexión desde la aplicación a cada servicio con las URLs de `.env.example` llegan con sus checks de `/health` en `be-002`, `be-005` y `be-006`.
- Render (`be-007`). **Nota para `be-007`:** según la documentación de Render, `.python-version` se lee en la **raíz del repositorio**, y aquí el backend vive en `backend/`. En Render se fijará `PYTHON_VERSION` con la versión **completa** (p. ej. `3.14.x`). El `backend/.python-version` de esta spec es para herramientas locales.
- El workflow de CI (Persona C, `ops-003`). Esta spec solo garantiza que las pruebas corren con `pytest`.
- CORS: la app Android no es un navegador y Swagger se sirve desde el mismo origen.

## 3. Requisitos

| ID | Requisito |
|---|---|
| `SETUP-01` | El backend vive en `backend/` con los paquetes `core/`, `routers/`, `services/`, `repositories/`, `models/` y `schemas/`. Cada paquete documenta su responsabilidad en su `__init__.py`. Las importaciones entre capas respetan la matriz de §4. |
| `SETUP-02` | Toda la configuración se lee en `app/core/config.py` desde variables de entorno y, opcionalmente, desde `backend/.env`, sin importar desde qué carpeta se ejecute el servidor. Las variables de entorno tienen prioridad sobre `.env`. El código no contiene secretos. `backend/.env.example` documenta **todas** las variables con valores de ejemplo, sin secretos reales. |
| `SETUP-03` | `ENVIRONMENT` acepta `development` (default) o `production`. Con `production`, el arranque **falla** si `DATABASE_URL`, `MONGODB_URI` o `RABBITMQ_URL` no se definieron explícitamente, en lugar de usar los valores de `localhost`. El error lista los **nombres** de las variables faltantes, nunca valores. `JWT_SECRET` es **opcional** en esta spec. |
| `SETUP-04` | `LOG_LEVEL` (`DEBUG`, `INFO`, `WARNING` o `ERROR`; default `INFO`) fija, al arrancar, el nivel de los loggers de la aplicación (`app.*`), que escriben en la salida de error estándar. Un valor inválido hace fallar el arranque. |
| `SETUP-05` | OpenAPI expone título, versión, descripción y la descripción de cada *tag* (`auth`, `users`, `fights`, `ranking`, `health`). La descripción incluye el enlace **absoluto** al contrato: `https://github.com/MiguelAm14/FighTec/blob/main/docs/API_CONTRACT.md`. Swagger UI está en `/docs` y ReDoc en `/redoc`. Swagger conserva el token entre recargas (`persistAuthorization`), aunque el botón **Authorize** recién aparece en `be-003`. |
| `SETUP-06` | `GET /` redirige a `/docs` y no aparece en el esquema de OpenAPI. |
| `SETUP-07` | `GET /health` responde con la forma del contrato §5.7: `{status, version, checks}`, cada check con `"ok"` o `"error"`. **Regla de estados, con precedencia `error` > `degraded` > `ok`:** <br>• falla algún check crítico (PostgreSQL) → `503` + `"error"`, aunque también fallen no críticos; <br>• fallan solo no críticos → `200` + `"degraded"`; <br>• todos pasan → `200` + `"ok"`; <br>• sin checks registrados → `200`, `"ok"`, `checks: {}`. |
| `SETUP-08` | En OpenAPI, `/health` tiene resumen y descripción (qué revisa, la regla de estados y que Render lo usa), y declara las respuestas `200` (ejemplos `ok` y `degraded`) y `503` (ejemplo `error`) con el mismo esquema. |
| `SETUP-09` | Los checks de `/health` corren en paralelo con un tiempo límite **inyectable** (default 2 s). Un check que lanza una excepción o se pasa del tiempo cuenta como `"error"`, y la respuesta llega en **menos de *timeout* + 0.5 s** (con el default, menos de 2.5 s). |
| `SETUP-10` | **Contrato de los checks:** cada check es una función `async` **no bloqueante**. No hace E/S síncrona en el *event loop*: usa drivers asíncronos o `asyncio.to_thread`. No suprime `asyncio.CancelledError`. El límite de tiempo no puede interrumpir código que bloquea el *event loop*. Por eso este requisito es obligatorio para todo check que se agregue en specs posteriores, y sus pruebas deben incluir el caso de *timeout*. |
| `SETUP-11` | Cuando un check falla, el servidor registra un `WARNING` con el **nombre del check y el tipo de error** (p. ej. `TimeoutError`). Nunca registra el mensaje de la excepción ni URLs, porque pueden contener credenciales. |
| `SETUP-12` | `backend/docker-compose.yml` levanta `postgres:17`, `mongo:8` y `rabbitmq:4-management` en volúmenes con nombre, con **puertos publicados solo en `127.0.0.1`** y un *healthcheck* por servicio. Los tres servicios usan usuario y contraseña locales. Las URLs por defecto de `.env.example` usan esas credenciales. |
| `SETUP-13` | Las dependencias **directas** están fijadas con `==`: las de ejecución en `requirements.txt`, y las de pruebas en `requirements-dev.txt`, que incluye la primera. Las dependencias transitivas **no** se fijan; decisión explícita, ver §4. La versión de Python (3.14) se fija en `backend/.python-version` para herramientas locales. |
| `SETUP-14` | Las pruebas son **aisladas**: no leen `backend/.env` ni las variables de entorno de la aplicación que existan en la máquina, limpian la caché de `get_settings()` antes y después de cada prueba, y tratan las **advertencias como errores**. `pytest`, ejecutado desde `backend/`, encuentra el paquete `app` sin instalarlo (`pythonpath` configurado). |
| `SETUP-15` | `backend/README.md` explica: requisitos, entorno virtual (incluido el caso de un Python sin `pip`), instalación, `docker compose`, cómo correr el servidor y las pruebas, y la estructura de capas. |

## 4. Diseño

### Estructura
```
backend/
├── app/
│   ├── __init__.py
│   ├── main.py              # create_app(): raíz de composición (FastAPI, OpenAPI, logging, routers, "/")
│   ├── core/
│   │   ├── __init__.py
│   │   ├── config.py        # Settings + get_settings() con caché + validación de producción
│   │   └── logging.py       # configura los loggers app.* según LOG_LEVEL
│   ├── routers/
│   │   ├── __init__.py
│   │   └── health.py        # GET /health
│   ├── services/
│   │   ├── __init__.py
│   │   └── health_service.py  # registro de checks, timeout inyectable, regla de estados
│   ├── schemas/
│   │   ├── __init__.py
│   │   └── health.py        # HealthResponse + ejemplos ok/degraded/error
│   ├── repositories/__init__.py   # (vacío hasta be-002)
│   └── models/__init__.py         # (vacío hasta be-002)
├── tests/
│   ├── conftest.py          # aislamiento de settings y fixture del cliente
│   ├── test_architecture.py # CA-1
│   ├── test_config.py       # CA-2, CA-3, CA-4
│   ├── test_app.py          # CA-5, CA-6
│   └── test_health.py       # CA-7, CA-8, CA-9, CA-10
├── .env.example
├── .python-version          # 3.14 (local)
├── docker-compose.yml
├── pyproject.toml           # solo configuración de pytest
├── requirements.txt
├── requirements-dev.txt
└── README.md
```
Las carpetas `db/` (conexiones) y `consumers/` (cola) se crean en `be-002` y `be-006`, y se agregan a la matriz de importaciones en esas specs.

### Matriz de importaciones permitidas (`SETUP-01`)

| Paquete | Puede importar de `app.` |
|---|---|
| `core` | — (ninguna otra capa) |
| `models` | `core` |
| `schemas` | `core` |
| `repositories` | `models`, `core` |
| `services` | `repositories`, `models`, `schemas`, `core` |
| `routers` | `services`, `schemas`, `core` |
| `main.py` | cualquiera (raíz de composición) |

Cualquier otra dirección está prohibida: por ejemplo `routers → repositories`, `services → routers`, `repositories → services` o `core → services`. La prueba analiza los imports (absolutos y relativos) de todos los módulos con `ast`.

### Configuración (`Settings`)
Se definen desde ahora **todas** las variables del proyecto, para que `.env.example` quede completo y se puedan ir creando las cuentas en la nube en paralelo. Cada spec posterior empieza a usar la suya.

| Variable | Default (solo desarrollo) | Efecto / la usa |
|---|---|---|
| `ENVIRONMENT` | `development` | `production` activa la validación de arranque de `SETUP-03` |
| `LOG_LEVEL` | `INFO` | Nivel de los loggers `app.*` (`SETUP-04`) |
| `DATABASE_URL` | `postgresql+psycopg://fightec:fightec@localhost:5432/fightec` | be-002 · obligatoria en producción |
| `MONGODB_URI` | `mongodb://fightec:fightec@localhost:27017/?authSource=admin` | be-005 · obligatoria en producción |
| `MONGODB_DB` | `fightec` | be-005 |
| `RABBITMQ_URL` | `amqp://fightec:fightec@localhost:5672/` | be-006 · obligatoria en producción |
| `JWT_SECRET` | *(ninguno; opcional en be-001)* | be-003, que lo vuelve obligatorio |
| `JWT_EXPIRE_MINUTES` | `10080` (7 días) | be-003 |
| `GOOGLE_CLIENT_ID` | *(ninguno; opcional en be-001)* | be-003, que lo vuelve obligatorio |

- `env_file` se resuelve **relativo a `backend/`**, no a la carpeta actual.
- Variables desconocidas se ignoran.
- `JWT_SECRET` es `SecretStr` para que no aparezca en `repr` ni en logs.
- La validación de producción usa `model_fields_set`: un valor que vino de una variable de entorno o de `.env` cuenta como definido; uno que vino del default no. Esto ya se comprobó con `pydantic-settings` 2.16.3.
- `get_settings()` usa `lru_cache`. Hay dos formas de reemplazarla:
  - `app.dependency_overrides` solo afecta a lo que se lee con `Depends(get_settings)`;
  - lo que se lee con una llamada directa (`create_app()`, logging) se controla cambiando las variables de entorno y llamando a `get_settings.cache_clear()`. Así lo hacen las pruebas.
- Las credenciales por defecto (`fightec`/`fightec`) son **solo para Docker local**, publicado en `127.0.0.1`. En la nube todas vienen de variables de entorno.

### `/health`
- `HealthService(checks, critical, timeout=2.0)`:
  - `checks` es un diccionario `nombre → check`, donde cada check es una función `async` que termina sin devolver nada si está bien y lanza una excepción si falla, siguiendo el contrato de `SETUP-10`;
  - `critical` es `{"postgres"}`.
- Ejecución: cada check corre como una tarea, y se espera con `asyncio.wait(tareas, timeout=timeout)`. Las tareas pendientes al vencer el tiempo se cancelan **sin esperar** a que terminen. Así, un check que ignora la cancelación no retrasa la respuesta, aunque igual infringe `SETUP-10`. Ningún límite de tiempo puede interrumpir un check que bloquea el *event loop*; por eso `SETUP-10` es obligatorio.
- La instancia vive en `app.state` y el router la obtiene con `Depends(get_health_service)`. Las pruebas inyectan checks falsos y un *timeout* corto.
- En este lote el registro está vacío. `be-002`, `be-005` y `be-006` agregan `postgres`, `mongo` y `rabbitmq`.

### OpenAPI
- `title="FighTec API"` y `version` igual a la del contrato (`1.0.0`).
- La descripción, en markdown y en español: qué es FighTec, que la autenticación con token llega en `be-003`, y el enlace absoluto al contrato (`SETUP-05`).
- `openapi_tags` con una descripción por grupo, y `swagger_ui_parameters={"persistAuthorization": True}`.
- `/health` declara las respuestas `200` y `503` con ejemplos (`SETUP-08`).

### Docker local (`SETUP-12`)

| Servicio | Imagen | Puerto | Credenciales locales | Healthcheck |
|---|---|---|---|---|
| PostgreSQL | `postgres:17` | `127.0.0.1:5432` | `fightec`/`fightec`, BD `fightec` | `pg_isready` |
| MongoDB | `mongo:8` | `127.0.0.1:27017` | root `fightec`/`fightec` | `mongosh --eval "db.adminCommand('ping')"` |
| RabbitMQ | `rabbitmq:4-management` | `127.0.0.1:5672`, `127.0.0.1:15672` | `fightec`/`fightec` | `rabbitmq-diagnostics -q ping` |

MongoDB usa usuario y contraseña para parecerse a Atlas, que siempre los exige. RabbitMQ usa un usuario propio en lugar de `guest`, para no depender de la regla que solo permite a `guest` conectarse desde *localhost*.

### Dependencias (versiones vigentes en PyPI al 2026-12-02, todas compatibles con Python 3.14)

| Archivo | Paquete | Versión | Nota |
|---|---|---|---|
| `requirements.txt` | `fastapi` | 0.165.0 | Resuelve a Starlette 1.10.0 |
| | `uvicorn[standard]` | 0.55.0 | |
| | `pydantic-settings` | 2.16.3 | |
| `requirements-dev.txt` | `-r requirements.txt` | — | |
| | `pytest` | 9.2.0 | |
| | `httpx2` | 2.17.0 | El `TestClient` de Starlette 1.10 importa `httpx2` primero; con `httpx` emite `StarletteDeprecationWarning`. Publicado por `github.com/pydantic/httpx2`. Verificado: sin advertencias con Python 3.14. |

**Decisión sobre dependencias transitivas (`SETUP-13`):** se fijan solo las directas. No se agrega un *lock file* en este lote porque:
1. un `pip freeze` hecho en Windows no sirve para el Linux de Render, ya que hay dependencias que dependen de la plataforma, como `colorama` o `uvloop`;
2. un lock multiplataforma requiere sumar una herramienta al equipo (`uv` o `pip-tools`);
3. si un build falla en Render por una versión transitiva nueva, Render mantiene en línea el último despliegue exitoso, y el CI de cada PR detecta la rotura antes.

Se revisará en `be-007` (opción: `uv pip compile --universal`).

### Pruebas (`SETUP-14`)
- `pyproject.toml` → `[tool.pytest.ini_options]` con `testpaths = ["tests"]`, `pythonpath = ["."]` y `filterwarnings = ["error"]`. Cualquier excepción futura a esa regla se agrega como un `ignore` puntual y justificado.
- Fixture `autouse` en `conftest.py` que:
  1. borra las variables de la aplicación del entorno (`monkeypatch.delenv`);
  2. desactiva la lectura de `backend/.env` (`env_file` en `None`);
  3. llama a `get_settings.cache_clear()` antes y después de cada prueba.
- Las pruebas que necesitan un `.env` usan uno temporal (`tmp_path`).

## 5. Criterios de aceptación

- **CA-1** (`SETUP-01`): **Dado** el repositorio, **cuando** se revisa `backend/app/`, **entonces** existen los seis paquetes, cada uno con un docstring de responsabilidad, y **ningún** módulo importa una capa fuera de la matriz de §4. La prueba falla si se agrega, por ejemplo, un import `services → routers` o `repositories → services`.
- **CA-2** (`SETUP-02`): **Dado** `DATABASE_URL` definida como variable de entorno y también en un `.env` temporal, **cuando** se cargan los settings, **entonces** gana la variable de entorno. **Dado** el `.env` sin la variable de entorno, **entonces** se usa el valor del `.env`. Además, `git grep` no encuentra secretos reales en `backend/`.
- **CA-3** (`SETUP-03`): **Dado** `ENVIRONMENT=production` sin `DATABASE_URL`, `MONGODB_URI` ni `RABBITMQ_URL`, **cuando** se cargan los settings, **entonces** fallan, con un error que nombra las tres variables y no contiene ningún valor. **Dado** que se definen las tres, **entonces** cargan bien. **Dado** `development` sin ellas, **entonces** cargan bien con los valores locales. **Dado** que no hay `JWT_SECRET`, **entonces** los settings cargan bien en ambos entornos.
- **CA-4** (`SETUP-04`, `SETUP-14`): **Dado** `LOG_LEVEL=DEBUG`, **cuando** se crea la app, **entonces** el logger `app` queda en `DEBUG`. **Dado** `LOG_LEVEL=VERBOSE`, **entonces** los settings fallan. **Dado** un `backend/.env` real con valores distintos, **cuando** corren las pruebas, **entonces** no se usan.
- **CA-5** (`SETUP-05`): **Dado** el servidor, **cuando** se pide `/openapi.json`, **entonces** contiene título, versión `1.0.0`, una descripción con el enlace absoluto al contrato, y los tags `auth`, `users`, `fights`, `ranking` y `health` con descripción. `/docs` y `/redoc` responden `200`.
- **CA-6** (`SETUP-06`): **Dado** el servidor, **cuando** se pide `GET /`, **entonces** responde una redirección a `/docs`, y `/` no aparece en `paths` de OpenAPI.
- **CA-7** (`SETUP-07`): **Dado** que no hay checks registrados, **cuando** se pide `GET /health`, **entonces** responde `200` con `{"status": "ok", "version": "1.0.0", "checks": {}}`.
- **CA-8** (`SETUP-07`): **Dado** un conjunto de checks, **cuando** se calcula la salud, **entonces**:
  - todos pasan → `200`, `"ok"`;
  - falla solo un no crítico → `200`, `"degraded"`;
  - falla el crítico → `503`, `"error"`;
  - fallan el crítico **y** uno no crítico → `503`, `"error"` (precedencia).
- **CA-9** (`SETUP-09`, `SETUP-11`): **Dado** un *timeout* inyectado de 0.2 s y tres checks: uno que tarda 5 s, uno que lanza una excepción y uno que **ignora la cancelación**, **cuando** se calcula la salud, **entonces** los tres aparecen como `"error"`, la respuesta llega en menos de 0.7 s, y se registra un `WARNING` por check con su nombre y tipo de error, sin el texto de la excepción.
- **CA-10** (`SETUP-08`): **Dado** `/openapi.json`, **entonces** la operación `GET /health` tiene `summary` y `description`, y declara `200` y `503` con ejemplos.
- **CA-11** (`SETUP-12`): **Dado** Docker instalado, **cuando** se ejecuta `docker compose up -d` en `backend/`, **entonces** *(verificación manual)*:
  - `docker compose ps` muestra los tres servicios como `healthy`;
  - los puertos solo escuchan en `127.0.0.1`;
  - con las credenciales de `.env.example`:
    - `psql` (dentro del contenedor, por TCP) ejecuta `SELECT 1`;
    - `mongosh` (dentro del contenedor) responde a `ping` autenticado;
    - la API de administración de RabbitMQ responde desde el host en `http://127.0.0.1:15672/api/overview`.

  La conexión desde la aplicación con cada URL completa se verifica con los checks de `/health` en `be-002`, `be-005` y `be-006`.
- **CA-12** (`SETUP-13`, `SETUP-14`): **Dado** un entorno virtual nuevo con Python 3.14, **cuando** se ejecuta `pip install -r requirements-dev.txt` (requiere red), **entonces** se instala sin errores. **Cuando** luego se ejecuta `pytest` en `backend/`, **entonces** todas las pruebas pasan **sin Docker ni red**, con las advertencias tratadas como errores.
- **CA-13** (`SETUP-15`): **Dado** el `README.md` del backend, **cuando** alguien del equipo sigue sus pasos desde cero, **entonces** llega a ver Swagger en `http://localhost:8000/docs`. *(Verificación manual.)*

## 6. Seguridad y no funcionales
- `.env` sigue ignorado por git (ya está en el `.gitignore` raíz) y solo se versiona `.env.example`.
- En producción no hay valores de respaldo hacia `localhost` (`SETUP-03`).
- **Logs:** nunca contienen valores de configuración, mensajes de excepción de los checks ni URLs, porque pueden llevar credenciales. Solo nombres y tipos de error (`SETUP-11`).
- `/health` no revela detalles internos: solo `"ok"` o `"error"` por dependencia.
- Los checks tienen límite de tiempo y son no bloqueantes, así que el health check de Render nunca se queda esperando (`SETUP-09`, `SETUP-10`).
- Docker local publica sus puertos solo en `127.0.0.1` (`SETUP-12`).

## 7. Plan de pruebas

| Prueba | Tipo | Criterio |
|---|---|---|
| `test_layers_have_docstrings` | unitaria | CA-1 |
| `test_layer_imports_follow_matrix` (parametrizada por módulo) | unitaria (análisis con `ast`) | CA-1 |
| `test_env_var_overrides_env_file` / `test_env_file_used_when_no_env_var` | unitaria | CA-2 |
| `test_production_requires_connection_urls` / `test_production_error_has_no_values` / `test_development_uses_local_defaults` / `test_jwt_secret_optional` | unitaria | CA-3 |
| `test_log_level_applied` / `test_invalid_log_level_rejected` / `test_tests_ignore_real_env_file` | unitaria | CA-4 |
| `test_openapi_metadata_and_tags` / `test_docs_and_redoc_available` | integración (TestClient) | CA-5 |
| `test_root_redirects_to_docs` | integración | CA-6 |
| `test_health_without_checks` | integración | CA-7 |
| `test_health_status_rules` (parametrizada: ok / degraded / error / error + degraded) | unitaria | CA-8 |
| `test_health_timeout_exception_and_ignored_cancellation` / `test_failed_check_logging_is_safe` | unitaria | CA-9 |
| `test_health_openapi_documents_200_and_503` | integración | CA-10 |
| `docker compose up -d` y los comandos de CA-11 | manual | CA-11 |
| `pip install` + `pytest` en un entorno virtual nuevo | manual / CI | CA-12 |
| Seguir el README desde cero | manual | CA-13 |

## 8. Tareas
- [x] Estructura de paquetes con docstrings (`SETUP-01`)
- [x] `core/config.py`, `core/logging.py` y `.env.example` (`SETUP-02`, `SETUP-03`, `SETUP-04`)
- [x] `main.py` con metadatos OpenAPI y redirección (`SETUP-05`, `SETUP-06`)
- [x] `HealthService`, esquema y router de `/health` (`SETUP-07` a `SETUP-11`)
- [x] `docker-compose.yml` con healthchecks (`SETUP-12`)
- [x] `requirements*.txt`, `.python-version`, `pyproject.toml` (`SETUP-13`, `SETUP-14`)
- [x] Pruebas en verde (`SETUP-14`)
- [x] `backend/README.md` (`SETUP-15`)
- [x] Entrada A-003 en `docs/PROMPTS.md`
- [x] Estado de la spec e índice actualizados

## 9. Notas de implementación

### Decisiones tomadas al implementar (no cambian requisitos)
1. **Modo fábrica:** se arranca con `uvicorn app.main:create_app --factory`. No hay un `app` a nivel de módulo, para que importar `app.main` (por ejemplo, al recolectar las pruebas) no lea la configuración. **`be-007` debe usar `--factory` en el comando de inicio de Render.**
2. **`MissingSettingsError` hereda de `RuntimeError`:** así Pydantic no la envuelve en un `ValidationError`, cuyo texto incluiría todos los valores de entrada, URLs con credenciales incluidas.
3. **`env_ignore_empty=True`:** una variable vacía en `.env` (p. ej. `JWT_SECRET=`) equivale a no definirla. En producción, una URL vacía cuenta como faltante.
4. **Normalización:** `ENVIRONMENT` y `LOG_LEVEL` aceptan mayúsculas o minúsculas (`Production`, `debug`).
5. **Robustez extra de `HealthService`:**
   - si se cancela la petición (el cliente cierra la conexión), también se cancelan los checks en curso;
   - un check que no es `async` se reporta como `error` (`TypeError`) en lugar de romper el endpoint;
   - los checks abandonados se conservan referenciados hasta que terminan y su excepción se marca como leída. Así no hay avisos de *task destroyed* ni de *exception never retrieved*.
6. **`HealthService.register()`:** es el punto de extensión por el que `be-002`, `be-005` y `be-006` agregarán sus checks.
7. **Tipos de estado únicos:** `HealthStatus` y `CheckStatus` viven en `schemas/health.py` y el servicio los reutiliza (`services → schemas` está permitido).
8. **Idioma:** los docstrings y comentarios están en español, igual que los comentarios del código Kotlin existente; los identificadores, en inglés.
9. **Pruebas adicionales a las del plan:**
   - `test_import_checker_detects_layers`: prueba que el verificador de la matriz detecta violaciones;
   - `test_empty_values_are_ignored`, `test_production_from_env_file_counts_as_defined`, `test_production_rejects_empty_url`;
   - `test_jwt_secret_is_masked`, `test_invalid_jwt_expire_minutes_rejected`;
   - `test_configure_logging_sets_level_once`, `test_get_settings_cache_and_cache_clear`;
   - `test_swagger_persists_authorization`, `test_health_endpoint_maps_status_to_http`;
   - `test_non_async_check_counts_as_error`, `test_cancelled_request_cancels_running_checks`.

### Verificación (2026-12-02)

| Criterio | Resultado | Evidencia |
|---|---|---|
| CA-1 a CA-10 | ✅ | `pytest`: **64 pruebas en verde** (0.6 s) con advertencias como errores. Las pruebas de tiempo se repitieron 10 veces sin fallos. |
| CA-2 (`git grep`) | ✅ | En `backend/` solo aparecen las credenciales locales `fightec`/`fightec` (documentadas como solo-local) y marcadores `<usuario>:<contraseña>`. |
| CA-11 | ✅ (2026-12-03) | Ejecutado por Persona A: `docker compose up -d` y todos los comandos de verificación de `backend/README.md` §4 pasaron. Después detuvo los contenedores. |
| CA-12 | ✅ | Entorno virtual nuevo (`backend/.venv`, Python 3.14.4) e instalación de `requirements-dev.txt` sin errores (Starlette 1.10.0; `httpx` no queda instalado). La suite no hace llamadas de red por diseño (TestClient en proceso), pero **no** se ejecutó con la red deshabilitada. |
| CA-13 | ✅ (2026-12-03) | Confirmado por Persona A: el resto del equipo conoce y siguió el README del backend. Prueba previa con un servidor real (`uvicorn --factory`): `/health` → `200 {"status":"ok","version":"1.0.0","checks":{}}`; `/` → `307` a `/docs`; `/docs` → `200`; OpenAPI con los 5 tags. |
| `SETUP-03` en un arranque real | ✅ | Con `ENVIRONMENT=production` y solo `DATABASE_URL` (con contraseña), `create_app()` falla con `MissingSettingsError: … MONGODB_URI, RABBITMQ_URL`, sin el valor secreto. |

## 10. Historial de revisiones

| Versión | Fecha | Autor | Cambio |
|---|---|---|---|
| v0.1 | 2026-12-01 | Persona A (con Claude Code) | Borrador inicial. |
| v0.2 | 2026-12-02 | Persona A (revisión) + Claude Code | Cambios bloqueantes: checks no bloqueantes que no suprimen la cancelación (`SETUP-10`); `JWT_SECRET` opcional; pruebas aisladas de `.env` y del entorno, con `pythonpath` y `test_config.py`; `httpx` → `httpx2`. Recomendaciones incorporadas: `503` documentado en `/health`; enlace absoluto al contrato; puertos en `127.0.0.1` e imagen `4-management`; Authorize en `be-003`; arranque fallido en producción sin URLs; precedencia `error` > `degraded`; logging seguro de checks fallidos; efecto definido de `LOG_LEVEL` y `ENVIRONMENT`; matriz completa de imports; *timeout* inyectable con cota medible; `cache_clear()` para lecturas directas; healthchecks y verificación de credenciales; `pip install` con red y `pytest` sin red; decisión explícita sobre dependencias transitivas; nota de Python para `be-007`. |
| v0.3 | 2026-12-03 | MiguelAm14 (con Claude Code) | `SETUP-05`: el enlace absoluto al contrato apunta al repositorio nuevo (`MiguelAm14/FighTec`), porque el original quedará archivado. |
| v0.3 | 2026-12-03 | Persona A | Sin cambios de contenido. Estado → **Verificada**: CA-11 y CA-13 confirmados. |
