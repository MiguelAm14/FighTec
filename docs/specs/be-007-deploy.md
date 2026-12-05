# be-007 · Despliegue en Render con despliegue continuo desde `main`

| Campo | Valor |
|---|---|
| **Estado** | Borrador |
| **Etiqueta** | `DEPLOY` |
| **Responsable** | Persona A |
| **Revisor** | Persona A (aprobación de la spec) · Persona C (PR: el flujo de GitHub Actions es su área) · Persona B (PR) |
| **Rama** | `chore/backend-deploy` (sale de `main`) |
| **Rúbrica** | API Cloud & Swagger (15): API y Swagger públicos · BD Cloud (10): Neon en producción · CI/CD (+3): despliegue automático al fusionar en `main` |
| **Relacionado** | `API_CONTRACT.md` §5.7 · `be-002` (§4, "Pendientes para `be-007`") · `be-003` (`GOOGLE_CLIENT_ID`) · `be-005` (Atlas) · `be-006` (CloudAMQP) · `.github/workflows/ci.yml` (Persona C) |

## 1. Contexto
La API, PostgreSQL (Neon), MongoDB (Atlas) y RabbitMQ (CloudAMQP) funcionan en local y las tres nubes ya están creadas. Falta publicar la API en Render, con Swagger accesible para la app, el profesor y la demo, y que cada fusión en `main` la despliegue sola si las pruebas pasan. Esta spec también resuelve los 5 pendientes que dejó `be-002`.

## 2. Alcance
**Incluye**
- `render.yaml` (Blueprint) con el servicio, sus comandos y sus variables.
- Un *health check* de *liveness* para Render.
- Un flujo de GitHub Actions que, en cada *push* a `main` que toque el backend, corre las pruebas y despliega.
- La sección de despliegue del README del backend, con el usuario de prueba de producción.

**No incluye**
- Desplegar desde otras ramas o *previews* por PR: solo `main`, por ahora.
- La URL pública en el contrato y la colección de Postman: van en el lote de entrega del backend.
- Crear el Web Client ID de Google: lo hace el equipo; esta spec solo lo recibe en `GOOGLE_CLIENT_ID`.

## 3. Requisitos

| ID | Requisito |
|---|---|
| `DEPLOY-01` | `render.yaml` en la raíz define un servicio web `fightec-api`: plan gratuito, `rootDir: backend`, región igual a la de Neon, Atlas y CloudAMQP, instalación con `pip install -r requirements.txt`, *health check* en `/health/live` y **despliegue automático de Render desactivado** (lo dispara el flujo de `DEPLOY-04`). |
| `DEPLOY-02` | **Arranque:** `alembic upgrade head` y, si termina bien, `uvicorn app.main:create_app --factory` en `0.0.0.0:$PORT`, con `--loop asyncio` y aceptando los *headers* del proxy de Render. Si la migración falla, el servicio no arranca. |
| `DEPLOY-03` | **Variables:** `ENVIRONMENT=production`, `PYTHON_VERSION` completa (igual a `backend/.python-version` más el parche), `MONGODB_DB=fightec` y `LOG_LEVEL=INFO` fijas en `render.yaml`. `JWT_SECRET` la genera Render. `DATABASE_URL`, `MONGODB_URI`, `RABBITMQ_URL` y `GOOGLE_CLIENT_ID` se cargan a mano en Render (`sync: false`), nunca en el repositorio. |
| `DEPLOY-04` | **Flujo `.github/workflows/deploy.yml`:** se ejecuta en cada *push* a `main` que cambie `backend/**`, `render.yaml` o el propio flujo. Un trabajo corre `pytest`. Si pasa, otro llama al *deploy hook* de Render guardado en el secreto `RENDER_DEPLOY_HOOK_URL`. Si el secreto falta, el trabajo falla con un mensaje claro. Nunca imprime el *hook*. Dos despliegues no corren a la vez, y uno en curso no se cancela. |
| `DEPLOY-05` | `GET /health/live` responde `200` con `{"status": "ok"}` **sin consultar ninguna dependencia**. `GET /health` no cambia: sigue informando PostgreSQL, MongoDB y RabbitMQ (contrato §5.7). |
| `DEPLOY-06` | **README del backend, sección "Despliegue":** crear el servicio desde el Blueprint, cargar las variables, crear el *deploy hook* y su secreto en GitHub, crear un usuario de prueba en producción y "despertar" el servicio antes de la demo. |

