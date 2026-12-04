# be-004 · Peleas, historial y ranking

| Campo | Valor |
|---|---|
| **Estado** | Implementada (v0.2) |
| **Etiqueta** | `FIGHT` |
| **Responsable** | Persona A |
| **Revisor** | Persona A (aprobación de la spec) · Persona B o C (PR) |
| **Rama** | `feature/backend-fights` (sale de `feature/backend-auth` mientras su PR no se fusione) |
| **Rúbrica** | API Cloud & Swagger (15): endpoints principales de la app · BD Cloud (10): el ranking y el historial salen de PostgreSQL |
| **Relacionado** | `API_CONTRACT.md` §1 (errores), §4 (`Fight`), §5.4, §5.5, §5.6 · `be-002` (tabla `fights`, `DB-14`) · `be-003` (`get_current_user`) |

## 1. Contexto
Es el núcleo de la app: al terminar una pelea, Android envía el resultado. Con eso se arman el historial del jugador y el ranking de la escuela. Esta spec guarda la pelea directamente en PostgreSQL. MongoDB (`be-005`) y la cola (`be-006`) se agregan después sin cambiar el contrato.

## 2. Alcance
**Incluye**
- `POST /fights`, `GET /fights/me` y `GET /ranking`, tal como los define el contrato.
- `503` en lugar de `500` cuando la BD no está disponible, en todos los endpoints que la usan (incluidos los de `be-003`).

**No incluye**
- Guardar `punches`, `kicks`, `specials` y `blocks`: se validan, pero se guardan en MongoDB desde `be-005`. **Consecuencia:** las peleas enviadas antes de `be-005` nunca tendrán ese detalle; aparecerán en el historial y el ranking, pero no en `/users/me/stats`.
- La cola: hasta `be-006`, la pelea se guarda en línea y `status` siempre es `"processed"`.
- Descartar peleas repetidas por `fightId` (lo necesita el consumidor de `be-006`). Si la conexión se pierde justo al confirmar el guardado, el reenvío de la app puede duplicar la pelea (contrato §9, punto 4).

## 3. Requisitos

| ID | Requisito |
|---|---|
| `FIGHT-01` | `POST /fights` 🔒 valida el cuerpo según §5.4 del contrato; si no cumple, `422`. Los 10 campos son obligatorios y cada uno llega con su tipo JSON (no se convierte `"35"`, `"yes"` ni `true` a número o booleano). Rangos: `playerCharId`, `enemyCharId`, `arenaId` `1 – 2147483647`; `durationSec` `0 – 3600`; `hpLeft` `0 – 100`; `punches`, `kicks`, `specials`, `blocks` `0 – 10000`. El usuario sale del token; un `userId` u otro campo de más se ignora. |
| `FIGHT-02` | La API genera el `fightId` (UUID v4) y `createdAt` (UTC), guarda la pelea en `fights` y responde `202` con `{"fightId": "...", "status": "processed"}`. |
| `FIGHT-03` | Si la BD no está disponible en cualquier momento de una petición que la usa, **incluida la búsqueda del usuario del token**, la API responde `503` con `{"detail": "Base de datos no disponible"}`. Del error se registra solo el tipo (`DB-14`). |
| `FIGHT-04` | `GET /fights/me` 🔒 devuelve solo las peleas del usuario, de la más reciente a la más antigua (con la misma fecha, por `id` descendente), con `limit` (20 por defecto, `1 – 100`) y `offset` (0 por defecto, `0 – 2147483647`). Cada elemento es el `Fight` del contrato. |
| `FIGHT-05` | `GET /ranking` (público) devuelve, por usuario con al menos una pelea: `position`, `userId`, `name`, `avatarUrl`, `wins`, `losses`, `totalFights` y `winRate` (fracción redondeada a 2 decimales). Orden: `wins` desc → `winRate` desc → `totalFights` asc → `userId` asc. `position` es el lugar en la lista (1, 2, 3…, sin posiciones compartidas). `limit` 20 por defecto, `1 – 100`. |
| `FIGHT-06` | Swagger documenta los tres endpoints con ejemplos y estas respuestas: `POST /fights` → `202`, `401`, `422`, `503`; `GET /fights/me` → `200`, `401`, `422`, `503`; `GET /ranking` → `200`, `422`, `503`. Los dos primeros muestran el candado. `GET /users/me` y `POST /auth/google` agregan o actualizan su `503`. |

## 4. Diseño

**Archivos**
```
backend/app/
├── schemas/fight.py                  # nuevo: FightCreate, FightRecord, FightAccepted, FightResponse, RankingEntry
├── services/fight_service.py         # nuevo: submit(), process(), history(), ranking()
├── repositories/fight_repository.py  # mod: list_by_user(), ranking()
├── routers/errors.py                 # nuevo: manejador de BD no disponible y su respuesta para Swagger
├── routers/fights.py                 # nuevo: POST /fights, GET /fights/me
├── routers/ranking.py                # nuevo: GET /ranking
├── routers/users.py, routers/auth.py # mod: documentan el 503
└── main.py                           # mod: incluye los dos routers y el manejador
```

