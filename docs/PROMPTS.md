# Registro de uso de IA (Vibecoding)

Este documento es la evidencia de cómo el equipo usa herramientas de IA (Claude Code, Cursor, Copilot, etc.) dentro de la metodología *Spec-Driven Development* (ver [`FighTec_SpecDriven.md`](FighTec_SpecDriven.md)).

## Reglas

1. **Registrar al momento**, el mismo día del trabajo. Documentar solo al final se nota y vale menos.
2. **Un registro por lote o interacción significativa**: una spec, una funcionalidad, un bug difícil. No hace falta registrar cada autocompletado.
3. **Prompt literal** si es corto. Si es largo, un **resumen fiel**, indicando cuál de los dos es.
4. **Siempre registrar las correcciones humanas**: qué estaba mal o incompleto en la salida de la IA y qué decidió la persona.
5. **Nunca pegar secretos** (tokens, `DATABASE_URL`, contraseñas).
6. Cada persona escribe **solo en su sección**, con su prefijo de ID (`A-`, `P1-`, `P2-`). Así no hay conflictos de merge ni IDs repetidos. Desde el plan de cierre ([`PLAN.md`](PLAN.md)), las secciones de Persona B y Persona C pasan a ser las de Persona 1 y Persona 2.

## Formato de cada registro

```markdown
### A-NNN · AAAA-MM-DD · <Herramienta> (<modelo>)
- **Spec / rama:** be-00X / `feature/…`
- **Objetivo:** qué se quería lograr.
- **Técnica de prompting:** p. ej. modo plan, archivo de instrucciones del proyecto (CLAUDE.md),
  documentos como contexto, la spec como prompt, preguntas de aclaración, iteración por lotes.
- **Prompt:** (literal | resumen fiel) …
- **Resultado:** qué produjo la IA (archivos, commits, decisiones).
- **Correcciones humanas:** qué se corrigió, rechazó o decidió y por qué.
- **Lecciones:** qué haríamos distinto o qué funcionó bien.
- **Revisión:** [ ] revisado por la persona responsable antes del PR
```

---

## Persona A — Backend, base de datos y nube

| ID | Fecha | Herramienta | Tema | Spec / rama |
|---|---|---|---|---|
| A-001 | 2026-12-01 | Claude Code (Claude Opus 5.5) | Diagnóstico del proyecto y plan de trabajo | — |
| A-002 | 2026-12-01 | Claude Code (Claude Opus 5.5) | Contrato de API v1 y andamiaje SDD | `docs/api-contract` |
| A-003 | 2026-12-02 | Claude Code (Claude Opus 5.5) | Spec be-001, revisión v0.2 e implementación de la base FastAPI | `feature/backend-setup` |
| A-004 | 2026-12-03 | claude.ai (Claude Sonnet 5.5) | Revisión técnica de la spec be-002 v0.1 | `feature/backend-db` |
| A-005 | 2026-12-03 | Claude Code (Claude Opus 5.5) | Spec be-002 (v0.1 y v0.2) e implementación de la capa de datos | `feature/backend-db` |
| A-006 | 2026-12-04 | Claude Code (Claude Opus 5.5) | Spec be-003 e implementación del inicio de sesión con Google | `feature/backend-auth` |
| A-007 | 2026-12-04 | Claude Code (Claude Sonnet 5.5) | Revisión técnica de la spec be-004 v0.1 | `feature/backend-fights` |
| A-008 | 2026-12-04 | Claude Code (Claude Opus 5.5) | Spec be-004 e implementación de peleas, historial y ranking | `feature/backend-fights` |
| A-009 | 2026-12-04 | Claude Code (Claude Opus 5.5) | Spec be-005 e implementación del detalle en MongoDB y las estadísticas | `feature/backend-nosql` |
| A-010 | 2026-12-04 | Claude Code (Claude Sonnet 5.5) | Revisión técnica de la spec be-006 v0.1 | `feature/backend-queue` |
| A-011 | 2026-12-04 | Claude Code (Claude Opus 5.5) | Spec be-006 e implementación de la cola de mensajes | `feature/backend-queue` |
| A-012 | 2026-12-05 | Claude Code (Claude Opus 5.5) | Spec be-007 (v0.1 y v0.2) e implementación del despliegue en Render | `chore/backend-deploy` |

### A-001 · 2026-12-01 · Claude Code (Claude Opus 5.5)
- **Spec / rama:** ninguna (sesión de planeación, en modo plan sin permisos de edición).
- **Objetivo:** confirmar qué está hecho y qué falta según `FighTec.pdf`, y armar un plan para la parte de Persona A que se acerque al máximo de la rúbrica sin cambiar el alcance.
- **Técnica de prompting:**
  - Archivo de instrucciones del proyecto (`CLAUDE.md`) con las reglas de trabajo: discutir dudas antes de tocar código, lotes con commits separados, una rama por funcionalidad, avisar de cambios incompatibles.
  - Los dos PDFs (reparto de tareas y rúbrica) como contexto.
  - **Modo plan:** la IA solo puede leer y proponer, y la persona aprueba antes de cualquier cambio.
  - Preguntas de aclaración con opciones cerradas.
- **Prompt (literal):**
  > Hi there! we are going to start working in this project but first of all please check @local-docs/FighTec.pdf and @"local-docs/Rúbrica de Evaluación - Proyecto Integrador Android.pdf" as well as the git history and code here so we can know what has been done and what is left to do (FightTec.pdf is the document that says what is missing I just want to confirm) and using "Rubrica de Evaluacion..." I want to ensure that we get close to the max score possible without changing the scope of the project. I already made some changes, just generated some of the files we are going to use. I'm in charge of the "Persona A" work.
- **Resultado:**
  - Diagnóstico verificado contra el código y el historial: el juego está completo; no existe backend, red, Room, i18n, Google Sign-In ni CI; los 12 commits son de una sola persona y van directo a `main` (riesgo alto en el criterio Git).
  - Mapa de la rúbrica para Persona A.
  - Plan de 10 lotes, con una rama y un PR cada uno.
  - Tabla comparativa de proveedores de BD: Neon, Supabase, Railway, Cloud SQL, RDS, DynamoDB y Render Postgres, comparando conexión, facilidad, CI/CD y precios con fuentes.
- **Correcciones humanas:**
  - La IA proponía decidir entre Neon y Supabase. La persona pidió primero una **comparativa más amplia** (Railway, Google Cloud, AWS RDS y DynamoDB) y con ella eligió **Neon**.
  - La persona pidió trabajar con **Spec-Driven Development** y un documento de metodología para el equipo. Eso no estaba en la propuesta inicial.
  - Decisiones tomadas por la persona sobre las propuestas de la IA:
    - agregar `GET /users/me/stats` para que MongoDB tenga una lectura real (NoSQL +3);
    - usuario de prueba con un script en lugar de un endpoint de desarrollo;
    - `POST /fights` responde `202` con respaldo si la cola no está disponible;
    - documentos en español y commits en inglés.
  - Problema técnico: la IA no pudo abrir la rúbrica en su primer intento porque el nombre del archivo tiene acentos en Unicode descompuesto (NFD). Lo resolvió copiando el archivo a una carpeta temporal.
- **Lecciones:**
  - Pedir la comparativa antes de elegir evitó atarse a la primera sugerencia.
  - El modo plan obligó a cerrar las decisiones antes de escribir una sola línea.
- **Revisión:** [✓] revisado por Persona A antes del PR

### A-002 · 2026-12-01 · Claude Code (Claude Opus 5.5)
- **Spec / rama:** `docs/api-contract` (lote 0 del plan).
- **Objetivo:** publicar el contrato de API antes de escribir código backend, para que Android avance con datos falsos, y dejar listo el andamiaje de la metodología.
- **Técnica de prompting:** ejecución del plan aprobado en A-001. El plan funcionó como especificación del lote, con un commit pequeño por entregable.
- **Prompt (resumen fiel):** aprobación del plan, más la decisión de idioma: documentos en español, commits en inglés.
- **Resultado:**
  - `.gitignore`: `.env` y artefactos de Python.
  - `docs/API_CONTRACT.md` v1: convenciones, catálogo, ejemplos por endpoint, validaciones, flujo de la cola, modelo de datos y puntos abiertos.
  - `docs/specs/README.md` y `_TEMPLATE.md`.
  - Este registro.
  - Borrador de `docs/FighTec_SpecDriven.md`.
- **Correcciones humanas:** *(pendiente de la revisión de Persona A)*
- **Decisiones propias de la IA, a validar:**
  - Specs nombradas por área (`be-`, `and-`, `ops-`) e IDs de registro por persona (`A-`, `B-`, `C-`), para evitar choques al trabajar en paralelo.
  - `/ranking` público.
  - `/health` responde `503` solo si cae PostgreSQL.
- **Lecciones:** —
- **Revisión:** [✓] revisado por Persona A antes del PR

### A-003 · 2026-12-02 · Claude Code (Claude Opus 5.5)
- **Spec / rama:** [`be-001-backend-setup`](specs/be-001-backend-setup.md) / `feature/backend-setup`.
- **Objetivo:** esqueleto del backend FastAPI por capas: configuración por entorno, Swagger, `/health`, Docker local y pruebas aisladas. Es la base de `be-002` a `be-007`.
- **Técnica de prompting:** ciclo SDD completo.
  1. La IA redactó la spec v0.1 con requisitos `SETUP-xx` y criterios de aceptación medibles.
  2. Persona A hizo una **revisión técnica detallada** de la spec antes de que existiera código.
  3. La IA verificó las afirmaciones de la revisión en lugar de aceptarlas a ciegas:
     - inspeccionó el código fuente de Starlette en un entorno temporal;
     - revisó los metadatos de PyPI del paquete propuesto, por el riesgo de *typosquatting*;
     - comprobó con un script el comportamiento de `pydantic-settings`.
  4. Se publicó la v0.2 y Persona A la aprobó.
  5. Implementación en commits pequeños que citan los IDs, con pruebas en cada paso.
- **Prompt (resumen fiel):**
  1. "continúa con el lote 1; la rama anterior ya se fusionó; ramifica desde main";
  2. la revisión de Persona A: 4 cambios bloqueantes y 15 recomendaciones (detalle abajo);
  3. "Approved, please go ahead and implement be-001".
- **Resultado:**
  - 7 commits de código: dependencias; capas con prueba de la matriz de imports; configuración con *fail-fast* en producción; fábrica de la app con OpenAPI; `/health`; `docker-compose`; README.
  - **64 pruebas en verde**, con advertencias como errores.
  - Smoke test con uvicorn real.
  - Pendiente de verificación manual: CA-11 (Docker Desktop apagado) y CA-13.
