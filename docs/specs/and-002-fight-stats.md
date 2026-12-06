# and-002 · Contadores de la pelea y envío del resultado

| Campo | Valor |
|---|---|
| **Estado** | Implementada (v0.1) |
| **Etiqueta** | `COUNT` |
| **Responsable** | Persona 1 (código) · Persona 2 (pruebas unitarias, §7) |
| **Revisor** | Persona 2 (código) · Persona 1 (pruebas) |
| **Rama** | `feature/fight-stats` · pruebas: `feature/android-i18n` (el PR de `and-005`) |
| **Rúbrica** | Problema real en la UI (15): cada pelea queda guardada en la nube · CI/CD (+3): pruebas que corre el CI |
| **Relacionado** | `API_CONTRACT.md` §5.4, §6, §9 (punto 1) · `and-001` (`FightRepository`, `applicationScope`) · `and-004` (peleas pendientes) · `docs/PLAN.md` 1.3 y 2.4 |

## 1. Contexto
Hoy la pelea termina y no deja rastro: `FightViewModel` no cuenta golpes, patadas, especiales ni bloqueos, y el resultado no se envía a ningún lado. Sin esto no hay historial, ranking ni estadísticas. El contrato (§5.4) ya define qué se envía y qué significa cada contador.

## 2. Alcance
**Incluye**
- Contar en `FightViewModel` los cuatro contadores del jugador, medir la duración y tomar la vida restante.
- Enviar el resultado **una sola vez** por pelea, en un *scope* que sobrevive al cambio de pantalla.
- Mostrar en `VictoryScreen` si el resultado se guardó.
- Cambios mínimos para que el ViewModel se pueda probar, y las pruebas.

**No incluye**
- Guardar la pelea como pendiente si no hay conexión (`and-004`). Mientras tanto, sin conexión la pelea se pierde y la pantalla lo dice.
- Contar ataques de la CPU.

## 3. Requisitos

| ID | Requisito |
|---|---|
| `COUNT-01` | `punches`, `kicks` y `specials` cuentan los ataques que el jugador **inicia** (contrato §9, punto 1: lanzados, no conectados). Un botón ignorado (ya está atacando, está herido, está bloqueando, la pelea terminó o, para el especial, la energía no está llena) no cuenta. |
| `COUNT-02` | `blocks` cuenta los golpes de la CPU que conectan mientras el jugador bloquea. |
| `COUNT-03` | `durationSec` es el tiempo desde la primera llamada a `startFight()` hasta que hay ganador, en segundos enteros redondeados, entre `0` y `3600`. Se mide con un reloj inyectable. |
| `COUNT-04` | `hpLeft` es la vida del jugador al terminar, entre `0` y `100` (`0` si perdió). |
| `COUNT-05` | El ViewModel obtiene `playerCharId`, `enemyCharId` y `arenaId` de los argumentos de navegación (`SavedStateHandle`: `playerId`, `enemyId`, `arenaId`). |
| `COUNT-06` | Cuando aparece un ganador, el ViewModel llama **una sola vez** a `FightSubmitter.submit(result)`, aunque el bucle siga corriendo. `resetFight()` reinicia los contadores y permite un nuevo envío. |
| `COUNT-07` | `FightRepository` implementa `FightSubmitter`: lanza `POST /fights` en el `applicationScope` de `and-001`, no en `viewModelScope`, y publica el estado en `lastSubmission: StateFlow<SubmissionState>` (`Idle`, `Sending`, `Saved`, `Failed`). `202` con `"queued"` o `"processed"` → `Saved`. |
| `COUNT-08` | `VictoryScreen` muestra el estado del envío con un `VictoryViewModel` que lee `lastSubmission`: "Guardando…", "Resultado guardado" o "No se pudo guardar". |
| `COUNT-09` | Para las pruebas: `tick()` pasa de `private` a `internal` con `@VisibleForTesting`; el ViewModel recibe por constructor `FightSubmitter`, `Random` (por defecto `Random.Default`) y el reloj (por defecto `System.nanoTime()` en milisegundos); los contadores se exponen en `stats: StateFlow<FightStats>`. |

## 4. Diseño

**Archivos**
```
app/src/main/java/com/example/fightec/
├── entities/FightResult.kt             # nuevo: FightResult y FightStats
├── repositories/FightSubmitter.kt      # nuevo: interface FightSubmitter { fun submit(result: FightResult) }
├── repositories/FightRepository.kt     # mod: implementa FightSubmitter, lastSubmission
├── viewmodels/FightViewModel.kt        # mod: contadores, reloj, envío único, constructor
├── viewmodels/VictoryViewModel.kt      # nuevo: expone lastSubmission
├── ui/FightArenaScreen.kt              # mod: crea el ViewModel con su factory
└── ui/VictoryScreen.kt                 # mod: muestra el estado del envío
app/src/test/java/com/example/fightec/
└── FightViewModelTest.kt               # nuevo (Persona 2); se borra ExampleUnitTest
```

