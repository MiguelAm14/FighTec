# be-006 · Cola de mensajes para las peleas (RabbitMQ)

| Campo | Valor |
|---|---|
| **Estado** | Verificada (v0.2) |
| **Etiqueta** | `QUEUE` |
| **Responsable** | Persona A |
| **Revisor** | Persona A (aprobación de la spec) · Persona B o C (PR) |
| **Rama** | `feature/backend-queue` (sale de `feature/backend-nosql` mientras su PR no se fusione) |
| **Rúbrica** | Colas de mensajes (+3): `POST /fights` publica en RabbitMQ (CloudAMQP) y un consumidor guarda la pelea |
| **Relacionado** | `API_CONTRACT.md` §5.4, §5.7, §6 · `be-003` (`AUTH-04`) · `be-004` (`submit()`/`process()`, pendientes para `be-006`) · `be-005` (pendiente: reintentar MongoDB) · `be-001` (`RABBITMQ_URL`) |

## 1. Contexto
El contrato (§6) define que `POST /fights` publique la pelea en la cola `fight_results` y que un consumidor, dentro del mismo servicio, la guarde en PostgreSQL y MongoDB. Así la petición responde rápido y una caída momentánea de una BD no hace perder la pelea. `be-004` y `be-005` dejaron listo `submit()`/`process()` y tres pendientes que esta spec resuelve.

## 2. Alcance
**Incluye**
- Publicador, consumidor (tarea de fondo en el mismo proceso), cola de reintentos, cola de mensajes fallidos (`fight_results.dlq`) y respaldo en línea.
- Los pendientes de `be-004` (el `503` antes de encolar; idempotencia por `fightId`) y de `be-005` (reintentar MongoDB).
- El check `rabbitmq` de `/health`.

**No incluye**
- Reprocesar a mano los mensajes de la DLQ: quedan ahí para revisarlos en el panel de RabbitMQ.
- Reintentar una escritura en MongoDB que falle en el respaldo en línea (sin cola): se registra, como en `be-005`.
- Configurar CloudAMQP: va con el despliegue (`be-007`).

## 3. Requisitos

| ID | Requisito |
|---|---|
| `QUEUE-01` | La app se conecta a `RABBITMQ_URL` con `aio-pika` (`connect_robust`) **en segundo plano**: arranca aunque RabbitMQ no responda, reintenta cada 5 s y, una vez conectada, se reconecta sola. Declara tres colas durables: `fight_results` (sus mensajes rechazados van a `fight_results.dlq`), `fight_results.dlq` y `fight_results.retry` (retiene cada mensaje 5 s y lo devuelve a `fight_results`). Al apagarse, cierra el broker antes que las bases de datos. |
| `QUEUE-02` | `POST /fights` publica el `FightRecord` en JSON camelCase como mensaje **persistente**, con `message_id` = `fightId` y confirmación del broker (máx. 2 s). Si se confirma, responde `202` con `status: "queued"`. |
| `QUEUE-03` | **Respaldo:** si la publicación falla por cualquier motivo (sin conexión, error, sin confirmación a tiempo, o el broker devuelve el mensaje porque la cola no existe), la API ejecuta `process()` en línea y responde `status: "processed"`. Si tampoco puede guardar, `503` (manejador de `be-004`). |
| `QUEUE-04` | **Consumidor** (`prefetch` 10): valida el mensaje como `FightRecord`, llama a `process()` y hace `ack` cuando la pelea está en PostgreSQL **y** en MongoDB. |
| `QUEUE-05` | **`process()` es idempotente por `fightId`, también si dos procesos coinciden:** si la pelea ya está en PostgreSQL, no la inserta; si el `INSERT` falla con `IntegrityError`, deshace la transacción y vuelve a buscarla: si ya existe, cuenta como guardada; si no, propaga el error. El detalle en MongoDB ya ignoraba repetidos (`be-005`). |
| `QUEUE-06` | **Errores en el consumidor:** <br>• si PostgreSQL o MongoDB no responden, el mensaje pasa a `fight_results.retry` y vuelve a los 5 s **al final** de la cola, sin límite de reintentos; <br>• si el mensaje es inválido, la BD lo rechaza (p. ej. un usuario que no existe) u ocurre cualquier otro error, va a la DLQ sin reintentos. <br>Se registra solo el tipo del error y el `fightId`, si se conoce. |
| `QUEUE-07` | **`POST /fights` comprueba el usuario solo si PostgreSQL responde:** verifica el JWT (firma y expiración) y busca al usuario con un límite de 2 s. Si no existe, `401` como en `AUTH-04`, y no se publica ni se guarda nada. Si la BD no está disponible o no responde a tiempo, sigue con el `userId` del token. Los demás endpoints protegidos no cambian. |
| `QUEUE-08` | `/health` agrega el check `rabbitmq` (conexión abierta), **no crítico**: si falla, `status: "degraded"` y `200`. |

