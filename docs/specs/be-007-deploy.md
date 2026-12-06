# be-007 · Despliegue en Render con despliegue continuo desde `main`

| Campo | Valor |
|---|---|
| **Estado** | Verificada (v0.2) |
| **Etiqueta** | `DEPLOY` |
| **Responsable** | Persona A |
| **Revisor** | Persona A (aprobación de la spec) · Persona C (PR: `ci.yml` es su área) · Persona B (PR) |
| **Rama** | `chore/backend-deploy` (sale de `main`) |
| **Rúbrica** | API Cloud & Swagger (15): API y Swagger públicos · BD Cloud (10): Neon en producción · CI/CD (+3): despliegue automático al fusionar en `main` |
| **Relacionado** | `API_CONTRACT.md` §5.7 · `be-002` (§4, "Pendientes para `be-007`") · `be-003` (`GOOGLE_CLIENT_ID`) · `be-005` (Atlas) · `be-006` (CloudAMQP) · `.github/workflows/ci.yml` (Persona C) |

## 1. Contexto
La API, PostgreSQL (Neon), MongoDB (Atlas) y RabbitMQ (CloudAMQP) funcionan en local, las tres nubes ya están creadas y el Web Client ID de Google ya existe. Falta publicar la API en Render, con Swagger accesible para la app, el profesor y la demo, y que cada fusión en `main` la despliegue sola si las pruebas pasan. Esta spec también resuelve los 5 pendientes que dejó `be-002`.

## 2. Alcance
**Incluye**
- `render.yaml` (Blueprint) con el servicio, sus comandos y sus variables.
- Un *health check* de *liveness* para Render.
- Una variable opcional para que las migraciones usen la conexión directa de Neon y la app la del pooler.
- Un trabajo `deploy` en `ci.yml` que, en cada *push* a `main`, despliega si pasan las pruebas del backend.
- La sección "Despliegue" del README del backend, con la guía para el dueño del repositorio y el usuario de prueba de producción.
- Una nota en el contrato §5.7 sobre qué ruta consulta Render (v1.0.1, sin cambios para la app).

**No incluye**
- Desplegar desde otras ramas o *previews* por PR: solo `main`, por ahora.
- La URL pública en el contrato: va en el lote de entrega del backend (`be-008`). Los endpoints protegidos se prueban con Swagger.
- El *keystore* compartido para el login de Google en el APK publicado (`PENDING` C-7, área de Persona C).

## 3. Requisitos

