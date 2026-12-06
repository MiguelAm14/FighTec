# ops-001 · Inicio de sesión con Google

| Campo | Valor |
|---|---|
| **Estado** | Implementada (v0.1) |
| **Etiqueta** | `GSI` |
| **Responsable** | Persona 1 |
| **Revisor** | Persona 2 |
| **Rama** | `feature/google-login` |
| **Rúbrica** | 3rd Party (15): Google Sign-In con Credential Manager |
| **Relacionado** | `API_CONTRACT.md` §1 (autenticación), §5.1, §8 · `be-003` · `and-001` (`TokenStore`, `AuthRepository`) · `docs/PLAN.md` 1.2 |

## 1. Contexto
El alumno debe iniciar sesión con su cuenta de Google para que sus peleas cuenten en el ranking. El backend ya verifica el `idToken` en `POST /auth/google` y devuelve un JWT propio. Los dos Client ID (Web y Android, con los SHA-1) ya existen en Google Cloud. Falta la parte de la app.

## 2. Alcance
**Incluye**
- `LoginScreen` y `AuthViewModel`.
- Obtener el `idToken` con Credential Manager y `GetGoogleIdOption`, cambiarlo por el JWT y guardarlo.
- Destino inicial según haya sesión o no, y regreso al login cuando el token deja de servir.
- Cerrar sesión (la función; el botón está en Perfil, `and-003`).

**No incluye**
- El *keystore* compartido para que el APK del CI pueda iniciar sesión (lo cubre `ops-005`).
- Entrar sin cuenta (modo invitado).

## 3. Requisitos

| ID | Requisito |
|---|---|
| `GSI-01` | `LoginScreen` muestra el nombre del juego y un botón "Iniciar sesión con Google". Mientras se inicia sesión, el botón se desactiva y aparece un indicador de carga. |
| `GSI-02` | `AuthViewModel` pide la credencial con `CredentialManager.getCredential`, usando `GetGoogleIdOption` con `setServerClientId(BuildConfig.WEB_CLIENT_ID)` y `setFilterByAuthorizedAccounts(false)`, para que aparezcan todas las cuentas del teléfono. |
| `GSI-03` | Si la credencial es `CustomCredential` de tipo `GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL`, se obtiene el `idToken` con `GoogleIdTokenCredential.createFrom(...)` y se envía a `POST /auth/google` mediante `AuthRepository`. |
| `GSI-04` | Con `200`, `AuthRepository` guarda el `token` en `TokenStore` y la app navega al menú, quitando el login de la pila (atrás no regresa al login). |
| `GSI-05` | Errores, con mensaje en pantalla y la opción de reintentar: el usuario cancela → sin mensaje; Google no ofrece ninguna credencial (`NoCredentialException`) → "No se pudo usar una cuenta de Google. Revisa las cuentas del teléfono e intenta de nuevo."; `401` del backend → "No se pudo verificar tu cuenta"; `NetworkError` → "Sin conexión"; otro error → "Algo salió mal". |
| `GSI-06` | El destino inicial de `AppNavigation` es `menu` si `TokenStore.token` tiene valor, y `login` si no. Mientras se lee DataStore, se muestra una pantalla de carga, sin parpadeo del login. |
| `GSI-07` | Si `TokenStore.token` pasa a `null` en cualquier momento (por un `401` en `AuthInterceptor`, `and-001`, o por cerrar sesión), la app navega a `login` y vacía la pila. |
| `GSI-08` | `AuthRepository.logout()` borra el token y llama a `CredentialManager.clearCredentialState(ClearCredentialStateRequest())`. |

## 4. Diseño

**Archivos**
```
app/src/main/java/com/example/fightec/
├── ui/LoginScreen.kt                  # nuevo
├── viewmodels/AuthViewModel.kt        # nuevo
├── repositories/AuthRepository.kt     # mod (de and-001): loginWithGoogle(idToken), logout()
└── ui/AppNavigation.kt                # mod: ruta "login", destino inicial y observación del token
```