## 4. Diseño

**Archivos**
```
backend/app/
├── core/db_errors.py              # nuevo: DB_UNAVAILABLE_ERRORS (sale de routers/errors.py)
├── db/broker.py                   # nuevo: RabbitBroker (conexión, colas, publicar, consumir, check, cierre)
├── services/fight_service.py      # mod: FightPublisher, submit() publica, process() idempotente, handle_message()
├── services/auth_service.py       # mod: id del usuario para POST /fights (QUEUE-07)
├── routers/errors.py              # mod: importa DB_UNAVAILABLE_ERRORS de core
├── routers/dependencies.py        # mod: FightUserIdDep, FightPublisherDep
├── routers/fights.py              # mod: POST /fights usa esas dependencias
└── main.py                        # mod: crea el broker, arranca el consumidor, check rabbitmq, create_app(broker=...)
backend/requirements.txt           # mod: aio-pika==10.2.3
```

**Decisiones**
- **`aio-pika`** con `connect_robust(fail_fast=False, reconnect_interval=5)`: la librería reintenta también la primera conexión, sin un bucle propio, y recupera sola el canal, las colas y el consumidor.
- **Publicar con `on_return_raises=True`.** Sin esa opción, publicar a una cola que no existe no lanza error y la API respondería `"queued"` por una pelea perdida. Con RabbitMQ detenido, publicar lanza `ChannelInvalidStateError`: por eso **cualquier** excepción cuenta como "no publicada".
- **El broker se inyecta**, como el almacén de `be-005`. `services` define un `Protocol` (`FightPublisher.publish(body, message_id) -> bool`), que devuelve `False` si no se pudo publicar. El consumidor devuelve `"ack"`, `"retry"` o `"dead"` y el broker lo traduce: `ack`; publicar en `fight_results.retry` y después `ack` (si no puede publicar, devuelve el original a la cola); o `reject` sin devolver. Así ninguna capa importa `db` (matriz de `be-001`).
- **`process()` informa si el detalle quedó en MongoDB.** En el respaldo en línea, un fallo de Mongo se registra y se responde igual (`NOSQL-03`). En el consumidor, produce `"retry"`: PostgreSQL ya tiene la pelea (`QUEUE-05`) y solo se escribe el detalle. Esto resuelve el pendiente de `be-005` en la ruta con cola.
- **Cola de reintentos en lugar de devolver el mensaje.** Un mensaje devuelto vuelve al frente de la cola: en una prueba con 30 mensajes que fallaban, solo 10 llegaron al consumidor. Con MongoDB caído, las peleas nuevas no habrían llegado ni a PostgreSQL. Con la cola de reintentos llegaron los 30.
- **Reintentos sin límite:** mientras una BD está caída, el mensaje espera sin perderse. Un límite exigiría colas *quorum* o contar entregas a mano.
- **Doble proceso posible:** si el broker recibe el mensaje pero su confirmación se pierde, la API también procesa en línea, quizá a la vez que el consumidor. Sin el manejo de `IntegrityError` de `QUEUE-05`, uno de los dos fallaría: la app recibiría `500` por una pelea guardada, o un mensaje bueno terminaría en la DLQ.
- **`QUEUE-07`:** el contrato pide `503` solo si no se puede encolar **ni** guardar, y hoy `get_current_user` consulta la BD antes. Verificar solo el JWT siempre dejaría que el token de un usuario borrado encolara peleas durante 7 días; comprobar siempre daría `503` con la cola disponible. La búsqueda usa su propia sesión, para que un corte no afecte a la del guardado.
  - **Riesgo que queda:** con PostgreSQL caído, la pelea de un usuario borrado recibe `202` y el consumidor la manda a la DLQ; nunca se guarda. Si además RabbitMQ está caído y PostgreSQL vuelve entre la búsqueda y el guardado, respondería `500`. La app no borra usuarios: ambos casos requieren borrarlo a mano.

**Pruebas existentes que cambian**
- `tests/db_support.py`: `app_client()` inyecta por defecto un broker en memoria **caído**, así que las pruebas de la API siguen recibiendo `"processed"`.
- Las llamadas directas a `create_app()` en `test_config.py` (`test_log_level_applied_by_create_app`) y `test_health_postgres.py` (`test_app_disposes_only_the_engine_it_created`, dos, y `test_app_startup_fails_on_proactor_with_psycopg`) inyectan ese broker.