| ID | Requisito |
|---|---|
| `DEPLOY-01` | `render.yaml` en la raíz define un servicio web `fightec-api`: `runtime: python`, `plan: free`, `region: ohio` (la de Neon), `rootDir: backend`, `buildCommand: pip install -r requirements.txt`, `healthCheckPath: /health/live` y **`autoDeployTrigger: "off"`**: Render no despliega solo, lo dispara el trabajo de `DEPLOY-04`. |
| `DEPLOY-02` | **Arranque** (`startCommand`): `alembic upgrade head && uvicorn app.main:create_app --factory --host 0.0.0.0 --port $PORT --loop asyncio --proxy-headers --forwarded-allow-ips "*"`. Si la migración falla, uvicorn no arranca y el despliegue falla. |
| `DEPLOY-03` | **Variables en `render.yaml`.** Fijas: `ENVIRONMENT=production`, `PYTHON_VERSION=3.14.4` (la de `backend/.python-version` más el parche), `MONGODB_DB=fightec` y `LOG_LEVEL=INFO`. `JWT_SECRET` la genera Render (`generateValue: true`). `DATABASE_URL` (pooler de Neon), `MIGRATIONS_DATABASE_URL` (conexión directa de Neon), `MONGODB_URI`, `RABBITMQ_URL` y `GOOGLE_CLIENT_ID` se cargan a mano en Render (`sync: false`), nunca en el repositorio. |
| `DEPLOY-04` | **Trabajo `deploy` en `.github/workflows/ci.yml`:** `needs: backend` y solo en *push* a `main` (`if: github.event_name == 'push' && github.ref == 'refs/heads/main'`); en los PR aparece como omitido. Lee el *deploy hook* del secreto `RENDER_DEPLOY_HOOK_URL` mediante `env`, nunca dentro del comando. Lo llama con `POST` y falla si Render no responde `2xx`. Si el secreto no existe, emite un aviso (`::warning::`) y termina sin desplegar (ver decisión 7). Nunca imprime el *hook*. Los trabajos `android` y `backend` no cambian. |
| `DEPLOY-05` | `GET /health/live` responde `200` con `{"status": "ok"}` **sin consultar ninguna dependencia**. `GET /health` no cambia: sigue informando PostgreSQL, MongoDB y RabbitMQ (contrato §5.7). |
| `DEPLOY-06` | **README del backend, sección "Despliegue":** <br>• **guía para el dueño del repositorio** (MiguelAm14): instalar la app de Render en GitHub solo sobre este repositorio y crear el secreto `RENDER_DEPLOY_HOOK_URL`; <br>• crear el servicio desde el Blueprint y cargar las variables; <br>• crear el *deploy hook* y pasarlo en privado al dueño del repositorio; <br>• el orden de esos pasos; <br>• crear un usuario de prueba en producción; <br>• "despertar" el servicio antes de la demo. <br>La sección §5 (Neon) cambia: ya no hay que alternar `DATABASE_URL` entre la cadena directa y la del pooler. |
| `DEPLOY-07` | **`MIGRATIONS_DATABASE_URL`** (opcional): si está definida, Alembic migra con ella; si no, con `DATABASE_URL`, como hasta ahora. Se normaliza igual que `DATABASE_URL` (`DB-02`) y no aparece en `repr()` (`DB-15`). La app nunca la usa: su motor sigue saliendo de `DATABASE_URL`. No es obligatoria en producción. |

## 4. Diseño

**Archivos**
```
render.yaml                          # nuevo (raíz: Render busca el Blueprint ahí)
.github/workflows/ci.yml             # mod: trabajo deploy (área de Persona C)
backend/app/routers/health.py        # mod: GET /health/live
backend/app/schemas/health.py        # mod: esquema de /health/live
backend/app/core/config.py           # mod: MIGRATIONS_DATABASE_URL y la propiedad alembic_database_url
backend/migrations/env.py            # mod: usa alembic_database_url
backend/.env.example                 # mod: MIGRATIONS_DATABASE_URL
backend/requirements-dev.txt         # mod: PyYAML, para la prueba de render.yaml y ci.yml
backend/tests/test_deploy_config.py  # nuevo
backend/tests/test_health.py         # mod: prueba de /health/live
backend/tests/test_config.py         # mod: pruebas de MIGRATIONS_DATABASE_URL
backend/README.md                    # mod: sección "Despliegue" y §5
docs/API_CONTRACT.md                 # mod: §5.7 e historial (v1.0.1)
```

**Decisiones (las 1, 2, 3, 4 y 5 resuelven los pendientes de `be-002`)**
1. **`--loop asyncio`** (pendiente 1): no hace falta comprobar si psycopg funciona con uvloop. El loop estándar es el que usan las pruebas, y el rendimiento extra no importa en este proyecto.
2. **`/health/live` como *health check* de Render** (pendientes 2 y 3). Render lo consulta cada pocos segundos. Con `/health`, el `SELECT 1` mantendría Neon despierto, y una BD caída haría que Render reiniciara la API sin arreglar nada. Una redirección a `/health` tendría el mismo problema. `/health` sigue siendo el que se abre antes de la demo. Es una ruta nueva y no rompe nada. En el contrato es la **v1.0.1**, porque la v1.1 ya está reservada para `clientFightId`.
3. **Dos cadenas de Neon** (pendiente 4). La app usa la del **pooler** (`DATABASE_URL`). Es la que Neon recomienda para aplicaciones, y el motor ya es compatible: `prepare_threshold=None`, `DB-01`. Alembic usa la **directa** (`MIGRATIONS_DATABASE_URL`), porque el modo transacción del pooler no es apto para cambios de esquema.
   - La variable es opcional, para que el desarrollo local y las pruebas sigan funcionando solo con `DATABASE_URL`.
   - No entra en `PRODUCTION_REQUIRED`, porque la app no la necesita para arrancar. Que Render la declare lo comprueba `test_deploy_config.py`.
   - La selección vive en `Settings.alembic_database_url`, que `env.py` usa después de `config.attributes["database_url"]` (las pruebas). Así se prueba sin ejecutar Alembic.