**Decisiones**
- **`submit()` y `process()` van separados.** `submit()` arma un `FightRecord` (el cuerpo completo, contadores incluidos, más `fightId`, `userId` y `createdAt`), llama a `process()` y devuelve `FightAccepted`: el `status` lo decide el service, no el router. `process()` guarda y hace `commit`. En `be-005`, `process()` también escribirá en MongoDB; en `be-006`, `submit()` publicará el `FightRecord` en la cola y el consumidor llamará a `process()`. Los endpoints no cambian de forma.
- **La API fija `createdAt`** en lugar de dejarlo a la BD: en `be-006` la fecha debe ser la de envío, no la de proceso, y el valor por defecto de SQLite (`CURRENT_TIMESTAMP`) solo tiene segundos, lo que dejaría empates en las pruebas. Puede llevar fracción de segundo (`"2026-12-01T18:42:10.435402Z"`), que sigue siendo ISO-8601 con `Z`.
- **`status: "processed"`** es válido según el contrato y la app lo trata como éxito, igual que `"queued"`. El esquema declara ambos valores desde ahora, para que Swagger no cambie en `be-006`.
- **Un solo manejador para el `503`** (`routers/errors.py`, registrado en `main.py`), para `OperationalError`, `InterfaceError` y `TimeoutError` (pool agotado) de SQLAlchemy. Capturar el error solo al guardar no basta: `get_current_user` consulta la BD antes, y hoy `GET /users/me` con la BD caída responde `500` (comprobado el 2026-12-04 con SQLite inaccesible y PostgreSQL en un puerto cerrado). `IntegrityError` y `DataError` siguen siendo `500`: indican un bug.
- **Techo de 32 bits en IDs y `offset`.** Las columnas son `Integer`. Sin el techo, un ID de `3000000000` pasa la validación y PostgreSQL lo rechaza con `DataError` (`500`), aunque SQLite lo acepta; un `offset` de `10^19` falla en ambos. Es el máximo de un `Int` de Kotlin, así que ningún cliente real se ve afectado.
- **El ranking es una sola consulta** (`GROUP BY` sobre `fights` con `JOIN` a `users`). Las victorias se cuentan con `SUM(CASE …)`, porque PostgreSQL no tiene `SUM(boolean)`. Se ordena por `wins` desc, `totalFights` asc, `userId` asc, **que es exactamente el orden del contrato**: `winRate` solo desempata entre quienes tienen las mismas `wins`, y ahí más proporción equivale a menos peleas (con `wins = 0`, todas las proporciones son 0). Así no hay divisiones en SQL.
- **`winRate`** se calcula en Python, `round(wins / totalFights, 2)`, en una sola función que reusará `be-005`, para que ranking y estadísticas redondeen igual.

**Pendientes para `be-006`**
- Con la BD caída, `get_current_user` responde `503` antes de poder encolar, pero el contrato §5.4 pide `503` solo si no se puede encolar **ni** guardar. Hay que decidirlo ahí (p. ej. que `POST /fights` solo verifique el JWT).
- `process()` debe ser idempotente por `fightId`.

## 5. Criterios de aceptación
- **CA-1** (`FIGHT-01`, `FIGHT-02`): **Dado** un usuario autenticado y un cuerpo válido, **cuando** llama a `POST /fights`, **entonces** `202` con un `fightId` UUID y `status: "processed"`, y la pelea queda en `fights` con su `user_id`. **Dado** un cuerpo que además trae el `userId` de otro usuario, **entonces** se guarda con el del token.
- **CA-2** (`FIGHT-01`): **Dado** un cuerpo fuera de las reglas (p. ej. `hpLeft: 101`, `arenaId: 0`, `arenaId: 2147483648`, `durationSec: 3601`, `punches: -1`, `playerWon: "yes"`, o sin `playerWon` o `blocks`), **entonces** `422` y no se guarda nada. **Dado** los valores límite válidos, **entonces** `202`. **Dado** que no hay token, **entonces** `401`.
- **CA-3** (`FIGHT-03`): **Dado** una BD inaccesible y un token bien firmado, **cuando** se llama a `POST /fights`, `GET /fights/me`, `GET /users/me` o `GET /ranking`, **entonces** `503` con el `detail` fijo. **Dado** que la BD falla solo al guardar la pelea, **entonces** también. En ambos casos el log nombra el tipo del error, sin su mensaje.
- **CA-4** (`FIGHT-04`): **Dado** un usuario con 3 peleas y otro con 1, **cuando** el primero pide `GET /fights/me?limit=2`, **entonces** recibe sus 2 peleas más recientes, en camelCase y con `createdAt` en `Z`; con `offset=2`, la restante. **Dado** dos peleas con la misma fecha, **entonces** salen por `id` descendente. `limit=0`, `limit=101`, `offset=-1` u `offset=2147483648` → `422`. Sin peleas → `[]`.
- **CA-5** (`FIGHT-05`): **Dado** usuarios con las mismas `wins` y distinto total, con `wins` y total iguales, con `wins = 0` y distinto total, y uno sin peleas, **cuando** se pide `GET /ranking`, **entonces** el orden y los valores siguen `FIGHT-05` (p. ej. 2 de 3 → `winRate: 0.67`), `position` empieza en 1, `limit` recorta después de ordenar y el usuario sin peleas no aparece. Funciona sin token y no incluye correos. `limit=0` o `limit=101` → `422`. Sin peleas → `[]`.
- **CA-6** (`FIGHT-06`): **Dado** `/openapi.json`, **entonces** cada endpoint documenta las respuestas de `FIGHT-06`, `status` admite `"queued"` y `"processed"`, y de los tres nuevos solo `POST /fights` y `GET /fights/me` exigen Bearer.