**Pruebas contra RabbitMQ real:** con `TEST_RABBITMQ_URL` (Docker), las pruebas del broker y de punta a punta. Vacían las tres colas al empezar y al terminar.

## 5. Criterios de aceptación
- **CA-1** (`QUEUE-02`, `QUEUE-04`): **Dado** el broker disponible, **cuando** se hace `POST /fights`, **entonces** `202` con `status: "queued"` y un mensaje con el `FightRecord` y `message_id` = `fightId`; al entregarlo al consumidor, la pelea queda en PostgreSQL y MongoDB, y el resultado es `ack`.
- **CA-2** (`QUEUE-03`): **Dado** que publicar falla (broker caído, error o sin confirmación), **entonces** `202` con `status: "processed"` y la pelea guardada. **Dado** además PostgreSQL caído, **entonces** `503`.
- **CA-3** (`QUEUE-05`): **Dado** el mismo mensaje entregado dos veces, o el mismo `FightRecord` procesado dos veces a la vez, **entonces** ambos terminan bien y hay una sola fila en `fights` y un solo documento en `fight_details`.
- **CA-4** (`QUEUE-06`): **Dado** un mensaje que no es un `FightRecord` válido, cuyo usuario no existe o que provoca un error inesperado, **entonces** `"dead"`. **Dado** PostgreSQL o MongoDB caídos al consumir, **entonces** `"retry"`; con Mongo caído, al reintentar con Mongo disponible, la fila de PostgreSQL no se duplica y el detalle se escribe.
- **CA-5** (`QUEUE-07`): **Dado** PostgreSQL inaccesible o que no responde y el broker disponible, **cuando** se hace `POST /fights` con un token válido, **entonces** `202` `"queued"`. **Dado** PostgreSQL disponible y un usuario borrado, con el broker disponible o caído, **entonces** `401` y no se publica ni se guarda nada. Sin token o con uno inválido, `401`.
- **CA-6** (`QUEUE-01`, `QUEUE-08`): **Dado** RabbitMQ caído, **entonces** la app arranca, `/health` responde `200` con `status: "degraded"` y `rabbitmq: "error"`, y la app se apaga sin quedarse esperando.
- **CA-7** (`QUEUE-01` a `QUEUE-04`, `QUEUE-06`): *(Con `TEST_RABBITMQ_URL`.)* **Dado** RabbitMQ real, **cuando** se hace `POST /fights`, **entonces** `"queued"` y la pelea aparece en `GET /fights/me` en menos de 5 s. **Dado** un mensaje inválido publicado en `fight_results`, **entonces** termina en `fight_results.dlq`.
- **CA-8** (`QUEUE-01`, `QUEUE-03`, `QUEUE-06`): *(Con `TEST_RABBITMQ_URL`.)* **Dado** 30 mensajes y un consumidor que pide reintentar todos, **entonces** los 30 le llegan y, cuando deja de fallar, todos reciben `ack`. **Dado** que `fight_results` no existe, **entonces** publicar devuelve `False`.

## 6. Seguridad
- `RABBITMQ_URL` nunca aparece en logs ni en `repr` (ya cumplido en `be-001`). De los errores se registra solo el tipo y el `fightId`.
- El `userId` del mensaje lo pone la API a partir del token; el cuerpo de la petición nunca lo define.
- Con PostgreSQL disponible, el token de un usuario borrado no puede registrar peleas (`QUEUE-07`).

## 7. Plan de pruebas

| Prueba | Criterio |
|---|---|
| `test_submit_fight_publishes_message` | CA-1 |
| `test_submit_fight_falls_back_inline` (caído / error / sin confirmar; con PostgreSQL caído → `503`) | CA-2 |
| `test_duplicate_message_processed_once` / `test_concurrent_process_keeps_one_fight` [sqlite, postgres] | CA-3 |
| `test_consumer_outcomes` (inválido, usuario inexistente, error inesperado, PostgreSQL caído, Mongo caído y reintento) | CA-4 |
| `test_submit_fight_queued_with_db_down` (inaccesible / no responde) / `test_submit_fight_deleted_user_gets_401` | CA-5 |
| `test_health_rabbitmq_down` | CA-6 |
| `test_queue_end_to_end` [rabbitmq] | CA-7 |
| `test_retry_queue_does_not_block` / `test_publish_to_missing_queue_fails` [rabbitmq] | CA-8 |