**Flujo**
```
LoginScreen ─▶ AuthViewModel.signIn(activityContext)
                 ├─ CredentialManager.getCredential(GetGoogleIdOption) ─▶ idToken
                 └─ AuthRepository.loginWithGoogle(idToken) ─▶ POST /auth/google ─▶ TokenStore.save(token)
AppNavigation observa TokenStore.token: null ─▶ "login" · valor ─▶ "menu"
```

**Estado de la pantalla**
```kotlin
sealed interface LoginUiState {
    data object Idle : LoginUiState
    data object Loading : LoginUiState
    data class Error(val reason: LoginError) : LoginUiState
}
enum class LoginError { NO_ACCOUNT, UNVERIFIED, OFFLINE, UNKNOWN }
```
El ViewModel devuelve el motivo y la pantalla elige el texto. Así `and-005` puede traducir los mensajes sin tocar el ViewModel.

**Decisiones**
- **`setFilterByAuthorizedAccounts(false)`:** en la primera vez no hay cuentas autorizadas, y con `true` Credential Manager devuelve `NoCredentialException`. Mostrar todas las cuentas sirve igual para la primera vez y para las siguientes.
- **El `Context` de la actividad** se pasa en cada llamada a `signIn` y no se guarda en el ViewModel, para no retenerlo. La documentación de Android recomienda un contexto de actividad para que la hoja de cuentas se muestre bien.
- **La sesión vive en `TokenStore`**, no en el ViewModel: así un `401` en cualquier pantalla lleva al login sin que cada pantalla lo maneje.
- **Dependencias:** `androidx.credentials`, `credentials-play-services-auth` y `googleid` ya quedan en `and-001`.

## 5. Criterios de aceptación
- **CA-1** (`GSI-01` a `GSI-04`): **Dado** un teléfono con una cuenta de Google y un APK compilado en una máquina cuyo SHA-1 está registrado, **cuando** el usuario toca el botón y elige su cuenta, **entonces** llega al menú, y el usuario aparece en Neon (`GET /users/me` responde con su nombre y correo). Cierra también `be-007` CA-6.
- **CA-2** (`GSI-06`): **Dado** que el usuario ya inició sesión, **cuando** cierra la app y la abre de nuevo, **entonces** entra directo al menú. **Dado** que no hay sesión, **entonces** entra al login.
- **CA-3** (`GSI-05`): **Dado** que el usuario cierra la hoja de cuentas, **entonces** se queda en el login sin mensaje de error. **Dado** el modo avión, **entonces** aparece "Sin conexión" y el botón vuelve a estar activo.
- **CA-4** (`GSI-07`): **Dado** que el token guardado deja de ser válido (p. ej. se cambia el `JWT_SECRET` o se usa un `DEBUG_TOKEN` inválido), **cuando** una pantalla llama a la API, **entonces** la app vuelve al login.
- **CA-5** (`GSI-08`): **Dado** una sesión iniciada, **cuando** se cierra sesión desde Perfil, **entonces** la app vuelve al login, y atrás no regresa al menú.

## 6. Seguridad y no funcionales
- El `idToken` de Google solo se envía al backend; nunca se guarda ni se registra en el log.
- El JWT se guarda en DataStore, dentro del almacenamiento privado de la app.
- El Web Client ID no es secreto; el Android Client ID no se usa en el código (Google lo asocia por paquete y SHA-1).
- El inicio de sesión solo funciona en APKs firmados con un *keystore* cuyo SHA-1 está registrado. Desde `ops-005` todas las máquinas y el CI firman con la misma llave (`app/fightec-debug.keystore`), así que basta registrar un solo SHA-1 (`./gradlew signingReport`, variante `debug`).

## 7. Plan de pruebas

| Prueba | Tipo | Criterio |
|---|---|---|
| Inicio de sesión con una cuenta real en un teléfono físico | manual | CA-1 |
| Cerrar y abrir la app con y sin sesión | manual | CA-2 |
| Cancelar la hoja de cuentas; modo avión | manual | CA-3 |
| `DEBUG_TOKEN` inválido → regreso al login | manual | CA-4 |
| Cerrar sesión desde Perfil (cuando exista `and-003`) | manual | CA-5 |