## 4. Diseño

**Archivos**
```
render.yaml                         # nuevo (raíz: Render busca el Blueprint ahí)
.github/workflows/deploy.yml        # nuevo (ci.yml de Persona C no cambia)
backend/app/routers/health.py       # mod: GET /health/live
backend/requirements-dev.txt        # mod: PyYAML, para la prueba de render.yaml y deploy.yml
backend/README.md                   # mod: sección "Despliegue"
docs/API_CONTRACT.md                # mod: §5.7 dice qué ruta usa Render (v1.1, sin cambios para la app)
```

**Decisiones (resuelven los pendientes de `be-002`)**
1. **`--loop asyncio`** (pendiente 1): no hace falta comprobar si psycopg funciona con uvloop. El loop estándar es el que prueban las pruebas, y el rendimiento extra no importa en este proyecto.
2. **`/health/live` como *health check* de Render** (pendientes 2 y 3): Render lo consulta cada pocos segundos. Si fuera `/health`, el `SELECT 1` mantendría Neon despierto, y una BD caída haría que Render reiniciara la API sin arreglar nada. `/health` sigue siendo el que se abre antes de la demo. Es una ruta nueva y no rompe nada; el contrato solo cambia una frase de §5.7.
3. **Una sola `DATABASE_URL`, la conexión directa de Neon** (pendiente 4), para la app y para las migraciones. Alembic necesita la conexión directa. La API usa a lo sumo 10 conexiones (`pool_size` 5 + `max_overflow` 5), muy por debajo del límite de Neon. Dos variables complicarían el arranque sin ganar nada con una sola instancia.
4. **`PYTHON_VERSION=3.14.4`** (pendiente 5): la misma versión que se usa en local; `backend/.python-version` sigue en `3.14` para el CI.
5. **Migrar en el arranque**, porque el plan gratuito de Render no tiene *pre-deploy command*. Con la BD al día, `alembic upgrade head` tarda menos de un segundo y no hace nada. Contra: si Neon no responde al arrancar, el servicio no inicia y Render reintenta. Es aceptable, porque sin BD la API tampoco podría guardar peleas.
6. **Flujo propio en lugar de modificar `ci.yml`:** no toca el archivo de Persona C, y el despliegue depende solo de las pruebas del backend, no del *build* de Android. Repite `pytest` en los *push* a `main`, aproximadamente un minuto más.
7. **Despliegue con *deploy hook*** y el automático de Render desactivado: así Render nunca despliega un commit cuyas pruebas fallaron. El *hook* es una URL secreta; quien la tenga puede disparar despliegues, por eso va en un secreto de GitHub.
8. **`JWT_SECRET` generado por Render** (`generateValue`, 256 bits): nadie tiene que inventarlo. Para crear el usuario de prueba de producción, se copia desde el panel de Render (`DEPLOY-06`).

**Prueba nueva:** `test_deploy_config.py` lee `render.yaml` y `deploy.yml` y comprueba lo que, si se rompe, solo se notaría al desplegar:
- `render.yaml` declara todas las variables obligatorias en producción (`PRODUCTION_REQUIRED` de `config.py`) y ningún secreto con valor;
- el *health check* apunta a una ruta que existe;
- el arranque migra antes de iniciar uvicorn, con `--loop asyncio`;
- `PYTHON_VERSION` coincide con `backend/.python-version`;
- el flujo solo corre en `main` y despliega solo si `pytest` pasa.

**Pruebas existentes que cambian:** ninguna.