- **Correcciones humanas** (revisión de la spec v0.1):
  - **Bloqueantes:**
    1. El límite de 2 s de `/health` no protege contra checks que bloquean el *event loop* o ignoran la cancelación. Se exigió que los checks sean no bloqueantes (`SETUP-10`), y la IA cambió además la espera a `asyncio.wait`, que no espera a los cancelados.
    2. `JWT_SECRET` debía ser opcional hasta `be-003`; la v0.1 era ambigua.
    3. Las pruebas no estaban aisladas de `backend/.env` ni del entorno; faltaban `pythonpath` y `test_config.py`.
    4. **La IA había fijado `httpx==0.29.0`**, pero el `TestClient` de Starlette 1.10 lo marca como obsoleto en favor de `httpx2`, y además queda fuera del rango que declara Starlette (`httpx<0.29`). La IA lo confirmó en el código fuente antes de cambiarlo.
  - **Recomendaciones adoptadas:**
    - documentar el `503` de `/health`;
    - usar un enlace absoluto al contrato (el relativo daba 404 desde `/docs`);
    - publicar los puertos de Docker solo en `127.0.0.1` y nombrar la imagen `4-management`;
    - aclarar que Authorize llega en `be-003`;
    - fallar al arrancar en producción si faltan URLs;
    - dejar explícita la precedencia `error` > `degraded`;
    - logging seguro de checks fallidos;
    - definir el efecto de `LOG_LEVEL` y `ENVIRONMENT`;
    - matriz completa de imports;
    - *timeout* inyectable con una cota medible;
    - `cache_clear()` para las lecturas directas de settings;
    - healthchecks y verificación de credenciales en Docker;
    - aclarar que `pip install` necesita red y `pytest` no;
    - decisión explícita sobre las dependencias transitivas;
    - nota de Python para `be-007`.
- **Decisiones propias de la IA, a validar:**
  - Sin *lock file*: solo se fijan las dependencias directas; razones en `be-001` §4.
  - CA-11 verifica las credenciales desde los contenedores; la prueba desde la app llega con cada check.
  - `filterwarnings = ["error"]`.
  - MongoDB con usuario y contraseña, y RabbitMQ con usuario propio en lugar de `guest`.
  - Arranque en modo fábrica (`--factory`).
  - `MissingSettingsError` como `RuntimeError`, para que el error no exponga valores.
- **Lecciones:**
  - La revisión humana de la spec encontró problemas reales (seguridad, pruebas frágiles, una dependencia obsoleta) **antes** de escribir código, cuando corregir era barato.
  - Fijar versiones sin revisar los rangos que declaran las dependencias produjo un pin fuera del rango soportado.
  - Antes de aceptar un paquete nuevo hay que verificar quién lo publica y por qué se recomienda.
- **Revisión:** [✓] revisado por Persona A antes del PR

### A-004 · 2026-12-03 · claude.ai (Claude Sonnet 5.5)
- **Spec / rama:** [`be-002-database`](specs/be-002-database.md) / `feature/backend-db`.
- **Objetivo:** revisar la spec `be-002` v0.1 antes de aprobarla, comprobando sus afirmaciones con experimentos en lugar de solo leerla.
- **Técnica de prompting:**
  - **Una IA distinta, en una conversación aparte, como revisora:** la spec la redactó Claude Opus 5.5 en Claude Code y la revisó Claude Sonnet 5.5 en claude.ai. Separarlas evita que la revisora herede el contexto y los puntos ciegos de la autora.
  - **Hallazgos propios como punto de partida:** Persona A probó antes la spec en copias del código (borrar los `CHECK` y valores por defecto de una migración y correr `alembic check`; provocar un usuario duplicado con y sin `hide_parameters`; aplicar la regla de TLS a una copia) y pidió a la IA confirmar o refutar cada afirmación contra el código.
  - La spec adjunta como contexto y una petición con formato: primero un resumen de arquitectura, luego la auditoría punto por punto con referencias a archivos y clases.
- **Prompt (literal):**
  > Analyze the attached be-002-database specification for my Android project. Provide a concise architectural summary of the spec, then audit the codebase to validate the open issues and discrepancies I have identified below. Reference specific files, classes, or queries where applicable to confirm or refute each claim.
  > 1. Schema checks do not protect the migration
  > I deleted every CHECK and server default from a generated migration. alembic check still reported no changes, on SQLite and PostgreSQL. A missing ON DELETE CASCADE was detected.
  > The spec tests constraints on a schema built by create_all, so the migration's constraints are never exercised.
  > The drift does not cover these constraints.
  > 2. Disabling SQL echo does not keep personal data out of errors
  > A duplicate-user error contained the email on both databases with echo=False. hide_parameters=True removed it. PostgreSQL's own error detail still showed the duplicated google_sub, so error messages must not be logged either.
  > 3. Existing be-001 tests will break by adding the TLS rule because their production URLs have no sslmode. The spec does not list that file as modified.
- **Resultado:** la IA amplió los 3 puntos, agregó un cuarto y 12 sugerencias. Todo quedó en la spec v0.2:
  - **Cambios previos a la aprobación:**
    1. `compare_metadata` no detecta `CHECK` ni valores por defecto, así que las restricciones se prueban sobre el esquema de la migración.
    2. `echo=False` no saca el correo de los errores: `hide_parameters=True`, y de los errores de BD se registra solo el tipo.
    3. La regla de TLS rompe 3 pruebas de `be-001`, y las apps de prueba sin motor inyectado chocarían con la guarda del loop en Windows.
    4. *(Agregado por la IA)* CA-9 nunca llegaba al *timeout*: un puerto cerrado falla al instante; hace falta un servidor que acepte y no responda.
  - **Sugerencias:** verificación contra Neon; redacción sobre los reinicios de Render; Neon despierto por el *health check* y migraciones por la conexión directa (`be-007`); `fileConfig`, `path_separator` y URL directa en Alembic; cerrar los motores de prueba; base terminada en `_test`; `pool_timeout` corto; `repr(Settings)` sin la contraseña; servicio de PostgreSQL en el CI.
- **Correcciones humanas:**
  - Persona A **verificó** el cuarto punto y las sugerencias antes de aprobarlos.
  - Marcó como "por verificar" la afirmación sobre Windows y pidió a Claude Code (Opus) comprobarla. Se confirmó: el `TestClient` de Starlette ejecuta el *lifespan* sobre `ProactorEventLoop` con Python 3.14.4.
  - Decidió **pedir a Persona C** el servicio de PostgreSQL en el CI, en lugar de modificar su archivo.
- **Lecciones:**
  - Los experimentos encontraron fallas que la lectura no ve: la prueba de *drift* parecía cubrir el esquema y no cubría los `CHECK`.
  - Llevar hallazgos propios a la IA revisora y pedirle confirmar o refutar cada uno contra el código dio una revisión concreta, no genérica.
- **Revisión:** [✓] revisado por Persona A antes del PR

### A-005 · 2026-12-03 · Claude Code (Claude Opus 5.5)
- **Spec / rama:** [`be-002-database`](specs/be-002-database.md) / `feature/backend-db`.
- **Objetivo:** capa de datos relacional: motor asíncrono para Neon, modelos `users` y `fights` con integridad en la BD, migraciones con Alembic, repositorios y el check `postgres` de `/health`.
- **Técnica de prompting:**
  1. La IA **investigó y verificó en un entorno temporal** antes de redactar la v0.1: psycopg con el loop de Windows, `greenlet` en SQLAlchemy 2.1, *prepared statements* con el pooler de Neon. Los hallazgos quedaron en la spec.
  2. Persona A revisó la v0.1 con otra IA en otra conversación (A-004) y trajo 4 cambios y 12 sugerencias.
  3. La IA **comprobó la afirmación pendiente** (el `TestClient` corre sobre `ProactorEventLoop` en Windows) con un script antes de incorporarla, y publicó la v0.2.
  4. Tras la aprobación, implementación en commits pequeños que citan los IDs, con **pruebas de mutación** para confirmar que las pruebas detectan lo que dicen detectar.
- **Prompt (resumen fiel):**
  1. "Done, please let us proceed with be-002" (redacción de la v0.1);
  2. la revisión de Persona A (A-004) y la respuesta a las preguntas de la IA sobre `be-001`;
  3. "Spec approved, please go ahead and implement it."
- **Resultado:**
  - 11 commits de código: dependencias; configuración (normalización de la URL, TLS en producción, URLs fuera de `repr`); paquete `app/db`; modelos; Alembic y migración inicial; pruebas de integridad; repositorios; integración en `create_app`; pruebas de salud; regla `_test`; Docker y README.
  - **135 pruebas en verde** (64 antes) y 23 variantes PostgreSQL *skipped* sin `TEST_DATABASE_URL`.
  - Smoke test con uvicorn real: sin `--loop`, el arranque falla con instrucciones; con la opción y sin BD, `/health` responde `503`.
  - Con Docker: CA-11 (158 pruebas en verde contra PostgreSQL) y CA-12 (migración y `/health` en verde). Persona A verificó CA-15 contra Neon (migración por la cadena directa y `/health` en `200` por la del pooler).
- **Correcciones humanas** (revisión de la spec v0.1, detalle en A-004):
  - **Las pruebas de restricciones corrían sobre `create_all`**, así que nunca probaban los `CHECK` de la migración, y la prueba de *drift* no los ve. La prueba de mutación lo confirmó: sin los `CHECK`, el *drift* pasa y solo fallan las pruebas sobre el esquema migrado.
  - **`echo=False` no bastaba** para sacar el correo de los errores: se agregó `hide_parameters=True` y la regla de registrar solo el tipo de error.
  - **La regla de TLS rompía 3 pruebas de `be-001`** que la v0.1 no listaba. Además, la IA no había previsto que toda app de prueba sin motor inyectado chocaría con su propia guarda del loop en Windows. Se reprodujo al cablear `main.py`: 9 pruebas fallaron hasta inyectar SQLite.
  - **CA-9 usaba un puerto cerrado**, que nunca ejercita el *timeout*; se agregó un servidor que acepta y no responde.
  - Persona A **confirmó CA-11 y CA-13 de `be-001`**, y la spec quedó Verificada.
- **Decisiones propias de la IA, a validar:**
  - `Field(repr=False)` en las tres URLs, en lugar de `SecretStr`.
  - Plantilla SQLite migrada una vez y copiada por prueba; PostgreSQL migrado una vez y vaciado por prueba.
  - El logging de `alembic.ini` solo desde la CLI.
  - `connect_timeout=10` en las migraciones.
  - CA-9 inyecta motores psycopg a propósito, sobre `SelectorEventLoop`.
