# and-001 · Capa de red y arquitectura por capas

| Campo | Valor |
|---|---|
| **Estado** | Implementada (v0.1) |
| **Etiqueta** | `NET` |
| **Responsable** | Persona 1 |
| **Revisor** | Persona 2 |
| **Rama** | `feature/android-network` |
| **Rúbrica** | Arquitectura (15): capas UI → ViewModel → Repository → Service |
| **Relacionado** | `API_CONTRACT.md` §1, §4, §5, §8 · `docs/PLAN.md` 1.1 · base de `ops-001`, `and-002`, `and-003` y `and-004` |

## 1. Contexto
La app no se comunica con el backend: `ApiService` y `FighterRepository` son clases vacías, no hay permiso `INTERNET` y faltan las dependencias de red. Esta spec monta la base que usan las demás: Retrofit contra la API de Render, el token en DataStore y los repositorios. También ordena el proyecto en las capas que pide el PDF.

## 2. Alcance
**Incluye**
- Dependencias de todo el trabajo de Android en `libs.versions.toml`, para tocar Gradle una sola vez.
- `ApiService` con los 7 endpoints del contrato, `RetrofitClient`, `AuthInterceptor` y `TokenStore`.
- DTO de red, separados de las entidades del juego.
- Repositorios `AuthRepository`, `FightRepository`, `RankingRepository` y `UserRepository`, y un resultado común (`ApiResult`).
- Clase `Application` con un contenedor manual de dependencias (`AppContainer`).
- `DEBUG_TOKEN` opcional, para probar sin login.

**No incluye**
- Login con Google y navegación por sesión (`ops-001`).
- Pantallas y ViewModels nuevos (`and-003`) y el envío de la pelea (`and-002`).
- Room (`and-004`): aquí solo se agregan sus dependencias.

## 3. Requisitos

| ID | Requisito |
|---|---|
| `NET-01` | `libs.versions.toml` declara, en sus versiones estables vigentes: Retrofit y su convertidor Gson, OkHttp y `logging-interceptor`, DataStore Preferences, Room (runtime y compilador con KSP), el plugin KSP, `androidx.credentials`, `credentials-play-services-auth`, `googleid`, `desugar_jdk_libs` y `kotlinx-coroutines-test` (pruebas). Navigation y `lifecycle-viewmodel-compose` pasan de `app/build.gradle.kts` al catálogo. `./gradlew assembleDebug` compila. |
| `NET-02` | El manifiesto declara `android.permission.INTERNET` y `android:name=".FighTecApp"`. |
| `NET-03` | `buildConfig = true`, con `BASE_URL = "https://fightec-api.onrender.com/"` (termina en `/`), `WEB_CLIENT_ID` y `DEBUG_TOKEN`. `DEBUG_TOKEN` se lee de `local.properties` solo en `debug`; en `release` es `""`. |
| `NET-04` | `ApiService` (Retrofit, funciones `suspend` que devuelven `Response<T>`) define: `POST auth/google`, `GET users/me`, `GET users/me/stats`, `POST fights`, `GET fights/me` (`limit`, `offset`), `GET ranking` (`limit`) y `GET health`. |
| `NET-05` | Los DTO usan los nombres camelCase del contrato. Los campos que el contrato permite en `null` (`avatarUrl`, `favoriteCharacterId`) son anulables. Las fechas llegan como `String`. |
| `NET-06` | `RetrofitClient` usa *timeouts* de 60 s (conexión y lectura), por el arranque en frío de Render. El log HTTP solo existe en `debug`, con el header `Authorization` oculto. |
| `NET-07` | `AuthInterceptor` agrega `Authorization: Bearer <token>` si hay token, salvo en `auth/google`. Si una petición con token recibe `401`, borra el token. |
| `NET-08` | `TokenStore` guarda el JWT en DataStore. Expone `token: StateFlow<String?>`, `save(token)` y `clear()`. En `debug`, si no hay token guardado y `DEBUG_TOKEN` no está vacío, usa `DEBUG_TOKEN`. |
| `NET-09` | Una función `safeApiCall` convierte cada llamada en `ApiResult`: `Success(data)`; `Unauthorized` (401); `HttpError(code, detail)` (otro código no 2xx, con `detail` del cuerpo si es texto); `NetworkError` (`IOException`, incluido el *timeout*). Nunca lanza excepciones a la capa superior. |
| `NET-10` | Los repositorios son la única capa que usa `ApiService` y `TokenStore`. Los ViewModels solo hablan con repositorios, y la UI solo con ViewModels. |
| `NET-11` | `FighTecApp` crea un `AppContainer` con `RetrofitClient`, `TokenStore`, los repositorios y un `applicationScope` (`SupervisorJob` + `Dispatchers.Default`) para tareas que deben sobrevivir a una pantalla. |
| `NET-12` | Se borran las clases vacías `services/ApiService` y `repositories/FighterRepository` actuales, y se reemplazan por las de esta spec. |

## 4. Diseño

