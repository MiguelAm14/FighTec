# FighTec · Plan para cerrar el proyecto

> **Estado:** propuesta v0.2 (2026-12-05). Reemplaza el reparto de tres personas de `FighTec.pdf` para lo que queda.
> **Persona 1:** lo principal de Android (arquitectura, login, resultado de la pelea, pantallas y Room). **Persona 2:** tareas acotadas que se hacen **después** de que Persona 1 termine.
> **Fuera de este reparto:** los pendientes del backend y la presentación (diapositivas, guion, video de respaldo y vestimenta).
> **Avance:** el código de Persona 1 está terminado, en PR pendientes de fusionar; ver §8.

## 1. Dónde estamos

*Actualizado el 2026-12-05, al cerrar el trabajo de Persona 1.*

### Backend (Persona A del PDF): terminado, con pendientes fuera de este reparto

| Entregable del PDF | Estado | Evidencia |
|---|---|---|
| FastAPI por capas, Swagger, JWT, `/auth/google` | ✅ | `be-001` a `be-004` verificadas; `https://fightec-api.onrender.com/docs` responde 200 |
| PostgreSQL en Neon + Alembic | ✅ | `/health` → `postgres: ok` |
| RabbitMQ (CloudAMQP) + consumidor | ✅ | `/health` → `rabbitmq: ok` |
| MongoDB Atlas (`fight_details`) | ✅ | `/health` → `mongo: ok` (2026-12-06; el 2026-12-05 respondía `error`) |
| Despliegue en Render + deploy continuo | ✅ | Servicio arriba |
| Entrega: URL pública y usuario de prueba | ⚠️ | La URL y el script del usuario de prueba existen, pero la URL no está en el contrato ni en el README (lo cubre 2.2). No se hace colección de pruebas externa: Swagger la reemplaza |

### Android (Persona B del PDF): código de Persona 1 terminado, sin fusionar

Además del juego (menú, selección, pelea, victoria), ya existen la capa de red por capas (Retrofit y DataStore), el login con Google, los contadores y el envío del resultado, las pantallas de Ranking, Historial y Perfil, y la caché con peleas pendientes (Room). Está en PR encadenados, todavía sin fusionar (§8). **Falta:** que el login con Google funcione, las pruebas unitarias y las traducciones: los textos siguen escritos directo en los Composables y `strings.xml` solo tiene `app_name`.

### Google, Git, CI/CD e IA (Persona C del PDF)

| Entregable | Estado |
|---|---|
| Web Client ID y Android Client ID | ⚠️ El Web Client ID está en la app y el backend valida tokens (401, no 503). Falta revisar el Android Client ID (§8) |
| Login en la app (Credential Manager, `LoginScreen`, DataStore) | ⚠️ Código listo (`ops-001`); Google responde `[28444]` (§8) |
| Protección de `main` (PR + 1 aprobación + CI obligatorio) | ✅ |
| Quitar `.idea/` del repositorio | ❌ (13 archivos versionados) |
| CI: Android (`assembleDebug` + pruebas) y backend (`pytest`) | ✅ en `ci.yml` (el PDF pedía `android.yml`; un solo archivo con dos trabajos cumple igual) |
| Traducciones (necesarias para el +3 completo de CI/CD) | ❌ |
| `docs/PROMPTS.md` | ⚠️ Entradas de Persona A y Persona 1; faltan las de Persona 2 |

## 2. Qué falta además de lo que dice el PDF