- **Lecciones:**
  - Una prueba de *drift* "en verde" no garantiza que la migración proteja nada: hay que probar el comportamiento sobre el esquema real y comprobarlo con una mutación.
  - La revisión encontró un error que la IA se había causado a sí misma (su guarda del loop contra sus propias pruebas). Una guarda nueva hay que probarla también contra las pruebas que ya existen.
  - En Windows, un puerto cerrado en *localhost* tarda unos 2 s en fallar: las mediciones de tiempo dependen del sistema operativo.
  - La verificación manual con Docker encontró lo que las pruebas con SQLite no podían: en Windows, `localhost` intenta primero IPv6 y Docker solo publica en IPv4, así que cada conexión esperaba hasta el *timeout*. Se cambiaron las URLs locales a `127.0.0.1`.
- **Revisión:** [✓] revisado por Persona A antes del PR

### A-006 · 2026-12-04 · Claude Code (Claude Opus 5.5)
- **Spec / rama:** [`be-003-auth`](specs/be-003-auth.md) / `feature/backend-auth`.
- **Objetivo:** cambiar el `idToken` de Google por un token propio, exponer `GET /users/me` con el botón **Authorize** de Swagger y dar a Persona B un usuario de prueba sin Google.
- **Técnica de prompting:**
  - La spec como prompt, en un **formato breve** (requisitos, criterios y decisiones a validar), acordado tras `be-002` para no saturar al equipo.
  - La spec lista desde el inicio las pruebas existentes que cambian, una lección de la revisión de `be-002`.
  - Verificación del comportamiento real de las librerías antes de mapear errores: el código fuente de `google-auth` y la advertencia de PyJWT con claves cortas.
- **Prompt (literal):**
  1. "Pushed the local feature/backend-db and opened the pr awaiting for confirmation, please go ahead with be-003."
  2. "For this one I didn't find any open issues or any recommendations so spec approved, please go ahead and implement it."
- **Resultado:**
  - 5 commits: spec; configuración y JWT; endpoints y dependencias; script de usuario de prueba y README; este registro.
  - 172 pruebas en verde (37 nuevas), con un verificador de Google falso (sin red).
  - Smoke test con uvicorn: token del script aceptado; `401` sin token; un `idToken` mal formado, rechazado por la librería real.
  - Pendiente: CA-7 (login real), en cuanto Persona C entregue el Web Client ID.
- **Correcciones humanas:** Persona A aprobó la spec sin cambios.
- **Correcciones de la IA sobre su propio trabajo:**
  - Su primer mapeo de errores de Google solo capturaba `ValueError`. Al revisar el código de `google-auth`, encontró que un emisor incorrecto lanza `GoogleAuthError`, que habría terminado en `500`. Se corrigió antes del commit.
  - En Git Bash, la salida del script mostraba los acentos mal (cp1252); se forzó UTF-8.
- **Decisiones propias de la IA, a validar:**
  - El mínimo de 32 caracteres de `JWT_SECRET` se exige también en desarrollo.
  - Alias `CurrentUser` en services para respetar la matriz de capas.
  - `google_sub` de los usuarios de prueba con el prefijo `test:`.
- **Lecciones:**
  - Leer el código de la librería, y no solo su documentación, evitó un `500` en un caso de error real.
  - Con la spec breve, la revisión fue rápida y la aprobación no necesitó cambios.
- **Revisión:** [✓] revisado por Persona A antes del PR

### A-007 · 2026-12-04 · Claude Code (Claude Sonnet 5.5)
- **Spec / rama:** [`be-004-fights-ranking`](specs/be-004-fights-ranking.md) / `feature/backend-fights`.
- **Objetivo:** revisar la spec `be-004` v0.1 contra el contrato antes de aprobarla, incluidas las decisiones que la sesión autora pedía validar.
- **Técnica de prompting:**
  - **Otro modelo, en una sesión aparte, como revisor** (como en A-004), esta vez en Claude Code: con acceso al repositorio, pudo comprobar afirmaciones ejecutando código.
  - La spec y el contrato como contexto (`@docs/specs/be-004-fights-ranking.md`, `@docs/API_CONTRACT.md`).
  - Las 5 decisiones de la sesión autora pegadas aparte, para auditarlas una por una.
  - Permiso explícito para incluir los cambios directamente en la spec.
- **Prompt (literal, sin el bloque pegado de decisiones):**
  > Hi there! Help me build a robust response to this spec, I need to either approve/reject it or suggest any changes, please make me a summary of relevant facts, check for any conflicting information, or if you need to know anything to make a better one just ask me, keep everything in this session please.
  > If there are any fixes, just include them please, if there are none I'll approve it right away.
  > @docs/specs/be-004-fights-ranking.md is the spec to review.
  > @docs/API_CONTRACT.md is the current API contract to review against.
  > These are some decisions taken by claude in another session, also look into these: […]
- **Resultado:** la spec v0.2. Los cambios principales:
  - **`503` en todo endpoint con la BD caída.** La v0.1 solo capturaba el error al guardar, pero `get_current_user` consulta la BD antes: `GET /users/me` respondía `500` (comprobado con SQLite inaccesible y PostgreSQL en un puerto cerrado).
  - **Techo de 32 bits** en IDs y `offset`: un ID de `3000000000` pasaba la validación y PostgreSQL lo rechazaba con `500`. **Tipos estrictos** en el cuerpo (`"35"` o `"yes"` no se convierten).
  - Historial desempatado por `id`; `position` sin posiciones compartidas.
  - **Ranking sin división en SQL:** ordenar por `totalFights` asc equivale a `winRate` desc cuando las victorias son iguales. `SUM(CASE …)`, porque PostgreSQL no tiene `SUM(boolean)`.
  - `FightRecord` con los contadores, respuestas documentadas por endpoint y pendientes para `be-006` (el `503` antes de encolar; idempotencia por `fightId`).
- **Correcciones humanas:** Persona A revisó los cambios y pidió a Claude Code (Opus) comprobar su consistencia antes de implementar (A-008).
- **Lecciones:**
  - Un revisor que puede ejecutar código encontró un `500` real que la lectura de la spec no mostraba.
  - Probar con PostgreSQL y no solo con SQLite importa: el desborde de 32 bits solo falla en PostgreSQL.
- **Revisión:** [✓] revisado por Persona A antes del PR

### A-008 · 2026-12-04 · Claude Code (Claude Opus 5.5)
- **Spec / rama:** [`be-004-fights-ranking`](specs/be-004-fights-ranking.md) / `feature/backend-fights`.
- **Objetivo:** `POST /fights`, `GET /fights/me` y `GET /ranking` según el contrato, guardando en PostgreSQL, con un diseño al que `be-005` (MongoDB) y `be-006` (cola) se conectan sin cambiar los endpoints.
- **Técnica de prompting:**
  - La spec breve como prompt, con las decisiones a validar listadas para el revisor.
  - **Verificación de la revisión antes de implementarla:** la IA contrastó las afirmaciones de la v0.2 con el código (la consulta del usuario antes del guardado, la equivalencia del orden del ranking, la regla `DB-14`).
  - **Pruebas de mutación** y la suite completa contra PostgreSQL local.
- **Prompt (literal):**
  1. "I reviewed A-006, tested what is possible without Persona C contributions so please continue with be-004-fights-ranking." (redacción de la v0.1)
  2. "Did the changes using Claude Code Sonnet 5.5, please check these fixes for consistency, if everything looks ok, please go ahead and implement the spec."
- **Resultado:**
  - 4 commits: spec v0.1; revisión v0.2 (A-007); funcionalidad con pruebas; este registro y el estado de la spec.
  - `FightService.submit()`/`process()`, `FightRepository.list_by_user()`/`ranking()`, routers `fights` y `ranking`, y un manejador único del `503`.
  - 207 pruebas en verde con SQLite (35 nuevas) y 232 contra PostgreSQL local.
  - Smoke test con uvicorn: `202`, `422`, historial y ranking reales.
- **Correcciones humanas:** la revisión de la v0.1 (A-007): sobre todo el `500` con la BD caída antes de llegar al guardado, y el desborde de 32 bits en PostgreSQL.
- **Decisiones propias de la IA, a validar:**
  - La documentación del `401` se comparte desde `routers/dependencies.py`.
  - `POST /auth/google` documenta su `503` con dos ejemplos (Google y BD).
  - `win_rate()` vive en `services/fight_service.py` para que `be-005` la reuse.
- **Lecciones:**
  - La v0.1 de la IA capturaba el error de BD solo donde lo esperaba (al guardar). Un manejador global cubre también lo que ocurre antes, en las dependencias.
  - Las pruebas de mutación confirmaron que las del `503` y del ranking detectan lo que dicen detectar.
- **Revisión:** [✓] revisado por Persona A antes del PR

### A-009 · 2026-12-04 · Claude Code (Claude Opus 5.5)
- **Spec / rama:** [`be-005-nosql-stats`](specs/be-005-nosql-stats.md) / `feature/backend-nosql`.
- **Objetivo:** guardar el detalle de cada pelea en MongoDB y exponer `GET /users/me/stats` con un *aggregation pipeline*, sin que una caída de MongoDB tumbe la API.
- **Técnica de prompting:**
  - La spec breve como prompt, con las decisiones a validar y las pruebas existentes que cambian listadas desde la v0.1 (lección de `be-002`).
  - **Doble implementación comprobada:** las pruebas corren con un almacén en memoria y, con `TEST_MONGODB_URI`, con MongoDB real, para confirmar que ambos dan lo mismo.
  - Lectura del código de PyMongo para entender un fallo intermitente, en lugar de silenciar la advertencia.
  - Pruebas de mutación y smoke test con MongoDB detenido a mitad de la sesión.
- **Prompt (literal):**
  1. "I reviewed and marked A-007 and A-008, I also pushed the branch, still waiting for feature/backend-db to be approved. Please go ahead with be-005-nosql-stats please." (redacción de la v0.1)
  2. "Great then, I reviewed the spec and found no issues, the decisions are correct and a good catch for potential issues that could mess up things later, so please go ahead and implement the spec please."
- **Resultado:**
  - 3 commits: spec; funcionalidad con pruebas; este registro, el estado de la spec y el README.
  - Cliente `AsyncMongoClient`, repositorio con índices y pipeline (`$match` + `$facet`), `FightDetailsStore` inyectable, `GET /users/me/stats` y el check `mongo`.
  - 219 pruebas en verde sin servicios y 247 con PostgreSQL y MongoDB locales.
- **Correcciones humanas:** Persona A aprobó la spec sin cambios.
- **Correcciones de la IA sobre su propio trabajo:**
  - La spec preveía 2 pruebas existentes modificadas; fueron 5. Las otras tres creaban la app sin inyectar el almacén, y una consultaba `/health` contra un MongoDB apagado.
  - Su primer intento de contener el socket sin cerrar de PyMongo (recolectar dentro de la prueba) no funcionó: el cliente seguía referenciado. Se movió al cierre de una fixture.
