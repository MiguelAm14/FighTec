# be-005 · Detalle de peleas en MongoDB y estadísticas del jugador

| Campo | Valor |
|---|---|
| **Estado** | Borrador |
| **Etiqueta** | `NOSQL` |
| **Responsable** | Persona A |
| **Revisor** | Persona A (aprobación de la spec) · Persona B o C (PR) |
| **Rama** | `feature/backend-nosql` (sale de `feature/backend-fights` mientras su PR no se fusione) |
| **Rúbrica** | Base de datos NoSQL (+3): `fight_details` en MongoDB Atlas y su *aggregation pipeline* · API Cloud & Swagger (15) |
| **Relacionado** | `API_CONTRACT.md` §1, §5.3, §5.7, §7 · `be-004` (`FightService.process()`, `FightRecord`, `win_rate()`) · `be-001` (`MONGODB_URI`, `MONGODB_DB`, checks de `/health`) |

## 1. Contexto
PostgreSQL guarda el resumen de cada pelea (historial y ranking). El detalle, con los golpes lanzados y bloqueados, va a MongoDB, y de ahí sale la pantalla de **Perfil** de Persona B con `GET /users/me/stats`. Es la parte NoSQL de la rúbrica.

## 2. Alcance
**Incluye**
- Cliente de MongoDB, escritura de `fight_details` en `process()` y `GET /users/me/stats`.
- El check `mongo` de `/health`.

**No incluye**
- Reintentar una escritura fallida en MongoDB: lo hará el consumidor de la cola (`be-006`).
- Copiar a MongoDB las peleas guardadas antes de `be-005` (ya se sabía en `be-004`: no tienen contadores).
- Configurar MongoDB Atlas: va con el despliegue (`be-007`).

## 3. Requisitos

| ID | Requisito |
|---|---|
| `NOSQL-01` | La app crea un cliente asíncrono de MongoDB (`AsyncMongoClient` de PyMongo) con `MONGODB_URI` y usa la base `MONGODB_DB`, con `serverSelectionTimeoutMS=3000` y `appname=fightec-api`. Crear el cliente **no se conecta**: la app arranca aunque MongoDB no responda. Al apagarse, cierra el cliente que creó. |
| `NOSQL-02` | `process()`, después de guardar en PostgreSQL, inserta en `fight_details` el documento de §7 del contrato (`fightId` como texto, `createdAt` como fecha). Índices: `fightId` único y `userId`. Se crean en la primera escritura, no al arrancar. Un `fightId` repetido se ignora. |
| `NOSQL-03` | Si MongoDB falla al escribir, `POST /fights` **igual responde `202`**: la pelea ya está en PostgreSQL. Se registra una advertencia solo con el tipo del error. |
| `NOSQL-04` | `GET /users/me/stats` 🔒 devuelve el objeto de §5.3 del contrato, calculado con **un *aggregation pipeline*** sobre `fight_details` del usuario. `winRate` usa `win_rate()` de `be-004`. Los promedios se redondean a 2 decimales. `favoriteCharacterId` es el `playerCharId` más usado; si hay empate, el de menor id. Sin peleas: todo en `0` y `favoriteCharacterId: null`. |
| `NOSQL-05` | Si MongoDB no responde al calcular las estadísticas, `503` con `{"detail": "Estadísticas no disponibles"}`; se registra solo el tipo del error. |
| `NOSQL-06` | `/health` agrega el check `mongo` (`ping`), **no crítico**: si falla, `status: "degraded"` y `200`, como dice §5.7 del contrato. |
| `NOSQL-07` | Swagger documenta `GET /users/me/stats` con ejemplo, candado y sus respuestas `200`, `401` y `503`. |

## 4. Diseño

**Archivos**
```
backend/app/
├── db/mongo.py                              # nuevo: create_mongo_client(), make_mongo_check()
├── repositories/fight_details_repository.py # nuevo: insert(), user_stats() -> StatsRow
├── schemas/stats.py                         # nuevo: UserStats, StatTotals, StatAverages
├── services/fight_service.py                # mod: FightDetailsStore, process() escribe en Mongo, stats()
├── routers/dependencies.py                  # mod: FightDetailsDep
├── routers/users.py                         # mod: GET /users/me/stats
├── routers/fights.py                        # mod: pasa FightDetailsDep al service
└── main.py                                  # mod: cliente de Mongo, check mongo, create_app(fight_details=...)
backend/requirements.txt                     # mod: pymongo==4.20.2
```

