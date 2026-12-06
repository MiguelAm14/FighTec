# and-003 · Pantallas de Ranking, Historial y Perfil

| Campo | Valor |
|---|---|
| **Estado** | Implementada (v0.1) |
| **Etiqueta** | `SCREENS` |
| **Responsable** | Persona 1 |
| **Revisor** | Persona 2 |
| **Rama** | `feature/android-screens` |
| **Rúbrica** | Problema real en la UI (15): ranking de la escuela, historial y estadísticas por jugador |
| **Relacionado** | `API_CONTRACT.md` §2 (catálogo), §5.2, §5.3, §5.5, §5.6 · `and-001` (repositorios) · `ops-001` (cerrar sesión) · `and-004` (caché) · `docs/PLAN.md` 1.4 |

## 1. Contexto
Las pantallas nuevas son lo que vuelve visible el "problema real": el alumno ve su lugar en el ranking de la escuela, su historial de peleas y sus estadísticas. Los datos ya están en la API; faltan las pantallas, sus ViewModels y los estados de carga y error.

## 2. Alcance
**Incluye**
- `RankingScreen`, `HistoryScreen` y `ProfileScreen`, con sus ViewModels.
- Botones en `MenuScreen` para llegar a cada una.
- Estados de carga, error con "Reintentar" y vacío en las tres.
- "Cerrar sesión" en Perfil.

**No incluye**
- Caché sin conexión (`and-004`).
- Traducciones: los textos pueden ir escritos directo; `and-005` los pasa a `strings.xml`.
- Paginación del historial: se muestran las 20 peleas más recientes.
- Fotos de perfil: se muestra la inicial del nombre, para no agregar una librería de imágenes.

## 3. Requisitos

| ID | Requisito |
|---|---|
| `SCREENS-01` | `MenuScreen` agrega tres botones: "RANKING", "HISTORIAL" y "PERFIL", que navegan a las rutas `ranking`, `history` y `profile`. Cada pantalla tiene un botón "Atrás". |
| `SCREENS-02` | Las tres pantallas usan un estado común `UiState<T>` (`Loading`, `Success(data)`, `Error(reason)`) y un mismo componente para la carga (indicador y "Conectando con el servidor…") y el error (mensaje y botón "Reintentar"). |
| `SCREENS-03` | `RankingScreen` muestra `GET /ranking?limit=20`: posición, inicial y nombre, victorias, derrotas y porcentaje de victorias (`winRate` × 100, sin decimales). La fila del usuario con sesión se resalta. |
| `SCREENS-04` | `RankingScreen` carga al entrar y tiene un botón "Actualizar". Es el "ranking en vivo" de la demo. |
| `SCREENS-05` | `HistoryScreen` muestra `GET /fights/me?limit=20`: resultado (victoria o derrota), personaje del jugador contra el rival (nombres del `GameCatalog`), duración (`m:ss`), vida restante y fecha en hora local. |
| `SCREENS-06` | `ProfileScreen` muestra `GET /users/me` (inicial, nombre y correo) y `GET /users/me/stats`: peleas, victorias, derrotas, porcentaje de victorias, totales de golpes, patadas, especiales y bloqueos, duración promedio y personaje favorito (nombre del `GameCatalog`, o "—" si es `null`). |
| `SCREENS-07` | `ProfileScreen` tiene un botón "Cerrar sesión" que llama a `AuthRepository.logout()` (`ops-001`, `GSI-08`). |
| `SCREENS-08` | Sin datos: el ranking muestra "Aún no hay peleas registradas" y el historial "Todavía no has peleado. ¡Ve a jugar!". Las estadísticas de un usuario sin peleas muestran ceros. |
| `SCREENS-09` | Mensajes de error según `ApiResult`: `NetworkError` → "Sin conexión. Revisa tu internet."; `HttpError` → "El servidor no respondió. Intenta de nuevo."; `Unauthorized` lo maneja `ops-001` (regreso al login). |
| `SCREENS-10` | Un ID del servidor que no está en el `GameCatalog` no cierra la app: se muestra "Personaje #N". |

## 4. Diseño