- **Decisiones propias de la IA, a validar:**
  - Ignorar solo esa `ResourceWarning`, y solo en las dos pruebas que apuntan a un puerto cerrado.
  - Con MongoDB caído, `POST /fights` espera ~3 s antes de responder `202` (queda para `be-006`).
- **Lecciones:**
  - Con `filterwarnings = error`, un recurso sin cerrar en una librería aparece como fallo en una prueba al azar. Reproducirlo fuera de pytest, con `tracemalloc`, mostró dónde se creaba el socket.
  - Probar el sustituto en memoria contra el servicio real evita que el sustituto mienta.
- **Revisión:** [✓] revisado por Persona A antes del PR

### A-010 · 2026-12-04 · Claude Code (Claude Sonnet 5.5)
- **Spec / rama:** [`be-006-queue`](specs/be-006-queue.md) / `feature/backend-queue`.
- **Objetivo:** revisar la spec `be-006` v0.1 antes de aprobarla, en especial la decisión de confiar solo en el JWT en `POST /fights`, que permitía al token de un usuario borrado seguir registrando peleas.
- **Técnica de prompting:**
  - **Otro modelo, en una sesión aparte, como revisor** (como en A-004 y A-007), con acceso al repositorio para comprobar las afirmaciones con experimentos.
  - La spec como contexto, con el resumen de decisiones de la sesión autora pegado para auditarlo.
  - Una objeción concreta de Persona A como punto de partida ("no me gusta"), pidiendo alternativas en lugar de un sí o un no.
  - Elección explícita de una de las opciones propuestas antes de que la IA escribiera la v0.2.
- **Prompt (literal, sin el bloque pegado de decisiones):**
  1. "Now please help me checking @docs/specs/be-006-queue.md and these open decisions, the one about the deleted user being able to still use their token I don't really like, what else can be done?"
  2. "Yes please write the v0.2 with the option A for deleted users and those fixes."
- **Resultado:** la spec v0.2. Los cambios principales:
  - **Opción A para el usuario borrado:** `401` cuando PostgreSQL responde; el token solo se acepta sin más si la BD no está disponible o tarda más de 2 s. Se comprobó que el límite de 2 s corta la búsqueda contra una BD colgada y contra un puerto cerrado, sin dejar conexiones tomadas.
  - **Cola de reintentos `fight_results.retry`:** devolver el mensaje a la cola lo deja al frente; en una prueba con 30 mensajes que fallaban, solo 10 llegaban al consumidor, así que con MongoDB caído las peleas nuevas no habrían llegado ni a PostgreSQL.
  - **Doble proceso simultáneo:** ante `IntegrityError`, volver a buscar la pelea.
  - **Cualquier error al publicar activa el respaldo**, incluido un mensaje devuelto por el broker (`on_return_raises=True`, comprobado con una cola inexistente). Errores inesperados del consumidor a la DLQ.
  - `fail_fast=False` en lugar de un bucle propio; las pruebas existentes que sí cambian; CA-8.
- **Correcciones humanas:** Persona A eligió la opción A entre las alternativas y pidió a Claude Code (Opus) revisar la consistencia de la v0.2 antes de implementarla (A-011).
- **Lecciones:**
  - Decir qué decisión no convence y pedir alternativas dio una opción mejor que aceptar o rechazar la propuesta original.
  - El bloqueo de la cola con `requeue` solo apareció al probar con más mensajes que el *prefetch*.
- **Revisión:** [✓] revisado por Persona A antes del PR

### A-011 · 2026-12-04 · Claude Code (Claude Opus 5.5)
- **Spec / rama:** [`be-006-queue`](specs/be-006-queue.md) / `feature/backend-queue`.
- **Objetivo:** que `POST /fights` publique en RabbitMQ y un consumidor en el mismo servicio guarde la pelea, con respaldo en línea, idempotencia y sin perder peleas cuando una BD se cae.
- **Técnica de prompting:**
  - La spec breve como prompt; la v0.2 de la revisión (A-010) verificada contra el código de la librería antes de implementarla.
  - Broker inyectable con una versión en memoria, y las mismas pruebas contra RabbitMQ real en colas de nombre único.
  - Pruebas de mutación sobre las cuatro decisiones clave y un smoke test deteniendo y levantando RabbitMQ con el servidor en marcha.
- **Prompt (literal):**
  1. "Please go ahead with be-006-queue." (redacción de la v0.1)
  2. "Please check this changes, if everything is ok, please go ahead and implement it." (sobre la v0.2)
- **Resultado:**
  - 4 commits: spec v0.1; revisión v0.2 (A-010); funcionalidad con pruebas; este registro, el estado de la spec y el README.
  - `RabbitBroker` (conexión en segundo plano, tres colas, publicación confirmada, consumidor), `process()` idempotente, `handle_fight_message()` y la comprobación del usuario en `POST /fights`.
  - 237 pruebas en verde sin servicios y 269 con PostgreSQL, MongoDB y RabbitMQ locales.
- **Correcciones humanas:** la revisión de la v0.1 (A-010), sobre todo el usuario borrado y la cola de reintentos.
- **Correcciones de la IA sobre la v0.2:** la spec decía que `connect_robust(fail_fast=False)` evitaba un bucle propio, pero en el código de aio-pika ese llamado espera hasta conectarse. Se creó la conexión a mano y se conectó en una tarea de fondo, que el cierre cancela aunque nunca haya conectado.
- **Decisiones propias de la IA, a validar:**
  - Silenciar los registros de aio-pika y aiormq, que incluyen el host del broker, y registrar eventos propios.
  - Colas de nombre único en las pruebas en lugar de vaciar las colas fijas.
  - El aviso de MongoDB ahora incluye el `fightId` (cambió una prueba de `be-005`).
- **Lecciones:**
  - Leer el código de la librería confirmó un detalle que la documentación no aclaraba: con `fail_fast=False`, la conexión inicial bloquea.
  - Detener el broker con el servidor en marcha mostró de punta a punta el respaldo y la reconexión, que las pruebas cubren por separado.
- **Revisión:** [✓] revisado por Persona A antes del PR

### A-012 · 2026-12-05 · Claude Code (Claude Opus 5.5)
- **Spec / rama:** [`be-007-deploy`](specs/be-007-deploy.md) / `chore/backend-deploy`.
- **Objetivo:** publicar la API en Render con Swagger público, y desplegar solo en cada fusión a `main` cuyas pruebas pasen.
- **Técnica de prompting:**
  - La spec breve como prompt, con los 5 pendientes de `be-002` como entrada.
  - Preguntas de aclaración con opciones y una recomendación antes de escribir la v0.2.
  - Verificación de cada campo de `render.yaml` contra la documentación oficial de Render antes de usarlo.
  - Prueba que lee `render.yaml` y `ci.yml` para detectar lo que solo fallaría al desplegar, y un *smoke test* del arranque contra los servicios locales.
- **Prompt:**
  1. (Resumen fiel) Redactar la spec `be-007` de despliegue en Render con despliegue continuo desde `main`.
  2. (Literal) "v0.2 approved, go ahead and implement it please."
- **Resultado:**
  - 4 commits: spec v0.1; v0.2; funcionalidad con pruebas, README y contrato; este registro con el estado de la spec. Queda un commit para los resultados del primer despliegue.
  - `render.yaml`, el trabajo `deploy` en `ci.yml`, `GET /health/live`, `MIGRATIONS_DATABASE_URL`, `test_deploy_config.py`, la sección "Despliegue" del README con la guía para el dueño del repositorio, y el contrato v1.0.1.
  - 247 pruebas en verde sin servicios y 279 con PostgreSQL, MongoDB y RabbitMQ locales.
- **Correcciones humanas** (revisión de la v0.1):
  - Se preguntó si `/health/live` hacía falta o bastaba redirigir a `/health`. Se mantuvo la ruta nueva, porque la redirección seguiría consultando la BD.
  - Usar el pooler de Neon en producción: la app usa el pooler y las migraciones la conexión directa (`MIGRATIONS_DATABASE_URL`).
  - Migrar desde un flujo de GitHub: se descartó, porque obligaba a guardar la contraseña de la BD en un secreto del repositorio.
  - `ci.yml` ya corría las pruebas: el despliegue pasó a ser un trabajo de `ci.yml` en lugar de un flujo aparte.
  - La región `ohio`, junto a Neon.
  - La nota del contrato como v1.0.1, dentro de esta rama.
  - Mantener el *deploy hook* con la app de Render instalada en el repositorio, y una guía para el dueño.
- **Correcciones de la IA:**
  - La v0.1 usaba `autoDeploy: false`, obsoleto según la documentación de Render: pasó a `autoDeployTrigger: "off"`.
  - La v0.1 hacía fallar el despliegue sin el secreto. Eso dejaría `main` en rojo en la primera fusión, porque el *hook* no puede existir antes que el servicio: pasó a un aviso.
  - El contrato reservaba la v1.1 para `clientFightId`, y su regla de "un PR propio" chocaba con el plan: se consultó y se usó la v1.0.1.
- **Decisiones propias de la IA, a validar:**
  - La selección de la URL de migración vive en `Settings.alembic_database_url`, para probarla sin ejecutar Alembic.
  - `MIGRATIONS_DATABASE_URL` no exige TLS en producción.
  - `autoDeployTrigger: checksPass` quedó como alternativa descartada: espera también el *build* de Android, y el despliegue no se ve en GitHub Actions.
- **Lecciones:**
  - La documentación de Render cambió desde la v0.1 (`autoDeployTrigger`): conviene verificar cada campo de infraestructura en la fuente oficial antes de escribir la spec.
  - El *smoke test* encontró que Click expande `*` en Windows, algo que ninguna prueba automática habría mostrado; en Render no afecta.
  - Pensar el orden de las acciones manuales reveló el problema del secreto en la primera fusión antes de que ocurriera.
- **Revisión:** [✓] revisado por Persona A antes del PR

---

## Persona 1 — Arquitectura Android, login, pantallas y Room

