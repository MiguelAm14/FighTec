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
| [`be-005-nosql-stats.md`](be-005-nosql-stats.md) | `NOSQL` | Persona A | Verficada | `feature/backend-nosql` |
| [`be-006-queue.md`](be-006-queue.md) | `QUEUE` | Persona A | Implementada | `feature/backend-queue` |
| [`be-007-deploy.md`](be-007-deploy.md) | `DEPLOY` | Persona A | Implementada | `chore/backend-deploy` |

> Persona B y Persona C: agreguen aquí sus specs (`and-…`, `ops-…`) con su propia etiqueta, por ejemplo `NET`, `ROOM`, `I18N`, `GSI`, `CI`.
