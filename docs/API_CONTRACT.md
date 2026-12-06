# Contrato de API — FighTec v1

| Campo | Valor |
|---|---|
| **Estado** | Aprobado (v1.0.2) |
| **Responsable** | Persona A (backend) |
| **Base URL local** | `http://localhost:8000` |
| **Base URL producción** | `https://fightec-api.onrender.com` |
| **Documentación viva** | Swagger en `/docs` · OpenAPI JSON en `/openapi.json` |

Este documento es la **especificación de más alto nivel** del proyecto: Android y backend lo implementan en paralelo. Cualquier cambio se hace en un PR propio aprobado por el equipo (ver [Historial de cambios](#historial-de-cambios)). Las especificaciones de `docs/specs/` lo detallan, pero nunca lo contradicen.

---

## 1. Convenciones

- **Formato:** JSON en UTF-8. Los campos JSON van en **camelCase**; las columnas de la BD en snake_case.
- **Fechas:** ISO-8601 en UTC, con `Z`. Ejemplo: `"2026-12-01T18:30:00Z"`.
- **IDs:** `users.id` es entero. `fights.id` es **UUID v4** en texto (permite descartar mensajes duplicados de la cola).
- **Autenticación:** header `Authorization: Bearer <token>`.
  - El backend emite el token (JWT HS256) en `POST /auth/google`; expira a los 7 días.
  - Ante un `401`, la app borra el token de DataStore y vuelve a la pantalla de login.
- **Paginación:** parámetros `limit` y `offset`.
- **Errores:** formato estándar de FastAPI:
  ```json
  { "detail": "Token inválido o expirado" }
  ```
  En `422` (validación), `detail` es una lista:
  ```json
  { "detail": [ { "loc": ["body", "hpLeft"], "msg": "Input should be less than or equal to 100", "type": "less_than_equal" } ] }
  ```

| Código | Significado en esta API |
|---|---|
| `200` | OK |
| `202` | Pelea aceptada (encolada o procesada) |
| `401` | Falta el token, es inválido o expiró · idToken de Google inválido |
| `422` | El cuerpo o los parámetros no pasan la validación |
| `503` | Una dependencia crítica no responde (BD o cola + BD) |

---

## 2. Catálogo compartido

Los IDs vienen de `app/src/main/java/com/example/fightec/entities/GameCatalog.kt`. El backend solo valida que sean `≥ 1`, así que agregar personajes o arenas **no requiere cambios en el backend**.

| `playerCharId` / `enemyCharId` | Personaje |
|---|---|
| 1 | Ing. Lamia Hamda |
| 2 | Ing. Ulloa |
| 3 | Captain QT |
| 4 | Oswaldo |
| 5 | Ing. Chespi |

| `arenaId` | Arena |
|---|---|
| 1 | Arena 1 |

---

## 3. Resumen de endpoints

| Método | Ruta | Auth | Descripción |
|---|---|---|---|
| `POST` | `/auth/google` | — | Recibe `{idToken}` y devuelve `{token, user}` |
| `GET` | `/users/me` | 🔒 | Perfil del usuario |
| `GET` | `/users/me/stats` | 🔒 | **Nuevo.** Estadísticas del jugador (fuente: MongoDB) |
| `POST` | `/fights` | 🔒 | Guarda el resultado de una pelea (vía cola) |
| `GET` | `/fights/me` | 🔒 | Historial del usuario |
| `GET` | `/ranking?limit=20` | — | Ranking por victorias |
| `GET` | `/health` | — | Estado del servicio y sus dependencias |
| `GET` | `/health/live` | — | *Health check* de Render, sin dependencias (v1.0.1) |

---

## 4. Objetos comunes

### `User`
```json
{
  "id": 7,
  "email": "alumno@escuela.edu.mx",
  "name": "Ana López",
  "avatarUrl": "https://lh3.googleusercontent.com/a/abc123",
  "createdAt": "2026-12-01T18:30:00Z"
}
```
`avatarUrl` puede ser `null`.

### `Fight` (resumen guardado en PostgreSQL)
```json
{
  "id": "3f6c2a9e-8b1d-4c7a-9f2e-1a2b3c4d5e6f",
  "playerCharId": 3,
  "enemyCharId": 1,
  "arenaId": 1,
  "playerWon": true,
  "durationSec": 74,
  "hpLeft": 35,
  "createdAt": "2026-12-01T18:42:10Z"
}
```

---

## 5. Endpoints

### 5.1 `POST /auth/google`
Intercambia el **idToken de Google** (obtenido en Android con Credential Manager + `GetGoogleIdOption`, usando como `serverClientId` el **Web Client ID**) por un token propio del backend.

**Request**
```json
{ "idToken": "eyJhbGciOiJSUzI1NiIsImtpZCI6Ij..." }
```

**Response `200`**
```json
{
  "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "user": {
    "id": 7,
    "email": "alumno@escuela.edu.mx",
    "name": "Ana López",
    "avatarUrl": "https://lh3.googleusercontent.com/a/abc123",
    "createdAt": "2026-12-01T18:30:00Z"
  }
}
```

**Comportamiento**
- Verifica con `google-auth` la firma, `aud` (igual al Web Client ID), `iss` (Google), la expiración y que el correo esté verificado.
- Busca al usuario por `google_sub`. Si no existe lo crea; si existe, actualiza `name` y `avatarUrl`.

**Errores:** `401` (idToken inválido o expirado) · `422` (falta `idToken`).

---

### 5.2 `GET /users/me` 🔒
**Response `200`:** objeto [`User`](#user).
**Errores:** `401`.

---

### 5.3 `GET /users/me/stats` 🔒 — *nuevo*
Estadísticas agregadas del jugador. Se calculan con un *aggregation pipeline* sobre la colección `fight_details` de **MongoDB**. Alimenta la pantalla de **Perfil**.

**Response `200`**
```json
{
  "totalFights": 12,
  "wins": 8,
  "losses": 4,
  "winRate": 0.67,
  "totals":   { "punches": 240, "kicks": 96, "specials": 14, "blocks": 51 },
  "averages": { "punches": 20.0, "kicks": 8.0, "specials": 1.17, "blocks": 4.25, "durationSec": 74.5 },
  "favoriteCharacterId": 3
}
```
- `winRate` es una fracción entre `0` y `1`, redondeada a 2 decimales; la app la formatea como porcentaje.
- `favoriteCharacterId` es el personaje más usado por el jugador.
- Un usuario sin peleas recibe todo en `0` y `favoriteCharacterId: null`.

**Errores:** `401`.

---

### 5.4 `POST /fights` 🔒
Registra el resultado de una pelea **del usuario autenticado** (el usuario sale del token, nunca del cuerpo).

**Request**
```json
{
  "playerCharId": 3,
  "enemyCharId": 1,
  "arenaId": 1,
  "playerWon": true,
  "durationSec": 74,
  "hpLeft": 35,
  "punches": 22,
  "kicks": 9,
  "specials": 1,
  "blocks": 4
}
```

| Campo | Tipo | Regla | Significado |
|---|---|---|---|
| `playerCharId`, `enemyCharId` | int | `≥ 1` | Ver [catálogo](#2-catálogo-compartido) |
| `arenaId` | int | `≥ 1` | Ver catálogo |
| `playerWon` | bool | — | `true` si ganó el jugador |
| `durationSec` | int | `0 – 3600` | Duración de la pelea en segundos |
| `hpLeft` | int | `0 – 100` | Vida del **jugador** al terminar (`0` si perdió) |
| `punches`, `kicks`, `specials` | int | `0 – 10000` | Ataques de ese tipo **lanzados** por el jugador |
| `blocks` | int | `0 – 10000` | Golpes del rival que el jugador **bloqueó** |

**Response `202`**
```json
{ "fightId": "3f6c2a9e-8b1d-4c7a-9f2e-1a2b3c4d5e6f", "status": "queued" }
```
`status` puede ser:
- `"queued"`: se publicó en la cola `fight_results` y el consumidor la guardará en milisegundos.
- `"processed"`: la cola no estaba disponible y el backend la guardó directamente (respaldo).

En ambos casos la app trata la respuesta como **éxito**.

**Consistencia eventual:** justo después del `202`, la pelea puede tardar unos instantes en aparecer en `/fights/me`, `/ranking` y `/users/me/stats`. Recomendación para Android: refrescar después de ~1 s o mostrar el resultado local mientras tanto.

**Errores:** `401` · `422` · `503` (no se pudo encolar **ni** guardar; la app la guarda como pendiente en Room y la reenvía después).

---

### 5.5 `GET /fights/me` 🔒
Historial del usuario, del más reciente al más antiguo.

| Query | Default | Regla |
|---|---|---|
| `limit` | 20 | `1 – 100` |
| `offset` | 0 | `≥ 0` |

**Response `200`:** lista de [`Fight`](#fight-resumen-guardado-en-postgresql).
```json
[
  { "id": "3f6c2a9e-8b1d-4c7a-9f2e-1a2b3c4d5e6f", "playerCharId": 3, "enemyCharId": 1, "arenaId": 1,
    "playerWon": true, "durationSec": 74, "hpLeft": 35, "createdAt": "2026-12-01T18:42:10Z" }
]
```
**Errores:** `401` · `422`.

---

### 5.6 `GET /ranking`
Ranking de la escuela. Es **público**, para mostrarlo sin sesión y en la demo de Swagger.

| Query | Default | Regla |
|---|---|---|
| `limit` | 20 | `1 – 100` |

**Response `200`**
```json
[
  { "position": 1, "userId": 7, "name": "Ana López", "avatarUrl": "https://lh3.googleusercontent.com/a/abc123",
    "wins": 15, "losses": 3, "totalFights": 18, "winRate": 0.83 },
  { "position": 2, "userId": 4, "name": "Luis Pérez", "avatarUrl": null,
    "wins": 11, "losses": 6, "totalFights": 17, "winRate": 0.65 }
]
```
- **Orden:** `wins` desc → `winRate` desc → `totalFights` asc → `userId` asc.
- Los usuarios sin peleas no aparecen.

**Errores:** `422`.

---

### 5.7 `GET /health`
Estado del servicio. Sirve para "despertar" el servicio antes de la demo.

> **v1.0.1:** el *health check* de Render es `GET /health/live`, que responde `200` con `{"status": "ok"}` sin consultar ninguna dependencia (`be-007`). Así Render no mantiene despierta la BD ni reinicia la API cuando falla una dependencia. Es una ruta de infraestructura: la app no la necesita, y `GET /health` no cambia.

**Response `200`**
```json
{ "status": "ok", "version": "1.0.0", "checks": { "postgres": "ok", "mongo": "ok", "rabbitmq": "ok" } }
```

| Situación | HTTP | `status` |
|---|---|---|
| Todo responde | `200` | `"ok"` |
| Mongo o RabbitMQ caídos (la API sigue funcionando) | `200` | `"degraded"` |
| PostgreSQL caído | `503` | `"error"` |

---

## 6. Flujo de `POST /fights` (cola de mensajes)

```
Android ──POST /fights──▶ API (valida + JWT)
                           │ publica mensaje {fightId, userId, ...}
                           ▼
                    RabbitMQ: cola "fight_results"  ──(fallo)──▶ "fight_results.dlq"
                           │
                           ▼
                    Consumidor (tarea de fondo del mismo servicio)
                     ├─▶ PostgreSQL: INSERT en fights   (resumen → ranking/historial)
                     └─▶ MongoDB:    insert en fight_details (detalle → estadísticas)
                           │
                           ▼
                         ack
```

- Si RabbitMQ no responde al publicar, la API ejecuta el mismo procesamiento en línea y responde `status: "processed"`.
- El consumidor es **idempotente**: si llega un `fightId` repetido, no lo duplica.

---

## 7. Modelo de datos (referencia)

**PostgreSQL (Neon)**
- `users(id, google_sub UNIQUE, email, name, avatar_url, created_at)`
- `fights(id UUID, user_id → users.id, player_char_id, enemy_char_id, arena_id, player_won, duration_sec, hp_left, created_at)`

**MongoDB (Atlas)** — colección `fight_details`
```json
{
  "fightId": "3f6c2a9e-8b1d-4c7a-9f2e-1a2b3c4d5e6f",
  "userId": 7,
  "playerCharId": 3, "enemyCharId": 1, "arenaId": 1,
  "playerWon": true, "durationSec": 74, "hpLeft": 35,
  "punches": 22, "kicks": 9, "specials": 1, "blocks": 4,
  "createdAt": "2026-12-01T18:42:10Z"
}
```
PostgreSQL guarda el **resumen** (ranking e historial); MongoDB guarda el **detalle** (estadísticas).

---

## 8. Notas para Android (Persona B y C)

- **Retrofit:** la base URL debe terminar en `/`. Los DTO usan los mismos nombres camelCase de este documento.
- **Datos falsos:** los ejemplos de este documento sirven como respuestas *mock* mientras el backend no esté desplegado.
- **Google Sign-In:** el `serverClientId` de `GetGoogleIdOption` es el **Web Client ID**, el mismo que el backend tiene en `GOOGLE_CLIENT_ID`. El Android Client ID (con los SHA-1) no se envía al backend.
- **Usuario de prueba:** el script `backend/scripts/create_test_user.py` crea un usuario y devuelve un token, para probar sin Google Sign-In (`backend/README.md` §6 y §8.5). El token vale 7 días y nunca se sube al repositorio.
- **Primera petición lenta:** el plan gratuito de Render duerme la API tras un rato sin tráfico, y la primera petición puede tardar unos 50 s. Los *timeouts* de la app son de 60 s.

---

## 9. Decisiones sobre los puntos abiertos

Los cuatro puntos de la versión inicial quedaron cerrados (v1.0.2):

1. **Contadores:** `punches`, `kicks` y `specials` cuentan ataques **lanzados**, no conectados.
2. **`GET /users/me/stats`:** aprobado. Lo usa la pantalla de Perfil.
3. **`/ranking`:** es público, no pide token.
4. **`clientFightId`:** queda **fuera de alcance**. Limitación conocida: si un reenvío offline llegó al servidor pero se perdió la respuesta, la app lo reenvía y la pelea puede quedar duplicada.

---

## Historial de cambios

| Versión | Fecha | Autor | Cambio |
|---|---|---|---|
| v1 | 2026-12-01 | Persona A | Contrato inicial a partir de `FighTec.pdf`. Agrega `GET /users/me/stats`, la respuesta `202` de `POST /fights`, el formato de `/ranking` y `/health`, y las reglas de validación. |
| v1.0.1 | 2026-12-05 | Persona A | §5.7: Render usa `GET /health/live` como *health check* (`be-007`). Sin cambios para la app. |
| v1.0.2 | 2026-12-06 | Persona 2 | Estado "Aprobado" y URL de producción. §8: usuario de prueba y arranque lento de Render. §9: cierra los cuatro puntos abiertos. Sin cambios en los endpoints. |