| ID | Fecha | Herramienta | Tema | Spec / rama |
|---|---|---|---|---|
| P1-001 | 2026-12-05 | Claude Code (Claude Opus 5.5) | Estado del proyecto, plan de cierre para dos personas y specs del trabajo restante | `docs/remaining-plan` |
| P1-002 | 2026-12-06 | Claude Code (Claude Opus 5.5) | Implementación de la capa de red (`and-001`) | `feature/android-network` |
| P1-003 | 2026-12-06 | Claude Code (Claude Sonnet 5.5) | Inicio de sesión con Google (`ops-001`) | `feature/google-login` |
| P1-004 | 2026-12-05 | Claude Code (Claude Sonnet 5.5) | Contadores de la pelea y envío del resultado (`and-002`) | `feature/fight-stats` |
| P1-005 | 2026-12-05 | Claude Code (Claude Sonnet 5.5) | Pantallas de Ranking, Historial y Perfil (`and-003`) | `feature/android-screens` |
| P1-006 | 2026-12-05 | Claude Code (Claude Sonnet 5.5) | Caché y peleas pendientes con Room (`and-004`) y cierre de Persona 1 | `feature/android-room` |
| P1-007 | 2026-12-06 | Claude Code (Claude Opus 5.5) | Siete escenarios 16 bits, selector con "Al azar" y tamaño de los luchadores (`and-006`) | `feature/android-arenas` |
| P1-008 | 2026-12-06 | Claude Code (Claude Opus 5.5) | Interfaz estilo 16 bits: menú y demás pantallas (`and-007`) | `feature/android-arenas` |
| P1-009 | 2026-12-07 | Claude Code (Claude Opus 5.5) | Nombres de los escenarios traducidos (`and-005`, `I18N-08`) | `feature/android-arena-names` |
| P1-010 | 2026-12-07 | Claude Code (Claude Opus 5.5) | Efectos de sonido y música por escenario (`and-008`) | `feature/android-sound-music` |
| P1-011 | 2026-12-07 | Claude Code (Claude Opus 5.5) | Ajustes de sonido y una CPU más difícil (`and-009`) | `feature/android-settings` |

### P1-001 · 2026-12-05 · Claude Code (Claude Opus 5.5)
- **Spec / rama:** [`PLAN.md`](PLAN.md), `and-001` a `and-005`, `ops-001`, `ops-002` y `be-008` / `docs/remaining-plan`.
- **Objetivo:** saber qué falta del proyecto según `FighTec.pdf`, encontrar lo que el PDF no menciona, y repartir el trabajo restante entre dos personas: lo más importante para Persona 1, sin esperar a Persona 2, y lo más sencillo para Persona 2.
- **Técnica de prompting:**
  - El PDF del proyecto como contexto, más una revisión del repositorio, el historial de Git, la protección de `main` y la API desplegada.
  - Preguntas de aclaración con opciones antes de escribir el plan (roles, fecha límite, estado de Google Cloud, dónde documentar).
  - Iteración por rondas: el plan se ajustó cuatro veces con correcciones de la persona.
  - Verificación en la documentación oficial (Context7) de la API de idiomas por app, Credential Manager y Room antes de escribir los pasos.
  - La plantilla de specs y `be-004` como ejemplo de formato.
- **Prompt:**
  1. (Resumen fiel) Revisar el estado del proyecto contra `FighTec.pdf`, documentar lo que falta con pasos concretos, sugerir lo que falta además del PDF y proponer otro reparto para dos personas, con lo importante para Persona 1 y lo sencillo para Persona 2. Hacer todas las preguntas necesarias.
  2. (Literal) "tmb puedes crear los specs?"
- **Resultado:**
  - `docs/PLAN.md`: estado actual, 10 faltantes fuera del PDF (cada uno con la tarea que lo cubre), reparto, pasos, decisiones del equipo, orden de trabajo y recortes.
  - Ocho specs en *Borrador*: `and-001` a `and-004` y `ops-001` (Persona 1); `and-005`, `ops-002` y `be-008` (Persona 2). El índice de specs, actualizado.
  - Las specs de Persona 2 se trabajaron junto con Persona 2, en la misma computadora: su commit tiene a Persona 2 como autor y a Persona 1 y Claude como coautores.
  - Hallazgos al revisar el repositorio y la API: MongoDB responde `error` en `/health` de producción; `.idea/` sigue versionada; `CLAUDE.md` se menciona pero no existe; falta la colección de Postman.
- **Correcciones humanas:**
  - La IA asumió que quien pedía el plan era Persona A, la del backend. Es otra persona: el plan dejó de presentarla como autora del backend.
  - La presentación (diapositivas, guion, video y vestimenta) salió del reparto.
  - Se quitaron el calendario por días y la tarea de cerrar los pendientes del backend.
  - Persona 2 trabaja **después** de que Persona 1 termine, y no en paralelo como proponía la IA. Eso eliminó las reglas para evitar conflictos.
  - Las traducciones incluyen un selector de idioma dentro del juego.
  - Se quitó el paso de configurar `git config` para Persona 2.
  - La persona preguntó si los faltantes fuera del PDF estaban en el reparto. Uno no lo estaba (despertar la API antes de probar): se asignó y la lista pasó a ser una tabla con la tarea que cubre cada punto.
- **Correcciones de la IA:**
  - Al escribir `and-002` encontró que el ViewModel de la pelea se destruye al navegar a la victoria (`popUpTo("select")`): el envío habría quedado cancelado. Pasó a un *scope* de la aplicación, y se corrigió el paso del plan que decía "detener el bucle".
  - La guía oficial usa hoy Room 3 (`androidx.room3`): las specs piden fijar versiones vigentes en lugar de números.
  - El selector de idioma exige `AppCompatActivity` en Android 12 o menor, y eso exige un tema `Theme.AppCompat`: con el tema actual, la app se cerraría al iniciar. Quedó en `and-005`.
  - `LoginUiState` guardaba un recurso de texto; pasó a un motivo (`LoginError`) para que `and-005` traduzca sin tocar el ViewModel.
  - Se advirtió que un secreto se pegó en el chat por error, y se recomendó regenerarlo.
- **Decisiones propias de la IA, a validar:**
  - Gson, inyección manual (`AppContainer`) y sin WorkManager, para reducir configuración.
  - `setFilterByAuthorizedAccounts(false)` en el login, para que la primera vez no falle con `NoCredentialException`.
  - Las peleas pendientes se guardan también ante `401`, y se borran al cerrar sesión.
  - La demo usa un APK compilado por Persona 1; el *keystore* compartido queda fuera de alcance.
- **Lecciones:**
  - Probar la API desplegada encontró una falla (MongoDB) que la documentación daba por resuelta.
  - Preguntar por los roles antes de planear habría evitado la primera corrección.
  - Leer la navegación antes de escribir la spec reveló un error que se habría visto recién en la demo.
- **Revisión:** [ ] revisado por Persona 1 antes del PR

### P1-002 · 2026-12-06 · Claude Code (Claude Opus 5.5)
- **Spec / rama:** [`and-001-network`](specs/and-001-network.md) / `feature/android-network`.
- **Objetivo:** montar la base de red de la app (Retrofit, token en DataStore, repositorios) y ordenar el proyecto por capas.
- **Técnica de prompting:**
  - La spec aprobada como prompt; un PR por spec.
  - Versiones consultadas en los repositorios oficiales de Maven antes de fijarlas, y compatibilidades revisadas en los POM y metadatos de Gradle (Retrofit con OkHttp, Room 3 con Kotlin).
  - Compilación antes y después de cada lote, empezando por las dependencias (el riesgo principal era KSP con AGP 9).
  - Prueba temporal contra la API real para comprobar el mapeo de respuestas.
- **Prompt:** (resumen fiel) "Mientras aprueban el PR anterior, empecemos lo de Persona 1 en una rama nueva; ¿qué opinas de un PR por spec?"
- **Resultado:**
  - 5 commits: aprobación de la spec, dependencias, capa `services/`, repositorios con el contenedor, y documentación.
  - `ApiService` con los 7 endpoints, `RetrofitClient` (60 s), `AuthInterceptor`, `TokenStore`, `ApiResult`/`safeApiCall`, DTO y modelos separados, cuatro repositorios, `AppContainer` y `FighTecApp`.
  - Compila con `assembleDebug testDebugUnitTest`; la prueba temporal contra Render pasó en los 6 casos.
- **Correcciones humanas:**
  - La persona propuso un PR por spec; se acordó encadenar ramas si una aprobación tarda.
- **Correcciones de la IA:**
  - `googleid` 1.2.1 rompió la compilación (metadatos de Kotlin 2.4): se bajó a 1.2.0 en lugar de subir Kotlin en todo el proyecto.
  - Se eligió OkHttp 4.12.0 (la de Retrofit 3) en lugar de la 5.x más reciente.
  - La primera compilación falló porque Gradle tomó el JRE de VS Code; se resolvió sin tocar el repositorio.
  - `FightResult` y `FightStats` se adelantaron de `and-002`, porque `FightRepository.submit` los necesita.
- **Decisiones propias de la IA, a validar:**
  - `WEB_CLIENT_ID` en `gradle.properties` (versionado, vacío por ahora) y `DEBUG_TOKEN` en `local.properties`.
  - `clearIfCurrent` en `TokenStore`, y que el `DEBUG_TOKEN` no se reutilice después de un `401`.
  - Una regla de R8 para los DTO aunque la optimización está apagada.
- **Lecciones:**
  - Compilar `main` antes de cambiar nada separó los problemas del entorno de los del código.
  - Revisar con qué versión se publicó cada librería evitó mezclar versiones mayores de OkHttp.
- **Revisión:** [ ] revisado por Persona 1 antes del PR

### P1-003 · 2026-12-06 · Claude Code (Claude Sonnet 5.5)
- **Spec / rama:** [`ops-001-google-sign-in`](specs/ops-001-google-sign-in.md) / `feature/google-login` (sale de `feature/android-network`).
- **Objetivo:** que el alumno inicie sesión con Google y la app recuerde la sesión.
- **Técnica de prompting:**
  - La spec aprobada como prompt; una rama encadenada sobre la de `and-001` mientras su PR espera aprobación.
  - Documentación oficial de Android (Context7) sobre `GetGoogleIdOption`, las excepciones de Credential Manager y el cierre de sesión.
  - Compilación después del cambio.
- **Prompt:** (literal) "si, el web id es …" (se entregó el Web Client ID, que no es secreto) como respuesta a la propuesta de seguir con `ops-001`.
- **Resultado:**
  - 6 commits: aprobación de la spec, Web Client ID, corrección de `TokenStore`, cliente de Google y repositorio, pantalla y navegación, y documentación.
  - `GoogleSignInClient`, `AuthRepository.signInWithGoogle` y `logout`, `AuthViewModel`, `LoginScreen` y la navegación según la sesión.
- **Correcciones humanas:** la persona pidió corregir el mensaje de error tras las pruebas en el emulador.
- **Correcciones de la IA:**
  - Las pruebas en un emulador creado por la IA mostraron que el mensaje "Agrega una cuenta" era engañoso: se cambió. La causa de que el login no funcione (`[28444]`) está en Google Cloud, no en la app.
  - La spec ponía Credential Manager en el ViewModel, contra la regla de capas de `and-001`: pasó a `services/`.
  - Encontró en su propio código de `and-001` que cambiar de pantalla podía cancelar la escritura del token; lo corrigió.
- **Decisiones propias de la IA, a validar:**
  - Sin `nonce`, porque el backend no lo verifica.
  - Registrar en `debug` el mensaje de error de Credential Manager.
