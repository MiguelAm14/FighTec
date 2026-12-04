# be-004 · Peleas, historial y ranking

| Campo | Valor |
|---|---|
| **Estado** | Borrador |
| **Etiqueta** | `FIGHT` |
| **Responsable** | Persona A |
| **Revisor** | Persona A (aprobación de la spec) · Persona B o C (PR) |
| **Rama** | `feature/backend-fights` (sale de `feature/backend-auth` mientras su PR no se fusione) |
| **Rúbrica** | API Cloud & Swagger (15): endpoints principales de la app · BD Cloud (10): el ranking y el historial salen de PostgreSQL |
| **Relacionado** | `API_CONTRACT.md` §4 (`Fight`), §5.4, §5.5, §5.6 · `be-002` (tabla `fights`) · `be-003` (`get_current_user`) |

## 1. Contexto
Es el núcleo de la app: al terminar una pelea, Android envía el resultado. Con eso se arman el historial del jugador y el ranking de la escuela. Esta spec guarda la pelea directamente en PostgreSQL. MongoDB (`be-005`) y la cola (`be-006`) se agregan después sin cambiar el contrato.

## 2. Alcance
**Incluye**
- `POST /fights`, `GET /fights/me` y `GET /ranking`, tal como los define el contrato.

**No incluye**
- Guardar `punches`, `kicks`, `specials` y `blocks`: se validan, pero se guardan en MongoDB en `be-005`.
- La cola: hasta `be-006`, la pelea se guarda en línea y `status` siempre es `"processed"`.
- Descartar peleas repetidas por `fightId` (lo necesita el consumidor de `be-006`).

## 3. Requisitos

| ID | Requisito |
|---|---|
| `FIGHT-01` | `POST /fights` 🔒 valida el cuerpo con las reglas de §5.4 del contrato (`422` si no cumple). El usuario sale del token, nunca del cuerpo. |
| `FIGHT-02` | La API genera el `fightId` (UUID v4) y `createdAt` (UTC), guarda la pelea en `fights` y responde `202` con `{"fightId": "...", "status": "processed"}`. |
| `FIGHT-03` | Si la BD no responde al guardar, `POST /fights` responde `503` con `{"detail": "No se pudo guardar la pelea"}`. |
| `FIGHT-04` | `GET /fights/me` 🔒 devuelve solo las peleas del usuario, de la más reciente a la más antigua, con `limit` (20 por defecto, `1–100`) y `offset` (`≥ 0`). Cada elemento es el `Fight` del contrato. |
| `FIGHT-05` | `GET /ranking` (público) devuelve, por usuario con al menos una pelea: `position`, `userId`, `name`, `avatarUrl`, `wins`, `losses`, `totalFights` y `winRate` (fracción redondeada a 2 decimales). Orden: `wins` desc → `winRate` desc → `totalFights` asc → `userId` asc. `limit` 20 por defecto, `1–100`. |
| `FIGHT-06` | Swagger documenta los tres endpoints con ejemplos y sus respuestas (`202`/`200`, `401`, `422`, `503` según corresponda); `POST /fights` y `GET /fights/me` muestran el candado. |

## 4. Diseño

**Archivos**
```
backend/app/
├── schemas/fight.py                  # nuevo: FightCreate, FightAccepted, FightResponse, RankingEntry
├── services/fight_service.py         # nuevo: submit(), process(), history(), ranking()
├── repositories/fight_repository.py  # mod: list_by_user(), ranking()
├── routers/fights.py                 # nuevo: POST /fights, GET /fights/me
├── routers/ranking.py                # nuevo: GET /ranking
└── main.py                           # mod: incluye los dos routers
```

