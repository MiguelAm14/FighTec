# and-006 · Escenarios 16 bits y selector de escenario

| Campo | Valor |
|---|---|
| **Estado** | Implementada |
| **Etiqueta** | `ARENA` |
| **Responsable** | Persona 1 |
| **Revisor** | Persona 2 |
| **Rama** | `feature/android-arenas` |
| **Rúbrica** | App Android (presentación del juego) |
| **Relacionado** | `API_CONTRACT.md` (catálogo de IDs: `arenaId`) · `and-003-screens.md` · `and-005-i18n.md` |

## 1. Contexto
El juego tiene un solo escenario: una foto real de la entrada del ITL (`ed1_entrada.jpg`), que no combina con los luchadores en pixel art. Con fotos del campus se hicieron siete escenarios en estilo 16 bits, con alumnos animando al fondo. Hacen falta en el juego, junto con una forma de elegirlos o de dejar que salga uno al azar.

## 2. Alcance
**Incluye**
- Siete escenarios 16 bits en el catálogo, con nombre propio.
- El escenario actual de la entrada, cambiado a estilo 16 bits y con el mismo ID.
- Dibujar los escenarios sin suavizado, igual que los sprites.
- Un selector de escenario en la pantalla de selección, con la opción "Al azar".

**No incluye**
- Cambios en el backend o en el contrato: `arenaId` ya acepta cualquier entero `≥ 1` (`API_CONTRACT.md`).
- Mostrar el escenario en el historial o en el ranking.
- Traducir los textos nuevos: lo hará `and-005`, junto con el resto de la app. Los nombres de los escenarios son nombres propios y no se traducen (`and-005` §2).
- Animar los escenarios.

## 3. Requisitos

| ID | Requisito |
|---|---|
| `ARENA-01` | `GameCatalog.arenas` tiene siete escenarios con IDs del 1 al 7, sin repetir. El ID 1 sigue siendo la entrada del Tec, así que las peleas ya guardadas con `arenaId = 1` siguen apuntando al mismo lugar. |
| `ARENA-02` | Cada escenario es un PNG de 320×144 px (20:9) en `res/drawable-nodpi/`, sin escalado por densidad. Se dibuja con `FilterQuality.None` en la pelea y en la miniatura del selector, para que los píxeles queden nítidos. |
| `ARENA-03` | La pantalla de selección permite recorrer las opciones con ◀ ▶. Cada opción muestra una miniatura y el nombre. La primera opción es "Al azar" y es la que aparece seleccionada al entrar. La elección se conserva al volver de la pelea a la selección. |
| `ARENA-04` | Con "Al azar", el escenario se elige al tocar "¡PELEAR!", entre todos los del catálogo. La revancha usa el mismo escenario de la pelea anterior. |
| `ARENA-05` | La pelea envía al servidor el `arenaId` del escenario que se jugó, nunca un valor especial para "Al azar". |

**Escenarios**

| ID | Nombre | Archivo | Foto de origen |
|---|---|---|---|
| 1 | Puerta del Tec | `arena_entrada.png` | Entrada principal (la del juego actual) |
| 2 | Pasillo del 19 | `arena_pasillo.png` | Pasillo y árbol del Ed. 19 |
| 3 | Cristal al Atardecer | `arena_cristal.png` | Vestíbulo de cristal del Ed. 19 |
| 4 | Turno Nocturno | `arena_noche.png` | Andador del campus de noche |
| 5 | La Tolvanera | `arena_atletismo.png` | Pista de atletismo con tolvanera |
| 6 | Diamante al Ocaso | `arena_beisbol.png` | Campo de béisbol al atardecer |
| 7 | Lab 404 | `arena_computo.png` | Laboratorio de Cómputo |

## 4. Diseño

**Archivos**
```
app/src/main/res/drawable-nodpi/arena_*.png          # nuevos: los 7 escenarios (320x144)
app/src/main/res/drawable/ed1_entrada.jpg            # se borra: lo reemplaza arena_entrada.png
entities/GameCatalog.kt                               # mod: 7 arenas y randomArena()
ui/FightArenaScreen.kt                                # mod: fondo con FilterQuality.None
ui/CharacterSelectScreen.kt                           # mod: selector con "Al azar"
ui/AppNavigation.kt                                   # mod: resuelve "Al azar" antes de navegar
test/.../entities/GameCatalogTest.kt                  # nuevo
```

**Decisiones**
- **Resolución nativa.** Se guarda el arte a 320×144 y se escala en pantalla sin suavizado. Cada archivo pesa unos 10 a 30 KB, en lugar de unos 60 KB a 1920×864, y se ve igual de nítido. Va en `drawable-nodpi/` porque en `drawable/` Android lo reescalaría con suavizado según la densidad del teléfono.
- **20:9 con margen.** Los escenarios se diseñaron para 20:9. En pantallas 16:9, `ContentScale.Crop` recorta los lados, que solo tienen público y fondo.
- **Zonas libres.** Los alumnos del fondo están detrás de la línea donde pisan los luchadores (90dp desde abajo) y fuera de la franja de los botones.
- **"Al azar" se resuelve en la navegación**, igual que el rival al azar. `CharacterSelectScreen` entrega `arenaId: Int?` (`null` es "Al azar") y `AppNavigation` elige el escenario con `GameCatalog.randomArena()`. Así la ruta `fight/{playerId}/{enemyId}/{arenaId}` y lo que se envía al servidor no cambian (`ARENA-05`).
- **Origen del arte.** Las imágenes se hicieron con un script de Python (Pillow y OpenCV) a partir de fotos del campus. El script recorta, quita personas reconocibles, expande a 20:9, reduce a una paleta de 32 colores con tramado y dibuja encima el pixel art (alumnos, mantas, gradas). El script y las fotos no van en el repositorio.