- **Lecciones:** pensar qué le pasa a la corrutina cuando la pantalla cambia evitó que la sesión se perdiera al cerrar la app.
- **Revisión:** [ ] revisado por Persona 1 antes del PR

### P1-004 · 2026-12-05 · Claude Code (Claude Sonnet 5.5)
- **Spec / rama:** [`and-002-fight-stats`](specs/and-002-fight-stats.md) / `feature/fight-stats` (sale de `feature/google-login`).
- **Objetivo:** contar lo que hace el jugador en cada pelea, enviar el resultado una sola vez y decir en la victoria si se guardó.
- **Técnica de prompting:**
  - La spec aprobada como prompt; otra rama encadenada mientras los PR anteriores esperan aprobación.
  - Pruebas unitarias temporales con un `Random` y un reloj falsos para recorrer CA-1 a CA-5.
  - Prueba de punta a punta en el emulador, en modo avión, leyendo en Logcat el cuerpo del `POST /fights`.
- **Prompt:** (literal) "ok, continuemos por mientras con and-002 y de paso corrige el mensaje de error"
- **Resultado:**
  - Contadores, duración y vida restante en `FightViewModel`; envío en el `applicationScope`; `VictoryViewModel` y el estado del envío en `VictoryScreen`.
  - El mensaje de error del login se corrigió en `feature/google-login`.
  - Las pruebas temporales pasaron y no se subieron: las definitivas son de Persona 2.
- **Correcciones humanas:** ninguna sobre `and-002` hasta ahora.
- **Correcciones de la IA:** la primera pelea en el emulador terminó antes de que llegaran los toques y envió todo en cero; se repitió con una revancha antes de dar los contadores por buenos.
- **Decisiones propias de la IA, a validar:**
  - Un envío lento de una pelea anterior no cambia el estado de la más nueva.
  - La duración empieza en el primer `startFight()` o `tick()`.
- **Lecciones:** enviar desde el `applicationScope` es necesario porque la pantalla de la pelea se destruye al pasar a la victoria.
- **Revisión:** [ ] revisado por Persona 1 antes del PR

### P1-005 · 2026-12-05 · Claude Code (Claude Sonnet 5.5)
- **Spec / rama:** [`and-003-screens`](specs/and-003-screens.md) / `feature/android-screens` (sale de `feature/fight-stats`).
- **Objetivo:** que el alumno vea el ranking de la escuela, su historial y su perfil, y pueda cerrar sesión.
- **Técnica de prompting:**
  - La spec aprobada como prompt; un commit por pantalla.
  - Para probar sin el login de Google, la IA levantó el backend real en local (copia solo de los archivos versionados, sin `.env`) y apuntó el emulador ahí de forma temporal.
  - Recorrido en el emulador comparando las capturas con los registros de red y con las respuestas de la API.
- **Prompt:** (literal) "si, continuemos"
- **Resultado:**
  - Ranking, Historial y Perfil con carga, error, vacío y "Reintentar"; botones en el menú; "Cerrar sesión".
  - CA-1 a CA-6 verificados contra la API local; de paso, `and-001` CA-2, `and-002` CA-6 (con conexión) y `ops-001` CA-5.
- **Correcciones humanas:** ninguna sobre `and-003` hasta ahora.
- **Correcciones de la IA:** las pausas que usaba en la consola no esperaban y varias capturas salían a media transición; pasó a pausar dentro del emulador.
- **Decisiones propias de la IA, a validar:**
  - "Cerrar sesión" en el encabezado de Perfil.
  - La fila propia del ranking dice "(tú)", además de ir resaltada.
- **Lecciones:** ejecutar el backend en local permite probar las pantallas sin depender de Google Cloud ni tocar producción.
- **Revisión:** [ ] revisado por Persona 1 antes del PR

### P1-006 · 2026-12-05 · Claude Code (Claude Sonnet 5.5)
- **Spec / rama:** [`and-004-room`](specs/and-004-room.md) y [`PLAN.md`](PLAN.md) §8 / `feature/android-room` (sale de `feature/android-screens`).
- **Objetivo:** mostrar el ranking y el historial sin conexión, no perder las peleas jugadas sin red, y dejar documentado el cierre del trabajo de Persona 1.
- **Técnica de prompting:**
  - La spec aprobada como prompt; un commit por grupo de requisitos.
  - Versión de `sqlite-framework` consultada en el repositorio de Maven de Google.
  - Prueba en el emulador contra el backend en local, alternando el modo avión y comparando capturas, registros de red y respuestas de la API.
  - Pruebas JVM temporales con API y DAO falsos para las ramas que el emulador no provoca (`503`, `401`, `422`, envíos simultáneos).
- **Prompt:** (literal) "si, y en ese mismo pr que hagas venga el cierre de persona 1."
- **Resultado:**
  - Base de datos Room con tres tablas; caché del ranking y del historial con aviso; peleas pendientes con reenvío al abrir la app y al volver al menú; limpieza al cerrar sesión.
  - CA-1 a CA-7 verificados en el emulador contra la API local.
  - `PLAN.md`: estado actualizado y §8 con entregas, orden de fusión, pendientes, limitaciones y notas para Persona 2.
- **Correcciones humanas:** ninguna sobre `and-004` hasta ahora.
- **Correcciones de la IA:**
  - Faltaba un `import` y la compilación falló; se corrigió antes de subir.
  - Un comentario duplicado en `SubmissionState` dejaba sin documentar la primera línea; se unió.
  - El plan pedía probar los contadores con un `FightRepository` falso, que ya no se puede sustituir así: se cambió por un `FightSubmitter`.
- **Decisiones propias de la IA, a validar:**
  - Borrar historial y pendientes también cuando entra una cuenta de Google distinta de la anterior.
  - Cerrar sesión intenta enviar las pendientes y espera la respuesta, aunque tarde.
  - Un `422` en el reenvío descarta la pelea.
  - "Reintentar" dentro del aviso de datos guardados.
- **Lecciones:** guardar sin conexión obliga a decidir de quién es cada dato local cuando cambia la sesión.
- **Revisión:** [ ] revisado por Persona 1 antes del PR

### P1-007 · 2026-12-06 · Claude Code (Claude Opus 5.5)
- **Spec / rama:** [`and-006-arenas`](specs/and-006-arenas.md) / `feature/android-arenas` (sale de `main`).
- **Objetivo:** cambiar el fondo actual (una foto) a un estilo 16 bits que combine con los luchadores, sumar más escenarios del campus y dejar que el jugador elija uno o lo deje al azar.
- **Técnica de prompting:**
  - Iteración visual antes de escribir la spec. Primero se probaron varios estilos retro sobre el fondo actual, y Persona 1 eligió 16 bits. Después se convirtieron las fotos del campus en dos rondas de correcciones, revisando hojas de contacto con los luchadores encima.
  - Script de Python (Pillow y OpenCV) fuera del repositorio. Expande la foto a 20:9, quita personas, reduce a 32 colores con tramado y dibuja alumnos, mantas y gradas en pixel art.
  - Con los escenarios aprobados se escribió la spec y luego se implementó, con un commit por grupo de requisitos.
  - Prueba en un emulador en modo avión con un token de depuración falso: entra al menú sin Google y las peleas quedan como pendientes en Room, donde se revisó el `arenaId`.
- **Prompt:** (literal) "super, ahora si estan muy bien los 7 escenarios, los puedes implementar al juego? en otra rama y conmigo de autor (MiguelAm14) , y que el jugador pueda elegir el escenario o bien ponerlos al azar, y ponles nombres chidos"
- **Prompt de seguimiento:** (literal) "aprovechando en la misma rama, la diferencia de tamanio entre personajes se ve muy grande, podemos ajustar los tamanos de los sprites?" y después (literal) "siento que los personajes son muy pequenos, los puedes hacer un poco mas grandes?"
- **Resultado:**
  - Siete escenarios de 320×144 en `drawable-nodpi`: Puerta del Tec, Pasillo del 19, Cristal al Atardecer, Turno Nocturno, La Tolvanera, Diamante al Ocaso y Lab 404. Se dibujan sin suavizado.
  - Selector ◀ ▶ en la pantalla de selección, con "Al azar" como opción inicial.
  - `GameCatalogTest` con 3 pruebas. CA-1 a CA-5 verificados (detalle en la spec, §9).
  - `ARENA-06`: los 15 sprites con lienzo cuadrado, sin espacio vacío de sobra y con los pies a la misma altura. Lamia, que salía chica y flotando, quedó de la estatura de los demás. En la pelea se dibujan 1.3 veces más grandes, sin cambiar los golpes. CA-6 verificado en el emulador.
- **Correcciones humanas** (sobre los escenarios, antes de la spec):
  - Se descartaron tres fotos: el salón, el estacionamiento y detrás de los salones.
  - Primera ronda:
    - Entrada: la multitud y los luchadores parecían estar sobre las paredes.
    - Pasillo del 19: la expansión había duplicado el edificio.
    - Cristal: el edificio no es todo de cristal, solo el centro.
    - Béisbol: el público debía estar en las gradas.
    - En general faltaba profundidad.
  - Segunda ronda:
    - Entrada: quitar a los alumnos detrás de la reja.
    - Pasillo: unos alumnos parecían flotar o atravesar el árbol.
    - Cristal: centrar la manta.
    - Noche: quitar unas ventanas amarillas.
    - Béisbol: más público en las gradas.
    - Cómputo: enderezar un pilar.
  - Ya con los escenarios en el juego, Persona 1 notó que los luchadores se veían de tamaños muy distintos (`ARENA-06`).
  - Persona 1 pidió ver el emulador en su pantalla y no solo las capturas de la IA.
  - Con los tamaños ya parejos, Persona 1 los sintió pequeños y pidió agrandarlos.
- **Correcciones de la IA:**
  - Las expansiones por costuras rompían letreros y deformaban el cristal. Se cambiaron por zonas protegidas, lotes pequeños y una fachada lateral sintetizada.
  - Al rellenar huecos grandes salían triángulos; se recortó más arriba, de modo que esas zonas quedan detrás de los botones.
  - Gradle tomaba el JRE de VS Code, sin `jlink`, y no compilaba. Se usó el JDK 25 de `~/.gradle/jdks`.
- **Decisiones propias de la IA, a validar:**
  - Los nombres de los escenarios.
  - Guardar el arte a 320×144 y escalarlo en pantalla, en lugar de guardarlo a 1920×864.
  - "Al azar" se resuelve en la navegación, así que la ruta y la API no cambian.
  - La elección del escenario se guarda con `rememberSaveable` solo dentro de la sesión; no se recuerda al cerrar la app.
  - "Al azar" no se traduce aquí; queda para `and-005`.
  - La estatura de cada pose (de 0.80 a 0.97 del cuadro) se ajustó a ojo con una hoja de comparación.
  - Agrandar solo el dibujo (×1.3) y no `FIGHTER_WIDTH`, para no cambiar los alcances ni los límites de la pelea.
