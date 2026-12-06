# ops-005 · Llave de firma compartida

| Campo | Valor |
|---|---|
| **Estado** | Implementada (v0.2) |
| **Etiqueta** | `KEY` |
| **Responsable** | Persona 2 |
| **Revisor** | Persona 1 |
| **Rama** | `docs/backend-handoff` (PR #17, ya fusionado) |
| **Rúbrica** | Login con Google (15) · Git (15) |
| **Relacionado** | `ops-001-google-sign-in.md` (§2 y §6) · `.github/workflows/release.yml` · `docs/PLAN.md` §8.3 |

## 1. Contexto
El login con Google falla con `[28444]` porque Google solo reconoce la app si el APK está firmado con una llave cuyo SHA-1 esté registrado en el cliente Android de Google Cloud. Hoy cada computadora genera su propia llave de *debug*, así que cada una tiene un SHA-1 distinto, y el APK que publica el CI se firma con otra llave nueva en cada ejecución. Resultado: el login solo funciona en la máquina cuyo SHA-1 se registró, y nunca en el APK descargado de *Releases*.

## 2. Alcance
**Incluye**
- Una llave de *debug* propia del proyecto, versionada en el repositorio.
- Configurar la compilación `debug` para firmar con ella, en cualquier máquina y en el CI.

**No incluye**
- Firmar para Google Play (no se publica en la tienda).
- Cambiar el flujo de login (`ops-001`) ni el workflow `release.yml`: ya compila con `assembleDebug`.
- Registrar el SHA-1 en Google Cloud: lo hace quien administra el proyecto de Google Cloud.

## 3. Requisitos

| ID | Requisito |
|---|---|
| `KEY-01` | Existe `app/fightec-debug.keystore` en el repositorio (alias `fightec`, contraseñas `android`), creada solo para este proyecto. |
| `KEY-02` | `app/build.gradle.kts` define `signingConfigs.debug` con esa llave. Cualquier compilación `debug` (Android Studio, `./gradlew assembleDebug` o el CI) produce el **mismo SHA-1**. |
| `KEY-03` | El SHA-1 queda anotado en esta spec (§9) para que se registre en el cliente Android de Google Cloud. No es un secreto. |
| `KEY-04` | La llave **solo** sirve para *debug*: no se usa para `release` ni para ninguna tienda. |

## 4. Diseño

**Archivos**
```
app/fightec-debug.keystore                  # nuevo
app/build.gradle.kts                        # mod: signingConfigs.debug
docs/specs/ops-001-google-sign-in.md        # mod: ya no es "fuera de alcance"
docs/specs/README.md                        # mod: fila nueva
```

**Creación de la llave (una sola vez)**
```bash
keytool -genkeypair -v -keystore app/fightec-debug.keystore -alias fightec \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -storepass android -keypass android -dname "CN=FighTec Debug, O=FighTec, C=MX"
```

**Configuración**
```kotlin
signingConfigs {
    getByName("debug") {
        storeFile = file("fightec-debug.keystore")
        storePassword = "android"
        keyAlias = "fightec"
        keyPassword = "android"
    }
}
```

**Decisión:** la llave va en el repositorio, sin secretos de GitHub. Así quien haga `git pull` firma igual, y el CI también, sin pasar archivos por privado. A cambio, cualquiera que vea el repositorio puede firmar un APK con ella; en un proyecto escolar sin publicación en tienda eso no tiene consecuencias.

## 5. Criterios de aceptación
- **CA-1** (`KEY-01`, `KEY-02`): **Dado** el repositorio clonado en dos máquinas, **cuando** se ejecuta `./gradlew signingReport`, **entonces** la variante `debug` muestra el mismo SHA-1 en las dos.
- **CA-2** (`KEY-02`): **Dado** un APK descargado de *Releases*, **cuando** se revisa con `apksigner verify --print-certs`, **entonces** su SHA-1 es el de `KEY-03`.
- **CA-3** (`KEY-03`): **Dado** el SHA-1 registrado en Google Cloud, **cuando** se instala el APK de *Releases* en un teléfono con cuenta de Google y se toca el botón, **entonces** el usuario llega al menú (cierra `ops-001` CA-1).

## 6. Seguridad y no funcionales
- La llave es de *debug*: identifica la app ante Google, no protege datos. No se reutiliza para ninguna otra app.
- Si algún día se publica en una tienda, se crea otra llave de *release* que **no** se sube al repositorio.
- Quien tenga instalada una versión firmada con otra llave debe desinstalarla antes de instalar la nueva: Android no deja actualizar encima.
- Sigue sin subirse ningún token, `.env` ni cadena de conexión.

## 7. Plan de pruebas

| Prueba | Tipo | Criterio |
|---|---|---|
| `./gradlew signingReport` en dos máquinas | manual | CA-1 |
| `apksigner verify --print-certs` sobre el APK de *Releases* | manual | CA-2 |
| Login con Google en un teléfono con el APK de *Releases* | manual | CA-3 |

## 8. Tareas
- [x] Spec aprobada (PR #17)
- [x] Crear la llave y configurar `signingConfigs.debug` (`KEY-01`, `KEY-02`)
- [x] Anotar el SHA-1 en §9 (`KEY-03`)
- [x] Actualizar `ops-001` (alcance y notas)
- [x] Entrada en `docs/PROMPTS.md`
- [x] Estado de la spec actualizado y fila del índice en `docs/specs/README.md`

## 9. Notas de implementación
1. **SHA-1 de la llave (`KEY-03`)** para registrar en el cliente Android de Google Cloud, con el paquete `com.example.fightec`:
   ```
   SHA-1:   8F:28:E9:97:D5:D4:E9:A3:C6:84:41:97:E2:D4:8F:0C:49:72:18:C7
   SHA-256: A2:76:C1:FB:C6:98:72:CF:32:B1:F8:AF:A5:88:54:83:BB:77:24:FF:F4:2A:AD:ED:8C:B9:5B:01:2F:0B:1B:D3
   ```
   Válida hasta el 2054-04-23.
2. `./gradlew :app:signingReport` muestra ese SHA-1 en la variante `debug`, y `apksigner verify --print-certs` sobre el `app-debug.apk` recién compilado da el mismo (`CN=FighTec Debug`).
3. `release.yml` no cambia: ya compila con `assembleDebug`, así que el APK de *Releases* sale con esta llave.
4. **SHA-1 registrado en Google Cloud** en el cliente Android existente (se editó, no se creó otro). Verificado en el emulador (2026-12-06): el login con Google responde `200` con un APK compilado en local con la llave compartida.
5. **Pendiente:** la prueba con el APK de *Releases* en un teléfono (CA-2 y CA-3) cuando exista el tag `v1.0.0`, y confirmar con la otra persona del equipo que su `signingReport` da el mismo SHA-1 (CA-1).
6. Quien tenga instalada una versión firmada con otra llave debe desinstalarla antes de instalar la nueva.

## 10. Historial de revisiones

| Versión | Fecha | Autor | Cambio |
|---|---|---|---|
| v0.1 | 2026-12-06 | Persona 2 y Persona 1 (con Claude Code) | Borrador inicial. |
| v0.2 | 2026-12-06 | Persona 2 (con Claude Code) | Implementada. SHA-1 registrado en Google Cloud y login probado en el emulador. |
