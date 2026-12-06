# be-008 · Entrega del backend: Postman y contrato final

| Campo | Valor |
|---|---|
| **Estado** | Borrador |
| **Etiqueta** | `HANDOFF` |
| **Responsable** | Persona 2 |
| **Revisor** | Persona 1 |
| **Rama** | `docs/backend-handoff` |
| **Rúbrica** | API Cloud & Swagger (15): entrega con URL pública, usuario de prueba y colección de Postman |
| **Relacionado** | `FighTec.pdf` (Persona A, punto 9) · `API_CONTRACT.md` (todo) · `backend/README.md` §6 y §8 · `docs/PLAN.md` 2.2 y §5 |

## 1. Contexto
El PDF pide que el backend se entregue con tres cosas: la URL pública, un usuario de prueba y una colección de Postman. La URL y el script del usuario de prueba existen, pero no hay colección. Además, el contrato sigue como "Propuesta", con la URL de producción `<pendiente>` y cuatro puntos abiertos (§9). Las decisiones de esos puntos ya están en `docs/PLAN.md` §5.

## 2. Alcance
**Incluye**
- Colección y entorno de Postman con todos los endpoints.
- Contrato v1.0.2: URL de producción, estado aprobado, puntos abiertos cerrados y notas para Android al día.
- Enlaces en el README raíz.

**No incluye**
- Cambios en el código del backend ni en el comportamiento de la API.
- Publicar tokens o credenciales.

## 3. Requisitos

| ID | Requisito |
|---|---|
| `HANDOFF-01` | `docs/postman/FighTec.postman_collection.json` tiene una petición por endpoint: `GET /health`, `POST /auth/google`, `GET /users/me`, `GET /users/me/stats`, `POST /fights`, `GET /fights/me`, `GET /ranking`. Cada una usa `{{baseUrl}}`, y las protegidas usan *Bearer Token* con `{{token}}`. |
| `HANDOFF-02` | `POST /fights` trae el cuerpo de ejemplo del contrato §5.4, y `GET /fights/me` y `GET /ranking` traen `limit` (y `offset`) como parámetros. |
| `HANDOFF-03` | `docs/postman/FighTec.postman_environment.json` define `baseUrl = https://fightec-api.onrender.com` y `token` **vacío**. Ningún archivo del repositorio contiene un token real. |
| `HANDOFF-04` | `docs/postman/README.md` explica cómo importar la colección y el entorno, y cómo obtener un token: con `backend/scripts/create_test_user.py` (`backend/README.md` §6 y §8.5) o pidiéndolo en privado a quien tenga acceso a la base de datos. |
| `HANDOFF-05` | `API_CONTRACT.md`: estado "Aprobado (v1.0.2)" y base URL de producción `https://fightec-api.onrender.com`. |
| `HANDOFF-06` | `API_CONTRACT.md` §9 cierra cada punto con su decisión: (1) los contadores son ataques **lanzados**; (2) `GET /users/me/stats` aprobado, lo usa Perfil; (3) `/ranking` es público; (4) `clientFightId` queda fuera de alcance, con la limitación: un reenvío offline cuya respuesta se perdió puede duplicar la pelea. |
| `HANDOFF-07` | `API_CONTRACT.md` §8: la nota del usuario de prueba dice que el script ya existe (`backend/scripts/create_test_user.py`), y se agrega que la API puede tardar ~50 s en responder la primera petición (plan gratis de Render). |
| `HANDOFF-08` | `API_CONTRACT.md` suma la fila v1.0.2 en el historial de cambios. |
| `HANDOFF-09` | El README raíz enlaza: la API (`https://fightec-api.onrender.com`), Swagger (`/docs`), la colección de Postman y la página de *Releases* para descargar el APK. |

## 4. Diseño

**Archivos**
```
docs/postman/FighTec.postman_collection.json    # nuevo
docs/postman/FighTec.postman_environment.json   # nuevo
docs/postman/README.md                          # nuevo
docs/API_CONTRACT.md                            # mod: encabezado, §8, §9, historial
README.md                                       # mod: enlaces
```

**Cómo armar la colección**
1. En Postman: *Import* → `https://fightec-api.onrender.com/openapi.json`. Si la importación falla, crear las 7 peticiones a mano.
2. Reemplazar la URL base por `{{baseUrl}}` y, en las protegidas, poner *Auth → Bearer Token → `{{token}}`*.
3. Crear el entorno "FighTec producción" con `baseUrl` y `token`.
4. Probar cada petición con un token real; **antes de exportar, vaciar `token`** en el entorno.
5. Exportar con el formato Collection v2.1.

## 5. Criterios de aceptación
- **CA-1** (`HANDOFF-01` a `HANDOFF-03`): **Dado** Postman sin nada, **cuando** se importan los dos archivos, se elige el entorno y se pega un token válido en `token`, **entonces** las 7 peticiones responden según el contrato (`POST /auth/google` con un `idToken` falso responde `401`, como se espera).
- **CA-2** (`HANDOFF-03`): **Dado** el PR, **cuando** se buscan `eyJ` y `Bearer ey` en `docs/postman/`, **entonces** no hay resultados.
- **CA-3** (`HANDOFF-05` a `HANDOFF-08`): **Dado** el contrato, **entonces** no quedan `<pendiente>` ni "Propuesta", §9 no tiene puntos abiertos, y el historial tiene la fila v1.0.2.
- **CA-4** (`HANDOFF-09`): **Dado** el README raíz en GitHub, **cuando** se hace clic en cada enlace nuevo, **entonces** todos abren.

## 6. Seguridad y no funcionales
- **Nunca se sube un token**, aunque sea del usuario de prueba: es una credencial válida por 7 días.
- No se suben las cadenas de conexión de Neon, Atlas ni CloudAMQP, ni el *deploy hook* de Render.

## 7. Plan de pruebas

| Prueba | Tipo | Criterio |
|---|---|---|
| Importar en un Postman limpio y ejecutar las 7 peticiones | manual | CA-1 |
| Búsqueda de tokens en `docs/postman/` | revisión | CA-2 |
| Revisión del contrato en el PR | revisión | CA-3 |
| Clic en los enlaces del README | manual | CA-4 |

## 8. Tareas
- [ ] Spec aprobada
- [ ] Colección, entorno y su README (`HANDOFF-01` a `HANDOFF-04`)
- [ ] Contrato v1.0.2 (`HANDOFF-05` a `HANDOFF-08`)
- [ ] README raíz (`HANDOFF-09`)
- [ ] Entrada en `docs/PROMPTS.md`
- [ ] Estado de la spec actualizado y fila del índice en `docs/specs/README.md`

## 9. Notas de implementación
*Se llena al terminar.*

## 10. Historial de revisiones

| Versión | Fecha | Autor | Cambio |
|---|---|---|---|
| v0.1 | 2026-12-05 | Persona 2 y Persona 1 (con Claude Code) | Borrador inicial. |