| # | Qué falta | Por qué importa | Se cubre en |
|---|---|---|---|
| 1 | **Arranque en frío de Render** (plan gratis) | La primera petición tras 15 min sin uso tarda ~50 s | *Timeouts* de 60 s: 1.1 (paso 5). Estado de carga: 1.4 (paso 2). Despertar la API antes de probar: 2.5 (paso 1) |
| 2 | **El APK del CI no puede iniciar sesión con Google** | Se firma con un *keystore* aleatorio cuyo SHA-1 no está registrado | Resuelto con `ops-005`: todas las compilaciones `debug` y el CI firman con `app/fightec-debug.keystore`. Falta registrar su SHA-1 en Google Cloud |
| 3 | **Puntos abiertos del contrato** (§9), estado "Propuesta" y URL `<pendiente>` | Android implementa contra el contrato | 2.2 (paso 3), con las decisiones de la §5 |
| 4 | **Enviar el resultado una sola vez** | El bucle sigue corriendo después del ganador, y hoy solo la UI detecta el final | 1.3 (paso 2) y su prueba en 2.4 |
| 5 | **Manejo de `401` y cierre de sesión** | El JWT expira a los 7 días; el contrato pide volver al login | `AuthInterceptor`: 1.1 (paso 5). Regreso al login: 1.2 (paso 2). Botón "Cerrar sesión": 1.4 (paso 3) |
| 6 | **Selector de idioma dentro del juego** | Permite mostrar la traducción sin entrar a la configuración del teléfono | 2.3 (paso 4) |
| 7 | **Pruebas de Android** (solo existe `ExampleUnitTest`) | Dan contenido real al CI (CI/CD +3) | 2.4 |
| 8 | **Duplicados al reenviar peleas offline** (sin `clientFightId`) | Un reenvío cuya respuesta se perdió duplica la pelea | Fuera de alcance. Se documenta como limitación al cerrar el contrato, 2.2 (paso 3) |
| 9 | **Higiene del repositorio** | Orden y consistencia del proyecto | `CLAUDE.md`: 2.1 (paso 2). Dependencias a `libs.versions.toml`: 1.1 (paso 2). Enlaces en el README raíz: 2.2 (paso 4) |
| 10 | **Release `v1.0.0`** | APK descargable de respaldo (sin login de Google, ver punto 2) | 2.5 (paso 3) |

## 3. Reparto

**Criterio:** Persona 1 se queda con todo lo que vale 15 puntos y con lo que toca la arquitectura de la app, y trabaja primero, sin esperar a nadie. Persona 2 empieza **cuando todo lo de Persona 1 esté fusionado en `main`**. Así no hay conflictos entre ramas y Persona 2 trabaja sobre la app completa.

### Persona 1 — Arquitectura Android, login, pantallas y Room

| # | Spec | Etiqueta | Qué | Rúbrica | Estimado |
|---|---|---|---|---|---|
| 1.1 | `and-001-network` | `NET` | Dependencias, capas, Retrofit, DataStore, repositorios | Arquitectura (15) | 3 h |
| 1.2 | `ops-001-google-sign-in` | `GSI` | Credential Manager, `AuthViewModel`, `LoginScreen` | 3rd Party (15) | 2–3 h |
| 1.3 | `and-002-fight-stats` | `COUNT` | Contadores y envío del resultado | Problema real (15) | 1 h |
| 1.4 | `and-003-screens` | `SCREENS` | Ranking, Historial y Perfil con carga, error y reintento | Problema real (15) | 3 h |
| 1.5 | `and-004-room` | `ROOM` | Caché y peleas pendientes | Room (+3) | 2–3 h |

### Persona 2 — Git, entregables, traducciones y pruebas

| # | Spec | Etiqueta | Qué | Rúbrica | Estimado |
|---|---|---|---|---|---|
| 2.1 | `ops-002-git-rules` | `GIT` | Quitar `.idea/`, `.gitignore`, higiene de docs | Git (15) | 0.5 h |
| 2.2 | `be-008-handoff` | `HANDOFF` | README, documentos y contrato v1.0.2 | API Cloud (15) | 1 h |
| 2.3 | `and-005-i18n` | `I18N` | Todos los textos a `strings.xml` (es) y `values-en`, y selector de idioma en el juego | CI/CD y traducciones (+3) | 3 h |
| 2.4 | `and-002-fight-stats` | `COUNT` | Pruebas unitarias de los contadores | CI/CD (+3) | 1 h |
| 2.5 | — | — | QA en dispositivo y tag `v1.0.0` | — | 1.5 h |