**Archivos**
```
app/src/main/java/com/example/fightec/
├── viewmodels/UiState.kt              # nuevo
├── viewmodels/RankingViewModel.kt     # nuevo
├── viewmodels/HistoryViewModel.kt     # nuevo
├── viewmodels/ProfileViewModel.kt     # nuevo: combina me() y stats()
├── ui/components/StateViews.kt        # nuevo: LoadingView, ErrorView, EmptyView
├── ui/RankingScreen.kt                # nuevo
├── ui/HistoryScreen.kt                # nuevo
├── ui/ProfileScreen.kt                # nuevo
├── ui/MenuScreen.kt                   # mod: tres botones nuevos
├── ui/AppNavigation.kt                # mod: rutas ranking, history, profile
└── entities/GameCatalog.kt            # mod: characterOrNull(id) para SCREENS-10
```

**Estado**
```kotlin
sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val reason: ErrorReason) : UiState<Nothing>
}
enum class ErrorReason { OFFLINE, SERVER }
```
Cada ViewModel expone `state: StateFlow<UiState<…>>` y una función `load()`, que llama al iniciar y al tocar "Reintentar" o "Actualizar".

**Decisiones**
- **El usuario resaltado en el ranking** se reconoce por `userId`. `ProfileViewModel` y `RankingViewModel` obtienen el `id` con `UserRepository.me()`. Si falla, el ranking se muestra sin resaltar.
- **Fechas:** `Instant.parse(createdAt)` y formato en la zona del teléfono (`java.time`, disponible gracias al *desugaring* de `and-001`). Acepta la fracción de segundo que puede enviar el backend.
- **Consistencia eventual** (contrato §5.4): una pelea recién enviada puede tardar ~1 s en aparecer. Como la carga ocurre al entrar a la pantalla, normalmente ya está; si no, "Actualizar" la trae.
- **Orientación horizontal:** las listas usan `LazyColumn` a todo lo alto. Perfil divide la pantalla en dos columnas (datos del usuario y estadísticas).
- **Textos escritos directo** por ahora. Los ViewModels devuelven motivos (`ErrorReason`) y no textos, para que `and-005` solo cambie las pantallas.

## 5. Criterios de aceptación
- **CA-1** (`SCREENS-01`): **Dado** el menú, **cuando** se toca cada botón nuevo, **entonces** se abre la pantalla correspondiente, y "Atrás" regresa al menú.
- **CA-2** (`SCREENS-03`, `SCREENS-04`): **Dado** un usuario que acaba de ganar una pelea, **cuando** abre el ranking, **entonces** su fila aparece resaltada con las victorias actualizadas (con "Actualizar" si aún no aparece).
- **CA-3** (`SCREENS-05`, `SCREENS-10`): **Dado** un usuario con peleas, **cuando** abre el historial, **entonces** ve sus peleas de la más reciente a la más antigua, con nombres de personajes, duración `m:ss` y fecha local.
- **CA-4** (`SCREENS-06`, `SCREENS-07`): **Dado** un usuario con peleas, **cuando** abre Perfil, **entonces** ve sus datos y estadísticas, que coinciden con `GET /users/me/stats` en Swagger. **Cuando** toca "Cerrar sesión", **entonces** vuelve al login.
- **CA-5** (`SCREENS-02`, `SCREENS-09`): **Dado** el modo avión, **cuando** abre cualquiera de las tres pantallas, **entonces** ve "Sin conexión…" y "Reintentar". **Dado** que vuelve la conexión y toca "Reintentar", **entonces** carga los datos.
- **CA-6** (`SCREENS-08`): **Dado** un usuario nuevo sin peleas, **entonces** el historial muestra el mensaje de vacío y Perfil muestra ceros y "—" como favorito.
- **CA-7** (`SCREENS-02`): **Dado** la API dormida (primera petición tras 15 min), **cuando** abre el ranking, **entonces** ve la carga hasta que responda (hasta ~60 s), sin error.

## 6. Seguridad y no funcionales
- El ranking no muestra correos: el contrato no los incluye.
- El correo del usuario solo aparece en su propio Perfil.
- Las pantallas no deben bloquear el hilo principal: toda la red va en `viewModelScope`.

## 7. Plan de pruebas