4. **`PYTHON_VERSION=3.14.4`** (pendiente 5): la misma versión que se usa en local. `backend/.python-version` sigue en `3.14` para el CI.
5. **Migrar en el arranque.** El plan gratuito de Render no tiene `preDeployCommand`; la documentación de Render lo reserva a servicios de pago.
   - Con la BD al día, `alembic upgrade head` tarda menos de un segundo y no hace nada.
   - Migrar en un flujo de GitHub exigiría guardar la cadena directa de Neon, con la contraseña de la BD, como secreto del repositorio. Así, las dos cadenas viven solo en Render.
   - Contra: si Neon no responde al arrancar, el servicio no inicia y Render reintenta. Es aceptable, porque sin BD la API tampoco podría guardar peleas.
6. **Trabajo en `ci.yml` y no un flujo aparte.** `ci.yml` ya corre `pytest` en cada *push* a `main`: el trabajo `deploy` reutiliza ese resultado, en lugar de repetir las pruebas en otro flujo. Consecuencias:
   - **Edita el archivo de Persona C:** C lo aprueba en el PR.
   - `ci.yml` no filtra rutas, así que una fusión solo de Android también redespliega. Es inofensivo: la misma versión vuelve a arrancar.
   - El trabajo no depende de `android`: un fallo de Android no bloquea el despliegue del backend.
   - `cancel-in-progress` puede cancelar una ejecución anterior a mitad del despliegue. La ejecución nueva despliega el commit más reciente, que es el que importa.
7. **Sin secreto, aviso en vez de fallo.** La primera fusión de esta rama en `main` ya corre `deploy`, pero el *hook* todavía no puede existir: el servicio se crea desde el Blueprint de `main`, después de fusionar. Si `deploy` fallara, `main` quedaría en rojo por una cuestión de orden. Con el aviso, la ejecución queda en verde con una anotación visible. Una vez creado el secreto, cualquier error de Render sí hace fallar el trabajo.
8. **Despliegue por *deploy hook*** con `autoDeployTrigger: "off"`. El campo `autoDeploy` está obsoleto según la documentación de Render. Así Render nunca despliega un commit cuyas pruebas fallaron. El *hook* es una URL secreta: quien la tenga puede disparar despliegues, por eso va en un secreto de GitHub.
   - **Alternativa descartada:** `autoDeployTrigger: checksPass`. También despliega solo si pasan las pruebas, pero espera **todos** los checks del commit, incluido el *build* de Android, y el despliegue no se ve como un paso de GitHub Actions, que es lo que se muestra en la rúbrica de CI/CD.
9. **Blueprint con la app de Render instalada en el repositorio.** La documentación de Render no confirma que se pueda crear un Blueprint desde la URL de un repositorio público sin conectar GitHub.
   - Por eso el dueño del repositorio instala la app de Render en GitHub **solo sobre `FighTec`**.
   - Persona A conecta su cuenta de Render con su cuenta de GitHub y crea el Blueprint desde `main`.
   - **Plan B**, si el repositorio no aparece en Render: crear el servicio web a mano desde la URL pública, con los mismos valores de `render.yaml`. En ese caso se genera `JWT_SECRET` con `python -c "import secrets; print(secrets.token_urlsafe(48))"`.