Los dos: entradas en `docs/PROMPTS.md` al terminar cada tarea (Vibecoding +3), y revisión de los PR del otro.

## 4. Pasos concretos

### Persona 1

**1.1 Capa de red — `and-001`**
1. Spec corta (§7).
2. Agregar a `libs.versions.toml`: Retrofit + convertidor (Gson; es lo que menos configuración necesita), OkHttp + logging-interceptor, DataStore Preferences, Room + KSP, `androidx.credentials`, `credentials-play-services-auth` y `googleid`. **Verificar las versiones vigentes y que KSP funcione con AGP 9.3.3** antes de fijarlas. Mover ahí también navigation y lifecycle-viewmodel.
3. `AndroidManifest.xml`: `<uses-permission android:name="android.permission.INTERNET"/>`.
4. `buildFeatures { buildConfig = true }` con `BASE_URL = "https://fightec-api.onrender.com/"` (termina en `/`) y `WEB_CLIENT_ID`. Ninguno es secreto.
5. Paquetes:
   - `services/`: `ApiService` (los 7 endpoints del contrato), `RetrofitClient` (*timeouts* de 60 s; logging solo en debug), `AuthInterceptor` (agrega `Bearer`; ante `401` borra el token), `TokenStore` (DataStore).
   - `entities/dto/`: DTO con los nombres camelCase del contrato.
   - `repositories/`: `AuthRepository`, `FightRepository`, `RankingRepository`, `UserRepository`. Devuelven `Result` o un `UiState` sellado (`Loading`, `Success`, `Error`).
   - Borrar las clases vacías `ApiService` y `FighterRepository` actuales.
6. Sin framework de inyección: un `AppContainer` en una clase `Application` que crea los repositorios, y *factories* para los ViewModels.

**1.2 Google Sign-In — `ops-001`**
1. `AuthViewModel` + `LoginScreen`: `GetGoogleIdOption` con `serverClientId = WEB_CLIENT_ID` → `idToken` → `POST /auth/google` → guardar el JWT en DataStore.
2. `AppNavigation`: el destino inicial es `login` si no hay token y `menu` si lo hay. Un `401` regresa a `login`.
3. Probar en un dispositivo físico con una cuenta de Google, con un APK compilado en tu máquina (SHA-1 registrado). Confirmar que el usuario aparece en el ranking después de su primera pelea.
4. Para avanzar sin depender del login: un `DEBUG_TOKEN` opcional, leído de `local.properties` (nunca se sube), generado con `backend/scripts/create_test_user.py`.

**1.3 Contadores y envío — `and-002`**
1. En `FightViewModel`: contar `punches`, `kicks`, `specials` y `blocks` del jugador (**ataques lanzados**; un bloqueo cuenta cuando el jugador bloquea un golpe), medir `durationSec` y tomar `hpLeft` al terminar.
2. Al haber ganador: llamar **una sola vez** a `FightRepository.submit(...)`, protegido con una bandera, aunque el bucle siga corriendo para la pose de victoria. El envío corre en el `applicationScope` y no en `viewModelScope`: al pasar a la victoria, la pelea sale de la pila y su ViewModel se destruye. El ViewModel lee `playerCharId`, `enemyCharId` y `arenaId` de los argumentos de navegación.
3. `VictoryScreen`: mostrar "Guardando…", "Resultado guardado" o "No se pudo guardar" (con Room, también "Guardado sin conexión").
4. El ViewModel recibe el repositorio por constructor, para que Persona 2 pueda probarlo con uno falso (2.4).