**Modelos**
```kotlin
data class FightStats(val punches: Int = 0, val kicks: Int = 0, val specials: Int = 0, val blocks: Int = 0)

data class FightResult(
    val playerCharId: Int, val enemyCharId: Int, val arenaId: Int,
    val playerWon: Boolean, val durationSec: Int, val hpLeft: Int,
    val stats: FightStats
)
```

**Dónde se cuenta**
- `punch()`, `kick()` y `special()`: el contador sube solo si el `update` realmente inicia el ataque. Se compara el estado antes y después, o se decide primero y luego se actualiza.
- `blocks`: en `tick()`, cuando `landHit(e, p, …)` conecta y `p.isBlocking` era `true`.
- El envío: en `tick()`, justo después de asignar `_winner`, protegido con `private var submitted = false`.

**Por qué no se usa `viewModelScope` para el envío**
Al terminar la pelea, `AppNavigation` navega a la victoria con `popUpTo("select")`, que saca la pelea de la pila y destruye su ViewModel. Una corrutina en `viewModelScope` se cancelaría, sobre todo si Render tarda ~50 s en despertar. Por eso el envío corre en el `applicationScope` del `AppContainer`.

**Por qué una interfaz `FightSubmitter`**
Las pruebas reemplazan el repositorio por uno falso que solo cuenta las llamadas, sin red ni Android.

## 5. Criterios de aceptación
- **CA-1** (`COUNT-01`): **Dado** una pelea nueva, **cuando** el jugador toca golpe una vez y el ataque inicia, **entonces** `stats.punches == 1`. **Dado** que toca golpe de nuevo mientras el primero sigue, **entonces** sigue en `1`.
- **CA-2** (`COUNT-01`): **Dado** la energía por debajo de 100, **cuando** toca especial, **entonces** `specials` no cambia.
- **CA-3** (`COUNT-02`): **Dado** que el jugador mantiene el bloqueo, **cuando** un golpe de la CPU lo alcanza, **entonces** `blocks` sube en 1.
- **CA-4** (`COUNT-06`): **Dado** una pelea que termina, **cuando** el bucle sigue corriendo muchos *ticks* más, **entonces** `submit` se llamó exactamente una vez, con `playerWon`, `hpLeft` y los contadores correctos.
- **CA-5** (`COUNT-03`, `COUNT-04`, `COUNT-05`): **Dado** un reloj falso que avanza 74 s entre el inicio y el final, **entonces** `durationSec == 74`; los IDs son los de la navegación y `hpLeft` está entre 0 y 100.
- **CA-6** (`COUNT-07`, `COUNT-08`): **Dado** la API disponible, **cuando** termina una pelea real en el teléfono, **entonces** la victoria muestra "Resultado guardado" y la pelea aparece en `GET /fights/me` y en el ranking. **Dado** el modo avión, **entonces** muestra "No se pudo guardar".

## 6. Seguridad y no funcionales
- El usuario de la pelea lo pone el backend a partir del token; la app no envía `userId`.
- Los valores siempre respetan los rangos del contrato (`COUNT-03`, `COUNT-04`), para no recibir `422`.
- Contar no debe afectar el rendimiento del bucle: solo sumas en memoria.

## 7. Plan de pruebas
Unitarias en `app/src/test/` (las escribe Persona 2 cuando el código esté en `main`; las corre el CI con `testDebugUnitTest`):

| Prueba | Criterio |
|---|---|
| `punch_counts_only_when_attack_starts` | CA-1 |
| `special_does_not_count_without_full_energy` | CA-2 |
| `blocked_hit_counts_as_block` | CA-3 |
| `result_is_submitted_once` | CA-4 |
| `duration_and_ids_come_from_clock_and_navigation` | CA-5 |
| Pelea real con y sin conexión | CA-6 (manual) |

**Cómo hacerlas deterministas**
- Llamar `tick()` directamente, sin `startFight()`, para no depender de corrutinas ni del tiempo real.
- Pasar un `Random` falso cuyo `nextFloat()` devuelva siempre `0.99`: la CPU nunca salta, esquiva ni bloquea, y siempre elige golpe. Así se acerca y ataca de forma predecible.
- Para CA-3: `setBlocking(true)` y unos cientos de `tick()` hasta que la CPU llegue y golpee.
- Para CA-4: unos miles de `tick()` sin defenderse, hasta que la CPU gane.
- `SavedStateHandle(mapOf("playerId" to 3, "enemyId" to 1, "arenaId" to 1))`.

