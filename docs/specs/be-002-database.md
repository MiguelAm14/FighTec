# be-002 · Base de datos relacional (PostgreSQL + SQLAlchemy + Alembic)

| Campo | Valor |
|---|---|
| **Estado** | Verificada (v0.2) |
| **Etiqueta** | `DB` |
| **Responsable** | Persona A |
| **Revisor** | Persona A (aprobación de la spec) · Persona B o C (PR) |
| **Rama** | `feature/backend-db` |
| **Rúbrica** | Base de Datos Cloud (10): "BD relacional en la nube integrada correctamente", sin "fallas de conexión, persistencia o seguridad". CA-15 deja evidencia contra Neon. |
| **Relacionado** | `API_CONTRACT.md` §7 (modelo de datos) · `be-001` (`SETUP-03`, `SETUP-10`, `SETUP-14`, matriz de capas) · `FighTec.pdf`, Persona A, punto 2 |

## 1. Contexto
`be-001` dejó el esqueleto sin persistencia. Esta spec agrega la capa de datos relacional sobre la que se construyen el inicio de sesión (`be-003`), las peleas y el ranking (`be-004`) y el consumidor de la cola (`be-006`). Comprende:
- conexión asíncrona a PostgreSQL (Neon en la nube, Docker en local);
- las tablas `users` y `fights` del contrato, con su integridad garantizada en la propia BD;
- migraciones versionadas con Alembic;
- repositorios básicos;
- el check `postgres` de `/health`.

**Hallazgos verificados antes de escribir esta spec** (2026-12-02, en un entorno temporal con Python 3.14.4):
1. **psycopg en modo async no funciona con el event loop por defecto de Windows** (`ProactorEventLoop`): lanza `InterfaceError: Psycopg cannot use the 'ProactorEventLoop'`. Con `SelectorEventLoop` sí funciona. uvicorn 0.55 usa `ProactorEventLoop` en Windows salvo con `--reload`, y acepta un loop propio con `--loop asyncio:SelectorEventLoop`. En Linux (Render, CI) el problema no existe.
2. **SQLAlchemy 2.1 ya no instala `greenlet` por defecto**, y su capa asíncrona lo necesita: hay que pedir `sqlalchemy[asyncio]`. Hay *wheels* para Python 3.14 en Windows y Linux, tanto de `greenlet` 3.5.6 como de `psycopg-binary` 3.3.9.
3. **El pooler de Neon** (PgBouncer en modo transacción) solo admite *prepared statements* con psycopg ≥ 3.2, PgBouncer ≥ 1.22 **y** libpq ≥ 17. Desactivarlos (`prepare_threshold=None`) hace que la app funcione igual con la cadena directa o con la del pooler.
4. En el plan gratuito, **Neon suspende la base tras 5 minutos sin actividad**, y la primera consulta tarda unos cientos de milisegundos más. Las conexiones abiertas antes de la suspensión mueren.
5. El plugin de pruebas de **AnyIO** (ya instalado como dependencia de Starlette) corre pruebas async sobre `SelectorEventLoop` y con aiosqlite, con las advertencias tratadas como errores.

**Hallazgos de la revisión de la v0.1** (2026-12-03, Persona A con Claude Sonnet 5.5, reproducidos en copias del código):

6. **`alembic check` / `compare_metadata` no detecta `CHECK` ni valores por defecto.** Tras borrar todos los `CHECK` y `server_default` de una migración generada, no reportó cambios ni en SQLite ni en PostgreSQL. Sí detectó la falta de `ON DELETE CASCADE`. Probar restricciones sobre un esquema de `create_all` deja sin probar el esquema que recibe producción.
7. **`echo=False` no saca los datos personales de los errores.** El `IntegrityError` de un usuario duplicado incluía el correo en ambos motores. `hide_parameters=True` lo quitó, pero el `DETAIL` de PostgreSQL sigue mostrando el `google_sub` duplicado, así que **el mensaje de un error de BD tampoco puede registrarse**.
8. **La regla de TLS rompe 3 pruebas de `be-001`** (`tests/test_config.py`), porque sus URLs de producción no tienen `sslmode`. Además, el `TestClient` de Starlette ejecuta el *lifespan* sobre `ProactorEventLoop` en Windows (lo confirmó Claude Code con Python 3.14.4). Por eso, toda prueba que cree la app sin inyectar un motor construiría un motor psycopg y chocaría con la guarda de `DB-04`.
9. **Un puerto cerrado no prueba el *timeout*.** Con un puerto cerrado, el check falla en 0.00 s con `OperationalError`. Con un servidor que acepta la conexión y nunca responde, falla por `TimeoutError` a los 0.30 s (*timeout* de 0.3 s). El diseño de `/health` manejó bien ambos casos, en asyncio y en uvloop.

## 2. Alcance
**Incluye**
- Motor asíncrono y fábrica de sesiones (`app/db/`), creados al arrancar la app y cerrados al apagarla.
- Normalización de `DATABASE_URL` y exigencia de TLS en producción.
- Detección temprana del event loop incompatible en Windows.
- Modelos `User` y `Fight` (`app/models/`) con restricciones, índices y fechas siempre en UTC.
- Alembic: configuración y migración inicial.
- Repositorios `UserRepository` y `FightRepository` con operaciones básicas.
- Check `postgres` (crítico) registrado en `/health`.
- Pruebas sobre SQLite siempre, y sobre PostgreSQL real cuando se define `TEST_DATABASE_URL`, en ambos casos sobre el esquema que crea la migración.
- Errores de BD y `repr(Settings)` sin datos personales ni credenciales.
- Base `fightec_test` en Docker local y actualización del README.
- **Verificación manual contra Neon** (CA-15): crear el proyecto, migrar por la conexión directa y ver `/health` en verde por la conexión del pooler.

