# Registro de uso de IA (Vibecoding)

Este documento es la evidencia de cómo el equipo usa herramientas de IA (Claude Code, Cursor, Copilot, etc.) dentro de la metodología *Spec-Driven Development* (ver [`FighTec_SpecDriven.md`](FighTec_SpecDriven.md)).

## Reglas

1. **Registrar al momento**, el mismo día del trabajo. Documentar solo al final se nota y vale menos.
2. **Un registro por lote o interacción significativa**: una spec, una funcionalidad, un bug difícil. No hace falta registrar cada autocompletado.
3. **Prompt literal** si es corto. Si es largo, un **resumen fiel**, indicando cuál de los dos es.
4. **Siempre registrar las correcciones humanas**: qué estaba mal o incompleto en la salida de la IA y qué decidió la persona.
5. **Nunca pegar secretos** (tokens, `DATABASE_URL`, contraseñas).
6. Cada persona escribe **solo en su sección**, con su prefijo de ID (`A-`, `B-`, `C-`). Así no hay conflictos de merge ni IDs repetidos.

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
  - 222 pruebas en verde sin servicios y 247 con PostgreSQL y MongoDB locales.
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
- **Revisión:** [ ] revisado por Persona A antes del PR

---

## Persona B — App Android (arquitectura, red y Room)

| ID | Fecha | Herramienta | Tema | Spec / rama |
|---|---|---|---|---|
| | | | | |

---

## Persona C — Google, Git, CI/CD, IA y presentación

| ID | Fecha | Herramienta | Tema | Spec / rama |
|---|---|---|---|---|
| | | | | |