## 8. Tareas
- [x] Broker, publicador, consumidor e integración (`QUEUE-01` a `QUEUE-08`)
- [x] Pruebas en verde, también contra RabbitMQ, PostgreSQL y MongoDB locales
- [x] Entrada en `docs/PROMPTS.md`, estado de la spec e índice

**Commits previstos (4):** la spec, su revisión v0.2, la funcionalidad con sus pruebas, y la documentación.

## 9. Notas de implementación
1. **`connect_robust(fail_fast=False)` espera hasta conectarse** (se comprobó en el código de aio-pika 10.2.3: `connect()` espera el evento `connected`). Por eso `RabbitBroker` crea la `RobustConnection` y se conecta en una tarea de fondo. `close()` cancela esa tarea y cierra la conexión aunque nunca haya llegado a conectarse.
2. **Los registros de aio-pika y aiormq se silencian** (nivel `CRITICAL`): incluyen el host y el mensaje de cada error. El broker registra sus propios eventos ("conectado", "reconectado") y los errores solo por tipo.
3. **Pruebas contra RabbitMQ con colas de nombre único**, borradas al terminar, en lugar de vaciar las tres colas fijas: así no tocan las colas de desarrollo. `RabbitBroker` acepta el nombre de la cola y la espera de reintento (300 ms en las pruebas, 5 s en la app).
4. **Una prueba existente más cambió:** `test_submit_fight_when_mongo_fails` (`be-005`), porque el aviso de MongoDB ahora incluye el `fightId` (`QUEUE-06`).
5. **Cambiar los argumentos de una cola ya creada** (p. ej. la espera de reintento) exige borrarla antes: RabbitMQ rechaza volver a declararla con otros argumentos, y el broker registraría "No se pudo preparar RabbitMQ". A tener en cuenta en CloudAMQP (`be-007`).
6. **Pruebas de mutación:** sin `on_return_raises`, falla `test_publish_to_missing_queue_fails`; devolviendo el mensaje a la cola en lugar de usar la de reintentos, `test_retry_queue_does_not_block` se queda en 10 mensajes y agota el tiempo; sin el manejo de `IntegrityError`, falla `test_concurrent_process_keeps_one_fight`; sin la búsqueda del usuario, fallan las dos variantes de `test_submit_fight_deleted_user_gets_401`.

### Verificación (2026-12-04)

| Criterio | Resultado | Evidencia |
|---|---|---|
| CA-1 a CA-6 | ✅ | `pytest` sin servicios: **237 en verde** y 32 *skipped* (variantes PostgreSQL, MongoDB y RabbitMQ), estable en 3 ejecuciones. |
| CA-7 y CA-8, y BD locales | ✅ | Con `TEST_RABBITMQ_URL`, `TEST_DATABASE_URL` y `TEST_MONGODB_URI` (Docker): **269 en verde**, 0 *skipped*, en 3 ejecuciones. |
| Smoke test con uvicorn | ✅ | RabbitMQ, MongoDB (base temporal) y SQLite migrada: `/health` con los tres checks en `ok`; `POST /fights` → `"queued"` y la pelea en el historial y las estadísticas; las tres colas creadas. Con RabbitMQ detenido: `/health` → `degraded` y `POST /fights` → `"processed"`. Al levantarlo, el broker se reconectó solo y `POST /fights` volvió a `"queued"`. El log solo muestra eventos y tipos de error. |
| Producción (2026-12-06) | ✅ | PR #6 fusionado. En Render con CloudAMQP: `GET /health` → `200` con `rabbitmq: ok` (y `postgres` y `mongo` en `ok`). El recorrido completo de una pelea en producción se comprueba en `be-007` CA-5. |

## 10. Historial de revisiones

| Versión | Fecha | Autor | Cambio |
|---|---|---|---|
| v0.1 | 2026-12-04 | Persona A (con Claude Code) | Borrador inicial. |
| v0.2 | 2026-12-04 | Persona A (revisión con Claude Sonnet 5.5 en Claude Code) | `POST /fights` comprueba el usuario cuando PostgreSQL responde, en lugar de verificar solo el JWT (`QUEUE-07`, CA-5); cola de reintentos, porque devolver el mensaje bloqueaba la cola (`QUEUE-01`, `QUEUE-06`, CA-8); idempotencia también con procesos simultáneos (`QUEUE-05`, CA-3); un mensaje devuelto o cualquier error al publicar activa el respaldo (`QUEUE-03`); errores inesperados a la DLQ; `fail_fast=False` en lugar de un bucle propio; `publish()` con `message_id`; `DB_UNAVAILABLE_ERRORS` en `core`; cierre del broker; pruebas existentes que sí cambian. |
