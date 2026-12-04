# be-003 · Inicio de sesión con Google y usuario actual

| Campo | Valor |
|---|---|
| **Estado** | Implementada (v0.1) · pendiente: CA-7 (login real, espera el Web Client ID de Persona C) |
| **Etiqueta** | `AUTH` |
| **Responsable** | Persona A |
| **Revisor** | Persona A (aprobación de la spec) · Persona B o C (PR) |
| **Rama** | `feature/backend-auth` (sale de `feature/backend-db` mientras su PR no se fusione) |
| **Rúbrica** | Servicios 3rd Party (15): el backend verifica el `idToken` de Google · API Cloud & Swagger (15): botón **Authorize** |
| **Relacionado** | `API_CONTRACT.md` §1 (autenticación), §4 (`User`), §5.1, §5.2, §8 · `be-002` (modelo `User`, `UserRepository`) |

## 1. Contexto
La app Android obtiene un `idToken` de Google (Persona C) y lo cambia por un token propio del backend. Con ese token se identifican todas las peticiones protegidas: peleas, historial y estadísticas (`be-004`, `be-005`). Esta spec agrega ese intercambio, el usuario actual y un script de usuario de prueba, para que Persona B pueda probar sin Google.

## 2. Alcance
**Incluye**
- `POST /auth/google` y `GET /users/me`, tal como los define el contrato.
- Emisión y verificación del JWT, y la dependencia `get_current_user` que reusarán `be-004` y `be-005`.
- Sesión de BD por petición (pendiente desde `be-002`).
- Script `scripts/create_test_user.py`.

**No incluye**
- Cierre de sesión o revocación de tokens: el token simplemente expira (7 días).
- Roles o permisos: todos los usuarios son alumnos.
- Probar el login con una cuenta real de Google antes de tener el Web Client ID de Persona C: queda como verificación manual (CA-7).

## 3. Requisitos

| ID | Requisito |
|---|---|
| `AUTH-01` | `POST /auth/google` recibe `{"idToken": "..."}` y lo verifica con `google-auth`: firma, `aud` igual a `GOOGLE_CLIENT_ID`, `iss` de Google, expiración y `email_verified`. Si es válido, crea el usuario por `google_sub` o, si ya existe, actualiza `name` y `avatarUrl`. Responde `200` con `{token, user}`. |
| `AUTH-02` | Si el `idToken` no es válido, responde `401` con `{"detail": "idToken de Google inválido"}`. Si falta, `422`. Si `GOOGLE_CLIENT_ID` no está configurado o Google no responde, `503`. |
| `AUTH-03` | El token propio es un JWT HS256 firmado con `JWT_SECRET`, con `sub` = id del usuario, `iat` y `exp` (`JWT_EXPIRE_MINUTES`, 7 días por defecto). |
| `AUTH-04` | `get_current_user` lee `Authorization: Bearer <token>`. Si falta, es inválido, expiró o el usuario ya no existe, responde `401` con `{"detail": "Token inválido o expirado"}` y el header `WWW-Authenticate: Bearer`. |
| `AUTH-05` | `GET /users/me` devuelve el `User` del contrato: camelCase y `createdAt` en UTC con `Z`. |
| `AUTH-06` | Swagger muestra el botón **Authorize** (esquema Bearer) y el candado en los endpoints protegidos. Cada endpoint documenta sus respuestas `200`, `401` y `422`/`503` según corresponda. |
| `AUTH-07` | **Configuración:** en producción, `JWT_SECRET` (al menos 32 caracteres) y `GOOGLE_CLIENT_ID` son obligatorios, y la app no arranca sin ellos. En desarrollo, si falta `JWT_SECRET`, se usa un secreto fijo de desarrollo y se registra una advertencia al arrancar. |
| `AUTH-08` | `scripts/create_test_user.py --email <correo> --name <nombre>` crea el usuario (o lo reutiliza) en la BD de `DATABASE_URL` e imprime un token válido para usar en Swagger, Postman o la app. |

## 4. Diseño