- **Lecciones:**
  - Con arte, revisar hojas de contacto con los luchadores y los botones encima evita sorpresas de composición en el juego.
  - El modo avión con un token falso permite probar la pelea completa sin tocar producción.
- **Revisión:** [ ] revisado por Persona 1 antes del PR

### P1-008 · 2026-12-06 · Claude Code (Claude Opus 5.5)
- **Spec / rama:** [`and-007-retro-menu`](specs/and-007-retro-menu.md) / `feature/android-arenas` (la misma rama de `and-006`, a pedido de Persona 1).
- **Objetivo:** que el menú de inicio se vea como la pantalla de título de un juego 16 bits.
- **Técnica de prompting:**
  - Propuesta corta antes de programar: fondo de escenario, logo pixel, luchadores, botones pixelados y fuente pixel.
  - Fuente libre descargada del repositorio público de Google Fonts, con su licencia. Se revisó que tuviera los caracteres del español.
  - Logo generado con Python y revisado en una vista ampliada antes de llevarlo a la app.
  - Revisión en el emulador que Persona 1 tenía abierto, con capturas del menú en reposo y con un botón presionado.
- **Prompt:** (literal) "aprovechando que la rama es de features de Ui, puedes tambien mejorar el menu de inicio? que se vea mas de juego y mas estilo 16 bits"
- **Prompt de seguimiento:** (literal) "se ve genial!! puedes incluir ese mismo estilo en las demas pantallas del juego? y un detalle menor, que los personajes se vean el uno al otro, por que en este ejmplo ven en la misma direccion"
- **Resultado:**
  - `Retro.kt` con `PixelFont`, `PixelButton` y `Modifier.scanlines()`, para reutilizar en otras pantallas.
  - Menú con escenario y luchadores al azar, logo "FIGHTEC" en pixel art, botones que se hunden y un cursor que parpadea junto a JUGAR.
  - CA-1 a CA-5 verificados (detalle en la spec, §9).
  - El mismo estilo en login, selección, ranking, historial, perfil, victoria y pelea. CA-6 y CA-7 verificados, salvo el login.
  - Oswaldo marcado como "mira a la izquierda": ya no pelea de espaldas al rival.
- **Correcciones humanas:** en el menú, Persona 1 vio a los dos luchadores mirando hacia el mismo lado. La causa era el dato de Oswaldo en el catálogo, que también afectaba la pelea.
- **Correcciones de la IA:**
  - La flecha ▶ de la fuente se veía deforme; se cambió por un triángulo dibujado con `Canvas`.
  - `maxWidth` no se podía leer dentro de `with(LocalDensity.current)` ni dentro de la columna, y la compilación falló dos veces; se leyó antes.
  - Los controles de la pelea se veían negros y los nombres chocaban con el reloj; se corrigió tras revisar la captura.
  - En Historial el título quedaba cargado a la derecha; ahora se centra en la pantalla.
- **Decisiones propias de la IA, a validar:**
  - La fuente Press Start 2P y la paleta: JUGAR rojo, los demás azules y el subtítulo amarillo.
  - Escenario y luchadores al azar en cada apertura de la app.
  - Botones sin efecto *ripple*.
  - El fondo de cada pantalla: escenario al azar en las listas, el elegido en la selección y el de la pelea en la victoria.
  - Las barras del rival se vacían hacia la derecha.
- **Lecciones:** dejar los textos como texto, con una fuente pixel, y no como imágenes mantiene abierta la traducción de `and-005`.
- **Revisión:** [ ] revisado por Persona 1 antes del PR

### P1-009 · 2026-12-07 · Claude Code (Claude Opus 5.5)
- **Spec / rama:** [`and-005-i18n`](specs/and-005-i18n.md) (v0.4) y [`and-006-arenas`](specs/and-006-arenas.md) (v0.5) / `feature/android-arena-names`.
- **Objetivo:** que con la app en inglés el nombre del escenario también salga en inglés.
- **Técnica de prompting:**
  - Antes de tocar código se buscó dónde se decidió no traducirlos: `and-005` §2 y `and-006` §2 lo decían explícitamente. Primero se cambiaron las specs, con un requisito nuevo (`I18N-08`), y después el código.
  - Rama aparte de la de sonido (`and-008`), aunque se pidieron juntas: son dos funcionalidades.
- **Prompt:** (literal) "oye estan muy padres, puedes implementarlo porfa. y de paso tambien un detalle, que al cambiar a ingles tmb se traduzca el nombre de la arena"
- **Resultado:**
  - `ArenaInfo.name` pasó de texto a recurso (`@StringRes`), con siete claves `arena_name_*` en español y en inglés.
  - La selección muestra el nombre y la descripción de la miniatura con `stringResource`.
  - `GameCatalogTest` comprueba recursos distintos; `StringsTest` ya obliga a que estén en los dos idiomas.
  - `./gradlew testDebugUnitTest assembleDebug` pasa.
- **Correcciones humanas:** *(pendiente de la revisión de Persona 1)*
- **Correcciones de la IA:** la compilación falló porque Gradle tomaba el JRE de la extensión de Java de VS Code, que no trae `jlink`; se compiló con el JDK 21 instalado (`JAVA_HOME`).
- **Decisiones propias de la IA, a validar:** los nombres en inglés: Tec Gate, Building 19 Hall, Sunset Glass, Night Shift, The Dust Devil, Diamond at Dusk y Lab 404 (este no cambia). El más largo tiene 16 caracteres, menos que "Cristal al Atardecer" (20), así que cabe en la selección.
- **Lecciones:** una decisión de "no incluye" en una spec también es un requisito: cambiarla pide cambiar la spec en el mismo PR.
- **Revisión:** [ ] revisado por Persona 1 antes del PR

### P1-010 · 2026-12-07 · Claude Code (Claude Opus 5.5)
- **Spec / rama:** [`and-008-sound`](specs/and-008-sound.md) / `feature/android-sound-music`.
- **Objetivo:** que el juego tenga los efectos de sonido que faltaban y una pista de música por escenario.
- **Técnica de prompting:**
  - Antes de la spec, una muestra para escuchar: una página que sintetiza en vivo, con la Web Audio API, las 8 pistas y los 17 efectos, más un botón que simula una pelea completa.
  - Con la muestra aprobada, la spec. El código de la muestra pasó a `tools/sound/` y se ejecuta en Node para generar los OGG, así que el juego suena igual que lo aprobado.
  - Se revisaron los eventos que ya existían en `FightViewModel` para decidir dónde suena cada efecto. Para cada requisito, una prueba que se comprobó que falla.
  - La versión de `node-web-audio-api` se consultó en npm antes de fijarla. Context7 no tenía esa librería.
- **Prompt:** (literal) "quiero que agreges efectos de sonido que faltan y banda sonora para cada arena. primero dame una muestra de los sonidos y banda sonora propuestos"
- **Prompt de seguimiento:** (literal) "oye estan muy padres, puedes implementarlo porfa. y de paso tambien un detalle, que al cambiar a ingles tmb se traduzca el nombre de la arena"
- **Resultado:**
  - `tools/sound/` (`synth.mjs`, `render.mjs`) y 25 OGG en `res/raw/` (1.4 MB). `hit1.mp3` se reemplazó por `sfx_hit_light.ogg`.
  - `FightViewModel.sounds` con 12 eventos de pelea; `SoundPlayer` (`SoundPool`) y `MusicPlayer` (`MediaPlayer`) para toda la app.
  - Música según la ruta, *jingle* de resultado, sonidos en los botones pixel y pausa en segundo plano.
  - `FightSoundTest` y `SoundAssetsTest` (11 pruebas) en verde, junto con las anteriores.
- **Correcciones humanas:** *(pendiente de la revisión de Persona 1)*
- **Correcciones de la IA:**
  - La muestra pedía la onda `"tri"`, que no existe. El navegador la tocaba como seno sin avisar; Node la rechazó. Se cambió a `"sine"`, que es lo que se escuchó.
  - El impacto del especial pasaba del máximo y los *jingles* se cortaban: se agregó un límite de pico y más duración.
  - No se pudo abrir la muestra en un navegador local para revisarla: se publicó después de revisar solo la sintaxis y que las melodías cuadraran.
- **Decisiones propias de la IA, a validar:**
  - Los títulos, tempos y tonalidades de las pistas, y que el tema de menú suene también en el login, la selección y las listas.
  - `MediaPlayer` y no Media3 ExoPlayer, para no agregar dependencias. Hay que escuchar si el bucle tiene un hueco en el teléfono.
  - Que suenen los efectos de la CPU también (sus golpes, saltos y aterrizajes), y "especial listo" solo para el jugador.
  - Sin ajuste de volumen ni silencio en el juego.
- **Lecciones:** generar los audios con el mismo código de la muestra evita la pregunta "¿suena igual que lo que aprobé?", y deja los audios reproducibles y sin licencias.
- **Revisión:** [ ] revisado por Persona 1 antes del PR

### P1-011 · 2026-12-07 · Claude Code (Claude Opus 5.5)
- **Spec / rama:** [`and-009-settings-difficulty`](specs/and-009-settings-difficulty.md) / `feature/android-settings`.
- **Objetivo:** que la CPU sea más difícil, y poder silenciar la música y ajustar el volumen de la música y de los efectos.
- **Técnica de prompting:**
  - Archivo de instrucciones del proyecto (CLAUDE.md): primero la spec, aprobada antes del código.
  - Preguntas de aclaración antes de la spec, con opciones y una recomendada: cómo subir la dificultad, qué silencia el botón, dónde va y si los volúmenes van juntos o separados.
  - Una prueba de balance que simula 200 peleas con jugadores programados, en lugar de ajustar la CPU "a ojo". Con ella se midió cada cambio de la CPU antes de quedarse con uno.
- **Prompt:** (literal) "let us implement another function for this project, this isn't part of the rubric though, so it can be just added in the same way in specs, it can be part of the and-009 specs. I want the game to be a little bit more challenging and also add a button to mute and demute the music and also settings to adjust the volume."
- **Decisiones de Persona 1:** una sola dificultad, más alta, para todos (un selector mezclaría victorias fáciles y difíciles en el ranking); el botón silencia solo la música; va en el menú y en la pelea; volúmenes separados para música y efectos.
- **Prompt de seguimiento:** (literal) "can you make it a 4/10 difficulty wise? instead of doing more commits, can you work over the changes already made please? Later it will be harder when difficulty modes are added, but that is a feature for another day."
- **Resultado:**
  - `CpuTuning` con los números de la CPU, el castigo (`TUNE-04`) y la guardia de combo (`TUNE-13`).
  - `AudioSettings`, `SettingsRepository` (DataStore `settings`), volumen en `MusicPlayer` y `SoundPlayer`.
  - Pantalla AJUSTES, `PixelVolumeMeter` y `MuteButton` en el menú, la pelea y los ajustes. Textos en español e inglés.
  - `FightDifficultyTest`, `FightBalanceTest` y `AudioSettingsTest` (15 pruebas) en verde, junto con las 26 anteriores.
  - Revisado en un emulador: la pantalla AJUSTES, el silencio (la pista sigue en `started`, en silencio), el guardado tras cerrar la app y el silencio en la pelea. Falta escuchar el sonido en un teléfono.
