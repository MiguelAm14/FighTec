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
- **Revisión:** [ ] revisado por Persona A antes del PR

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