**Archivos**
```
backend/app/
├── core/security.py          # nuevo: create_access_token(), decode_access_token()
├── core/config.py            # mod: AUTH-07
├── schemas/auth.py           # nuevo: GoogleLoginRequest, AuthResponse
├── schemas/user.py           # nuevo: UserResponse (camelCase)
├── services/google_auth.py   # nuevo: verify_google_id_token() -> GoogleIdentity (en un hilo aparte)
├── services/auth_service.py  # nuevo: login_with_google(), get_user_from_token()
├── repositories/user_repository.py  # mod: update_profile()
├── routers/dependencies.py   # nuevo: get_session(), get_current_user()
├── routers/auth.py           # nuevo: POST /auth/google
├── routers/users.py          # nuevo: GET /users/me
└── main.py                   # mod: incluye los routers y el verificador de Google en app.state
backend/scripts/create_test_user.py   # nuevo
```

**Decisiones**
- **`google-auth[requests]`** es la librería oficial de Google para verificar el `idToken`. Es síncrona (descarga los certificados de Google), así que se ejecuta con `asyncio.to_thread` para no bloquear el *event loop*.
- **PyJWT** para el token propio.
- **El verificador de Google se inyecta** (`app.state.google_verifier`): las pruebas lo reemplazan por uno falso y no necesitan red ni una cuenta de Google.
- **La sesión por petición** sale de `app.state.session_factory` (`be-002`). El service hace `commit`; los repositorios siguen sin hacerlo.
- **Capas:** `get_current_user` vive en `routers/dependencies.py` y llama a `AuthService`; el router no importa repositorios (matriz de `be-001`).
- **Usuario de prueba:** su `google_sub` es `test:<correo>`, para que nunca choque con una cuenta real de Google.
- **`503` en `POST /auth/google`** si falta `GOOGLE_CLIENT_ID` o Google no responde: es el significado que §1 del contrato da a `503`. En desarrollo, así se puede trabajar con el script sin configurar Google.

**Pruebas existentes que cambian** (por `AUTH-07`):
- `tests/test_config.py` y `tests/test_db_config.py`: los escenarios de producción agregan `JWT_SECRET` y `GOOGLE_CLIENT_ID`, porque sin ellos la configuración de producción ahora falla.
- `test_jwt_secret_optional` (`be-001`) pasa a probar el respaldo de desarrollo; en producción, la ausencia de `JWT_SECRET` ahora es un error.
- `test_architecture.py` no cambia: las capas y la matriz siguen igual.

**Ejemplo de uso del script**
```powershell
python scripts/create_test_user.py --email alumno.prueba@escuela.edu.mx --name "Alumno Prueba"
```
Imprime el `id` del usuario y el token.

**Dependencias nuevas** (`requirements.txt`): `google-auth[requests]==2.63.3`, `PyJWT==2.15.1`.

## 5. Criterios de aceptación
- **CA-1** (`AUTH-01`, `AUTH-03`, `AUTH-05`): **Dado** un `idToken` válido de un usuario nuevo, **cuando** se llama a `POST /auth/google`, **entonces** responde `200`, se crea el usuario y el `token` sirve para `GET /users/me`. **Dado** un segundo login del mismo `google_sub` con otro nombre o foto, **entonces** el `id` es el mismo y `name`/`avatarUrl` se actualizan.
- **CA-2** (`AUTH-02`): **Dado** un `idToken` inválido o con el correo sin verificar, **entonces** `401` con el `detail` del contrato. **Dado** un cuerpo sin `idToken`, **entonces** `422`. **Dado** que falta `GOOGLE_CLIENT_ID`, **entonces** `503`.
- **CA-3** (`AUTH-04`, `AUTH-05`): **Dado** un token válido, **cuando** se pide `GET /users/me`, **entonces** `200` con `id`, `email`, `name`, `avatarUrl` y `createdAt` terminado en `Z`. **Dado** que no hay token, el token es inválido, expiró o el usuario fue borrado, **entonces** `401` con `WWW-Authenticate: Bearer`.
- **CA-4** (`AUTH-06`): **Dado** `/openapi.json`, **entonces** existe un esquema de seguridad Bearer, `GET /users/me` lo exige y ambos endpoints documentan sus respuestas.
- **CA-5** (`AUTH-07`): **Dado** `ENVIRONMENT=production` sin `JWT_SECRET`, con uno de menos de 32 caracteres o sin `GOOGLE_CLIENT_ID`, **entonces** la configuración falla sin mostrar valores. **Dado** desarrollo sin `JWT_SECRET`, **entonces** la app arranca con el secreto de desarrollo y una advertencia.
- **CA-6** (`AUTH-08`): **Dado** el script ejecutado dos veces con el mismo correo, **entonces** hay un solo usuario y ambos tokens funcionan en `GET /users/me`.
- **CA-7** (`AUTH-01`): *(Verificación manual, cuando Persona C entregue el Web Client ID.)* **Dado** un `idToken` real obtenido desde la app, **cuando** se llama a `POST /auth/google`, **entonces** `200` y el usuario aparece en la BD.