- **Correcciones humanas:**
  - La IA dejó la CPU en un nivel que estimó en 5 de 10 (`cooldown` 20). Persona 1 la pidió en 4 de 10: `cooldown` 24, con el que el Golpeador gana 119 de 200 peleas. La dificultad más alta queda para los modos de dificultad de otra spec.
- **Correcciones de la IA:**
  - Los valores de la CPU de la v0.1 de la spec no servían: el jugador que solo aprieta puño ganaba 200 de 200 peleas, igual que antes. Con un seguimiento cuadro por cuadro se encontró la causa: un golpe aturde 20 cuadros y el siguiente puño llega a los 19, así que la CPU nunca tenía un cuadro libre. Se agregó la guardia de combo y la defensa a alcance del ataque, y se bajó el `cooldown` (spec v0.3).
  - `cooldown` 20 bajaba mucho más que 22 o 18; podía ser una coincidencia con el ritmo fijo del bot. Se agregó un Golpeador irregular, que confirmó la tendencia.
  - La spec decía que los ajustes no entraban al respaldo en la nube; la app sí respalda todo. Se corrigió la frase antes de aprobarla.
  - El almacén de ajustes iba en `services/`, pero en este proyecto los ViewModels solo usan repositorios: pasó a `repositories/SettingsRepository.kt`.
- **Decisiones propias de la IA, a validar:**
  - Los números finales de la CPU y que el castigo sea siempre un puño.
  - Silenciar es volumen 0 y no pausa, para que la pista siga donde iba.
  - Pasos de 10 con ◀ ▶ en lugar de un deslizador libre, y la curva `(v / 100)²`.
  - Que la app espere a leer los ajustes, junto con la sesión, antes de mostrar la primera pantalla.
- **Lecciones:** la prueba de balance encontró en segundos un problema que el ajuste de números no iba a resolver. Medir antes de afinar ahorró varias vueltas de "jugar y ver".
- **Revisión:** [ ] revisado por Persona 1 antes del PR

---

## Persona 2 — Git, entregables, traducciones y pruebas

| ID | Fecha | Herramienta | Tema | Spec / rama |
|---|---|---|---|---|
| P2-001 | 2026-12-06 | Claude Code (Claude Sonnet 5.5) | Llave de firma compartida para el login con Google (`ops-005`) | `docs/backend-handoff` |
| P2-002 | 2026-12-06 | Claude Code (Claude Sonnet 5.5) | Limpieza del repositorio (`ops-002`) y entrega del backend: README y contrato (`be-008`) | `docs/handoff-implementation` |
| P2-003 | 2026-12-06 | Claude Code (Claude Sonnet 5.5) | Traducciones y selector de idioma (`and-005`) y pruebas de los contadores (`and-002`) | `feature/android-i18n` |

### P2-001 · 2026-12-06 · Claude Code (Claude Sonnet 5.5)
- **Spec / rama:** [`ops-005-shared-debug-key`](specs/ops-005-shared-debug-key.md) / `docs/backend-handoff` (PR #17).
- **Objetivo:** que el login con Google funcione en cualquier computadora y en el APK descargado de *Releases*, sin crear un cliente de Google por cada llave.
- **Técnica de prompting:**
  - Primero se preguntó cómo estaba el login y se comparó el problema de fondo (cada máquina firma con su propia llave de *debug*) con las opciones: un cliente por llave, o una llave compartida.
  - Se pidió explicar qué riesgo tiene subir la llave al repositorio antes de decidir.
  - Spec antes que código; la llave y la configuración, en commits separados y con el mismo SHA-1 comprobado con `signingReport` y `apksigner`.
- **Prompt:** (literal) "lo puedes hacer pero en esta misma y rama y usando c0razon-de-lavadora como autor? por favor"
- **Resultado:**
  - `app/fightec-debug.keystore` (alias `fightec`, válida hasta 2054) y `signingConfigs.debug` en `app/build.gradle.kts`.
  - El SHA-1 queda anotado en la spec (§9) y `ops-001` ya apunta a `ops-005`.
  - Probado en el emulador: el login con Google responde `200` con la llave compartida.
- **Correcciones humanas:** Persona 1 cambió el SHA-1 del cliente Android en Google Cloud y agregó una cuenta al emulador para la prueba.
- **Correcciones de la IA:**
  - El primer toque en el botón falló: Credential Manager espera 3 s y Google respondió tarde. El segundo toque funcionó.
  - La app entraba sola por el `DEBUG_TOKEN`; hubo que cerrar sesión para ver el botón de Google.
- **Decisiones propias de la IA, a validar:** la llave va en el repositorio con contraseña `android` (es de *debug*, no protege datos), y `release.yml` no cambia porque ya compila con `assembleDebug`.
- **Lecciones:** el SHA-1 no es un secreto; lo sensible sería una llave de *release*, que nunca se sube.
- **Revisión:** [ ] revisado por Persona 1 antes del PR

### P2-002 · 2026-12-06 · Claude Code (Claude Sonnet 5.5)
- **Spec / rama:** [`ops-002-git-rules`](specs/ops-002-git-rules.md) y [`be-008-handoff`](specs/be-008-handoff.md) / `docs/handoff-implementation`.
- **Objetivo:** dejar el repositorio limpio (sin `.idea/`, con `CLAUDE.md`) y la entrega del backend documentada: README raíz, contrato aprobado y sin menciones a Postman.
- **Técnica de prompting:**
  - Las specs se aprobaron en el PR #17; la implementación va en una rama nueva porque ese PR se fusionó antes de hacerla.
  - Un commit por requisito, con su etiqueta, y revisión de cada diff antes del commit.
  - Verificación de los criterios con búsquedas: "postman" y las cadenas de conexión en lo que cambió, y los enlaces del README con `curl`.
- **Prompt:** (literal) "ok muy bien, entonces continuemos con lo de persona 2"
- **Resultado:**
  - `.idea/` fuera del control de versiones y `/.idea/` en `.gitignore`.
  - `CLAUDE.md` en la raíz, enlazado desde la guía.
  - README raíz con qué es FighTec, arquitectura, enlaces (API, Swagger, `/health`, *Releases*), cómo correr y cómo usar el usuario de prueba, sin tokens.
  - Contrato v1.0.2: aprobado, URL de producción, §8 al día, §9 con las cuatro decisiones.
  - Postman solo queda en este registro y en la spec de `be-008`.
- **Correcciones humanas:** *(pendiente de la revisión de Persona 1)*
- **Correcciones de la IA:**
  - El primer borrador del README anunciaba "Español e inglés", que todavía no existe (`and-005`); se quitó.
  - `create_test_user.py` también nombraba a Postman, en un mensaje de consola; se cambió el texto sin tocar la lógica.
  - La arquitectura del README se corrigió para mostrar que el consumidor guarda en PostgreSQL y en MongoDB.
- **Decisiones propias de la IA, a validar:** el README resume y enlaza en lugar de repetir `backend/README.md`; `CLAUDE.md` cabe en una página.
- **Lecciones:** si un PR se fusiona antes de implementar, las specs quedan aprobadas pero sin cumplir: conviene revisar el índice antes de seguir.
- **Revisión:** [ ] revisado por Persona 1 antes del PR

### P2-003 · 2026-12-06 · Claude Code (Claude Sonnet 5.5)
- **Spec / rama:** [`and-005-i18n`](specs/and-005-i18n.md) y [`and-002-fight-stats`](specs/and-002-fight-stats.md) (pruebas) / `feature/android-i18n`.
- **Objetivo:** cerrar el trabajo de Persona 2 en un solo PR: la app en español e inglés con selector de idioma, y las pruebas unitarias de `FightViewModel`.
- **Técnica de prompting:**
  - Primero las pruebas, porque no dependen del resto, y después la traducción por grupos de pantallas, con un commit por grupo.
  - Las pruebas se hicieron deterministas con un `Random` falso y un reloj falso, y se comprobó que fallan: se quitó a propósito la bandera del envío único y `result_is_submitted_once` falló.
  - La versión de AppCompat se consultó en la documentación de Android y en Google Maven antes de fijarla.
  - La verificación se hizo en el emulador que tenía Persona 1: capturas de cada pantalla en inglés, cambio y persistencia del idioma con `cmd locale`, y un volcado de la interfaz para leer las descripciones de accesibilidad.
  - Para probar la pelea sin ensuciar producción: modo avión, y después se borró de la base local la pelea pendiente de la prueba (era la única).
- **Prompt:** (literal) "ya mergee el pr. para el proximo quiero que mezcles and 005 con and 002 para termianr todo con el proximo pr"
- **Resultado:**
  - `FightViewModelTest` (9 pruebas) y `StringsTest` (3 pruebas); se borró `ExampleUnitTest`.
  - 70 textos en `values/strings.xml` y `values-en/strings.xml`; ninguna pantalla con texto fijo.
  - Botón ES / EN en el menú; el idioma se guarda al cerrar la app.
  - Descripciones de accesibilidad en los botones de la pelea y en las flechas de arena.
  - Verificación en Android 15 (detalle en `and-005` §9).
- **Correcciones humanas:** *(pendiente de la revisión de Persona 1)*
- **Correcciones de la IA:**
  - El selector de idioma quedó encima de los íconos de la barra de estado; se movió debajo de las barras del sistema.
  - Los botones de la pelea se leían como "flecha" o como el emoji; se cambió para que se lea la acción.
  - El sprite de cada luchador decía "Jugador" o "CPU", texto escrito en el ViewModel; ahora usa el nombre del personaje.
- **Decisiones propias de la IA, a validar:**
  - `Theme.AppCompat.Light` y no `DayNight`, para que la apariencia no cambie.
  - Los nombres de personajes y arenas no se traducen.
  - Un `StringsTest` que compara las claves de los dos idiomas, para que el CI avise si falta una traducción.
- **Lecciones:** una vez el idioma elegido volvió al del sistema tras reinstalar la app, y no se repitió; hay que revisarlo en un teléfono real. Falta probar en Android 12 o menor.
- **Revisión:** [ ] revisado por Persona 1 antes del PR
