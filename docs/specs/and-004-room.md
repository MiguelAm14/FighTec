# and-004 · Caché sin conexión y peleas pendientes con Room

| Campo | Valor |
|---|---|
| **Estado** | Implementada (v0.1) |
| **Etiqueta** | `ROOM` |
| **Responsable** | Persona 1 |
| **Revisor** | Persona 2 |
| **Rama** | `feature/android-room` |
| **Rúbrica** | Room (+3) |
| **Relacionado** | `API_CONTRACT.md` §5.4 (`503` → pendiente), §9 (punto 4) · `and-001` (dependencias) · `and-002` (`FightRepository.submit`) · `and-003` (`UiState`, pantallas) · `docs/PLAN.md` 1.5 y §7 |

## 1. Contexto
Sin internet, el ranking y el historial muestran un error, y una pelea jugada sin conexión se pierde. Room permite mostrar lo último que se descargó y guardar las peleas pendientes para enviarlas cuando vuelva la conexión. El contrato (§5.4) ya prevé este caso: ante un `503`, la app guarda la pelea como pendiente.

## 2. Alcance
**Incluye**
- Base de datos Room con tres tablas: ranking, historial y peleas pendientes.
- Ranking e historial: primero la caché, luego la red.
- Guardar como pendiente la pelea que no se pudo enviar, y reenviarla después.
- Mostrar las pendientes en el historial.

**No incluye**
- Caché de Perfil (`/users/me` y estadísticas): sin conexión, Perfil muestra el error de `and-003`.
- Evitar duplicados si se pierde la respuesta de un envío que sí llegó (sin `clientFightId`, contrato §9 punto 4). Es una limitación conocida.
- WorkManager: el reenvío ocurre con la app abierta.

## 3. Requisitos

| ID | Requisito |
|---|---|
| `ROOM-01` | `AppDatabase` (versión 1) con `RankingEntity`, `CachedFightEntity` y `PendingFightEntity`, y sus DAO con funciones `suspend` y `Flow`. La crea el `AppContainer`. |
| `ROOM-02` | `RankingRepository` expone `ranking: Flow<List<RankingEntry>>` desde Room y `refresh(): ApiResult<Unit>`. Si la red responde, reemplaza la tabla completa en una transacción. |
| `ROOM-03` | `FightRepository` hace lo mismo con el historial (`history: Flow<…>` y `refresh()`). |
| `ROOM-04` | `UiState.Success` agrega `isStale: Boolean`. Si `refresh()` falla y hay caché, la pantalla muestra los datos con el aviso "Sin conexión: mostrando datos guardados". Si falla y no hay caché, muestra el error de `and-003`. |
| `ROOM-05` | `FightRepository.submit` guarda la pelea en `PendingFightEntity` si el envío termina en `NetworkError`, `HttpError(503)` o `Unauthorized`. `lastSubmission` pasa a un nuevo estado `SavedOffline`, y la victoria muestra "Guardado sin conexión. Se enviará después." |
| `ROOM-06` | `flushPending()` envía las pendientes de la más antigua a la más reciente. `202` → la borra; `422` → la borra y lo registra en el log (nunca será válida); `NetworkError`, `503` o `Unauthorized` → se detiene y conserva el resto. Un `Mutex` evita dos envíos simultáneos. |
| `ROOM-07` | `flushPending()` se llama al abrir la app con sesión y cada vez que se muestra el menú (`MenuViewModel`). Después de enviar alguna, refresca el ranking y el historial. |
| `ROOM-08` | El historial muestra también las pendientes, arriba y con la etiqueta "Pendiente". |
| `ROOM-09` | Al cerrar sesión: se intenta `flushPending()` una vez y luego se borran el historial y las pendientes, para que el siguiente usuario no vea ni envíe peleas ajenas. El ranking, que es público, se conserva. |

## 4. Diseño

**Archivos**
```
app/src/main/java/com/example/fightec/
├── entities/local/RankingEntity.kt       # nuevo
├── entities/local/CachedFightEntity.kt   # nuevo
├── entities/local/PendingFightEntity.kt  # nuevo
├── services/local/AppDatabase.kt         # nuevo
├── services/local/RankingDao.kt          # nuevo
├── services/local/FightDao.kt            # nuevo: historial y pendientes
├── repositories/RankingRepository.kt     # mod
├── repositories/FightRepository.kt       # mod: caché, pendientes, flushPending()
├── repositories/AuthRepository.kt        # mod: limpieza al cerrar sesión
├── viewmodels/UiState.kt                 # mod: isStale
├── viewmodels/MenuViewModel.kt           # nuevo: llama a flushPending()
└── ui/HistoryScreen.kt, ui/RankingScreen.kt, ui/VictoryScreen.kt   # mod: aviso y estados nuevos
```