**No incluye**
- Alta o actualización del usuario a partir de Google (`upsert`): `be-003`.
- Historial paginado y consulta de ranking: `be-004`.
- Inserción idempotente por `fightId` para el consumidor de la cola: `be-006`.
- Dependencias FastAPI de sesión por petición y política de transacciones en services: `be-003`, con el primer endpoint que use la BD.
- Ejecutar las migraciones en Render y definir su `healthCheckPath`: `be-007` (ver §4, "Pendientes para `be-007`").
- El servicio de PostgreSQL en el CI: lo agrega Persona C en `.github/workflows/ci.yml`; Persona A se lo solicita. Esta spec deja lista la variable `TEST_DATABASE_URL` para usarlo. Mientras no exista, las variantes PostgreSQL aparecen como *skipped* en el CI.

## 3. Requisitos

| ID | Requisito |
|---|---|
| `DB-01` | La app usa un **motor asíncrono** de SQLAlchemy creado a partir de `DATABASE_URL`. <br>**Siempre:** `echo=False` y `hide_parameters=True` (`DB-14`). <br>**Para PostgreSQL** (driver psycopg), además: <br>• `pool_pre_ping=True` y `pool_recycle=240` s, menos que los 5 min tras los que Neon suspende; <br>• `pool_size=5`, `max_overflow=5` y `pool_timeout=5` s (el valor por defecto, 30 s, retiene la petición demasiado tiempo si el pool se agota); <br>• `connect_timeout=5` s; <br>• `prepare_threshold=None` (compatible con la cadena directa y con la del pooler de Neon); <br>• `application_name=fightec-api`. <br>**Para SQLite** (solo pruebas): `PRAGMA foreign_keys=ON` en cada conexión, porque SQLite no aplica las FK sin esa instrucción. <br>Crear el motor **no abre conexiones**: la app arranca aunque la BD no responda. Al apagarse, la app cierra (`dispose`) el motor que creó ella misma; un motor inyectado lo cierra quien lo inyectó. |
| `DB-02` | `DATABASE_URL` acepta los esquemas `postgres://` y `postgresql://`, que se normalizan a `postgresql+psycopg://`. Así se puede pegar tal cual la cadena que entrega Neon. El resto de la URL (credenciales, host, parámetros como `sslmode` o `channel_binding`) no cambia. Los demás esquemas (p. ej. `sqlite+aiosqlite://` en pruebas) no se tocan. |
| `DB-03` | Con `ENVIRONMENT=production`, `DATABASE_URL` debe pedir TLS: `sslmode=require`, `verify-ca` o `verify-full`. Si no, el arranque **falla** con `InvalidSettingsError`. El error nombra la variable y los valores de `sslmode` aceptados, nunca la URL. En desarrollo no se exige. Se valida **después** de la regla de variables faltantes de `SETUP-03`: si falta alguna, el error sigue siendo `MissingSettingsError`. **Cambia el comportamiento de `SETUP-03`:** una configuración de producción que antes cargaba sin `sslmode` ahora falla (ver §4, "Ajustes a pruebas de `be-001`"). |
| `DB-04` | Si el driver es psycopg y el event loop en ejecución es `ProactorEventLoop` (Windows), la app **falla al arrancar** con un mensaje que explica la solución: `--loop asyncio:SelectorEventLoop`. Sin esta guarda, el error aparecería después, como un `InterfaceError` críptico en `/health`. |
| `DB-05` | **Modelos.** La clase base vive en `app/models/base.py`, con una convención de nombres para las restricciones, de modo que las migraciones generen nombres deterministas. Las tablas y columnas son **exactamente** las del contrato §7 (detalle en §4). Las fechas se guardan como `timestamptz` con valor por defecto `now()` en la BD, y **siempre se leen como `datetime` con zona UTC**, sin importar el motor (`UTCDateTime`). |
| `DB-06` | **La integridad la garantiza la BD**, como segunda línea detrás de la validación de la API: <br>• `NOT NULL` en todas las columnas salvo `avatar_url`; <br>• `users.google_sub` único; <br>• FK `fights.user_id → users.id` con `ON DELETE CASCADE`; <br>• `CHECK`: `player_char_id`, `enemy_char_id` y `arena_id ≥ 1`; `duration_sec` entre 0 y 3600; `hp_left` entre 0 y 100. <br>Estas garantías se prueban **sobre el esquema que crea la migración**, no sobre `create_all` (hallazgo 6). |
| `DB-07` | Índices: el único de `users.google_sub` y uno compuesto `fights(user_id, created_at)` para el historial. |
| `DB-08` | **Alembic**, en `backend/migrations/` con `backend/alembic.ini`: <br>• una migración inicial crea ambas tablas, con sus restricciones e índices; <br>• `env.py` toma la URL de `Settings`, o la que inyecten las pruebas en `config.attributes`, **nunca de `alembic.ini`**. Crea el motor pasándole la URL directamente y **nunca** usa `config.set_main_option`: `ConfigParser` interpreta el `%` de las contraseñas codificadas y su error mostraría la URL; <br>• usa un motor **síncrono**, por lo que no le afecta el event loop; <br>• configura el logging desde `alembic.ini` **solo** al ejecutarse desde la CLI, y con `disable_existing_loggers=False`. Llamado desde las pruebas, no toca el logging: el `env.py` por defecto desactiva los loggers de la app y cambia los handlers de la raíz; <br>• `alembic.ini` conserva `path_separator`: sin esa clave, Alembic emite una advertencia y las pruebas fallan (`filterwarnings = error`); <br>• `render_as_batch` está activo para SQLite; <br>• `upgrade head` y `downgrade base` funcionan en una BD vacía. |
| `DB-09` | Una prueba comprueba que, después de `alembic upgrade head`, el esquema coincide con los modelos (sin diferencias en `compare_metadata`): tablas, columnas, tipos, nulabilidad, índices, únicos y FK. Como `compare_metadata` no ve `CHECK` ni valores por defecto, esos se cubren por comportamiento: las pruebas de restricciones (CA-6) y de repositorios (CA-8) corren sobre el esquema de la migración. |
| `DB-10` | **Repositorios** en `app/repositories/`: <br>• `UserRepository`: `add`, `get_by_id`, `get_by_google_sub`; <br>• `FightRepository`: `add`, `get_by_id`. <br>Reciben un `AsyncSession` y **nunca hacen `commit`**: la transacción la define quien los llama. Pueden hacer `flush` para obtener IDs o hacer aparecer los errores de integridad. |
| `DB-11` | `create_app()` registra en `/health` el check **`postgres`** (crítico), que ejecuta `SELECT 1` con el motor y cumple el contrato de checks (`SETUP-10`), incluido el caso de *timeout*. Si se inyecta un `HealthService`, `create_app()` **no** registra checks por defecto: quien lo inyecta controla qué se revisa. |
| `DB-12` | **Pruebas en dos motores:** <br>• las pruebas de repositorios, restricciones y migraciones corren **siempre** sobre SQLite (archivo temporal) y, **además**, sobre PostgreSQL cuando existe `TEST_DATABASE_URL`; si no existe, esas variantes se reportan como *skipped*; <br>• el esquema de esas pruebas lo crea `alembic upgrade head`; <br>• las pruebas sobre PostgreSQL **se niegan a correr** si el nombre de la base no termina en `_test`; <br>• **toda prueba que cree la app le inyecta un motor SQLite**, para que ninguna construya un motor psycopg por accidente; <br>• toda fixture que crea un motor lo cierra (`dispose`) al terminar; <br>• las pruebas async usan el plugin de AnyIO sobre `SelectorEventLoop`; <br>• sin `TEST_DATABASE_URL`, `pytest` sigue sin necesitar Docker ni red (`SETUP-14`). |
| `DB-13` | `docker compose` crea también la base `fightec_test` mediante un script de inicialización. El README documenta: <br>• el comando de Windows para desarrollo; <br>• cómo aplicar migraciones, en local y en Neon (por la conexión directa); <br>• cómo correr las pruebas contra PostgreSQL; <br>• cómo crear `fightec_test` a mano si el volumen ya existía. |
| `DB-14` | **Sin datos personales ni credenciales en logs ni en mensajes de error.** <br>• Eco de SQL desactivado y parámetros ocultos en los errores (`DB-01`). <br>• De un error de BD se registra **solo el tipo**, nunca el mensaje: el `DETAIL` de PostgreSQL incluye valores, como el `google_sub` duplicado. <br>• La app no registra sentencias, parámetros ni URLs. |
| `DB-15` | `repr()` y `str()` de `Settings` **no muestran** `database_url`, `mongodb_uri` ni `rabbitmq_url`, porque llevan contraseñas en la nube (`Field(repr=False)`). Su valor sigue disponible para el código que lo necesita. |

