# FighTec · Guía de trabajo con Spec-Driven Development

> **Estado: borrador v0.1** (2026-12-01). Se completará al terminar el backend, con specs reales como ejemplo. Ya se puede usar tal como está.

## 1. Qué es y por qué lo usamos

**Spec-Driven Development (SDD):** antes de programar una funcionalidad se escribe una **especificación** corta y verificable: qué se va a hacer, qué no, y cómo sabremos que quedó bien. El código se escribe después, contra esa spec.

Con herramientas de IA (Claude Code, Cursor, Copilot), **la spec es el mejor prompt**: le da a la IA un contexto preciso y nos da a nosotros un criterio para revisar lo que produce.

Lo que nos aporta:

| Beneficio | Criterio de la rúbrica |
|---|---|
| Android y backend avanzan en paralelo gracias al contrato | Problema real, API Cloud |
| Cada PR se traza a una spec y a sus criterios de aceptación | Git & Colaboración (15) |
| Prompts estructurados y documentados, no autocompletado suelto | Vibecoding (+3) |
| Las pruebas salen de los criterios de aceptación y las corre el CI | CI/CD (+3) |

## 2. Artefactos

| Archivo | Qué es | Quién lo mantiene |
|---|---|---|
| [`docs/API_CONTRACT.md`](API_CONTRACT.md) | Contrato backend ↔ Android. Es la spec de más alto nivel. | Persona A; los cambios se aprueban en equipo |
| [`docs/specs/<área>-NNN-slug.md`](specs/README.md) | Una spec por funcionalidad, hecha con la [plantilla](specs/_TEMPLATE.md) | El responsable de la funcionalidad |
| [`docs/specs/README.md`](specs/README.md) | Índice de specs, etiquetas y estados | Todos |
| [`docs/PROMPTS.md`](PROMPTS.md) | Registro de uso de IA, una sección por persona | Cada uno la suya |

## 3. El ciclo de una funcionalidad

```
 1. Rama ─▶ 2. Spec (Borrador) ─▶ 3. Revisión (Aprobada) ─▶ 4. Implementación
                                                                     │
 7. Merge (Verificada) ◀─ 6. PR + registro IA ◀─ 5. Verificación (Implementada)
```

1. **Rama:** desde `main` actualizado: `git switch main && git pull && git switch -c feature/<slug>`.
2. **Spec:** copiar `docs/specs/_TEMPLATE.md` a `docs/specs/<área>-NNN-<slug>.md`, reservar una etiqueta en el índice y llenarla. Commit: `docs(spec): add and-001 network layer spec`.
3. **Revisión:** otra persona del equipo lee la spec y comenta. Cuando está de acuerdo, el estado pasa a **Aprobada**. **No se programa antes de este paso.**
4. **Implementación:** commits pequeños que citan los requisitos: `feat(net): add AuthInterceptor [NET-03]`.
5. **Verificación:** cada criterio de aceptación tiene una prueba (o una verificación manual descrita). Se marcan las tareas y el estado pasa a **Implementada**.
6. **PR y registro de IA:** entrada en `docs/PROMPTS.md` y PR con la plantilla de la §4. **Nadie aprueba su propio PR.**
7. **Merge:** al fusionar, el estado pasa a **Verificada** y se actualiza el índice.

## 4. Convenciones de Git

- **Nunca** se hace push directo a `main`; todo entra por PR con al menos una aprobación.
- **Ramas:** `feature/…`, `fix/…`, `chore/…`, `docs/…` (p. ej. `feature/android-network`, `feature/google-login`).
- **Commits:** en **inglés**, con el formato *Conventional Commits* y la etiqueta del requisito:
  - `feat(auth): verify Google idToken [AUTH-02]`
  - `fix(ranking): order ties by win rate [FIGHT-05]`
  - `docs(spec): add be-003 auth spec`
  - Tipos: `feat`, `fix`, `docs`, `test`, `refactor`, `chore`, `ci`.
- **Commits pequeños y frecuentes**, cada uno con **su propia cuenta** (`git config user.name` y `user.email`). La rúbrica revisa que los tres tengan aportes visibles.
- **Documentos en español; commits y código en inglés.**