## 6. Seguridad
- Nunca se registran el `idToken`, el token propio ni `JWT_SECRET`. Los errores de verificación se registran solo por tipo.
- El `detail` de los `401` es fijo: no revela por qué falló el token.
- `JWT_SECRET` es obligatorio en producción; el secreto de desarrollo no sirve fuera de `ENVIRONMENT=development`.

## 7. Plan de pruebas
Todas sobre SQLite, con el verificador de Google falso.

| Prueba | Criterio |
|---|---|
| `test_google_login_creates_then_updates_user` | CA-1 |
| `test_google_login_errors` (parametrizada: inválido, correo sin verificar, sin `idToken`, sin `GOOGLE_CLIENT_ID`) | CA-2 |
| `test_users_me_ok` / `test_users_me_unauthorized` (parametrizada: sin token, inválido, expirado, usuario borrado) | CA-3 |
| `test_openapi_bearer_security` | CA-4 |
| `test_production_requires_auth_settings` / `test_development_jwt_secret_fallback` | CA-5 |
| `test_create_test_user_script` | CA-6 |
| Login real desde la app | CA-7 (manual) |

## 8. Tareas
- [x] Dependencias, configuración y `core/security.py` (`AUTH-03`, `AUTH-07`)
- [x] Verificador de Google, `AuthService`, dependencias y routers (`AUTH-01`, `AUTH-02`, `AUTH-04` a `AUTH-06`)
- [x] Script de usuario de prueba y README (`AUTH-08`)
- [x] Pruebas en verde
- [x] Entrada en `docs/PROMPTS.md`, estado de la spec e índice
- [ ] CA-7 cuando Persona C entregue el Web Client ID

## 9. Notas de implementación
1. **El largo mínimo de `JWT_SECRET` (32) se exige siempre que esté definida**, no solo en producción: PyJWT emite `InsecureKeyLengthWarning` con claves HMAC más cortas. El secreto de desarrollo cumple el mínimo.
2. **Emisor incorrecto:** `google-auth` lo reporta con `GoogleAuthError`, que no es `ValueError` (se comprobó en su código fuente). Sin mapearlo aparte, habría sido un `500`; ahora es `401`, igual que los demás fallos del token. `TransportError` (Google no responde) es `503`.
3. **Capas:** los routers reciben el usuario como `CurrentUser`, un alias que exporta `services/auth_service.py`, para no importar `models` (matriz de `be-001`).
4. **El script fuerza salida UTF-8:** en Git Bash, Python escribía en cp1252 y los acentos salían mal.

### Verificación (2026-12-04)

| Criterio | Resultado | Evidencia |
|---|---|---|
| CA-1 a CA-6 | ✅ | `pytest`: **172 pruebas en verde** y 23 *skipped* (variantes PostgreSQL de `be-002`); 37 nuevas. |
| Smoke test con uvicorn | ✅ | BD SQLite migrada con Alembic y token del script: `GET /users/me` → `200` con `createdAt` en `Z`; sin token → `401` con `WWW-Authenticate: Bearer`; `POST /auth/google` con un `idToken` mal formado, verificado por la librería real → `401`. |
| CA-7 | ⏳ pendiente | Requiere el Web Client ID de Persona C (`PENDING.md`, C-1). |

## 10. Historial de revisiones

| Versión | Fecha | Autor | Cambio |
|---|---|---|---|
| v0.1 | 2026-12-04 | Persona A (con Claude Code) | Borrador inicial, en el formato breve acordado tras `be-002`. |