## 4. Diseño

### Estructura (archivos nuevos y modificados)
```
backend/
├── app/
│   ├── main.py                    # (mod) motor + sessionmaker en app.state, lifespan, check postgres, guarda del loop
│   ├── core/config.py             # (mod) normalización y TLS de DATABASE_URL, InvalidSettingsError, repr=False en URLs
│   ├── db/                        # (nuevo) infraestructura de BD: solo importa core
│   │   ├── __init__.py
│   │   ├── engine.py              # create_engine_from_url(), create_session_factory(), ensure_compatible_event_loop()
│   │   └── health.py              # make_postgres_check(engine)
│   ├── models/
│   │   ├── __init__.py            # (mod) exporta Base, User, Fight (Alembic importa Base.metadata)
│   │   ├── base.py                # Base + convención de nombres + UTCDateTime
│   │   ├── user.py
│   │   └── fight.py
│   └── repositories/
│       ├── user_repository.py
│       └── fight_repository.py
├── migrations/                    # (nuevo) Alembic
│   ├── env.py
│   ├── script.py.mako
│   └── versions/0001_create_users_and_fights.py
├── docker/postgres-init/01-create-test-db.sql   # (nuevo) CREATE DATABASE fightec_test
├── alembic.ini                    # (nuevo) sin URL, con path_separator
├── docker-compose.yml             # (mod) monta el script de inicialización
├── requirements.txt               # (mod)
├── requirements-dev.txt           # (mod)
├── pyproject.toml                 # (mod) marcador "postgres"
├── README.md                      # (mod)
└── tests/
    ├── conftest.py                # (mod) BD migradas SQLite/PostgreSQL, motor y sesión, app con motor SQLite, anyio_backend
    ├── test_architecture.py       # (mod) agrega la capa db
    ├── test_config.py             # (mod) URLs de producción con sslmode=require; create_app con motor inyectado
    ├── test_health.py             # (mod) toda app recibe un motor SQLite; CA-7 de be-001 inyecta un HealthService vacío
    ├── test_db_config.py          # CA-1 a CA-4, CA-14
    ├── test_models.py             # CA-5, CA-6, CA-13
    ├── test_migrations.py         # CA-7
    ├── test_repositories.py       # CA-8
    └── test_health_postgres.py    # CA-9
```
Se usa la carpeta `migrations/` y no `alembic/` para que no se confunda con el paquete `alembic` instalado.

### Matriz de importaciones (actualiza la de `be-001` §4)

| Paquete | Puede importar de `app.` |
|---|---|
| `db` *(nuevo)* | `core` |
| `models` | `core` *(sin cambios: la clase base vive en `models/base.py`)* |
| `repositories` | `models`, `core` *(sin cambios: `AsyncSession` viene de SQLAlchemy, no de `app.db`)* |
| `main.py` | cualquiera (raíz de composición) |

Ninguna capa importa `db` en este lote; solo `main.py`. La forma en que los routers obtendrán una sesión se define en `be-003`.