**Archivos**
```
app/src/main/java/com/example/fightec/
├── FighTecApp.kt                 # nuevo: Application, crea AppContainer
├── AppContainer.kt               # nuevo: dependencias manuales
├── services/
│   ├── ApiService.kt             # reemplaza la clase vacía
│   ├── RetrofitClient.kt         # nuevo
│   ├── AuthInterceptor.kt        # nuevo
│   ├── TokenStore.kt             # nuevo (DataStore)
│   └── ApiResult.kt              # nuevo: ApiResult + safeApiCall
├── entities/dto/                 # nuevo: AuthDtos, UserDto, StatsDto, FightDtos, RankingEntryDto, HealthDto
└── repositories/
    ├── AuthRepository.kt         # nuevo: loginWithGoogle(idToken), logout()
    ├── UserRepository.kt         # nuevo: me(), stats()
    ├── FightRepository.kt        # nuevo: submit(...), history(limit, offset)
    └── RankingRepository.kt      # nuevo: ranking(limit)
```
Se borra `repositories/FighterRepository.kt`.

**`ApiResult`**
```kotlin
sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>
    data object Unauthorized : ApiResult<Nothing>
    data object NetworkError : ApiResult<Nothing>
    data class HttpError(val code: Int, val detail: String?) : ApiResult<Nothing>
}
```

**Decisiones**
- **Gson** y no kotlinx-serialization: no necesita otro plugin de Kotlin. Como Gson puede dejar en `null` un campo no anulable si falta en el JSON, los DTO marcan como anulables los campos que el contrato permite en `null`.
- **Inyección manual** (`AppContainer`) y no Hilt: menos configuración y menos riesgo con AGP 9. Los ViewModels se crean con `viewModelFactory { initializer { … } }`, leyendo el contenedor de `FighTecApp`.
- **El token se lee de memoria:** un interceptor de OkHttp es síncrono y DataStore es asíncrono. `TokenStore` carga el valor una vez y lo mantiene en un `StateFlow`; el interceptor lee `token.value`.
- **Desugaring de Java 8+:** con `minSdk = 24`, `java.time` necesita *core library desugaring* (`isCoreLibraryDesugaringEnabled = true`). Lo usa `and-003` para mostrar las fechas, que pueden traer fracción de segundo (`2026-12-01T18:42:10.435402Z`).
- **KSP y AGP 9.3.3:** antes de fijar versiones, comprobar en la documentación oficial que la versión de KSP sea compatible con la de Kotlin y AGP del proyecto, y qué artefacto de Room recomienda hoy la guía (Room 3 usa `androidx.room3`).

## 5. Criterios de aceptación
- **CA-1** (`NET-01`, `NET-02`, `NET-12`): **Dado** el proyecto, **cuando** se ejecuta `./gradlew assembleDebug testDebugUnitTest`, **entonces** compila sin errores, y no quedan versiones escritas directo en `app/build.gradle.kts`.
- **CA-2** (`NET-03`, `NET-08`): **Dado** `DEBUG_TOKEN` en `local.properties` (token de `backend/scripts/create_test_user.py`), **cuando** la app llama a `GET users/me` en `debug`, **entonces** responde `200` con ese usuario. **Dado** un APK `release`, **entonces** `DEBUG_TOKEN` es `""`.
- **CA-3** (`NET-04`, `NET-05`, `NET-09`): **Dado** la API en Render, **cuando** se llama a cada endpoint desde un repositorio, **entonces** se obtiene `Success` con los datos del contrato. `avatarUrl: null` no produce un error.
- **CA-4** (`NET-07`, `NET-09`): **Dado** un token inválido, **cuando** se llama a `GET users/me`, **entonces** el resultado es `Unauthorized` y `TokenStore.token` pasa a `null`.
- **CA-5** (`NET-06`, `NET-09`): **Dado** el teléfono en modo avión, **cuando** se llama a cualquier endpoint, **entonces** el resultado es `NetworkError` y la app no se cierra.
- **CA-6** (`NET-06`): **Dado** un build `debug`, **cuando** se hace una petición con token, **entonces** Logcat muestra la petición con `Authorization: ██`. En `release` no hay log HTTP.

## 6. Seguridad y no funcionales
- `DEBUG_TOKEN` solo vive en `local.properties`, que ya está en `.gitignore`. Nunca se sube.
- El log HTTP oculta el header `Authorization`.
- Solo HTTPS: la `BASE_URL` es `https://` y no se habilita tráfico en texto plano.
- `BASE_URL` y `WEB_CLIENT_ID` no son secretos.

## 7. Plan de pruebas

| Prueba | Tipo | Criterio |
|---|---|---|
| `./gradlew assembleDebug testDebugUnitTest` (también en el CI) | build | CA-1 |
| Llamadas con `DEBUG_TOKEN` a los 7 endpoints, revisadas en Logcat | manual | CA-2, CA-3, CA-6 |
| Token inválido en `DEBUG_TOKEN` → `Unauthorized` y token borrado | manual | CA-4 |
| Modo avión → `NetworkError` | manual | CA-5 |

