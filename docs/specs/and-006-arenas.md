# and-006 · Escenarios 16 bits, selector de escenario y tamaño de los luchadores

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
- Emparejar el tamaño de los sprites de los luchadores, que sobre los escenarios nuevos se notaba muy distinto.

**No incluye**
- Cambios en el backend o en el contrato: `arenaId` ya acepta cualquier entero `≥ 1` (`API_CONTRACT.md`).
- Mostrar el escenario en el historial o en el ranking.
- Traducir los textos nuevos: lo hará `and-005`, junto con el resto de la app. Los nombres de los escenarios también se traducen, desde `and-005` v0.4 (`I18N-08`).
- Animar los escenarios.

## 3. Requisitos

| ID | Requisito |
|---|---|
| `ARENA-01` | `GameCatalog.arenas` tiene siete escenarios con IDs del 1 al 7, sin repetir. El ID 1 sigue siendo la entrada del Tec, así que las peleas ya guardadas con `arenaId = 1` siguen apuntando al mismo lugar. |
| `ARENA-02` | Cada escenario es un PNG de 320×144 px (20:9) en `res/drawable-nodpi/`, sin escalado por densidad. Se dibuja con `FilterQuality.None` en la pelea y en la miniatura del selector, para que los píxeles queden nítidos. |
| `ARENA-03` | La pantalla de selección permite recorrer las opciones con ◀ ▶. Cada opción muestra una miniatura y el nombre. La primera opción es "Al azar" y es la que aparece seleccionada al entrar. La elección se conserva al volver de la pelea a la selección. |
| `ARENA-04` | Con "Al azar", el escenario se elige al tocar "¡PELEAR!", entre todos los del catálogo. La revancha usa el mismo escenario de la pelea anterior. |
| `ARENA-05` | La pelea envía al servidor el `arenaId` del escenario que se jugó, nunca un valor especial para "Al azar". |
| `ARENA-06` | Los luchadores se ven de estatura parecida y con los pies sobre la misma línea, en la pelea, en la selección y en la victoria. Cada sprite es un PNG cuadrado, sin margen de sobra arriba o a los lados, con los pies a 2% del borde de abajo. Los píxeles del dibujo no se reescalan. En la pelea, el sprite se dibuja 1.3 veces más grande que el cuadro del luchador, con los pies en el mismo lugar. Los alcances y los golpes no cambian. |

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
ui/FightArenaScreen.kt                                # mod: fondo con FilterQuality.None y sprites x1.3 (ARENA-06)
ui/CharacterSelectScreen.kt                           # mod: selector con "Al azar"
ui/AppNavigation.kt                                   # mod: resuelve "Al azar" antes de navegar
app/src/main/res/drawable/{lamia,ulloa,oswi,oswi_qt,chespi}_*.png  # mod: lienzo cuadrado y ajustado (ARENA-06)
test/.../entities/GameCatalogTest.kt                  # nuevo
```

**Decisiones**
- **Resolución nativa.** Se guarda el arte a 320×144 y se escala en pantalla sin suavizado. Cada archivo pesa unos 10 a 30 KB, en lugar de unos 60 KB a 1920×864, y se ve igual de nítido. Va en `drawable-nodpi/` porque en `drawable/` Android lo reescalaría con suavizado según la densidad del teléfono.
- **20:9 con margen.** Los escenarios se diseñaron para 20:9. En pantallas 16:9, `ContentScale.Crop` recorta los lados, que solo tienen público y fondo.
- **Zonas libres.** Los alumnos del fondo están detrás de la línea donde pisan los luchadores (90dp desde abajo) y fuera de la franja de los botones.
- **"Al azar" se resuelve en la navegación**, igual que el rival al azar. `CharacterSelectScreen` entrega `arenaId: Int?` (`null` es "Al azar") y `AppNavigation` elige el escenario con `GameCatalog.randomArena()`. Así la ruta `fight/{playerId}/{enemyId}/{arenaId}` y lo que se envía al servidor no cambian (`ARENA-05`).
- **Tamaño de los luchadores.** Cada sprite tenía un lienzo y un margen distintos: Lamia ocupaba el 62% del cuadro y flotaba un 19% sobre el piso, mientras que Chespi y Captain QT ocupaban el 97%. Como `FighterSprite` ajusta cada imagen a un cuadro del mismo tamaño, el margen decidía la estatura. Se recortó el espacio vacío y se puso cada figura en un lienzo cuadrado cuyo lado sale de la altura deseada: unos 0.80 a 0.88 del cuadro de pie, y más en las poses con brazos o accesorios arriba, para que el cuerpo no cambie de tamaño entre poses.
- **Luchadores más grandes solo a la vista.** `FighterSprite` dibuja el sprite a `SPRITE_SCALE = 1.3` del cuadro (`FIGHTER_WIDTH`), centrado en el mismo punto y con los pies en la misma línea. Los golpes se calculan con la distancia entre los luchadores, no con el dibujo, así que el juego se siente igual. No se usó más de 1.3 porque, en lo más alto del salto, la cabeza saldría de la pantalla.
- **Origen del arte.** Las imágenes se hicieron con un script de Python (Pillow y OpenCV) a partir de fotos del campus. El script recorta, quita personas reconocibles, expande a 20:9, reduce a una paleta de 32 colores con tramado y dibuja encima el pixel art (alumnos, mantas, gradas). El script y las fotos no van en el repositorio.

## 5. Criterios de aceptación
- **CA-1** (`ARENA-01`): **Dado** el catálogo, **entonces** tiene 7 escenarios con IDs del 1 al 7 y nombres distintos, y el ID 1 es "Puerta del Tec".
- **CA-2** (`ARENA-02`): **Dado** cualquier escenario, **cuando** empieza la pelea, **entonces** el fondo llena la pantalla con los píxeles nítidos, sin borrosidad.
- **CA-3** (`ARENA-03`): **Dado** que se abre la selección, **entonces** aparece "Al azar", y ◀ ▶ recorren las 8 opciones en círculo, con miniatura y nombre.
- **CA-4** (`ARENA-04`, `ARENA-05`): **Dado** "Al azar", **cuando** se juegan varias peleas, **entonces** salen escenarios distintos del catálogo, la revancha repite el escenario y el `arenaId` enviado está entre 1 y 7.
- **CA-5** (`ARENA-03`, `ARENA-04`): **Dado** un escenario elegido, **cuando** se pelea, **entonces** la pelea usa ese escenario, y al volver a la selección sigue elegido.
- **CA-6** (`ARENA-06`): **Dado** cualquier par de luchadores, **cuando** pelean o aparecen en la selección, **entonces** se ven de estatura parecida y ninguno flota sobre la línea del piso.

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
| Hoja con los 15 sprites sobre la línea del piso, y selección y pelea en el emulador | manual | CA-6 |

## 8. Tareas
- [x] Spec aprobada
- [x] Imágenes y catálogo (`ARENA-01`, `ARENA-02`)
- [x] Fondo sin suavizado (`ARENA-02`)
- [x] Selector con "Al azar" (`ARENA-03`, `ARENA-04`, `ARENA-05`)
- [x] Tamaño de los luchadores (`ARENA-06`)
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
- CA-6: en la selección los cinco luchadores se ven de la misma estatura, y en la pelea Lamia y Ulloa quedan parejos. Con la escala de 1.3, Oswaldo y Ulloa ocupan cerca de un tercio del alto de la pantalla y los controles no los tapan. Los sprites siguen en `drawable/`, sin cambiar de carpeta, para no tocar cómo los decodifica Android.
- **Pendiente:** no se probó en un teléfono 16:9, donde `ContentScale.Crop` recorta un poco los lados.
- **Entorno local:** Gradle tomaba el JRE de la extensión de Java de VS Code, que no trae `jlink`, y fallaba la compilación. Se compiló con el JDK 25 que Gradle descarga en `~/.gradle/jdks`. Esto no afecta al CI.

## 10. Historial de revisiones

| Versión | Fecha | Autor | Cambio |
|---|---|---|---|
| v0.1 | 2026-12-06 | Persona 1 (con Claude Code) | Borrador inicial, aprobado por Persona 1 a partir de los escenarios que eligió. Persona 2 lo revisa en el PR. |
| v0.2 | 2026-12-06 | Persona 1 (con Claude Code) | Implementada: tareas marcadas y notas de verificación. Los requisitos no cambian. |
| v0.3 | 2026-12-06 | Persona 1 (con Claude Code) | Se agrega `ARENA-06` (tamaño de los luchadores), a pedido de Persona 1 al ver los escenarios en el emulador. |
| v0.4 | 2026-12-06 | Persona 1 (con Claude Code) | `ARENA-06`: los luchadores se dibujan 1.3 veces más grandes en la pelea, a pedido de Persona 1. |
| v0.5 | 2026-12-07 | Persona 1 (con Claude Code) | §2: los nombres de los escenarios ya se traducen (`and-005`, `I18N-08`). Los requisitos de esta spec no cambian. |