### Modelo de datos

**`users`**

| Columna | Tipo | Restricciones |
|---|---|---|
| `id` | `Integer` | PK, autoincremental |
| `google_sub` | `String(255)` | `NOT NULL`, `UNIQUE` (`uq_users_google_sub`) |
| `email` | `String(320)` | `NOT NULL` (no es único: la identidad es `google_sub`) |
| `name` | `String(255)` | `NOT NULL` |
| `avatar_url` | `String(2048)` | nullable |
| `created_at` | `UTCDateTime` (`timestamptz`) | `NOT NULL`, default `now()` |

**`fights`**

| Columna | Tipo | Restricciones |
|---|---|---|
| `id` | `Uuid` (UUID nativo en PostgreSQL) | PK. Lo genera la API (`fightId`); `uuid4` es el valor de respaldo |
| `user_id` | `Integer` | `NOT NULL`, FK → `users.id` `ON DELETE CASCADE` |
| `player_char_id` | `Integer` | `NOT NULL`, `CHECK (≥ 1)` |
| `enemy_char_id` | `Integer` | `NOT NULL`, `CHECK (≥ 1)` |
| `arena_id` | `Integer` | `NOT NULL`, `CHECK (≥ 1)` |
| `player_won` | `Boolean` | `NOT NULL` |
| `duration_sec` | `Integer` | `NOT NULL`, `CHECK (0 – 3600)` |
| `hp_left` | `Integer` | `NOT NULL`, `CHECK (0 – 100)` |
| `created_at` | `UTCDateTime` (`timestamptz`) | `NOT NULL`, default `now()` |

Índice `ix_fights_user_id_created_at` sobre `(user_id, created_at)`.

**Convención de nombres:** `pk_%(table_name)s`, `uq_%(table_name)s_%(column_0_name)s`, `ix_%(column_0_label)s`, `ck_%(table_name)s_%(constraint_name)s` y `fk_%(table_name)s_%(column_0_name)s_%(referred_table_name)s`.

**`UTCDateTime`:** `TypeDecorator` sobre `DateTime(timezone=True)`.
- Al **escribir**, exige un `datetime` con zona y lo convierte a UTC.
- Al **leer**, devuelve un `datetime` con zona UTC. Si el motor lo devuelve sin zona, como SQLite, se interpreta como UTC.

Así `be-003` y `be-004` pueden serializar siempre como `"…Z"`, tal como pide el contrato.

### Motor y sesiones (`app/db/engine.py`)
- `create_engine_from_url(url)`: aplica `echo=False` y `hide_parameters=True` siempre. Según el dialecto, agrega las opciones de PostgreSQL o activa `PRAGMA foreign_keys=ON` en SQLite (`DB-01`). Las pruebas también crean sus motores SQLite con esta función, así prueban la misma configuración que usa la app.
- `create_session_factory(engine)`: `async_sessionmaker(engine, expire_on_commit=False)`.
- `ensure_compatible_event_loop(engine)`: implementa `DB-04`. Se llama en el *lifespan*, ya con el loop corriendo.
- `create_app(*, engine=None, health_service=None)`:
  1. si no recibe un motor, lo crea a partir de los settings;
  2. guarda `engine` y `session_factory` en `app.state`;
  3. registra el check `postgres` si **no** se inyectó un `HealthService`;
  4. en el *lifespan*, ejecuta la guarda del loop al arrancar y hace `dispose()` al apagar, solo si el motor lo creó la app.

### Configuración (`app/core/config.py`)
- `InvalidSettingsError(RuntimeError)` es la nueva clase base de los errores de configuración. `MissingSettingsError` pasa a heredar de ella y sigue siendo un `RuntimeError`, así que no cambia el comportamiento de `be-001`.
- Un validador de `database_url` aplica `DB-02`.
- La validación de producción agrega `DB-03` después de la de variables faltantes, con el mismo cuidado de no incluir valores en el mensaje.
- `database_url`, `mongodb_uri` y `rabbitmq_url` se declaran con `Field(repr=False)` (`DB-15`). No se usa `SecretStr` porque obligaría a llamar `get_secret_value()` en cada uso y no protege más que esto para `repr`/`str`.
- **No se agregan variables nuevas.** `TEST_DATABASE_URL` es solo para pruebas y la lee `tests/conftest.py`; no forma parte de `Settings`.

### Alembic
- `alembic.ini` apunta a `migrations/`, conserva `path_separator = os` y **no** tiene `sqlalchemy.url`.
- `env.py`:
  - resuelve la URL en este orden: `config.attributes["database_url"]` (pruebas), luego `get_settings().database_url`;
  - la convierte a su variante síncrona: `postgresql+psycopg` funciona igual en modo síncrono, y `sqlite+aiosqlite` pasa a `sqlite`;
  - crea el motor con esa URL directamente (`create_engine(url, poolclass=NullPool)`), sin pasar por `config.set_main_option`;
  - llama a `fileConfig(config.config_file_name, disable_existing_loggers=False)` solo si `config.attributes.get("configure_logger", True)`; las pruebas pasan `False`;
  - usa `Base.metadata` de `app.models`, `compare_type=True` y `render_as_batch` en SQLite. No se activa `compare_server_default`: compara texto SQL, da falsos positivos entre motores, y los valores por defecto ya se prueban por comportamiento (`DB-09`).
- La migración `0001_create_users_and_fights` se escribe y revisa a mano, partiendo de `--autogenerate`. Incluye un `downgrade()` completo.

### Comando de desarrollo
```
uvicorn app.main:create_app --factory --reload --loop asyncio:SelectorEventLoop
```
- `--loop asyncio:SelectorEventLoop` es necesario en Windows y no hace daño en Linux.
- En Render (Linux) se usará el loop por defecto (ver "Pendientes para `be-007`").