**Decisiones**
- **`submit()` y `process()` van separados:** `submit()` genera el `fightId` y la fecha y llama a `process()`, que guarda la pelea. En `be-006`, `submit()` publicará en la cola y el consumidor llamará a `process()`; en `be-005`, `process()` también escribirá en MongoDB. Así los siguientes lotes no tocan los routers.
- **La API fija `createdAt`** en lugar de dejarlo a la BD: SQLite solo guarda segundos y el historial necesita un orden estable. Además, en `be-006` la fecha debe ser la de envío, no la de proceso.
- **`status: "processed"`** es válido según el contrato y la app lo trata como éxito, igual que `"queued"`. No hay cambio de contrato.
- **El ranking se calcula en una sola consulta SQL** (`GROUP BY` sobre `fights` con `JOIN` a `users`). El orden usa la proporción exacta de victorias; la respuesta la redondea a 2 decimales. Es suficiente para el tamaño de una escuela, sin tablas ni caché extra.
- **`503` solo ante errores de conexión de la BD** (`OperationalError` de SQLAlchemy); se registra solo el tipo del error.

## 5. Criterios de aceptación
- **CA-1** (`FIGHT-01`, `FIGHT-02`): **Dado** un usuario autenticado y un cuerpo válido, **cuando** llama a `POST /fights`, **entonces** `202` con un `fightId` UUID y `status: "processed"`, y la pelea queda en `fights` con su `user_id`.
- **CA-2** (`FIGHT-01`): **Dado** un cuerpo fuera de las reglas (p. ej. `hpLeft: 101`, `arenaId: 0`, falta `playerWon`), **entonces** `422`. **Dado** que no hay token, **entonces** `401`.
- **CA-3** (`FIGHT-03`): **Dado** que la BD falla al guardar, **entonces** `503` con el `detail` fijo.
- **CA-4** (`FIGHT-04`): **Dado** un usuario con 3 peleas y otro con 1, **cuando** el primero pide `GET /fights/me?limit=2`, **entonces** recibe sus 2 peleas más recientes, en camelCase y con `createdAt` en `Z`; con `offset=2`, la restante. `limit=0` o `limit=101` → `422`.
- **CA-5** (`FIGHT-05`): **Dado** varios usuarios con peleas (incluidos empates en `wins`) y uno sin peleas, **cuando** se pide `GET /ranking`, **entonces** el orden y los valores siguen `FIGHT-05`, `position` empieza en 1 y el usuario sin peleas no aparece. Funciona sin token.
- **CA-6** (`FIGHT-06`): **Dado** `/openapi.json`, **entonces** los tres endpoints aparecen con sus respuestas, y solo `POST /fights` y `GET /fights/me` exigen Bearer.

## 6. Seguridad
- Un usuario solo ve y crea sus propias peleas: el `user_id` siempre sale del token.
- `GET /ranking` es público y solo expone `name` y `avatarUrl`, nunca el correo.

## 7. Plan de pruebas
Sobre SQLite con la BD migrada. La consulta del ranking también corre en PostgreSQL cuando `TEST_DATABASE_URL` está definida (como en `be-002`).

| Prueba | Criterio |
|---|---|
| `test_submit_fight_saves_and_returns_202` | CA-1 |
| `test_submit_fight_validation_and_auth` (parametrizada) | CA-2 |
| `test_submit_fight_db_down_returns_503` | CA-3 |
| `test_fight_history_order_and_pagination` | CA-4 |
| `test_ranking_order_and_values` (SQLite y PostgreSQL) | CA-5 |
| `test_openapi_fights_and_ranking` | CA-6 |

## 8. Tareas
- [ ] Schemas, `FightService`, repositorio y routers (`FIGHT-01` a `FIGHT-06`)
- [ ] Pruebas en verde
- [ ] Entrada en `docs/PROMPTS.md`, estado de la spec e índice

**Commits previstos (3):** la spec, la funcionalidad con sus pruebas, y la documentación.

## 9. Notas de implementación
Se llena al terminar.

## 10. Historial de revisiones

| Versión | Fecha | Autor | Cambio |
|---|---|---|---|
| v0.1 | 2026-12-04 | Persona A (con Claude Code) | Borrador inicial. |
