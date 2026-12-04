# be-006 · Cola de mensajes para las peleas (RabbitMQ)

| Campo | Valor |
|---|---|
| **Estado** | Borrador |
| **Etiqueta** | `QUEUE` |
| **Responsable** | Persona A |
| **Revisor** | Persona A (aprobación de la spec) · Persona B o C (PR) |
| **Rama** | `feature/backend-queue` (sale de `feature/backend-nosql` mientras su PR no se fusione) |
| **Rúbrica** | Colas de mensajes (+3): `POST /fights` publica en RabbitMQ (CloudAMQP) y un consumidor guarda la pelea |
| **Relacionado** | `API_CONTRACT.md` §5.4, §5.7, §6 · `be-004` (`submit()`/`process()`, pendientes para `be-006`) · `be-005` (pendiente: reintentar MongoDB) · `be-001` (`RABBITMQ_URL`) |

## 1. Contexto
El contrato (§6) define que `POST /fights` publique la pelea en la cola `fight_results` y que un consumidor, dentro del mismo servicio, la guarde en PostgreSQL y MongoDB. Así la petición responde rápido y una caída momentánea de una BD no hace perder la pelea. `be-004` y `be-005` dejaron listo `submit()`/`process()` y tres pendientes que esta spec resuelve.

## 2. Alcance
**Incluye**
- Publicador, consumidor (tarea de fondo en el mismo proceso), cola de mensajes fallidos (`fight_results.dlq`) y respaldo en línea.
- Los pendientes de `be-004` (el `503` antes de encolar; idempotencia por `fightId`) y de `be-005` (reintentar MongoDB).
- El check `rabbitmq` de `/health`.

**No incluye**
- Reprocesar a mano los mensajes de la DLQ: quedan ahí para revisarlos en el panel de RabbitMQ.
- Configurar CloudAMQP: va con el despliegue (`be-007`).

## 3. Requisitos

| ID | Requisito |
|---|---|
| `QUEUE-01` | La app se conecta a `RABBITMQ_URL` con `aio-pika` (`connect_robust`) **en segundo plano**: arranca aunque RabbitMQ no responda, reintenta con espera creciente (1 s a 30 s) y, una vez conectada, se reconecta sola. Declara la cola durable `fight_results`, cuyos mensajes rechazados van a la cola durable `fight_results.dlq`. |
| `QUEUE-02` | `POST /fights` publica el `FightRecord` en JSON camelCase como mensaje **persistente**, con `message_id` = `fightId` y confirmación del broker (máx. 2 s). Si se confirma, responde `202` con `status: "queued"`. |
| `QUEUE-03` | **Respaldo:** si no hay conexión o el broker no confirma a tiempo, la API ejecuta `process()` en línea y responde `status: "processed"`, como hoy. Si tampoco puede guardar, `503` (manejador de `be-004`). |
| `QUEUE-04` | **Consumidor** (`prefetch` 10): valida el mensaje como `FightRecord`, llama a `process()` y hace `ack` cuando la pelea está en PostgreSQL **y** en MongoDB. |
| `QUEUE-05` | **`process()` es idempotente por `fightId`:** si la pelea ya está en PostgreSQL, no la inserta de nuevo; el detalle en MongoDB ya ignoraba repetidos (`be-005`). |
| `QUEUE-06` | **Errores en el consumidor:** si PostgreSQL o MongoDB no responden, espera 5 s y devuelve el mensaje a la cola para reintentarlo. Si el mensaje es inválido o la BD lo rechaza (p. ej. un usuario que no existe), va a la DLQ sin reintentos. Se registra solo el tipo del error y el `fightId`. |
| `QUEUE-07` | **`POST /fights` solo verifica el JWT** (firma y expiración), sin consultar la BD. Con PostgreSQL caído y RabbitMQ disponible, la pelea se encola y responde `202`, como pide §5.4 del contrato. Los demás endpoints protegidos siguen igual. |
| `QUEUE-08` | `/health` agrega el check `rabbitmq` (conexión abierta), **no crítico**: si falla, `status: "degraded"` y `200`. |

## 4. Diseño

**Archivos**
```
backend/app/
├── db/broker.py                   # nuevo: RabbitBroker (conexión en segundo plano, topología, publicar, consumir)
├── services/fight_service.py      # mod: FightPublisher, submit() publica, process() idempotente, handle_message()
├── repositories/fight_repository.py  # sin cambios (usa get_by_id)
├── routers/dependencies.py        # mod: CurrentUserIdDep (solo JWT), FightPublisherDep
├── routers/fights.py              # mod: POST /fights usa CurrentUserIdDep
└── main.py                        # mod: crea el broker, arranca el consumidor, check rabbitmq, create_app(broker=...)
backend/requirements.txt           # mod: aio-pika==10.2.3
```