### Pruebas
- `anyio_backend` es una fixture de sesión que devuelve `("asyncio", {"loop_factory": asyncio.SelectorEventLoop})`.
- **BD migradas** (fixtures de sesión, síncronas, con Alembic programático y `configure_logger=False`):
  - **sqlite:** `alembic upgrade head` sobre un archivo plantilla en un directorio temporal; cada prueba recibe una **copia** del archivo, así empieza siempre con el esquema de la migración y sin datos;
  - **postgres:** usa `TEST_DATABASE_URL`, y se marca *skipped* si no existe. Si el nombre de la base no termina en `_test`, la fixture **falla** con un mensaje claro antes de conectarse. Al empezar la sesión vacía la base y ejecuta `upgrade head`; cada prueba vacía las tablas al terminar (`TRUNCATE … RESTART IDENTITY CASCADE`).
- Fixture `db_engine`, parametrizada `["sqlite", "postgres"]`: crea el motor con `create_engine_from_url()` sobre la BD migrada y lo cierra con `dispose()` al terminar. Fixture `db_session` encima de ella.
- **Las pruebas de migración** (CA-7) usan su propio archivo SQLite vacío. En PostgreSQL ejecutan `downgrade base` y `upgrade head` sobre `TEST_DATABASE_URL` y dejan la base en `head` al terminar.
- **App en pruebas:** la fixture `client` y toda prueba que llame a `create_app()` le inyectan un motor SQLite, que la fixture cierra al terminar (`DB-12`).
- **Servidor mudo para CA-9:** un socket de `127.0.0.1` en `listen()` que nunca llama a `accept()`. El sistema operativo completa la conexión TCP y psycopg queda esperando la respuesta del servidor.
- Marcador `postgres` en `pyproject.toml`, para poder ejecutar solo esas pruebas: `pytest -m postgres`.
- **Ajustes a pruebas de `be-001`:**
  - `tests/test_config.py`: las URLs de producción incluyen `sslmode=require` (`DB-03` cambia el comportamiento de `SETUP-03`; sin el ajuste fallan 3 pruebas). `test_log_level_applied_by_create_app` inyecta un motor SQLite;
  - `tests/test_health.py`: `test_health_without_checks` inyecta un `HealthService()` vacío, porque la app por defecto ahora registra `postgres`; `test_health_endpoint_maps_status_to_http` inyecta un motor SQLite (en Windows, sin él, chocaría con la guarda de `DB-04`);
  - la fixture `client` crea la app con un motor SQLite;
  - `test_architecture.py` agrega la capa `db` a la matriz.

### Pendientes para `be-007`
Se anotan aquí para no perderlos; se resuelven en la spec de despliegue.
1. **Loop en Render:** verificar que psycopg funciona con el loop por defecto (uvloop); si no, fijar `--loop asyncio`.
2. **El *health check* de Render mantiene Neon despierto.** Si Render consulta `/health` cada pocos segundos, el `SELECT 1` impide que Neon se suspenda y consume horas de cómputo del plan gratuito. Opciones: un `healthCheckPath` de *liveness* que no toque la BD, o guardar el resultado del check unos segundos.
3. **Render reinicia instancias cuyo *health check* falla** de forma sostenida. Reiniciar la API no arregla una BD caída, así que conviene que el `healthCheckPath` de Render dependa solo del proceso (mismo remedio que el punto 2), y que `/health` siga informando las dependencias.
4. **Migraciones por la conexión directa de Neon**, no por la del pooler: el modo transacción de PgBouncer no es apto para DDL ni para el bloqueo de Alembic. Decidir cómo recibe Render la cadena directa (p. ej. una variable aparte solo para migrar).
5. `PYTHON_VERSION` completa y `.python-version` (ya anotado en `be-001`).

## 5. Criterios de aceptación