## 5. Criterios de aceptación
- **CA-1** (`ARENA-01`): **Dado** el catálogo, **entonces** tiene 7 escenarios con IDs del 1 al 7 y nombres distintos, y el ID 1 es "Puerta del Tec".
- **CA-2** (`ARENA-02`): **Dado** cualquier escenario, **cuando** empieza la pelea, **entonces** el fondo llena la pantalla con los píxeles nítidos, sin borrosidad.
- **CA-3** (`ARENA-03`): **Dado** que se abre la selección, **entonces** aparece "Al azar", y ◀ ▶ recorren las 8 opciones en círculo, con miniatura y nombre.
- **CA-4** (`ARENA-04`, `ARENA-05`): **Dado** "Al azar", **cuando** se juegan varias peleas, **entonces** salen escenarios distintos del catálogo, la revancha repite el escenario y el `arenaId` enviado está entre 1 y 7.
- **CA-5** (`ARENA-03`, `ARENA-04`): **Dado** un escenario elegido, **cuando** se pelea, **entonces** la pelea usa ese escenario, y al volver a la selección sigue elegido.

## 6. Seguridad y no funcionales
- **Personas reales.** Las fotos no muestran personas reconocibles: se borraron las que se veían de cerca. Las que quedan miden unos pocos píxeles.
- **Tamaño del APK.** Los 7 PNG suman menos de 200 KB, y se borra `ed1_entrada.jpg` (unos 350 KB).

## 7. Plan de pruebas

| Prueba | Tipo | Criterio que valida |
|---|---|---|
| `GameCatalogTest.arenas_haveSevenUniqueIdsFromOne` | unitaria | CA-1 |
| `GameCatalogTest.arenas_haveDistinctNames` | unitaria | CA-1 |
| `GameCatalogTest.randomArena_returnsCatalogArenas` | unitaria | CA-4 |
| Recorrer el selector y pelear en cada escenario | manual | CA-2, CA-3, CA-5 |
| Varias peleas con "Al azar" y una revancha | manual | CA-4 |

## 8. Tareas
- [x] Spec aprobada
- [x] Imágenes y catálogo (`ARENA-01`, `ARENA-02`)
- [x] Fondo sin suavizado (`ARENA-02`)
- [x] Selector con "Al azar" (`ARENA-03`, `ARENA-04`, `ARENA-05`)
- [x] Pruebas en verde
- [x] Entrada en `docs/PROMPTS.md`
- [x] Estado de la spec actualizado y fila del índice en `docs/specs/README.md`

## 9. Notas de implementación
- **Sin desviaciones de la spec.** Los 7 PNG pesan 136 KB en total; cuatro de ellos tienen 256 colores o menos y se guardaron con paleta indexada, idénticos píxel por píxel al original.
- **Verificación** (2026-12-06), en un emulador Pixel 7 con Android 15 (2400×1080, 20:9), en modo avión y con un token de depuración falso. Así la app entra al menú sin Google y sin llamar a la API de producción.
  - CA-1 y CA-4 (azar): `GameCatalogTest`, 3 pruebas en verde con `./gradlew testDebugUnitTest assembleDebug`.
  - CA-3: "Al azar" aparece al entrar, y ◀ ▶ recorren las 8 opciones en círculo, con miniatura y nombre.
  - CA-2: "Diamante al Ocaso" llena la pantalla, con los píxeles nítidos.
  - CA-5: la revancha repite el escenario, y al volver con "atrás" el escenario sigue elegido.
  - CA-4 (en el emulador): seis peleas con "Al azar" dieron Puerta del Tec, Cristal al Atardecer (dos veces), Pasillo del 19, Lab 404 y La Tolvanera. En la tabla `pending_fights`, la pelea de béisbol quedó con `arenaId = 6` y una al azar en La Tolvanera con `arenaId = 5`.
- **Pendiente:** no se probó en un teléfono 16:9, donde `ContentScale.Crop` recorta un poco los lados.
- **Entorno local:** Gradle tomaba el JRE de la extensión de Java de VS Code, que no trae `jlink`, y fallaba la compilación. Se compiló con el JDK 25 que Gradle descarga en `~/.gradle/jdks`. Esto no afecta al CI.

## 10. Historial de revisiones

| Versión | Fecha | Autor | Cambio |
|---|---|---|---|
| v0.1 | 2026-12-06 | Persona 1 (con Claude Code) | Borrador inicial, aprobado por Persona 1 a partir de los escenarios que eligió. Persona 2 lo revisa en el PR. |
| v0.2 | 2026-12-06 | Persona 1 (con Claude Code) | Implementada: tareas marcadas y notas de verificación. Los requisitos no cambian. |
