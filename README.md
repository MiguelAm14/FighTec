# FighTec

[![CI](https://github.com/MiguelAm14/FighTec/actions/workflows/ci.yml/badge.svg)](https://github.com/MiguelAm14/FighTec/actions/workflows/ci.yml)

Juego de peleas arcade para Android, hecho como proyecto final de la materia de Android. Eliges un luchador, peleas contra la CPU y tu resultado cuenta en un ranking compartido.

**Qué incluye**
- Inicio de sesión con Google.
- Pelea contra la CPU, con varios luchadores y arenas.
- Ranking global, historial de peleas y perfil con estadísticas.
- Caché sin conexión: el ranking y el historial se ven sin red, y las peleas jugadas sin conexión se guardan y se envían después.
- Español e inglés, con un selector ES / EN en el menú.
- Efectos de sonido y música chiptune original: una pista por escenario y un tema de menú, generados con código en `tools/sound/`.
- Pantalla de ajustes con el volumen de la música y de los efectos, y un botón para silenciar la música en el menú y en la pelea.

## Arquitectura

```
App Android (Kotlin + Compose)        API REST (FastAPI)            Datos
UI ─▶ ViewModel ─▶ Repository ─▶ Service ──HTTPS──▶ /auth /fights /ranking
                  └─ Room (caché y peleas pendientes)      │
                                                           └─▶ RabbitMQ ─▶ consumidor ─▶ PostgreSQL (usuarios, peleas)
                                                                                      └─▶ MongoDB (estadísticas)
```

La app va por capas (UI → ViewModel → Repository → Service). `POST /fights` publica cada pelea en RabbitMQ; un consumidor, dentro del mismo servicio, la guarda en PostgreSQL (usuarios, peleas y ranking) y actualiza las estadísticas en MongoDB.

## Enlaces

| | |
|---|---|
| **API en producción** | <https://fightec-api.onrender.com> |
| **Swagger** (probar los endpoints) | <https://fightec-api.onrender.com/docs> |
| **Estado de la API** | <https://fightec-api.onrender.com/health> |
| **Descargar el APK** | [Releases](https://github.com/MiguelAm14/FighTec/releases) |
| **Contrato de la API** | [`docs/API_CONTRACT.md`](docs/API_CONTRACT.md) |
| **Specs** | [`docs/specs/`](docs/specs/README.md) |

> La API corre en el plan gratuito de Render: si lleva un rato sin uso, **la primera petición puede tardar unos 50 s** en responder.

## Cómo correrlo

- **App:** abre el proyecto en Android Studio y ejecuta `app`, o compila con `./gradlew assembleDebug`. Las compilaciones de *debug* se firman con la llave del proyecto (`app/fightec-debug.keystore`), así que todas tienen el mismo SHA-1 (ver [`ops-005`](docs/specs/ops-005-shared-debug-key.md)). Pruebas: `./gradlew testDebugUnitTest`.
- **Backend:** sigue los pasos de [`backend/README.md`](backend/README.md) (entorno virtual, configuración, migraciones y servidor).

## Usuario de prueba

Para probar sin iniciar sesión con Google se crea un usuario con un script y se usa su token. **El token es una credencial: no lo subas al repositorio.**

1. Crea el usuario y el token con `backend/scripts/create_test_user.py` ([`backend/README.md`](backend/README.md) §6; para la API en producción, §8.5).
2. **En Swagger:** pulsa *Authorize* y pega el token, sin escribir `Bearer`.
3. **En la app:** agrega `fightec.debugToken=<token>` a `local.properties` (el archivo no se sube) y vuelve a compilar. La app entra con ese usuario hasta que cierres sesión.

## Cómo contribuir

Lee [`docs/FighTec_SpecDriven.md`](docs/FighTec_SpecDriven.md) y [`CLAUDE.md`](CLAUDE.md). En resumen: una rama por cambio, PR a `main` con una aprobación y el CI en verde, y commits en inglés con *Conventional Commits*.