- **CA-1** (`DB-01`, `DB-14`): **Dado** `DATABASE_URL` de PostgreSQL, **cuando** se crea la app, **entonces** el motor tiene las opciones de `DB-01` (`echo=False`, `hide_parameters=True`, `pool_pre_ping`, `pool_recycle=240`, `pool_size=5`, `max_overflow=5`, `pool_timeout=5`, `connect_timeout=5`, `prepare_threshold=None`, `application_name`) y **no se abrió ninguna conexión**. **Dado** un motor SQLite creado con `create_engine_from_url()`, **entonces** `PRAGMA foreign_keys` vale `1` y `hide_parameters` está activo.
- **CA-2** (`DB-02`): **Dado** `DATABASE_URL` con `postgres://…`, `postgresql://…` o `postgresql+psycopg://…`, **cuando** se cargan los settings, **entonces** queda `postgresql+psycopg://…`, con la misma información de conexión y los mismos parámetros (`sslmode`, `channel_binding`). **Dado** `sqlite+aiosqlite:///…`, **entonces** queda igual.
- **CA-3** (`DB-03`): **Dado** `ENVIRONMENT=production`, todas las URLs definidas y `DATABASE_URL` sin `sslmode` o con `sslmode=disable`, **cuando** se cargan los settings, **entonces** fallan con `InvalidSettingsError`, y el mensaje nombra `DATABASE_URL` y los valores aceptados sin incluir la URL. **Dado** `sslmode=require` (o `verify-full`), **entonces** cargan bien. **Dado** `development` sin `sslmode`, **entonces** cargan bien. **Dado** `production` con una URL faltante y `DATABASE_URL` sin `sslmode`, **entonces** el error sigue siendo `MissingSettingsError`.
- **CA-4** (`DB-04`): **Dado** Windows, un motor psycopg y un `ProactorEventLoop`, **cuando** se ejecuta la guarda, **entonces** falla con un mensaje que menciona `--loop asyncio:SelectorEventLoop`. **Dado** un `SelectorEventLoop`, o un motor SQLite, **entonces** no falla. *(La variante Proactor solo corre en Windows; en otros sistemas se reporta como skipped.)*
- **CA-5** (`DB-05`, `DB-07`): **Dado** `Base.metadata`, **entonces** las tablas, columnas, tipos, nulabilidad, la clave única, la FK con `CASCADE`, los `CHECK` y los índices coinciden con §4, y los nombres siguen la convención. **Dado** un registro guardado, **cuando** se lee, **entonces** `created_at` es un `datetime` con zona UTC, en ambos motores.
- **CA-6** (`DB-06`, `DB-09`): **Dado** el esquema creado por `alembic upgrade head` y cada violación (un ID `< 1`, `duration_sec` fuera de 0–3600, `hp_left` fuera de 0–100, un `google_sub` repetido, una FK a un usuario inexistente o un campo obligatorio nulo), **cuando** se hace `flush`, **entonces** se lanza `IntegrityError`. **Dado** un usuario con peleas, **cuando** se borra, **entonces** sus peleas se borran en cascada. En ambos motores.
- **CA-7** (`DB-08`, `DB-09`): **Dado** una BD vacía, **cuando** se ejecuta `alembic upgrade head`, **entonces** existen `users`, `fights` y `alembic_version`, y `compare_metadata` contra los modelos no reporta diferencias. **Cuando** luego se ejecuta `alembic downgrade base`, **entonces** solo queda `alembic_version`. En SQLite siempre, y en PostgreSQL con `TEST_DATABASE_URL`, donde también se comparan los tipos. Ejecutar la migración desde las pruebas no cambia el nivel ni los handlers del logger `app`, ni emite advertencias.
- **CA-8** (`DB-10`, `DB-09`): **Dado** un `AsyncSession` sobre el esquema creado por `alembic upgrade head`:
  - `UserRepository.add` y luego `get_by_id` / `get_by_google_sub` devuelven el mismo usuario, con `id` y `created_at` asignados por la BD;
  - `FightRepository.add` con un UUID dado conserva ese UUID, y la BD asigna `created_at`;
  - **dado** un `add` seguido de `rollback`, nada queda guardado, porque los repositorios no hacen `commit`;
  - `get_*` de un ID inexistente devuelve `None`.

  En ambos motores.
- **CA-9** (`DB-11`): **Dado** la app con un motor que responde, **cuando** se pide `/health`, **entonces** `200` con `checks.postgres = "ok"`. **Dado** un *timeout* de salud de 0.3 s y `connect_timeout=5`:
  - con un motor que apunta a un puerto cerrado de `127.0.0.1`, **entonces** `503`, `status: "error"` y `checks.postgres = "error"`;
  - con un motor que apunta a un servidor local que acepta la conexión y nunca responde, **entonces** `503`, `checks.postgres = "error"`, respuesta en **menos de 0.8 s**, y el log registra `TimeoutError` sin la URL.

  **Dado** un `HealthService` inyectado, **entonces** no se registra `postgres`.
- **CA-10** (`DB-12`): **Dado** que no existe `TEST_DATABASE_URL`, **cuando** se ejecuta `pytest`, **entonces** todo pasa, las variantes PostgreSQL aparecen como *skipped*, y no se usa Docker ni red. **Dado** `TEST_DATABASE_URL` con una base cuyo nombre no termina en `_test` (p. ej. `fightec` o `latest`), **entonces** las variantes PostgreSQL fallan con un mensaje que explica la regla, sin conectarse a la base.
- **CA-11** (`DB-12`, `DB-13`): **Dado** `docker compose up -d` y `TEST_DATABASE_URL=postgresql+psycopg://fightec:fightec@127.0.0.1:5432/fightec_test`, **cuando** se ejecuta `pytest`, **entonces** todas las pruebas pasan, incluidas las variantes PostgreSQL. *(Verificación manual. Además confirma, desde el host y con el driver real, las credenciales de `.env.example`.)*
- **CA-12** (`DB-08`, `DB-13`): **Dado** Docker local y `backend/.env` con la `DATABASE_URL` de ejemplo, **cuando** se ejecuta `alembic upgrade head` y luego el comando de desarrollo, **entonces** se crean las tablas, la salida de Alembic se ve en la consola y `/health` responde `{"status": "ok", …, "checks": {"postgres": "ok"}}`. *(Verificación manual.)*
- **CA-13** (`DB-14`): **Dado** un usuario guardado con un correo, **cuando** se agrega otro con el mismo `google_sub` y se hace `flush`, **entonces** se lanza `IntegrityError` y **el correo no aparece** en `str()` del error. En ambos motores. **Dado** el código de `app/`, **entonces** ningún log de un error de BD incluye su mensaje (lo cubre la prueba de logging del check de CA-9).
- **CA-14** (`DB-15`): **Dado** `Settings` con URLs que llevan contraseña, **cuando** se evalúan `repr(settings)` y `str(settings)`, **entonces** no contienen las contraseñas ni las URLs, y `settings.database_url` sigue devolviendo la URL completa.
- **CA-15** (`DB-01`, `DB-02`, `DB-08`, `DB-11`): **Dado** un proyecto en Neon, **cuando** se ejecuta `alembic upgrade head` con la cadena **directa** en `DATABASE_URL`, **entonces** se crean `users`, `fights` y `alembic_version`. **Cuando** luego se arranca la app con la cadena **del pooler** (host `…-pooler…`), **entonces** `/health` responde `200` con `checks.postgres = "ok"`. *(Verificación manual de Persona A. Las cadenas viven solo en `backend/.env` o en variables de la terminal; nunca en archivos versionados, capturas ni `PROMPTS.md`.)*

