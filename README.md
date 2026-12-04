# FighTec

[![CI](https://github.com/MiguelAm14/FighTec/actions/workflows/ci.yml/badge.svg)](https://github.com/MiguelAm14/FighTec/actions/workflows/ci.yml)

Juego de peleas arcade para Android, hecho como proyecto final de la materia de Android. Incluye un backend en FastAPI para el ranking, el historial y las estadísticas.

## Estructura

| Carpeta | Contenido |
|---|---|
| `app/` | App Android (Kotlin + Jetpack Compose) |
| `backend/` | API REST (FastAPI) — ver [`backend/README.md`](backend/README.md) |
| `docs/` | Contrato de la API, specs y metodología |

## Cómo correrlo

- **App:** abre el proyecto en Android Studio y ejecuta `app`, o compila con `./gradlew assembleDebug`.
- **Backend:** sigue los pasos de [`backend/README.md`](backend/README.md).

## Cómo contribuir

Lee [`docs/FighTec_SpecDriven.md`](docs/FighTec_SpecDriven.md). En resumen: una rama por cambio, PR a `main` con una aprobación y el CI en verde, y commits en inglés con *Conventional Commits*.