**1.4 Pantallas — `and-003`**
1. `RankingViewModel`, `HistoryViewModel` y `ProfileViewModel` (este último con `/users/me` + `/users/me/stats`).
2. Pantallas con estados de carga, error con "Reintentar" y vacío. Los textos pueden ir escritos directo: Persona 2 los traduce al final (2.3).
3. Botones en `MenuScreen`: Ranking, Historial y Perfil. Perfil incluye "Cerrar sesión".
4. Ranking: refrescar al entrar y con un botón (consistencia eventual de ~1 s, contrato §5.4). Es el "ranking en vivo" de la demo.

**1.5 Room — `and-004` (recortable)**
1. Entidades y DAO: `RankingEntity`, `FightEntity` y `PendingFightEntity`.
2. Los repositorios muestran primero la caché y luego actualizan desde la red. Sin red, muestran la caché y un aviso.
3. Si `POST /fights` falla por red, la pelea se guarda en `PendingFightEntity`. Se reenvían al abrir la app y al volver al menú (sin WorkManager, para no agregar más dependencias).
4. **Si el tiempo no alcanza**, recortar en este orden: reenvío automático → botón manual de "Reenviar"; caché del historial → solo caché del ranking.

### Persona 2 (cuando todo lo de Persona 1 esté en `main`)

**2.1 Git — `ops-002`**
1. `git rm -r --cached .idea` y agregar `/.idea/` al `.gitignore`.
2. Crear `CLAUDE.md` con las reglas de `FighTec_SpecDriven.md` §5, o quitar esa mención.

**2.2 Entrega del backend — `be-008`**
1. README raíz: qué es FighTec, arquitectura en breve, enlaces (API, Swagger, `/health`, APK de Releases, contrato y specs), cómo correr la app y el backend, y cómo obtener un usuario de prueba. **Sin tokens.**
2. Quitar de `be-007` y de `backend/README.md` las menciones a una colección de pruebas externa: para probar protegidos se usa Swagger.
3. Contrato v1.0.2: URL de producción, estado *Aprobado* y cierre de los puntos de §9 con las decisiones de la §5 de este plan.

**2.3 Traducciones y selector de idioma — `and-005`**
1. Pasar a `res/values/strings.xml` **todos** los textos de las pantallas, las de siempre y las nuevas de Persona 1 ("JUGAR", "ELIGE TU LUCHADOR", "¡VICTORIA!", "Ganó: %1$s", "Reintentar", "Cerrar sesión"…), y usarlos con `stringResource`.
2. Crear `res/values-en/strings.xml` con las traducciones.
3. Agregar `contentDescription` traducibles a los botones de emoji (◀ ▶ 🛡 ⬆ 👊 🦶 ⭐).
4. Selector de idioma (API de idiomas por app de AndroidX):
   - Agregar la dependencia `androidx.appcompat:appcompat` (versión vigente).
   - `MainActivity`: cambiar `ComponentActivity` por `AppCompatActivity`. En Android 12 o menor el cambio de idioma solo funciona con `AppCompatActivity`.
   - `themes.xml`: el tema debe heredar de `Theme.AppCompat` (por ejemplo `Theme.AppCompat.DayNight.NoActionBar`). Con el tema actual (`android:Theme.Material…`), `AppCompatActivity` se cierra al iniciar.
   - `AndroidManifest.xml`: el servicio `androidx.appcompat.app.AppLocalesMetadataHolderService` con `autoStoreLocales = true`, para que el idioma se guarde en Android 12 o menor. Agregar también `android:localeConfig="@xml/locales_config"`, con `es` y `en` en `res/xml/locales_config.xml`, para que el idioma aparezca en la configuración del sistema en Android 13 o mayor.
   - En `MenuScreen`: un botón ES/EN que llama a `AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("en"))` (o `"es"`). La actividad se recrea y la pantalla cambia de idioma.
5. Probar: cambiar el idioma en el menú, cerrar la app y abrirla de nuevo (el idioma se mantiene). Probarlo en un emulador con Android 12 o menor y en otro con Android 13 o mayor.