**Decisiones**
- **`aio-pika`** con `connect_robust`: tras la primera conexión, recupera sola la conexión, el canal, las colas y el consumidor. La primera conexión no la reintenta, por eso va en un bucle propio en segundo plano.
- **El broker se inyecta**, como el almacén de `be-005`. `services` define un `Protocol` (`FightPublisher.publish(body) -> bool`), que devuelve `False` si no se pudo publicar, sin tipos de error compartidos. El consumidor devuelve `"ack"`, `"retry"` o `"dead"` y el broker traduce eso a `ack`/`reject`. Así ninguna capa importa `db` (matriz de `be-001`). Las pruebas usan un broker en memoria: "caído" por defecto, para que las pruebas existentes sigan recibiendo `"processed"`, o "disponible", con entrega manual de los mensajes al consumidor.
- **Respaldo en línea con MongoDB opcional, consumidor con MongoDB obligatorio.** En línea, si Mongo falla se registra y se responde igual (como en `be-005`). En el consumidor, un fallo de Mongo devuelve el mensaje a la cola: al reintentar, PostgreSQL ya tiene la pelea (`QUEUE-05`) y solo se escribe el detalle. Esto resuelve el pendiente de `be-005`.
- **Reintentos sin límite, con 5 s de espera:** mientras una BD está caída, el mensaje espera sin perderse. Es lo más simple; un límite exigiría colas *quorum* o contar entregas a mano.
- **`QUEUE-07`, solo JWT en `POST /fights`:** el contrato pide `503` solo si no se puede encolar **ni** guardar, y hoy `get_current_user` consulta la BD antes. Consecuencia: el token de un usuario borrado podría encolar una pelea, que el consumidor mandaría a la DLQ. La app nunca borra usuarios, así que solo podría pasar a mano.
- **Doble proceso posible:** si el broker recibe el mensaje pero su confirmación se pierde, la API también procesa en línea; el consumidor lo descarta después por `QUEUE-05`.

**Pruebas existentes que cambian:** ninguna, si el broker en memoria está "caído" por defecto (`app_client()` lo inyecta, como el almacén de `be-005`).

**Pruebas contra RabbitMQ real:** con `TEST_RABBITMQ_URL` (Docker), una prueba de punta a punta publica, consume y comprueba la DLQ. Vacía `fight_results` y `fight_results.dlq` al empezar y al terminar.

## 5. Criterios de aceptación
- **CA-1** (`QUEUE-02`, `QUEUE-04`): **Dado** el broker disponible, **cuando** se hace `POST /fights`, **entonces** `202` con `status: "queued"` y un mensaje persistente con el `FightRecord`; al entregarlo al consumidor, la pelea queda en PostgreSQL y MongoDB, y el resultado es `ack`.
- **CA-2** (`QUEUE-03`): **Dado** el broker caído o sin confirmar, **entonces** `202` con `status: "processed"` y la pelea guardada. **Dado** además PostgreSQL caído, **entonces** `503`.
- **CA-3** (`QUEUE-05`): **Dado** el mismo mensaje entregado dos veces, **entonces** hay una sola fila en `fights` y un solo documento en `fight_details`.
- **CA-4** (`QUEUE-06`): **Dado** un mensaje que no es un `FightRecord` válido o cuyo usuario no existe, **entonces** `"dead"`. **Dado** PostgreSQL o MongoDB caídos al consumir, **entonces** `"retry"`; con Mongo caído, al reintentar con Mongo disponible, la fila de PostgreSQL no se duplica y el detalle se escribe.
- **CA-5** (`QUEUE-07`): **Dado** PostgreSQL caído y el broker disponible, **cuando** se hace `POST /fights` con un token válido, **entonces** `202` `"queued"`. Sin token o con uno inválido, `401`.
- **CA-6** (`QUEUE-01`, `QUEUE-08`): **Dado** RabbitMQ caído, **entonces** la app arranca y `/health` responde `200` con `status: "degraded"` y `rabbitmq: "error"`.
- **CA-7** (`QUEUE-01` a `QUEUE-04`, `QUEUE-06`): *(Con `TEST_RABBITMQ_URL`.)* **Dado** RabbitMQ real, **cuando** se hace `POST /fights`, **entonces** `"queued"` y la pelea aparece en `GET /fights/me` en menos de 5 s. **Dado** un mensaje inválido publicado en `fight_results`, **entonces** termina en `fight_results.dlq`.

## 6. Seguridad
- `RABBITMQ_URL` nunca aparece en logs ni en `repr` (ya cumplido en `be-001`). De los errores se registra solo el tipo y el `fightId`.
- El `userId` del mensaje lo pone la API a partir del token; el cuerpo de la petición nunca lo define.

## 7. Plan de pruebas

| Prueba | Criterio |
|---|---|
| `test_submit_fight_publishes_message` | CA-1 |
| `test_submit_fight_falls_back_inline` (caído / sin confirmar; con PostgreSQL caído → `503`) | CA-2 |
| `test_duplicate_message_processed_once` | CA-3 |
| `test_consumer_outcomes` (inválido, usuario inexistente, PostgreSQL caído, Mongo caído y reintento) | CA-4 |
| `test_submit_fight_queued_with_db_down` | CA-5 |
| `test_health_rabbitmq_down` | CA-6 |
| `test_queue_end_to_end` [rabbitmq] | CA-7 |

## 8. Tareas
- [ ] Broker, publicador, consumidor e integración (`QUEUE-01` a `QUEUE-08`)
- [ ] Pruebas en verde, también contra RabbitMQ, PostgreSQL y MongoDB locales
- [ ] Entrada en `docs/PROMPTS.md`, estado de la spec e índice

**Commits previstos (3):** la spec, la funcionalidad con sus pruebas, y la documentación.

## 9. Notas de implementación
Se llena al terminar.

## 10. Historial de revisiones

| Versión | Fecha | Autor | Cambio |
|---|---|---|---|
| v0.1 | 2026-12-04 | Persona A (con Claude Code) | Borrador inicial. |