10. **`JWT_SECRET` generado por Render** (`generateValue`, 256 bits en base64): nadie tiene que inventarlo. Para crear el usuario de prueba de producción, se copia desde el panel de Render (`DEPLOY-06`). Render solo pide los valores `sync: false` al crear el servicio. Una variable nueva en el futuro se agrega a mano en el panel.

**Prueba nueva:** `test_deploy_config.py` lee `render.yaml` y `ci.yml` con PyYAML. Comprueba lo que, si se rompe, solo se notaría al desplegar:
- `render.yaml` declara todas las variables de `PRODUCTION_REQUIRED` más `MIGRATIONS_DATABASE_URL`, y ninguna de ellas lleva valor en el archivo (solo `sync: false` o `generateValue`);
- plan, región, `rootDir` y `autoDeployTrigger` son los de `DEPLOY-01`;
- el *health check* apunta a una ruta que existe en la app;
- el arranque migra antes de iniciar uvicorn, con `--loop asyncio` y `--proxy-headers`;
- `PYTHON_VERSION` empieza con el contenido de `backend/.python-version`;
- el trabajo `deploy` depende de `backend`, solo corre en *push* a `main`, y toma el *hook* del secreto mediante `env`.

PyYAML lee la clave `on:` de un flujo como el booleano `True` (YAML 1.1), y la prueba lo tiene en cuenta.

**Pruebas existentes que cambian:** ninguna.

## 5. Criterios de aceptación
- **CA-1** (`DEPLOY-05`): **Dado** la app con PostgreSQL, MongoDB y RabbitMQ caídos, **cuando** se pide `GET /health/live`, **entonces** `200` con `{"status": "ok"}`, mientras `GET /health` responde `503`.
- **CA-2** (`DEPLOY-01` a `DEPLOY-03`): **Dado** `render.yaml`, **entonces** cumple lo que comprueba `test_deploy_config.py`.
- **CA-3** (`DEPLOY-04`): **Dado** `ci.yml`, **entonces** `deploy` depende de `backend`, solo corre en *push* a `main`, y el *hook* sale del secreto. *(Comprobación manual: tras crear el secreto, una fusión en `main` muestra `deploy` en verde en Actions y un despliegue nuevo en Render.)*
- **CA-4** (`DEPLOY-01` a `DEPLOY-03`, `DEPLOY-07`): *(Manual, tras el primer despliegue.)* **Dado** el servicio en Render, **entonces** `https://<servicio>.onrender.com/docs` abre Swagger, `/health` responde `200` con los tres checks en `ok`, y el log muestra la migración y "RabbitMQ conectado".
- **CA-5** (`DEPLOY-06`): *(Manual.)* **Dado** un usuario de prueba creado contra producción, **cuando** se usa su token en Swagger, **entonces** `POST /fights` → `"queued"` y la pelea aparece en `GET /fights/me`, `GET /ranking` y `GET /users/me/stats`.
- **CA-6** (`be-003` CA-7): *(Manual.)* **Dado** un `idToken` real obtenido desde la app, **cuando** se llama a `POST /auth/google` en producción, **entonces** `200` y el usuario aparece en Neon. Con el APK que publica el CI, depende de C-7.
- **CA-7** (`DEPLOY-07`): **Dado** `MIGRATIONS_DATABASE_URL` con `postgres://…`, **cuando** se cargan los settings, **entonces** `alembic_database_url` es esa URL normalizada a `postgresql+psycopg://…`, `DATABASE_URL` no cambia y ninguna de las dos aparece en `repr()`. **Dado** que no está definida, **entonces** `alembic_database_url` es `DATABASE_URL`.