| Prueba | Tipo | Criterio |
|---|---|---|
| Navegación desde el menú y regreso | manual | CA-1 |
| Pelear, abrir el ranking y el historial | manual | CA-2, CA-3 |
| Perfil contra `GET /users/me/stats` en Swagger; cerrar sesión | manual | CA-4 |
| Modo avión y "Reintentar" | manual | CA-5 |
| Usuario nuevo (otra cuenta de Google o `create_test_user.py`) | manual | CA-6 |
| Abrir el ranking con la API dormida | manual | CA-7 |

## 8. Tareas
- [x] Spec aprobada (revisión de Persona 2 en el PR #8)
- [x] `UiState`, componentes de estado y `characterOrNull` (`SCREENS-02`, `SCREENS-09`, `SCREENS-10`)
- [x] Ranking (`SCREENS-03`, `SCREENS-04`)
- [x] Historial (`SCREENS-05`)
- [x] Perfil y cerrar sesión (`SCREENS-06`, `SCREENS-07`)
- [x] Botones del menú, rutas y estados vacíos (`SCREENS-01`, `SCREENS-08`)
- [ ] Verificación manual en dispositivo (hecha en emulador contra la API local; falta contra Render)
- [x] Entrada en `docs/PROMPTS.md`
- [x] Estado de la spec actualizado y fila del índice en `docs/specs/README.md`

## 9. Notas de implementación
1. **`LoadingViewModel`** (en `viewmodels/UiState.kt`) reúne `state` y `load()` para los tres ViewModels. `Unauthorized` se queda en "cargando", porque la app ya va camino al login.
2. **`ui/components/Formats.kt`** (no estaba en el diseño) reúne el nombre del personaje (`SCREENS-10`), la duración, el porcentaje y la fecha.
3. **Fechas:** se leen con `OffsetDateTime`, que acepta tanto `Z` como un desfase, y se muestran con el formato del idioma del teléfono.
4. **"Cerrar sesión" está en el encabezado** de Perfil, para que funcione aunque la carga falle o no haya conexión.
5. **Cierre de sesión** protegido con `NonCancellable`: salir de la pantalla a medias no deja la sesión abierta.
6. **"Atrás"** regresa a la ruta `menu` por nombre, para que un doble toque no saque también el menú.
7. **`ApiResult.flatMap`** se agregó para encadenar `me()` y `stats()` en Perfil.

### Verificación (2026-12-05)

Como el inicio de sesión con Google todavía no funciona (`ops-001` CA-1), se usó un emulador Android 15 contra **el código real del backend ejecutado en local** (SQLite, con los sustitutos en memoria de MongoDB y RabbitMQ de las pruebas) y un usuario de prueba. El cambio temporal de `BASE_URL` no se subió.

| Criterio | Resultado | Evidencia |
|---|---|---|
| Compilación | ✅ | `./gradlew assembleDebug testDebugUnitTest` e `installDebug` en verde. |
| CA-1 | ✅ | Los tres botones abren su pantalla y "Atrás" regresa al menú. |
| CA-2 | ✅ | Tras ganar una pelea, la fila del usuario salió resaltada en el ranking con 1 victoria. |
| CA-3 | ✅ | Historial de la más reciente a la más antigua, con `m:ss` y fecha local; un ID desconocido se mostró como "Personaje #9". |
| CA-4 | ✅ | Perfil coincidió con `GET /users/me/stats`. "Cerrar sesión" llevó al login; "atrás" salió de la app y al reabrirla siguió en el login. |
| CA-5 | ✅ | En modo avión, las tres pantallas mostraron "Sin conexión…" y "Reintentar". Con la red de vuelta, "Reintentar" cargó Perfil. |
| CA-6 | ✅ | Usuario sin peleas: historial con el mensaje de vacío y Perfil con ceros y "—". |
| CA-7 | ⏳ | Necesita Render dormido y una sesión real. |

Falta repetir el recorrido contra Render cuando funcione el inicio de sesión. El ranking vacío y el mensaje de error del servidor no se probaron en el emulador.

## 10. Historial de revisiones

| Versión | Fecha | Autor | Cambio |
|---|---|---|---|
| v0.1 | 2026-12-05 | Persona 1 (con Claude Code) | Borrador inicial. |