## 6. Seguridad y no funcionales
- **TLS obligatorio en producción** (`DB-03`). Neon lo exige de todos modos; la validación evita configuraciones accidentales sin cifrado.
- **Sin secretos ni datos personales en logs ni errores** (`DB-14`, `DB-15`): sin eco de SQL, parámetros ocultos en los errores, errores de BD registrados solo por tipo (`SETUP-11`) y `repr(Settings)` sin URLs.
- **Integridad en la BD** (`DB-06`): aunque un bug saltara la validación de la API, la BD rechaza datos fuera de rango o huérfanos. Se prueba sobre el esquema que crea la migración, que es el que recibe producción.
- **Consultas parametrizadas:** todo pasa por el ORM o por `text()` con parámetros. Nunca se arma SQL concatenando texto.
- **Resiliencia ante la suspensión de Neon:** `pool_pre_ping` y `pool_recycle=240` s descartan las conexiones muertas tras los 5 min de inactividad. El arranque en frío (cientos de ms) entra en el *timeout* de 2 s de `/health`.
- **Sin conexión al arrancar** (`DB-01`): si la BD no responde, el proceso arranca igual y `/health` informa la falla con `503`, en lugar de caerse al iniciar. Render puede reiniciar la instancia si su *health check* falla de forma sostenida; cómo evitar reinicios inútiles se decide en `be-007` (§4, "Pendientes", punto 3).
- **Pool acotado:** `pool_timeout=5` s evita que una petición quede retenida 30 s si el pool se agota.
- **Pruebas que no pueden borrar una base real** (`DB-12`): exigen que el nombre de la base termine en `_test`.

## 7. Plan de pruebas

| Prueba | Tipo | Criterio |
|---|---|---|
| `test_engine_options_for_postgres` / `test_engine_creation_does_not_connect` / `test_sqlite_engine_enables_foreign_keys` | unitaria | CA-1 |
| `test_database_url_normalization` (parametrizada) | unitaria | CA-2 |
| `test_production_requires_tls` (parametrizada: sin sslmode / disable / require / verify-full) / `test_tls_error_has_no_url` / `test_development_allows_no_tls` / `test_missing_settings_reported_before_tls` | unitaria | CA-3 |
| `test_proactor_loop_rejected_on_windows` / `test_selector_loop_accepted` / `test_sqlite_engine_skips_loop_check` | unitaria | CA-4 |
| `test_metadata_matches_spec` / `test_created_at_is_utc` [sqlite, postgres] | unitaria + integración | CA-5 |
| `test_fight_integrity_violations` (parametrizada) / `test_user_required_fields` / `test_duplicate_google_sub_rejected` / `test_fight_limits_are_accepted` / `test_delete_user_cascades_fights` [sqlite, postgres] | integración, esquema migrado | CA-6 |
| `test_upgrade_downgrade_and_no_drift` [sqlite, postgres] / `test_migration_keeps_app_logging` | integración | CA-7 |
| `test_user_repository_roundtrip` / `test_fight_repository_keeps_uuid` / `test_repositories_do_not_commit` / `test_get_missing_returns_none` [sqlite, postgres] | integración, esquema migrado | CA-8 |
| `test_health_postgres_ok` / `test_health_postgres_closed_port_returns_503` / `test_health_postgres_silent_server_times_out` / `test_injected_health_service_has_no_default_checks` | integración | CA-9 |
| `pytest` sin `TEST_DATABASE_URL` · `test_postgres_fixture_refuses_non_test_database` (parametrizada: `fightec`, `latest`) | manual / CI + unitaria | CA-10 |
| `pytest` con `TEST_DATABASE_URL` y Docker | manual | CA-11 |
| `alembic upgrade head` + uvicorn + `/health` en local | manual | CA-12 |
| `test_integrity_error_hides_email` [sqlite, postgres] | integración | CA-13 |
| `test_settings_repr_hides_urls` | unitaria | CA-14 |
| `alembic upgrade head` (directa) + uvicorn (pooler) + `/health` en Neon | manual | CA-15 |

## 8. Tareas
- [x] Dependencias y marcador `postgres` (`DB-12`)
- [x] `config.py`: `InvalidSettingsError`, normalización, TLS en producción y `repr=False` (`DB-02`, `DB-03`, `DB-15`), con el ajuste de `tests/test_config.py`
- [x] `app/db/`: motor, sesiones, guarda del loop y check (`DB-01`, `DB-04`, `DB-11`, `DB-14`)
- [x] Modelos, convención de nombres y `UTCDateTime` (`DB-05`, `DB-06`, `DB-07`)
- [x] Alembic y migración inicial (`DB-08`, `DB-09`)
- [x] Repositorios (`DB-10`)
- [x] `main.py`: lifespan, `app.state` y registro del check (`DB-01`, `DB-04`, `DB-11`)
- [x] Fixtures de BD migradas, motor inyectado en toda app de prueba y ajustes a pruebas de `be-001` (`DB-12`)
- [x] Script `fightec_test` en Docker y README (`DB-13`)
- [x] Pruebas en verde
- [x] Verificación manual de CA-11 y CA-12
- [x] Verificación manual contra Neon (CA-15), a cargo de Persona A
- [x] Solicitar a Persona C el servicio de PostgreSQL y `TEST_DATABASE_URL` en el CI (opcional; el CI pasa sin él)
- [x] Entrada en `docs/PROMPTS.md` de la implementación
- [x] Estado de la spec e índice actualizados

## 9. Notas de implementación

