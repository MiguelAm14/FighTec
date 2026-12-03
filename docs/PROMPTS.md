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