## 8. Tareas
- [x] Spec aprobada (revisión de Persona 2 en el PR #8)
- [x] `AuthViewModel` y `LoginScreen` (`GSI-01` a `GSI-05`)
- [x] Ruta `login`, destino inicial y observación del token en `AppNavigation` (`GSI-06`, `GSI-07`)
- [x] `logout()` (`GSI-08`)
- [ ] Verificación manual en dispositivo físico
- [x] Entrada en `docs/PROMPTS.md`
- [x] Estado de la spec actualizado y fila del índice en `docs/specs/README.md`

## 9. Notas de implementación
1. **Credential Manager vive en `services/GoogleSignInClient`,** y `AuthViewModel` lo usa a través de `AuthRepository.signInWithGoogle(activityContext)`. §3 (`GSI-02`) y §4 lo ponían en el ViewModel, pero eso contradice `and-001` `NET-10` (los ViewModels solo hablan con repositorios). El comportamiento es el mismo, y el `Context` de la actividad se sigue pasando en cada llamada sin guardarse.
2. **`LoginError` está en `entities/`,** porque lo usan el repositorio, el ViewModel y la pantalla.
3. **Corrección en `TokenStore` (`and-001`, `NET-08`):** guardar o borrar el token hace que la app cambie de pantalla, lo que podía cancelar la corrutina antes de escribir en disco. Ahora `save` y `clear` son `NonCancellable` y escriben el disco antes de avisar. Además, un DataStore ilegible cuenta como "sin sesión".
4. **`logout()`** limpia primero el estado de Credential Manager y borra el token al final, porque borrarlo cambia de pantalla.
5. **Sin `nonce`** en `GetGoogleIdOption`: el backend no lo verifica (`be-003`).
6. **Log en `debug`** (`GoogleSignIn`): tipo y mensaje del error de Credential Manager, nunca el token. Un SHA-1 o paquete no registrado puede llegar como "cancelado", así que ahí se ve la causa.
7. **Web Client ID** en `gradle.properties` (`fightec.webClientId`). Debe ser igual al `GOOGLE_CLIENT_ID` de Render; si no, el backend responde `401`.
8. **"Cerrar sesión"** todavía no tiene botón: llega con Perfil (`and-003`). Para volver al login mientras tanto, borrar los datos de la app.

### Verificación (2026-12-06)

| Criterio | Resultado | Evidencia |
|---|---|---|
| Compilación | ✅ | `./gradlew assembleDebug testDebugUnitTest` en verde. |
| CA-2 (sin sesión) | ✅ | Emulador Android 15 (Play Store): una instalación sin sesión abre en el login. |
| CA-3 (sin credencial) | ✅ | Sin cuentas en el emulador, el botón muestra el mensaje y vuelve a estar activo. Cancelar y modo avión quedan pendientes: necesitan que Google ofrezca una cuenta. |
| CA-4 | ✅ | Con un `DEBUG_TOKEN` inválido la app abre en el menú; `GET /users/me` responde `401`, el token se borra y la app vuelve al login (prueba instrumentada temporal, no se subió). |
| CA-1 | ⏳ | Google responde `[28444]` (configuración del proyecto en Google Cloud): falta registrar en un Android Client ID el SHA-1 de la llave compartida (`ops-005` §9), o revisar la pantalla de consentimiento. |
| CA-2 (con sesión) | ⏳ | Depende de CA-1. |
| CA-5 | ✅ | (2026-12-05, con `and-003`) Sesión de un usuario de prueba contra el backend en local: "Cerrar sesión" llevó al login y "atrás" salió de la app. |

**Hallazgos de las pruebas**
- Una cuenta escolar con política de administración (`DeviceManagementScreenlockRequired`) en un dispositivo sin bloqueo de pantalla impide el inicio de sesión, **incluso si hay otra cuenta válida**: Google tarda en responder y Android deja de esperar.
- `NoCredentialException` no significa solo "no hay cuentas": también llega con la cuenta bloqueada o con el proyecto mal configurado. Por eso cambió el mensaje de `GSI-05`. La causa real se ve en Logcat (`Auth.Api.Credentials`).

## 10. Historial de revisiones

| Versión | Fecha | Autor | Cambio |
|---|---|---|---|
| v0.1 | 2026-12-05 | Persona 1 (con Claude Code) | Borrador inicial. |
