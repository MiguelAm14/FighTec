# FighTec · Reglas de trabajo con IA

Este archivo resume las reglas del equipo para quien trabaje con un asistente de IA en este repositorio. El detalle está en [`docs/FighTec_SpecDriven.md`](docs/FighTec_SpecDriven.md) (§5).

## Proyecto
Juego de peleas arcade para Android (Kotlin + Jetpack Compose) con una API en FastAPI. La carpeta `app/` es la app, `backend/` es la API y `docs/` guarda el contrato, las specs y la metodología.

## Reglas

1. **Discute antes de tocar código.** Si algo es ambiguo, pregunta. No inventes requisitos.
2. **Primero la spec, luego el código.** Cada funcionalidad tiene su spec en `docs/specs/` (índice en [`docs/specs/README.md`](docs/specs/README.md)). No se escribe código hasta que la spec esté aprobada. Si el código cambia lo que dice la spec, se actualiza la spec en el mismo PR.
3. **El contrato manda.** [`docs/API_CONTRACT.md`](docs/API_CONTRACT.md) es la spec de más alto nivel. Las specs lo detallan y nunca lo contradicen.
4. **Una rama por funcionalidad**, creada desde `main` actualizado. `main` está protegida: todo entra por PR, con una aprobación y el CI en verde.
5. **Commits pequeños, en inglés, con *Conventional Commits* y la etiqueta del requisito**, por ejemplo `feat(auth): verify Google idToken [AUTH-02]`. Mejor muchos commits chicos que uno grande.
6. **Avisa de los cambios incompatibles con el contrato** antes de implementarlos: se hacen primero en el contrato, en su propio PR.
7. **Nunca pegues secretos** (tokens, cadenas de conexión, contraseñas, `.env`) en un prompt, un commit ni un documento.
8. **Los documentos van en español**; el código, los nombres y los mensajes de commit, en inglés.
9. **Revisa todo lo que genera la IA.** Lo que se corrige a mano se anota en [`docs/PROMPTS.md`](docs/PROMPTS.md).

## Comandos útiles
```bash
./gradlew testDebugUnitTest assembleDebug     # app: pruebas y APK de debug
cd backend && pytest                          # backend: pruebas
```

## Si usas otra herramienta
Copia estas reglas a `.cursorrules` (Cursor) o a `.github/copilot-instructions.md` (Copilot).
