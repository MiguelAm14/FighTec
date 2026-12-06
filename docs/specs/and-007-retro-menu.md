# and-007 · Menú de inicio estilo 16 bits

| Campo | Valor |
|---|---|
| **Estado** | Implementada |
| **Etiqueta** | `MENU` |
| **Responsable** | Persona 1 |
| **Revisor** | Persona 2 |
| **Rama** | `feature/android-arenas` (la comparte con `and-006`; las dos son de interfaz) |
| **Rúbrica** | App Android (presentación del juego) |
| **Relacionado** | `and-003-screens.md` (menú) · `and-005-i18n.md` (textos) · `and-006-arenas.md` (escenarios y sprites) |

## 1. Contexto
El menú de inicio era texto y botones de Material sobre un fondo liso. Con los escenarios y los luchadores en pixel art (`and-006`), no parecía la pantalla de título de un juego. Persona 1 pidió que el menú se viera más de juego y en estilo 16 bits.

## 2. Alcance
**Incluye**
- Pantalla de título: un escenario de fondo, el logo en pixel art y dos luchadores.
- Una fuente pixel y un botón pixelado, reutilizables en otras pantallas.

**No incluye**
- Cambiar las otras pantallas (selección, ranking, historial, perfil, victoria). Pueden usar después `PixelButton` y `PixelFont`.
- Traducir los textos: lo hará `and-005`. La fuente tiene acentos, ñ, ¡ y ¿, así que no estorba.
- Música o sonidos.

## 3. Requisitos

| ID | Requisito |
|---|---|
| `MENU-01` | El fondo es un escenario del catálogo elegido al azar, oscurecido arriba y abajo y con líneas de barrido (*scanlines*). A los lados hay dos luchadores distintos elegidos al azar, frente a frente. |
| `MENU-02` | El título es un logo "FIGHTEC" en pixel art (PNG de 176×30 en `drawable-nodpi`), escalado por un número entero y sin suavizado. Debajo va "TORNEO ARCADE ESCOLAR" en la fuente pixel. |
| `MENU-03` | Los botones son pixelados: borde grueso, esquinas recortadas, un canto claro y uno oscuro. Al presionarlos se hunden en su base. Junto a JUGAR parpadea un cursor ▶ cada 0.5 s, sin transición suave. |
| `MENU-04` | El menú conserva sus cuatro acciones y destinos (JUGAR, RANKING, HISTORIAL, PERFIL) y sigue reenviando las peleas pendientes cada vez que se vuelve a él (`and-004`). |
| `MENU-05` | La fuente Press Start 2P (SIL Open Font License 1.1) va en `res/font/`, y su licencia en `assets/licenses/PressStart2P-OFL.txt`, dentro del APK. |

## 4. Diseño

**Archivos**
```
ui/Retro.kt                                  # nuevo: PixelFont, pixelTextStyle, PixelButton, Modifier.scanlines
ui/MenuScreen.kt                             # mod: pantalla de título
res/font/press_start_2p.ttf                  # nuevo
res/drawable-nodpi/menu_logo.png             # nuevo: logo 176x30
assets/licenses/PressStart2P-OFL.txt         # nuevo: licencia de la fuente
```

**Decisiones**
- **Fuente y no imágenes para los textos.** `and-005` va a traducir los textos, así que los botones y el subtítulo son texto con una fuente pixel. Solo el logo es imagen, porque "FIGHTEC" es el nombre del juego y no se traduce.
- **Press Start 2P.** Es una fuente pixel libre (OFL), de Google Fonts, diseñada sobre una cuadrícula de 8 px. Cubre el español.
- **Logo.** Se generó con un script de Python a partir de la misma fuente, a 3× su cuadrícula: letras inclinadas, degradado por bandas de amarillo a naranja, contorno oscuro y extrusión 3D. El script no va en el repositorio.
- **Escala entera del logo.** `PixelLogo` calcula cuántas veces cabe el logo en el 52% del ancho y usa ese número entero, para que todos los píxeles del arte midan lo mismo.
- **Botón sin *ripple*.** El hundimiento del botón ya indica el toque. Mantiene `Role.Button` para la accesibilidad.
- **Escenario y luchadores con `remember`.** Se eligen al abrir el menú y no cambian al volver de otra pantalla.

## 5. Criterios de aceptación
- **CA-1** (`MENU-01`): **Dado** que se abre la app, **entonces** el menú muestra un escenario y dos luchadores distintos mirándose, y al reabrir la app pueden ser otros.
- **CA-2** (`MENU-02`): **Dado** el menú, **entonces** el logo se ve nítido, con píxeles parejos, y el subtítulo está en fuente pixel.
- **CA-3** (`MENU-03`): **Dado** el menú, **cuando** se mantiene presionado un botón, **entonces** se hunde, y el cursor junto a JUGAR parpadea.
- **CA-4** (`MENU-04`): **Dado** el menú, **cuando** se toca cada botón, **entonces** abre la misma pantalla que antes.
- **CA-5** (`MENU-05`): **Dado** el APK, **entonces** incluye la fuente y `assets/licenses/PressStart2P-OFL.txt`.

## 6. Seguridad y no funcionales
- **Licencia.** La OFL permite incluir la fuente en una app, con su licencia. No se vende la fuente sola ni se usa su nombre reservado para otra fuente.
- **Tamaño del APK.** La fuente pesa 116 KB y el logo menos de 2 KB.

## 7. Plan de pruebas

| Prueba | Tipo | Criterio que valida |
|---|---|---|
| Abrir la app varias veces y ver el menú | manual | CA-1, CA-2 |
| Mantener presionado un botón; ver el cursor | manual | CA-3 |
| Tocar cada botón | manual | CA-4 |
| Revisar el contenido del APK | manual | CA-5 |

## 8. Tareas
- [x] Spec aprobada
- [x] Fuente, licencia y logo (`MENU-02`, `MENU-05`)
- [x] `Retro.kt` con el botón pixelado (`MENU-03`)
- [x] Pantalla de título (`MENU-01`, `MENU-04`)
- [x] Pruebas en verde
- [x] Entrada en `docs/PROMPTS.md`
- [x] Estado de la spec actualizado y fila del índice en `docs/specs/README.md`

## 9. Notas de implementación
- **Verificación** (2026-12-06), en el emulador Pixel 7 de `and-006` (modo avión, token de depuración falso):
  - CA-1 y CA-2: el menú mostró "Diamante al Ocaso" con Oswaldo frente a Ulloa, y después frente a Chespi. El logo se ve nítido.
  - CA-3: RANKING se hunde mientras se mantiene presionado, y el cursor parpadea.
  - CA-4: al soltar RANKING se abrió el ranking, y "atrás" regresó al menú.
- La flecha ▶ de la fuente se veía deforme, así que el cursor se dibuja con un `Canvas`, como un triángulo de 7×13 píxeles.
- CA-5: `unzip -l` del APK lista `res/font/press_start_2p.ttf`, `assets/licenses/PressStart2P-OFL.txt` y `menu_logo.png`.
- **Pendiente:** no se probó en un teléfono 16:9.

## 10. Historial de revisiones

| Versión | Fecha | Autor | Cambio |
|---|---|---|---|
| v0.1 | 2026-12-06 | Persona 1 (con Claude Code) | Spec a partir del pedido de Persona 1, aprobada por Persona 1. Persona 2 la revisa en el PR. |
| v0.2 | 2026-12-06 | Persona 1 (con Claude Code) | Implementada, con notas de verificación. |