## 6. Seguridad
- Ningún secreto en el repositorio: `render.yaml` solo declara los nombres (`sync: false`) o pide a Render que genere el valor.
- Las dos cadenas de Neon, con la contraseña de la BD, viven solo en Render.
- El *deploy hook* vive solo en el secreto de GitHub y en Render. El trabajo lo recibe por `env` y nunca lo imprime: `curl` corre en modo silencioso y descarta la respuesta. GitHub, además, enmascara los secretos en los logs.
- `ci.yml` mantiene `permissions: contents: read`.
- La app de Render en GitHub se instala solo sobre `FighTec` ("Only select repositories"), no sobre toda la cuenta.
- Atlas permite conexiones desde `0.0.0.0/0`, porque Render gratis no tiene IP fija. La protección es la contraseña y TLS, como se acordó en la configuración de Atlas.

## 7. Plan de pruebas

| Prueba | Criterio |
|---|---|
| `test_health_live_ignores_dependencies` | CA-1 |
| `test_render_blueprint` / `test_ci_deploy_job` (`test_deploy_config.py`) | CA-2, CA-3 |
| `test_migrations_database_url_*` (`test_config.py`) | CA-7 |
| Fusión en `main` y panel de Render | CA-3, CA-4 (manual) |
| Usuario de prueba en producción | CA-5 (manual) |
| Login real desde la app | CA-6 (manual) |

## 8. Tareas
- [x] `/health/live`, `MIGRATIONS_DATABASE_URL`, `render.yaml`, trabajo `deploy` y sus pruebas (`DEPLOY-01` a `DEPLOY-05`, `DEPLOY-07`)
- [x] README y contrato (`DEPLOY-06`)
- [x] Entrada en `docs/PROMPTS.md`, estado de la spec e índice
- [x] Primer despliegue, CA-3, CA-4 y CA-5 (necesita las acciones de §9)

**Commits previstos (5):** la spec v0.1, la v0.2, la funcionalidad con sus pruebas y la documentación, el registro (PROMPTS y estado), y los resultados del despliegue.

## 9. Notas de implementación
**Acciones fuera del código** (no las puede hacer la IA), en este orden:
1. **Persona C:** revisar y aprobar el cambio de `ci.yml` en el PR.
2. **MiguelAm14 (dueño del repositorio):** instalar la app de Render en GitHub solo sobre `FighTec`. Puede hacerlo antes o después de fusionar, pero antes del paso 3. La guía está en el README, "Despliegue".
3. **Persona A**, después de fusionar:
   - crear el servicio desde el Blueprint de `main`;
   - cargar las 5 variables manuales;
   - comprobar CA-4 en el primer despliegue, que Render hace al crear el servicio;
   - crear el *deploy hook* y pasarlo en privado a MiguelAm14.
4. **MiguelAm14:** crear el secreto `RENDER_DEPLOY_HOOK_URL` (**Settings → Secrets and variables → Actions**).
5. **Persona A:** comprobar CA-3 con la siguiente fusión en `main` (o volviendo a ejecutar el último CI de `main`) y CA-5.

**Pendiente de otra área:** C-7 (*keystore* compartido) para que el login de Google funcione en el APK que publica el CI (CA-6). *Actualización 2026-12-06:* el plan de cierre (`docs/PLAN.md`) lo deja fuera de alcance; la demo usa un APK compilado en una máquina con el SHA-1 registrado.

**Hallazgos de la implementación**
1. **`autoDeployTrigger` y no `autoDeploy`:** la documentación de Render marca `autoDeploy` como obsoleto. Confirma también que `preDeployCommand` es solo para servicios de pago (decisión 5).
2. **Click expande comodines en Windows:** uvicorn usa Click, que en Windows expande el `*` de `--forwarded-allow-ips "*"` a nombres de archivo, aunque vaya entre comillas. En Render (Linux) bash pasa `"*"` tal cual, así que `render.yaml` no cambia. Para probar el arranque en Windows, se usa la variable `FORWARDED_ALLOW_IPS="*"` de uvicorn.
3. **PyYAML ya llegaba con `uvicorn[standard]`.** Se fija igual en `requirements-dev.txt`, porque la prueba la importa directamente.
4. **App de Render en GitHub:** la guía usa el enlace de instalación de la documentación de Render (`github.com/apps/render/installations/new`). La documentación no dice si un colaborador ve en su cuenta de Render un repositorio de otra cuenta personal. Si no lo ve, se aplica el plan B del README §8.2.
5. **`MIGRATIONS_DATABASE_URL` no repite la regla de TLS de `DB-03`:** las cadenas de Neon ya traen `sslmode=require`, y la variable es opcional.