### Decisiones tomadas al implementar
1. **Ayudas de prueba en `tests/db_support.py`**, importado como módulo (pytest agrega `tests/` al `sys.path`, igual que con `conftest.py`). `app_client()` cierra el motor **dentro del loop del TestClient** (`client.portal.call(engine.dispose)`), donde se abrieron sus conexiones.
2. **CA-9 inyecta motores psycopg a propósito** (puerto cerrado y servidor mudo), con el TestClient sobre `SelectorEventLoop` (`app_client(selector_loop=True)`). Es la única excepción a "toda app de prueba recibe un motor SQLite", y es explícita.
3. **En Windows, un puerto cerrado de `127.0.0.1` también termina por *timeout*:** Windows reintenta unos 2 s una conexión rechazada en *localhost*. Medido: 0.31 s con *timeout* de 0.3 s, tanto con puerto cerrado como con servidor mudo. La revisión midió 0.00 s con `OperationalError` para el puerto cerrado, probablemente en otro sistema. CA-9 no fija el tiempo del caso de puerto cerrado, así que pasa en ambos.
4. **`created_at` está disponible justo después del `flush`**, sin `refresh`: SQLAlchemy 2.1 trae los valores por defecto del servidor con `INSERT … RETURNING` (PostgreSQL y SQLite ≥ 3.35).
5. **La migración usa `DateTime(timezone=True)`**, no `UTCDateTime`, para no depender del código de la app; `compare_metadata` no reporta diferencias.
6. **`env.py` agrega `connect_timeout=10` y `hide_parameters=True`** al motor de las migraciones en PostgreSQL, para no quedar colgado ante una BD que no responde y por coherencia con `DB-14`.
7. **`127.0.0.1` en lugar de `localhost` en las URLs locales** (`.env.example`, valores por defecto de `Settings`, README, CA-11). Docker publica los puertos solo en IPv4 (`be-001`), y en Windows `localhost` intenta primero `::1`, donde la conexión queda esperando hasta el *timeout* (medido: 10.04 s con `connect_timeout=10`, contra 0.02 s con `127.0.0.1`). Con `localhost`, las pruebas contra PostgreSQL se quedaban colgadas y `/health` habría dado `"postgres": "error"`. Quien tenga un `backend/.env` anterior debe cambiarlo a mano.
8. **Pruebas extra** fuera del plan de §7: `test_invalid_settings_error_is_runtime_error`, `test_fight_id_defaults_to_uuid4`, `test_app_disposes_only_the_engine_it_created`, `test_app_startup_fails_on_proactor_with_psycopg` y `test_postgres_fixture_accepts_test_database`.

### Verificación (2026-12-03)

| Criterio | Resultado | Evidencia |
|---|---|---|
| CA-1 a CA-10, CA-13, CA-14 | ✅ | `pytest`: **135 pruebas en verde y 23 *skipped*** (las variantes PostgreSQL, sin `TEST_DATABASE_URL`), con advertencias como errores. Antes de `be-002` eran 64. Las pruebas de salud se repitieron 10 veces sin fallos. |
| Hallazgo 6 (prueba de mutación) | ✅ | Sin los `CHECK` en la migración, fallan las 7 pruebas de rango de CA-6 y la de *drift* sigue pasando. Sin los valores por defecto, falla todo `INSERT` (`NOT NULL` en `created_at`). |
| Hallazgo 8 (reproducido) | ✅ | Con `main.py` cableado y antes de ajustar las pruebas, 9 pruebas de `be-001` fallaron por `IncompatibleEventLoopError` (TestClient sobre `ProactorEventLoop`). |
| `DB-04` con uvicorn real | ✅ | Sin `--loop`, el arranque falla con el mensaje que indica `--loop asyncio:SelectorEventLoop`. Con la opción y sin BD: `/health` → `503 {"status":"error",…,"checks":{"postgres":"error"}}` en 2.03 s, y el log solo dice `postgres (TimeoutError)`. |
| CA-11 | ✅ (2026-12-03) | Docker con el volumen previo a `be-002`: `fightec_test` se creó con el comando del README §4. Con `TEST_DATABASE_URL` en `127.0.0.1`: **158 pruebas en verde, 0 skipped** (`pytest -m postgres`: 23). Con una base `fightec`, las variantes PostgreSQL fallan con el mensaje de la regla `_test` y la base queda intacta (0 tablas). |
| CA-12 | ✅ (2026-12-03) | `alembic upgrade head` sobre `fightec` muestra en consola `Running upgrade  -> 0001` y crea `users`, `fights` y `alembic_version`. Con el comando de desarrollo de Windows, `/health` → `200 {"status":"ok","version":"1.0.0","checks":{"postgres":"ok"}}` (43 ms; 6 ms la segunda vez). |
| CA-15 | ✅ (2026-12-04) | Verificado por Persona A con su proyecto de Neon, siguiendo `backend/README.md` §5: `alembic upgrade head` por la cadena directa (`PostgresqlImpl`, `Running upgrade  -> 0001`) y la app por la del pooler, con `GET /health` → `200 OK`. |

## 10. Historial de revisiones

| Versión | Fecha | Autor | Cambio |
|---|---|---|---|
| v0.1 | 2026-12-02 | Persona A (con Claude Code) | Borrador inicial, con los hallazgos verificados de §1. |
| v0.2 | 2026-12-03 | Persona A (revisión con Claude Sonnet 5.5) + Claude Code | Cambios previos a la aprobación: restricciones y repositorios probados sobre el esquema de la migración, porque `compare_metadata` no ve `CHECK` ni valores por defecto (`DB-06`, `DB-09`, `DB-12`); `hide_parameters=True` y errores de BD registrados solo por tipo, con prueba del correo (`DB-01`, `DB-14`, CA-13); ajuste de `tests/test_config.py` y motor SQLite inyectado en toda app de prueba (`DB-03`, `DB-12`); caso de *timeout* real en CA-9. Sugerencias incorporadas: verificación manual contra Neon (CA-15); redacción de "sin conexión al arrancar" ante los reinicios de Render; pendientes para `be-007` (Neon despierto por el *health check*, migraciones por la conexión directa); `fileConfig` sin desactivar loggers, `path_separator` y URL pasada directo al motor en Alembic (`DB-08`); cierre de todo motor de prueba; nombre de base terminado en `_test`; `pool_timeout=5` s; `repr(Settings)` sin URLs (`DB-15`); el servicio de PostgreSQL en el CI lo solicita Persona A a Persona C. |