**Tablas**

| Tabla | Clave | Columnas |
|---|---|---|
| `ranking` | `position` | `userId`, `name`, `avatarUrl`, `wins`, `losses`, `totalFights`, `winRate` |
| `cached_fights` | `id` (UUID del servidor) | los campos de `Fight` del contrato |
| `pending_fights` | `localId` (autogenerado) | los 10 campos de `POST /fights` y `createdAtMillis` |

**Flujo de una pelea sin conexión**
```
Victoria ─▶ submit() ─▶ NetworkError ─▶ INSERT pending_fights ─▶ "Guardado sin conexión"
Menú ─▶ MenuViewModel ─▶ flushPending() ─▶ POST /fights ─▶ 202 ─▶ DELETE pending ─▶ refresh()
```

**Decisiones**
- **Room en su versión vigente con KSP** (ver la nota de `and-001`; la guía oficial usa hoy `androidx.room3`). Solo hay versión 1 del esquema: no hace falta migración.
- **Las pendientes se guardan también ante `401`:** el token pudo expirar justo al terminar la pelea. Después de volver a iniciar sesión, el siguiente `flushPending()` las envía.
- **El ranking se reemplaza completo** en cada actualización, porque las posiciones cambian; borrar e insertar en una transacción es más simple que comparar filas.
- **Sin WorkManager:** el reenvío al abrir la app y al volver al menú basta para la demo y evita otra dependencia.

## 5. Criterios de aceptación
- **CA-1** (`ROOM-02`, `ROOM-04`): **Dado** que el ranking se abrió una vez con conexión, **cuando** se activa el modo avión y se vuelve a abrir, **entonces** muestra los mismos datos con el aviso de "datos guardados".
- **CA-2** (`ROOM-03`, `ROOM-04`): igual que CA-1, para el historial.
- **CA-3** (`ROOM-05`, `ROOM-08`): **Dado** el modo avión, **cuando** se termina una pelea, **entonces** la victoria dice "Guardado sin conexión…" y la pelea aparece en el historial como "Pendiente".
- **CA-4** (`ROOM-06`, `ROOM-07`): **Dado** una pelea pendiente, **cuando** vuelve la conexión y el usuario regresa al menú, **entonces** la pelea se envía una sola vez, desaparece de pendientes y aparece en el ranking y en `GET /fights/me`.
- **CA-5** (`ROOM-06`): **Dado** dos pendientes y una conexión que falla al enviar la primera, **entonces** las dos se conservan y se reintentan después, en orden.
- **CA-6** (`ROOM-09`): **Dado** un usuario con historial en caché, **cuando** cierra sesión y entra otro, **entonces** el segundo no ve el historial del primero.
- **CA-7** (`ROOM-04`): **Dado** una instalación nueva sin caché y en modo avión, **cuando** abre el ranking, **entonces** ve el error con "Reintentar" de `and-003`.

## 6. Seguridad y no funcionales
- La base de datos vive en el almacenamiento privado de la app.
- Las pendientes no guardan el token ni el `userId`: se envían con el token vigente al momento del reenvío. Por eso se borran al cerrar sesión (`ROOM-09`).
- Las consultas a Room nunca corren en el hilo principal (DAO `suspend` y `Flow`).

## 7. Plan de pruebas

| Prueba | Tipo | Criterio |
|---|---|---|
| Ranking e historial en modo avión después de abrirlos con conexión | manual | CA-1, CA-2 |
| Pelea en modo avión → historial con "Pendiente" | manual | CA-3 |
| Quitar el modo avión, volver al menú, revisar Swagger | manual | CA-4 |
| Dos peleas sin conexión y reconexión | manual | CA-5 |
| Cerrar sesión y entrar con otra cuenta | manual | CA-6 |
| Borrar datos de la app y abrir el ranking sin conexión | manual | CA-7 |