**Decisiones**
- **PyMongo con su API asíncrona** (`AsyncMongoClient`). Motor, la librería async anterior, está obsoleta.
- **PostgreSQL primero, MongoDB después.** Si Mongo falla, la pelea sigue en el historial y el ranking, y solo falta en las estadísticas. Al revés podría quedar en las estadísticas una pelea que no existe en PostgreSQL.
- **El almacén de detalles se inyecta**, como el verificador de Google en `be-003`. `services` define un `Protocol` (`FightDetailsStore`), el repositorio de Mongo lo implementa y `main.py` lo pone en `app.state`. Las pruebas usan una versión en memoria. Así los routers no importan repositorios (matriz de `be-001`).
- **Los índices se crean en la primera escritura**, no al arrancar. Si se crearan al arrancar con MongoDB caído, cada arranque esperaría el *timeout* de 3 s.
- **El pipeline:** `$match` por `userId`, seguido de un `$facet` con dos ramas. Una suma los totales y cuenta las victorias con `$cond`. La otra agrupa por `playerCharId` y ordena por usos desc e id asc. Los promedios y `winRate` se calculan en Python, para redondear igual que el ranking.
- **`503` en las estadísticas**, en lugar de devolver ceros que no son ciertos. El §1 del contrato ya usa `503` para "una dependencia no responde", y la app ya trata ese código (B-4), así que no cambia el contrato.

**Pruebas existentes que cambian**
- `tests/db_support.py`: `app_client()` inyecta por defecto el almacén en memoria, para que ninguna prueba intente conectarse a MongoDB.
- `test_app_disposes_only_the_engine_it_created` (`be-002`) crea la app sin inyectar nada y espera `checks == {"postgres": "ok"}`. Ahora inyecta el almacén en memoria y sigue probando solo el motor.

**Pruebas contra MongoDB real:** con `TEST_MONGODB_URI` definida (Docker), las pruebas del repositorio corren también contra MongoDB, en la base `fightec_test`, que se vacía en cada prueba. Sin la variable, aparecen como *skipped*, igual que las de PostgreSQL.

## 5. Criterios de aceptación
- **CA-1** (`NOSQL-02`): **Dado** un `POST /fights` válido, **entonces** hay un documento en `fight_details` con los 13 campos de §7 del contrato y el `fightId` de la respuesta. **Dado** que se procesa dos veces el mismo `FightRecord`, **entonces** hay un solo documento.
- **CA-2** (`NOSQL-03`): **Dado** que MongoDB falla al escribir, **entonces** `POST /fights` responde `202`, la pelea está en PostgreSQL y el log nombra el tipo del error, sin su mensaje.
- **CA-3** (`NOSQL-04`): **Dado** un usuario con peleas con distintos personajes (incluido un empate en usos) y otro usuario con peleas, **cuando** pide `GET /users/me/stats`, **entonces** los totales, promedios, `winRate` y `favoriteCharacterId` siguen `NOSQL-04` y solo cuentan sus peleas. **Dado** un usuario sin peleas, **entonces** ceros y `null`. Las mismas pruebas dan el mismo resultado con el almacén en memoria y con MongoDB real.
- **CA-4** (`NOSQL-05`): **Dado** que MongoDB no responde, **cuando** se pide `GET /users/me/stats`, **entonces** `503` con el `detail` fijo. Sin token, `401`.
- **CA-5** (`NOSQL-01`, `NOSQL-06`): **Dado** MongoDB caído, **entonces** la app arranca y `/health` responde `200` con `status: "degraded"` y `mongo: "error"`. **Dado** MongoDB disponible, `mongo: "ok"`.
- **CA-6** (`NOSQL-07`): **Dado** `/openapi.json`, **entonces** `GET /users/me/stats` exige Bearer y documenta `200`, `401` y `503`.

## 6. Seguridad
- `MONGODB_URI` nunca aparece en logs ni en `repr` (ya cumplido en `be-001`). De los errores de MongoDB se registra solo el tipo.
- Las estadísticas solo se calculan para el usuario del token.

## 7. Plan de pruebas

| Prueba | Criterio |
|---|---|
| `test_submit_fight_writes_details` / `test_process_twice_keeps_one_document` [memoria, mongo] | CA-1 |
| `test_submit_fight_when_mongo_fails` | CA-2 |
| `test_user_stats_values` [memoria, mongo] / `test_stats_endpoint` | CA-3 |
| `test_stats_mongo_unavailable_returns_503` | CA-4 |
| `test_health_mongo_check` [mongo caído; MongoDB real] | CA-5 |
| `test_openapi_stats` | CA-6 |

## 8. Tareas
- [ ] Cliente, repositorio, service y endpoint (`NOSQL-01` a `NOSQL-07`)
- [ ] Pruebas en verde, también contra MongoDB y PostgreSQL locales
- [ ] Entrada en `docs/PROMPTS.md`, estado de la spec e índice

**Commits previstos (3):** la spec, la funcionalidad con sus pruebas, y la documentación.

## 9. Notas de implementación
Se llena al terminar.

## 10. Historial de revisiones

| Versión | Fecha | Autor | Cambio |
|---|---|---|---|
| v0.1 | 2026-12-04 | Persona A (con Claude Code) | Borrador inicial. |