## 8. Tareas
**Persona 1**
- [x] Spec aprobada (revisión de Persona 2 en el PR #8)
- [x] `FightResult`, `FightStats`, `FightSubmitter` y cambios de constructor (`COUNT-05`, `COUNT-09`)
- [x] Contadores, reloj y envío único (`COUNT-01` a `COUNT-04`, `COUNT-06`)
- [x] `lastSubmission`, `VictoryViewModel` y `VictoryScreen` (`COUNT-07`, `COUNT-08`)
- [ ] CA-6 en dispositivo (hecho en emulador sin conexión y con la API local; falta contra Render)
- [x] Entrada en `docs/PROMPTS.md`

**Persona 2**
- [x] `FightViewModelTest` (CA-1 a CA-5) y borrar `ExampleUnitTest`
- [ ] CI en verde (al abrir el PR); [x] entrada en `docs/PROMPTS.md` (P2-003)
- [x] Estado de la spec actualizado y fila del índice en `docs/specs/README.md`

## 9. Notas de implementación
1. **`FightResult` y `FightStats` ya existían** en `entities/PlayerModels.kt` desde `and-001`, así que no se creó `entities/FightResult.kt`.
2. **`SubmissionState`** está en `entities/SubmissionState.kt`, con las constantes en mayúsculas (`IDLE`, `SENDING`, `SAVED`, `FAILED`).
3. **`FightSubmitter` es un `fun interface`.** En `FightRepository`, el `submit` suspendido de `and-001` pasó a ser privado (`send`): el único punto de entrada es el que usa el `applicationScope`.
4. **Dos peleas seguidas:** si el envío de la anterior termina tarde, no pisa el estado de la más nueva.
5. **La duración empieza a medirse** en la primera llamada a `startFight()` o a `tick()`, para que las pruebas puedan avanzar la pelea sin el bucle real.
6. **Bloqueos:** se cuenta uno cuando el golpe de la CPU pasa a "conectado" en ese *tick* y el jugador estaba bloqueando.
7. **Cambio posterior (`and-004`, `ROOM-05`):** sin conexión, con `503` o con `401`, la pelea ahora se guarda como pendiente y la victoria dice "Guardado sin conexión. Se enviará después.". "No se pudo guardar" queda para los demás errores. Esto reemplaza la segunda parte de CA-6; la verificación de abajo es anterior.

8. **Pruebas definitivas (Persona 2, 2026-12-06):** `FightViewModelTest` tiene 9 pruebas, con un `Random` que siempre responde 0.99 y un reloj falso. Además de las cinco de §7, cubre el especial con la energía llena, que un golpe sin bloquear no cuenta como bloqueo, el redondeo y el tope de la duración, y que `resetFight()` permite un nuevo envío. Si se quita la bandera `submitted`, `result_is_submitted_once` falla. Se borró `ExampleUnitTest`.

### Verificación (2026-12-05)

| Criterio | Resultado | Evidencia |
|---|---|---|
| Compilación | ✅ | `./gradlew testDebugUnitTest assembleDebug` e `installDebug` en verde. |
| CA-1 a CA-5 | ✅ | Pruebas unitarias temporales (2026-12-05). Desde 2026-12-06 las cubre `FightViewModelTest`, que corre el CI. |
| CA-6 (modo avión) | ✅ | Emulador Android 15: tras una revancha se envió un solo `POST /fights` con `punches: 2`, `kicks: 1`, `specials: 0`, `blocks: 5`, `durationSec: 22`, `hpLeft: 0` y la victoria mostró "No se pudo guardar". |
| CA-6 (con la API, en local) | ✅ | Con el backend en local y un usuario de prueba: `202`, la victoria mostró "Resultado guardado" y la pelea apareció en el historial y en el ranking. |
| CA-6 (contra Render) | ⏳ | Necesita una sesión real: depende de `ops-001` CA-1. |

## 10. Historial de revisiones

| Versión | Fecha | Autor | Cambio |
|---|---|---|---|
| v0.1 | 2026-12-05 | Persona 1 (con Claude Code) | Borrador inicial. |
| v0.2 | 2026-12-06 | Persona 2 (con Claude Code) | Las pruebas unitarias (§7) van en la rama y el PR de `and-005`, en lugar de `test/fight-stats`. Los requisitos no cambian. |
| v0.3 | 2026-12-06 | Persona 2 (con Claude Code) | `FightViewModelTest` escrito (§9, nota 8). |