**2.4 Pruebas de los contadores**
1. En `app/src/test/`, 3–4 pruebas de `FightViewModel` con un `FightSubmitter` falso (basta una lambda):
   - lanzar un golpe incrementa `punches`;
   - el especial solo cuenta cuando la energía está llena;
   - un golpe recibido mientras se bloquea incrementa `blocks`;
   - el resultado se envía **una sola vez** aunque el bucle siga corriendo.
2. Borrar `ExampleUnitTest` y confirmar que el CI las corre (`testDebugUnitTest`).

**2.5 Cierre**
1. Antes de empezar, abrir `https://fightec-api.onrender.com/health` hasta que responda, para despertar la API (arranque en frío de ~50 s).
2. QA en dispositivo con esta lista: login con Google → elegir personaje → pelear → resultado guardado → ranking actualizado → historial → perfil y estadísticas → cambio de idioma → modo avión (historial en caché) → Swagger y `/health` en el navegador. Reportar fallos como *issues* para Persona 1.
3. Tag `v1.0.0`, después de la última fusión.

## 5. Decisiones del equipo

| Tema | Decisión |
|---|---|
| `punches/kicks/specials` | Ataques **lanzados** (propuesta del contrato) |
| `blocks` | Golpes recibidos mientras el jugador bloquea |
| `GET /users/me/stats` | Aprobado; lo usa Perfil |
| `/ranking` | Público, sin token |
| `clientFightId` | Fuera de alcance; posible duplicado al reenviar offline (limitación documentada) |
| Serialización | Gson |
| Inyección de dependencias | Manual (`AppContainer`), sin Hilt |
| Login en el APK del CI | Fuera de alcance; la demo se hace con el APK de Persona 1 |
| Idiomas | Español (por defecto) e inglés, con selector en el menú |

## 6. Orden de trabajo

```
Persona 1:  1.1 Red ─▶ 1.2 Login ─▶ 1.3 Contadores ─▶ 1.4 Pantallas ─▶ 1.5 Room
                                                                          │
                                                       todo fusionado en main
                                                                          ▼
Persona 2:                    2.1 Git ─▶ 2.2 README y contrato ─▶ 2.3 Traducciones ─▶ 2.4 Pruebas ─▶ 2.5 QA y tag
```

- **Persona 1 no depende de Persona 2**, salvo para aprobar sus PR (nadie aprueba los propios). Si Persona 2 no está disponible, pide la aprobación a otro integrante.
- **Un PR por spec**, cada rama desde `main` actualizado. **Excepción:** `ops-002` y `ops-005` (llave de firma compartida) van en el PR de `be-008` (rama `docs/backend-handoff`), porque son solo configuración y documentos. Así Persona 2 abre 3 PRs en lugar de 4.
- **Cambio (2026-12-06):** el PR #17 se fusionó antes de implementar `be-008` y `ops-002`, y eso fue el PR #18. Para cerrar, `and-005` y las pruebas de `and-002` (2.3 y 2.4) van juntas en un último PR, en la rama `feature/android-i18n`.
- **Specs ligeras:** por el tiempo, cada spec ocupa una página (objetivo, requisitos con etiqueta, criterios de aceptación). Se aprueba con un comentario en el PR y no en un PR aparte.
- **Los fallos que encuentre Persona 2 en QA** los corrige Persona 1.

## 7. Recortes si el tiempo no alcanza

En este orden, de lo primero que se sacrifica a lo último:
1. Reenvío automático de peleas pendientes → botón manual (1.5).
2. Caché del historial (se mantiene la del ranking) (1.5).
3. Estadísticas en Perfil (se deja solo `/users/me`).
4. Pruebas unitarias de los contadores (2.4).
5. Tag y release `v1.0.0`.

**No se recortan:** capa de red por capas, Google Sign-In, envío del resultado, Ranking e Historial, traducciones con selector de idioma, y entradas en `PROMPTS.md`.