## 5. Criterios de aceptación
- **CA-1** (`DEPLOY-05`): **Dado** la app con PostgreSQL, MongoDB y RabbitMQ caídos, **cuando** se pide `GET /health/live`, **entonces** `200` con `{"status": "ok"}`, mientras `GET /health` responde `503`.
- **CA-2** (`DEPLOY-01` a `DEPLOY-03`): **Dado** `render.yaml`, **entonces** cumple lo que comprueba `test_deploy_config.py`.
- **CA-3** (`DEPLOY-04`): **Dado** `deploy.yml`, **entonces** se dispara solo con *push* a `main` y las rutas del backend, el despliegue depende de `pytest`, y el *hook* sale del secreto. *(Comprobación manual: un push a `main` muestra los dos trabajos en verde en Actions y un despliegue nuevo en Render.)*
- **CA-4** (`DEPLOY-01` a `DEPLOY-03`): *(Manual, tras el primer despliegue.)* **Dado** el servicio en Render, **entonces** `https://<servicio>.onrender.com/docs` abre Swagger, `/health` responde `200` con los tres checks en `ok`, y el log muestra la migración y "RabbitMQ conectado".
- **CA-5** (`DEPLOY-06`): *(Manual.)* **Dado** un usuario de prueba creado contra producción, **cuando** se usa su token en Swagger, **entonces** `POST /fights` → `"queued"` y la pelea aparece en `GET /fights/me`, `GET /ranking` y `GET /users/me/stats`.
- **CA-6** (`be-003` CA-7): *(Manual, cuando exista el Web Client ID.)* **Dado** un `idToken` real obtenido desde la app, **cuando** se llama a `POST /auth/google` en producción, **entonces** `200` y el usuario aparece en Neon.

## 6. Seguridad
- Ningún secreto en el repositorio: `render.yaml` solo declara los nombres (`sync: false`) o pide a Render que genere el valor.
- El *deploy hook* vive solo en el secreto de GitHub y en Render; el flujo nunca lo imprime.
- El flujo tiene permisos de solo lectura sobre el repositorio.
- Atlas permite conexiones desde `0.0.0.0/0` (Render gratis no tiene IP fija): la protección es la contraseña y TLS, ya documentado en la guía de Atlas.

## 7. Plan de pruebas

| Prueba | Criterio |
|---|---|
| `test_health_live_ignores_dependencies` | CA-1 |
| `test_render_blueprint` / `test_deploy_workflow` (`test_deploy_config.py`) | CA-2, CA-3 |
| Push a `main` y panel de Render | CA-3, CA-4 (manual) |
| Usuario de prueba en producción | CA-5 (manual) |
| Login real desde la app | CA-6 (manual) |

## 8. Tareas
- [ ] `/health/live`, `render.yaml`, `deploy.yml` y su prueba (`DEPLOY-01` a `DEPLOY-05`)
- [ ] README y contrato (`DEPLOY-06`)
- [ ] Primer despliegue y CA-4, CA-5 (Persona A; necesita las acciones del equipo de §9)
- [ ] Entrada en `docs/PROMPTS.md`, estado de la spec e índice

**Commits previstos (3):** la spec, la funcionalidad con sus pruebas y la documentación, y el registro con los resultados del despliegue.

## 9. Notas de implementación
**Acciones fuera del código** (no las puede hacer la IA):
- **Persona A:** crear el servicio en Render desde el Blueprint y cargar las 4 variables manuales; crear el *deploy hook*.
- **MiguelAm14 (dueño del repositorio):** autorizar la app de Render en GitHub sobre el repositorio (si es privado) y crear el secreto `RENDER_DEPLOY_HOOK_URL` (**Settings → Secrets and variables → Actions**).
- **Equipo:** el Web Client ID de Google para `GOOGLE_CLIENT_ID`. Sin él, la app no arranca en producción (`AUTH-07`).

El resto se llena al terminar.

## 10. Historial de revisiones

| Versión | Fecha | Autor | Cambio |
|---|---|---|---|
| v0.1 | 2026-12-05 | Persona A (con Claude Code) | Borrador inicial. |
