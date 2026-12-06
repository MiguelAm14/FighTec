# be-008 · Entrega del backend: documentación y README

| Campo | Valor |
|---|---|
| **Estado** | Implementada (v0.3) |
| **Etiqueta** | `HANDOFF` |
| **Responsable** | Persona 2 |
| **Revisor** | Persona 1 |
| **Rama** | `docs/backend-handoff` (PR #17, solo specs y llave) y `docs/handoff-implementation` (implementación; también lleva `ops-002`) |
| **Rúbrica** | API Cloud & Swagger (15): la entrega documenta la URL pública, Swagger y el usuario de prueba |
| **Relacionado** | `FighTec.pdf` (Persona A, punto 9) · `API_CONTRACT.md` (todo) · `backend/README.md` §6 y §8 · `docs/PLAN.md` 2.2 y §5 |

## 1. Contexto
El PDF pide que el backend se entregue con tres cosas: la URL pública, un usuario de prueba y una colección de Postman. **El equipo decidió no hacer la colección:** Swagger (`/docs`) ya permite probar cada endpoint con el botón *Authorize*, y el tiempo se usa mejor en dejar la documentación al día. En su lugar se actualizan los documentos y el README raíz.

Hoy el README raíz es mínimo: no menciona la API, Swagger ni el APK. El contrato sigue como "Propuesta", con la URL de producción `<pendiente>` y cuatro puntos abiertos (§9), y varios documentos todavía hablan de la colección de Postman. Las decisiones de los puntos abiertos ya están en `docs/PLAN.md` §5.

## 2. Alcance
**Incluye**
- README raíz al día: qué es FighTec, enlaces, cómo correr la app y el backend, y cómo obtener un usuario de prueba.
- Contrato v1.0.2: URL de producción, estado aprobado, puntos abiertos cerrados y notas para Android al día.
- Quitar de los documentos las menciones a la colección de Postman.

**No incluye**
- La colección de Postman (decisión del equipo, §1).
- Cambios en el código del backend ni en el comportamiento de la API.
- Publicar tokens o credenciales.

## 3. Requisitos

| ID | Requisito |
|---|---|
| `HANDOFF-01` | `README.md` explica qué es FighTec y qué incluye: login con Google, pelea contra la CPU, ranking, historial, perfil con estadísticas y caché sin conexión. Resume la arquitectura: app por capas, API en FastAPI, PostgreSQL, MongoDB y RabbitMQ. |
| `HANDOFF-02` | `README.md` enlaza: la API (`https://fightec-api.onrender.com`), Swagger (`/docs`), `/health`, la página de *Releases* para descargar el APK, el contrato y las specs. Avisa que la primera petición puede tardar ~50 s (plan gratis de Render). |
| `HANDOFF-03` | `README.md` explica cómo correr la app (Android Studio o `./gradlew assembleDebug`) y el backend (enlace a `backend/README.md`), y cómo obtener un usuario de prueba: con `backend/scripts/create_test_user.py` (`backend/README.md` §6 y §8.5), y para la app, con `fightec.debugToken` en `local.properties`. |
| `HANDOFF-04` | `docs/specs/be-007-deploy.md` y `backend/README.md` §6 ya no mencionan la colección de Postman; para probar protegidos, usan Swagger. |
| `HANDOFF-05` | `API_CONTRACT.md`: estado "Aprobado (v1.0.2)" y base URL de producción `https://fightec-api.onrender.com`. |
| `HANDOFF-06` | `API_CONTRACT.md` §9 cierra cada punto con su decisión: (1) los contadores son ataques **lanzados**; (2) `GET /users/me/stats` aprobado, lo usa Perfil; (3) `/ranking` es público; (4) `clientFightId` queda fuera de alcance, con la limitación: un reenvío offline cuya respuesta se perdió puede duplicar la pelea. |
| `HANDOFF-07` | `API_CONTRACT.md` §8: la nota del usuario de prueba dice que el script ya existe (`backend/scripts/create_test_user.py`), y se agrega que la API puede tardar ~50 s en responder la primera petición (plan gratis de Render). |
| `HANDOFF-08` | `API_CONTRACT.md` suma la fila v1.0.2 en el historial de cambios. |

## 4. Diseño

**Archivos**
```
README.md                           # mod: descripción, enlaces, cómo correr, usuario de prueba
docs/API_CONTRACT.md                # mod: encabezado, §8, §9, historial
docs/specs/be-007-deploy.md         # mod: quitar la mención a Postman
backend/README.md                   # mod: §6 sin Postman
```

**Estructura sugerida del README raíz**
1. Qué es FighTec (2 o 3 frases) y qué incluye.
2. Arquitectura en breve (una lista corta o un diagrama de texto).
3. Enlaces: API, Swagger, `/health`, *Releases*, contrato y specs.
4. Cómo correr la app y el backend.
5. Usuario de prueba (sin pegar tokens).
6. Cómo contribuir (lo que ya dice hoy).

**Decisión:** el README no repite lo que ya está en `backend/README.md`: resume y enlaza.

## 5. Criterios de aceptación
- **CA-1** (`HANDOFF-01` a `HANDOFF-03`): **Dado** el README raíz en GitHub, **cuando** lo lee alguien que no conoce el proyecto, **entonces** entiende qué es FighTec, sabe dónde está la API y Swagger, y sabe cómo correr la app y obtener un usuario de prueba.
- **CA-2** (`HANDOFF-02`): **Dado** el README raíz, **cuando** se hace clic en cada enlace nuevo, **entonces** todos abren.
- **CA-3** (`HANDOFF-04`): **Dado** el PR, **cuando** se busca "postman" (sin distinguir mayúsculas) en `README.md`, `backend/` y `docs/`, **entonces** solo aparece en `docs/PROMPTS.md` (registro histórico) y en esta spec.
- **CA-4** (`HANDOFF-05` a `HANDOFF-08`): **Dado** el contrato, **entonces** no quedan `<pendiente>` ni "Propuesta", §9 no tiene puntos abiertos, y el historial tiene la fila v1.0.2.
- **CA-5**: **Dado** el PR, **cuando** se buscan `eyJ`, `Bearer ey`, `postgresql://`, `mongodb+srv://` y `amqps://` en los archivos cambiados, **entonces** no hay resultados.

## 6. Seguridad y no funcionales
- **Nunca se sube un token**, aunque sea del usuario de prueba: es una credencial válida por 7 días.
- No se suben las cadenas de conexión de Neon, Atlas ni CloudAMQP, ni el *deploy hook* de Render.

## 7. Plan de pruebas

| Prueba | Tipo | Criterio |
|---|---|---|
| Leer el README en GitHub | revisión | CA-1 |
| Clic en los enlaces del README | manual | CA-2 |
| Búsqueda de "postman" | revisión | CA-3 |
| Revisión del contrato en el PR | revisión | CA-4 |
| Búsqueda de tokens y cadenas de conexión | revisión | CA-5 |

## 8. Tareas
- [x] Spec aprobada (PR #17)
- [x] README raíz (`HANDOFF-01` a `HANDOFF-03`)
- [x] Documentos sin Postman (`HANDOFF-04`)
- [x] Contrato v1.0.2 (`HANDOFF-05` a `HANDOFF-08`)
- [x] Entrada en `docs/PROMPTS.md`
- [x] Estado de la spec actualizado y fila del índice en `docs/specs/README.md`

## 9. Notas de implementación
1. **Postman también estaba en `backend/scripts/create_test_user.py`**, en el mensaje que imprime el script, y en `be-003` (`AUTH-08`) y `docs/PLAN.md`. Se cambiaron los textos; la lógica del script no se tocó.
2. **El README anunció el selector de idioma** hasta que existió: se agregó con `and-005`.
3. **Enlaces:** `/health`, `/docs` y la página de *Releases* responden `200`. *Releases* está vacía hasta el tag `v1.0.0`.
4. **CA-5:** ninguna línea agregada contiene `eyJ`, `Bearer ey` ni cadenas de conexión (las que salen en el contrato y en `backend/README.md` ya estaban y son ejemplos).
5. **Pendiente de verificación:** CA-1 (lectura del README por alguien que no conoce el proyecto) y CA-4 (revisión del contrato en el PR); la spec pasa a *Verificada* al fusionar.
6. **La rama cambió:** el PR #17 se fusionó con las specs y la llave, antes de implementar; esto va en `docs/handoff-implementation`.

## 10. Historial de revisiones

| Versión | Fecha | Autor | Cambio |
|---|---|---|---|
| v0.1 | 2026-12-05 | Persona 2 y Persona 1 (con Claude Code) | Borrador inicial. |
| v0.2 | 2026-12-06 | Persona 2 y Persona 1 (con Claude Code) | Se reemplaza la colección de Postman por la actualización de los documentos y del README. Se quita `HANDOFF-09` (sus enlaces pasan a `HANDOFF-02`). |
| v0.3 | 2026-12-06 | Persona 2 (con Claude Code) | Implementada: README, contrato v1.0.2 y documentos sin Postman. |