## 8. Cierre de Persona 1 (2026-12-05)

Las cinco specs de Persona 1 están **Implementadas**. Ninguna pasa todavía a *Verificada*: faltan las fusiones y los criterios que dependen del login con Google. No se aplicó ningún recorte de la §7.

### 8.1 Entregas y orden de fusión

| Orden | Spec | PR | Rama | Sale de |
|---|---|---|---|---|
| 1 | `and-001-network` | #10 | `feature/android-network` | `main` |
| 2 | `ops-001-google-sign-in` | #11 | `feature/google-login` | la de #10 |
| 3 | `and-002-fight-stats` | #12 | `feature/fight-stats` | la de #11 |
| 4 | `and-003-screens` | #13 | `feature/android-screens` | la de #12 |
| 5 | `and-004-room` y este cierre | #14 | `feature/android-room` | la de #13 |

Los PR están encadenados porque cada uno necesita el anterior. Para fusionarlos:
1. Fusionar solo el PR cuya base sea `main`, con **Create a merge commit**. Al borrarse su rama, GitHub cambia solo la base del siguiente a `main`.
2. Cambiar la base no dispara el CI: **cerrar y volver a abrir** ese PR para que corran "Android build" y "Backend tests".
3. Aprobar **después** del cambio de base, porque la aprobación anterior se descarta.
4. Repetir con el siguiente.

### 8.2 Qué falta de lo de Persona 1

| Pendiente | Criterios | Qué hace falta |
|---|---|---|
| Aprobar y fusionar los cinco PR | — | Revisión de Persona 2 u otro integrante (§8.1) |
| El login con Google responde `[28444]` | `ops-001` CA-1, CA-2 (con sesión) y CA-3 (cancelar y modo avión) | En Google Cloud, en el mismo proyecto que el Web Client ID: un Android Client ID con el paquete `com.example.fightec` y el SHA-1 de la llave compartida (`ops-005` §9), y revisar la pantalla de consentimiento (usuarios de prueba o publicada) |
| Recorrido contra Render con una sesión real | `and-001` CA-3, `and-002` CA-6, `and-003` CA-7, `and-004` CA-1 a CA-6 | Depende del login |
| Cambio de cuenta con dos cuentas de Google | `and-004` nota 9 | Depende del login |
| Teléfono físico | `ops-001` CA-1; el resto solo se probó en emulador | Depende del login |
| Revisar las entradas de IA | `PROMPTS.md`, P1-001 a P1-006 | Persona 1 marca su revisión y valida las decisiones propias de la IA |

En el emulador no se probaron el ranking vacío ni el mensaje de error del servidor (`and-003`).

### 8.3 Limitaciones conocidas

- Si se pierde la respuesta de un envío que sí llegó, el reenvío duplica la pelea (sin `clientFightId`).
- Una pelea enviada después queda con la fecha del envío.
- Perfil no tiene caché, y sin conexión el ranking no marca la fila propia.
- Cerrar sesión con pendientes y la API dormida puede tardar hasta ~60 s.
- El APK del CI no puede iniciar sesión con Google (§2, punto 2).

### 8.4 Para Persona 2

Empieza cuando los cinco PR estén en `main` (§3).

- **Pruebas (2.4):** `FightViewModel(savedStateHandle, submitter, random, clockMillis)` recibe un `FightSubmitter`, y `tick()` es `internal`. Los casos están en `and-002` §7.
- **Traducciones (2.3):** hay textos en `ui/` (incluida `ui/components/`) y en `entities/GameCatalog.kt`. Los más nuevos son los avisos sin conexión, "Pendiente" y los mensajes de envío de la victoria.
- **Git y entrega (2.1, 2.2):** `.idea/` sigue versionada, no existe `CLAUDE.md`, y el README raíz no enlaza la API ni Swagger.
- **QA (2.5):** sin el login resuelto no se puede completar la lista; confirmar antes con Persona 1.