**Plantilla del cuerpo del PR**
```markdown
## Spec
docs/specs/and-001-network.md (estado: Implementada)

## Qué cambia
- …

## Criterios de aceptación
- [x] CA-1 …
- [x] CA-2 …

## Cómo probar
1. …

## Registro de IA
docs/PROMPTS.md → B-003
```

## 5. Cómo usar la IA dentro del ciclo

**Archivo de instrucciones del proyecto.** El repo tiene un [`CLAUDE.md`](../CLAUDE.md) con nuestras reglas de trabajo: discutir dudas antes de tocar código, lotes con commits separados, una rama por funcionalidad, avisar de cambios incompatibles. Si usan Cursor o Copilot, copien esas reglas a `.cursorrules` o `.github/copilot-instructions.md`.

**Prompts por etapa** (adaptar los nombres):

| Etapa | Prompt de ejemplo |
|---|---|
| Spec | "Lee `docs/API_CONTRACT.md` §5.5 y `docs/specs/_TEMPLATE.md`. Redacta la spec `and-003` para la pantalla de Historial. No escribas código. Pregúntame lo que sea ambiguo." |
| Plan | "Con la spec `and-003` aprobada, propón un plan de implementación dividido en commits. No modifiques archivos todavía." |
| Implementación | "Implementa las tareas 1–3 de `and-003`. Respeta las capas UI → ViewModel → Repository → Service. Cita los IDs de requisito en cada commit." |
| Verificación | "Revisa el diff de la rama contra los criterios de aceptación de `and-003` y dime cuáles no se cumplen y por qué." |

**Reglas de oro**
- La IA se equivoca: **todo lo que genera se revisa**, y lo corregido se anota en `PROMPTS.md`.
- Un lote a la vez; mejor muchos commits pequeños que uno enorme.
- Nunca pegarle secretos (tokens, URLs de BD, contraseñas).

## 6. Specs sugeridas por persona

Etiquetas propuestas (pueden cambiarlas en el índice):

| Persona | Spec | Etiqueta | Cubre | Rúbrica |
|---|---|---|---|---|
| A | `be-001` … `be-007` | `SETUP`, `DB`, `AUTH`, `FIGHT`, `NOSQL`, `QUEUE`, `DEPLOY` | Backend, BD, Mongo, cola y despliegue | API Cloud (15), BD Cloud (10), NoSQL (+3), Colas (+3) |
| B | `and-001-network` | `NET` | Retrofit, OkHttp, `AuthInterceptor`, DTO del contrato, repositorios | Arquitectura (15) |
| B | `and-002-fight-stats` | `COUNT` | Contar golpes, patadas, especiales y bloqueos en `FightViewModel`, y enviar el resultado | Problema real (15) |
| B | `and-003-screens` | `SCREENS` | Ranking, Historial y Perfil, con estados de carga, error y reintento | Problema real (15) |
| B | `and-004-room` | `ROOM` | Caché de ranking e historial; peleas pendientes offline | Room (+3) |
| B | `and-005-i18n` | `I18N` | Textos a `strings.xml` (es) y `values-en` | CI/CD & Traducciones (+3) |
| C | `ops-001-google-sign-in` | `GSI` | Credential Manager, `LoginScreen`, `AuthViewModel`, JWT en DataStore | 3rd Party (15) |
| C | `ops-002-git-rules` | `GIT` | Protección de `main`, convención de ramas, quitar `.idea/` | Git (15) |
| C | `ops-003-ci` | `CI` | `android.yml` (assembleDebug + tests) y `backend.yml` (pytest) | CI/CD & Traducciones (+3) |
| C | `ops-004-demo` | `DEMO` | Cinco diapositivas, guion de demo y video de respaldo | Exposición (5), Demo (5) |

## 7. Definición de "terminado"

Una funcionalidad está terminada cuando:
- [ ] la spec está **Verificada** y su fila del índice está actualizada;
- [ ] todos los criterios de aceptación pasan, con prueba automática o verificación manual descrita;
- [ ] no rompe el contrato (si lo cambia, hubo un PR al contrato aprobado antes);
- [ ] no hay secretos en el repo;
- [ ] tiene su entrada en `docs/PROMPTS.md`;
- [ ] el PR fue aprobado por **otra** persona y se fusionó.

## 8. Ejemplo completo

*Pendiente:* se agregará al cerrar el backend, usando una spec real (`be-003-auth`) desde el borrador hasta el PR.