## 8. Tareas
- [x] Spec aprobada (revisión de Persona 2 en el PR #8)
- [x] Entidades, DAO y `AppDatabase` (`ROOM-01`)
- [x] Caché del ranking (`ROOM-02`, `ROOM-04`)
- [x] Caché del historial (`ROOM-03`) — *recortable*
- [x] Pendientes y reenvío (`ROOM-05` a `ROOM-08`) — *recortable: el reenvío automático puede quedar como botón "Reenviar"*
- [x] Limpieza al cerrar sesión (`ROOM-09`)
- [ ] Verificación manual en dispositivo (hecha en emulador contra la API local; falta contra Render)
- [x] Entrada en `docs/PROMPTS.md`
- [x] Estado de la spec actualizado y fila del índice en `docs/specs/README.md`

## 9. Notas de implementación
No se aplicó ningún recorte de `docs/PLAN.md` §7: hay caché del historial y reenvío automático.

1. **`viewmodels/CachedContent.kt`** (no estaba en el diseño) reúne la regla "primero la caché, luego la red" de Ranking e Historial: con datos en caché se muestran siempre (con `isStale` si falló la actualización); sin datos, carga y después error o vacío.
2. **El aviso de datos guardados incluye "Reintentar"**, y "Actualizar" del ranking se desactiva mientras descarga.
3. **Sin conexión, el ranking no marca la fila "(tú)"**, porque el perfil no se guarda (§2). Una caché vacía sin conexión muestra el error, aunque la última descarga también viniera vacía.
4. **`cached_fights` tiene una columna más, `position`,** para conservar el orden del servidor.
5. **Room 3 usa `AndroidSQLiteDriver`**, de `androidx.sqlite:sqlite-framework` 2.7.1.
6. **`SavedOffline` es `SubmissionState.SAVED_OFFLINE`.**
7. **El reenvío corre en el `applicationScope`** (`FightRepository.syncPending()`): salir del menú no lo corta. Si envió alguna, espera 1 s (la cola del servidor, contrato §5.4) y refresca el historial y el ranking.
8. **Un contador de sesión** impide que un envío o una descarga que termina tarde escriba datos de la cuenta anterior después de cerrar sesión.
9. **`ROOM-09`, además:** si se inicia sesión con una cuenta de Google distinta de la anterior, se borran el historial y las pendientes (`TokenStore.rememberUser`). Cubre el caso en que la sesión termina por un `401` y entra otra persona.
10. **Cerrar sesión espera el intento de envío:** con pendientes y Render dormido puede tardar hasta ~60 s, sin indicador.
11. **Limitación:** una pelea enviada después queda con la fecha del envío, no la de la partida (`POST /fights` no tiene ese campo). Se suma a la de los duplicados (§2).

### Verificación (2026-12-05)

Igual que en `and-003`: emulador Android 15 contra **el código real del backend ejecutado en local** (SQLite, con los sustitutos en memoria de MongoDB y RabbitMQ) y usuarios de prueba. El cambio temporal de `BASE_URL` no se subió.

| Criterio | Resultado | Evidencia |
|---|---|---|
| Compilación | ✅ | `./gradlew assembleDebug testDebugUnitTest` e `installDebug` en verde. |
| CA-1 | ✅ | En modo avión, el ranking mostró los mismos datos con el aviso (sin la marca "(tú)", nota 3). |
| CA-2 | ✅ | En modo avión, el historial mostró lo guardado con el aviso. |
| CA-3 | ✅ | La victoria mostró "Guardado sin conexión. Se enviará después." y la pelea salió arriba del historial como "Pendiente". |
| CA-4 | ✅ | Al volver al menú con red hubo un `POST /fights` por pendiente, ambos `202`; salieron de pendientes y aparecieron en `GET /fights/me` y en el ranking. También se reenvió al abrir la app. |
| CA-5 | ✅ | Con dos pendientes y sin red, al volver al menú solo se intentó la primera y se conservaron las dos. Después se enviaron en orden, la más antigua primero. |
| CA-6 | ✅ | Con historial en caché y una pendiente, "Cerrar sesión" sin red hizo un intento y llevó al login. Con otro usuario de prueba, sin borrar los datos de la app, no apareció nada del anterior (ni sin red ni con red) y la pendiente ajena no se envió. |
| CA-7 | ✅ | Instalación nueva en modo avión: error con "Reintentar"; con la red de vuelta, cargó el ranking. |
| `ROOM-05`, `ROOM-06` (`503`, `401`, `422`, envíos simultáneos) | ✅ | 5 pruebas JVM temporales de `FightRepository` con API y DAO falsos (no se subieron). Incluyen que un envío que termina después de cerrar sesión no se guarda. |

Falta repetir el recorrido contra Render con una sesión de Google, y probar `ROOM-09` con dos cuentas de Google reales (nota 9).

## 10. Historial de revisiones

| Versión | Fecha | Autor | Cambio |
|---|---|---|---|
| v0.1 | 2026-12-05 | Persona 1 (con Claude Code) | Borrador inicial. |
