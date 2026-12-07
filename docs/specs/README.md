# Especificaciones (Spec-Driven Development)

Esta carpeta guarda una **especificación por funcionalidad**. La regla del equipo: **primero la spec, luego el código**. La metodología completa está en [`../FighTec_SpecDriven.md`](../FighTec_SpecDriven.md).

## Jerarquía

1. [`../API_CONTRACT.md`](../API_CONTRACT.md): contrato compartido backend ↔ Android. Es la spec de más alto nivel.
2. `docs/specs/*.md`: specs por funcionalidad. Detallan el contrato y **nunca lo contradicen**. Si una spec necesita cambiarlo, primero va un PR al contrato.

## Convenciones

- **Nombre de archivo:** `<área>-<NNN>-<slug>.md`, por ejemplo `be-003-auth.md`.
  - Áreas: `be` (backend, Persona A), `and` (Android, Persona B), `ops` (Google, Git, CI/CD, presentación, Persona C).
  - Cada área numera por su cuenta, así no chocamos al trabajar en paralelo.
- **Etiqueta de requisitos:** cada spec reserva una etiqueta única en la tabla de abajo (p. ej. `AUTH`). Sus requisitos se numeran `AUTH-01`, `AUTH-02`…, y los commits los citan: `feat(auth): verify Google idToken [AUTH-02]`.
- **Plantilla:** copiar [`_TEMPLATE.md`](_TEMPLATE.md).
- **Estados:** `Borrador` → `Aprobada` → `Implementada` → `Verificada` (o `Obsoleta`).
  - **Aprobada:** revisada por el responsable y otro integrante. Recién aquí se escribe código.
  - **Implementada:** el código está en la rama y las pruebas pasan.
  - **Verificada:** se comprobaron todos los criterios de aceptación y el PR se fusionó.

## Índice

| Spec | Etiqueta | Responsable | Estado | Rama |
|---|---|---|---|---|
| [`be-001-backend-setup.md`](be-001-backend-setup.md) | `SETUP` | Persona A | Verificada | `feature/backend-setup` |
| [`be-002-database.md`](be-002-database.md) | `DB` | Persona A | Verificada | `feature/backend-db` |
| [`be-003-auth.md`](be-003-auth.md) | `AUTH` | Persona A | Verificada | `feature/backend-auth` |
| [`be-004-fights-ranking.md`](be-004-fights-ranking.md) | `FIGHT` | Persona A | Verificada | `feature/backend-fights` |
| [`be-005-nosql-stats.md`](be-005-nosql-stats.md) | `NOSQL` | Persona A | Verificada | `feature/backend-nosql` |
| [`be-006-queue.md`](be-006-queue.md) | `QUEUE` | Persona A | Verificada | `feature/backend-queue` |
| [`be-007-deploy.md`](be-007-deploy.md) | `DEPLOY` | Persona A | Verificada | `chore/backend-deploy` |
| [`be-008-handoff.md`](be-008-handoff.md) | `HANDOFF` | Persona 2 | Implementada | `docs/handoff-implementation` |
| [`and-001-network.md`](and-001-network.md) | `NET` | Persona 1 | Implementada | `feature/android-network` |
| [`and-002-fight-stats.md`](and-002-fight-stats.md) | `COUNT` | Persona 1 · Persona 2 (pruebas) | Implementada | `feature/fight-stats` |
| [`and-003-screens.md`](and-003-screens.md) | `SCREENS` | Persona 1 | Implementada | `feature/android-screens` |
| [`and-004-room.md`](and-004-room.md) | `ROOM` | Persona 1 | Implementada | `feature/android-room` |
| [`and-005-i18n.md`](and-005-i18n.md) | `I18N` | Persona 2 | Implementada | `feature/android-i18n` |
| [`and-006-arenas.md`](and-006-arenas.md) | `ARENA` | Persona 1 | Implementada | `feature/android-arenas` |
| [`and-007-retro-menu.md`](and-007-retro-menu.md) | `MENU` | Persona 1 | Implementada | `feature/android-arenas` |
| [`and-008-sound.md`](and-008-sound.md) | `SOUND` | Persona 1 | Implementada | `feature/android-sound-music` |
| [`and-009-settings-difficulty.md`](and-009-settings-difficulty.md) | `TUNE` | Persona 1 | Implementada | `feature/android-settings` |
| [`ops-001-google-sign-in.md`](ops-001-google-sign-in.md) | `GSI` | Persona 1 | Implementada | `feature/google-login` |
| [`ops-002-git-rules.md`](ops-002-git-rules.md) | `GIT` | Persona 2 | Implementada | `docs/handoff-implementation` |
| [`ops-005-shared-debug-key.md`](ops-005-shared-debug-key.md) | `KEY` | Persona 2 | Implementada | `docs/backend-handoff` |
| `ops-004-demo.md` | `DEMO` | Por definir | Por escribir | `docs/demo` |

> Reparto para el cierre en [`../PLAN.md`](../PLAN.md): Persona 1 y Persona 2. La presentación (`ops-004`) queda fuera de ese reparto. El CI (`ops-003`) ya existe en `.github/workflows/ci.yml`.