### Verificación (2026-12-05)

| Criterio | Resultado | Evidencia |
|---|---|---|
| CA-1, CA-2, CA-3 (parte automática) y CA-7 | ✅ | `pytest` sin servicios: **247 en verde** y 32 *skipped*. Con `TEST_DATABASE_URL`, `TEST_MONGODB_URI` y `TEST_RABBITMQ_URL` (Docker): **279 en verde**, 0 *skipped*. |
| Arranque de `DEPLOY-02` (local) | ✅ | Con PostgreSQL, MongoDB y RabbitMQ locales:<br>• `alembic upgrade head` con `MIGRATIONS_DATABASE_URL` (`postgres://…`, normalizada) aplicó `0001` a una base vacía;<br>• uvicorn arrancó con `--proxy-headers`;<br>• `/health/live` → `200 {"status":"ok"}`;<br>• `/health` → `200` con los tres checks en `ok`;<br>• el log muestra "RabbitMQ conectado".<br>En modo `--sql`, con `DATABASE_URL` de SQLite y `MIGRATIONS_DATABASE_URL` de PostgreSQL, Alembic genera SQL de PostgreSQL. |
| CA-3 (manual), CA-4, CA-5 | ✅ | Ver "Verificación en producción". |
| CA-6 | ↪ | Se traslada a `ops-001` CA-1 (login real desde la app, con el usuario en Neon). |

### Verificación en producción (2026-12-06)

| Criterio | Resultado | Evidencia |
|---|---|---|
| CA-3 | ✅ | El CI de la fusión del PR #8 en `main` (ejecución `47589180314`) pasó `Backend tests`, `Android build` y `Deploy backend to Render`; el paso del *hook* respondió "Despliegue solicitado a Render." En el panel de Render aparece el despliegue nuevo, en *Live*. |
| CA-4 | ✅ | `https://fightec-api.onrender.com/docs` → `200`; `/health/live` → `200 {"status":"ok"}`; `/health` → `200` con `postgres`, `mongo` y `rabbitmq` en `ok`. El log de Render muestra la migración de Alembic y "RabbitMQ conectado". |
| CA-5 | ✅ | Con el token del usuario de prueba en Swagger: `POST /fights` → `"queued"`, y la pelea aparece en `GET /fights/me`, `GET /ranking` y `GET /users/me/stats`. |
| Observación | — | El 2026-12-05, `/health` llegó a responder `degraded` con `mongo: error`; el 2026-12-06 los tres checks están en `ok`. |

## 10. Historial de revisiones

| Versión | Fecha | Autor | Cambio |
|---|---|---|---|
| v0.1 | 2026-12-05 | Persona A (con Claude Code) | Borrador inicial. |
| v0.2 | 2026-12-05 | Persona A (revisión con Claude Code) | Pooler para la app y conexión directa para las migraciones (`MIGRATIONS_DATABASE_URL`, `DEPLOY-07`, CA-7). Trabajo `deploy` en `ci.yml` en lugar de `deploy.yml` (`DEPLOY-04`); sin el secreto, aviso en lugar de fallo. Región `ohio`. `autoDeployTrigger` en lugar del obsoleto `autoDeploy`. La app de Render se instala en el repositorio para usar el Blueprint, con guía para el dueño y un plan B. Contrato v1.0.1 en lugar de v1.1. Orden de las acciones manuales. |