## 8. Tareas
- [x] Spec aprobada (revisión de Persona 2 en el PR #8)
- [x] Dependencias, manifiesto y `buildConfig` (`NET-01` a `NET-03`)
- [x] `services/`, DTO y `ApiResult` (`NET-04` a `NET-09`)
- [x] Repositorios, `FighTecApp` y `AppContainer`; borrar las clases vacías (`NET-10` a `NET-12`)
- [ ] Verificación manual en dispositivo (falta CA-3 con sesión contra Render) y CI en verde
- [x] Entrada en `docs/PROMPTS.md`
- [x] Estado de la spec actualizado y fila del índice en `docs/specs/README.md`

**Commits (5):** la aprobación de la spec, las dependencias, la capa `services/`, los repositorios con el contenedor, y esta documentación.

## 9. Notas de implementación
1. **OkHttp 4.12.0 y no 5.x:** Retrofit 3.0.0 (la última) se publicó con OkHttp 4.12.0. Se usa la misma versión para `okhttp` y `logging-interceptor`, para no mezclar versiones mayores.
2. **`googleid` 1.2.0 y no 1.2.1:** la 1.2.1 está compilada con metadatos de Kotlin 2.4, que el Kotlin 2.2.10 del proyecto no puede leer (`compileDebugKotlin` falla aunque no se use). Si el proyecto sube de Kotlin, se puede actualizar.
3. **Room 3 (`androidx.room3` 3.0.3) con KSP 2.3.15** compila con AGP 9.3.3 y su Kotlin integrado. Room 3 solo exige `kotlin-stdlib` 2.1.20 o mayor.
4. **Dónde van los valores de `buildConfig`:**
   - `WEB_CLIENT_ID` sale de `fightec.webClientId` en `gradle.properties` (versionado, porque no es secreto). Queda vacío hasta que se pegue el Web Client ID; lo necesita `ops-001`.
   - `DEBUG_TOKEN` sale de `fightec.debugToken` en `local.properties` (ignorado por Git), solo en `debug`.
5. **Modelos de la app separados de los DTO** (`entities/PlayerModels.kt`): `User`, `PlayerStats`, `FightSummary`, `RankingEntry`, `FightStats` y `FightResult`. Los repositorios devuelven estos modelos; los DTO no salen de la capa de red. `FightResult` y `FightStats` estaban previstos en `and-002`, pero se crearon aquí porque `FightRepository.submit` los necesita.
6. **`TokenStore`:**
   - `isLoaded` indica cuándo se leyó DataStore (para `ops-001`, `GSI-06`).
   - `clearIfCurrent(token)` solo borra el token que recibió el `401`, para que una respuesta tardía no borre un token nuevo.
   - Después del primer `clear`, el `DEBUG_TOKEN` ya no se vuelve a usar. Así un token de prueba inválido no regresa tras un `401` (CA-4).
7. **`RetrofitClient.create` recibe el interceptor** en lugar de crear `AuthInterceptor`, para poder probar la capa de red sin Android.
8. **Regla de R8** para `entities/dto/**`: Gson llena los DTO por reflexión. Hoy la optimización está apagada, pero así no se rompe si se activa.
9. **Entorno local (no cambia el repositorio):** en esta máquina, Gradle eligió como JDK 25 el JRE de la extensión de Java de VS Code, que no trae `jlink`, y la compilación falló en `JdkImageTransform`. Se resuelve con `-Porg.gradle.java.installations.auto-detect=false`, que hace que Gradle descargue un JDK 25 completo. En Android Studio y en el CI no pasa.

### Verificación (2026-12-06)

| Criterio | Resultado | Evidencia |
|---|---|---|
| CA-1 | ✅ | `./gradlew assembleDebug testDebugUnitTest` en verde; no quedan versiones escritas en `app/build.gradle.kts`. |
| CA-3 (endpoints públicos), CA-4 (mapeo), CA-5 | ✅ | Prueba temporal en la JVM contra `https://fightec-api.onrender.com` (no se subió): `GET /health` → `Success` con los tres checks; `GET /ranking` → `Success` con `avatarUrl: null` sin error; `GET /users/me` con un token inválido y `GET /fights/me` sin token → `Unauthorized`; `GET /ranking?limit=0` → `HttpError(422, null)`; un host inexistente → `NetworkError`. |
| CA-4 (token borrado), CA-5, CA-6 | ✅ | Emulador Android 15, prueba instrumentada temporal (no se subió) con un `DEBUG_TOKEN` inválido: `GET /users/me` → `Unauthorized` y el token pasa a `null`; en modo avión, `NetworkError` sin cierre; el log muestra `Authorization: ██` y el token no aparece. Esa petición tardó 33 s con Render dormido. |
| CA-2 | ✅ | (2026-12-05, con `and-003`) Con un `DEBUG_TOKEN` de un usuario de prueba y el backend en local, `GET /users/me` respondió `200` con ese usuario. En `release`, que `DEBUG_TOKEN` sea `""` se garantiza en `app/build.gradle.kts`. |

## 10. Historial de revisiones

| Versión | Fecha | Autor | Cambio |
|---|---|---|---|
| v0.1 | 2026-12-05 | Persona 1 (con Claude Code) | Borrador inicial. |