## 6. Seguridad
- Un usuario solo ve y crea sus propias peleas: el `user_id` siempre sale del token.
- `GET /ranking` es público y solo expone `userId`, `name`, `avatarUrl` y sus totales, nunca el correo ni `google_sub`.
- El `503` tiene un `detail` fijo; ni la respuesta ni el log incluyen el mensaje del error de BD.

## 7. Plan de pruebas
Sobre SQLite con la BD migrada. Las marcadas [sqlite, postgres] corren además en PostgreSQL cuando `TEST_DATABASE_URL` está definida (como en `be-002`).

| Prueba | Criterio |
|---|---|
| `test_submit_fight_saves_and_returns_202` / `test_submit_fight_ignores_user_id_in_body` | CA-1 |
| `test_submit_fight_validation_and_auth` (parametrizada) / `test_submit_fight_accepts_limits` | CA-2 |
| `test_db_unavailable_returns_503` (parametrizada por endpoint) / `test_submit_fight_save_failure_returns_503` | CA-3 |
| `test_fight_history_order_and_pagination` / `test_history_same_date_order` [sqlite, postgres] | CA-4 |
| `test_ranking_order_and_values` [sqlite, postgres] / `test_ranking_endpoint` | CA-5 |
| `test_openapi_fights_and_ranking` | CA-6 |

## 8. Tareas
- [x] Manejador de BD no disponible (`FIGHT-03`)
- [x] Schemas, `FightService`, repositorio y routers (`FIGHT-01`, `FIGHT-02`, `FIGHT-04` a `FIGHT-06`)
- [x] Pruebas en verde, también contra PostgreSQL local
- [x] Entrada en `docs/PROMPTS.md`, estado de la spec e índice

**Commits previstos (4):** la spec, su revisión v0.2, la funcionalidad con sus pruebas, y la documentación.

## 9. Notas de implementación
1. **`UNAUTHORIZED_RESPONSE`** (documentación del `401` en Swagger) pasó de `routers/users.py` a `routers/dependencies.py`, junto a `get_current_user`, para que lo compartan los tres routers protegidos.
2. **`POST /auth/google`** documenta su `503` con dos ejemplos: Google no disponible y BD no disponible.
3. **`test_db_unavailable_returns_503`** cubre también `POST /auth/google`, además de los endpoints de CA-3, porque `FIGHT-03` aplica a todo endpoint que usa la BD.
4. **Tipos estrictos:** además de los casos de CA-2, se prueba que `playerWon: 1`, `hpLeft: 35.5` y `playerWon: null` dan `422`.
5. **`win_rate()`** vive en `services/fight_service.py`; `be-005` la importa de ahí.
6. **Pruebas de mutación:** sin el manejador del `503`, fallan 6 pruebas (los endpoints responden `500`); sin el desempate por `totalFights`, falla la prueba del ranking.

### Verificación (2026-12-04)

| Criterio | Resultado | Evidencia |
|---|---|---|
| CA-1 a CA-6 | ✅ | `pytest` con SQLite: **207 en verde** y 25 *skipped* (variantes PostgreSQL); 35 más que en `be-003`. |
| PostgreSQL local | ✅ | Con `TEST_DATABASE_URL` (Docker): **232 en verde**, 0 *skipped*. Incluye el historial con la misma fecha y el ranking. |
| Smoke test con uvicorn | ✅ | BD SQLite migrada con Alembic y token del script: `POST /fights` → `202` con `status: "processed"`; `playerWon: "yes"` → `422`; `GET /fights/me` → la pelea, con `createdAt` en `Z`; `GET /ranking` sin token → `winRate: 1.0`; `/docs` → `200`. |

## 10. Historial de revisiones

| Versión | Fecha | Autor | Cambio |
|---|---|---|---|
| v0.1 | 2026-12-04 | Persona A (con Claude Code) | Borrador inicial. |
| v0.2 | 2026-12-04 | Persona A (revisión con Claude Sonnet 5.5 en Claude Code) | `503` en todo endpoint con la BD caída, porque la búsqueda del usuario respondía `500` antes de llegar al guardado (`FIGHT-03`, CA-3); techo de 32 bits en IDs y `offset`, y tipos estrictos (`FIGHT-01`, `FIGHT-04`); desempate del historial por `id` y definición de `position`; ranking sin división en SQL y `SUM(CASE …)`; `FightRecord` con los contadores en `process()`; respuestas por endpoint (`FIGHT-06`); consecuencias de no guardar los contadores y pendientes para `be-006`. |
