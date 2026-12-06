# and-007 · Interfaz estilo 16 bits (menú y demás pantallas)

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
El menú de inicio era texto y botones de Material sobre un fondo liso. Con los escenarios y los luchadores en pixel art (`and-006`), no parecía la pantalla de título de un juego. Persona 1 pidió que el menú se viera más de juego y en estilo 16 bits. Después de verlo, pidió llevar el mismo estilo a las demás pantallas, y que los luchadores del menú se miraran de frente.

## 2. Alcance
**Incluye**
- Pantalla de título: un escenario de fondo, el logo en pixel art y dos luchadores.
- Piezas compartidas: fuente pixel, botón pixelado, panel, flechas, barra de carga y avatar.
- El mismo estilo en el login, la selección, el ranking, el historial, el perfil, la victoria y la pelea.
- Corregir hacia dónde mira Oswaldo: sus sprites miran a la izquierda, pero el catálogo decía lo contrario.

**No incluye**
- Traducir los textos: lo hará `and-005`. La fuente tiene acentos, ñ, ¡ y ¿, así que no estorba.
- Música o sonidos.

## 3. Requisitos

| ID | Requisito |
|---|---|
| `MENU-01` | El fondo es un escenario del catálogo elegido al azar, oscurecido arriba y abajo y con líneas de barrido (*scanlines*). A los lados hay dos luchadores distintos elegidos al azar, que se miran de frente. Para eso, `facesRight` de cada personaje en `GameCatalog` dice hacia dónde mira de verdad su sprite: Oswaldo mira a la izquierda. |
| `MENU-02` | El título es un logo "FIGHTEC" en pixel art (PNG de 176×30 en `drawable-nodpi`), escalado por un número entero y sin suavizado. Debajo va "TORNEO ARCADE ESCOLAR" en la fuente pixel. |
| `MENU-03` | Los botones son pixelados: borde grueso, esquinas recortadas, un canto claro y uno oscuro. Al presionarlos se hunden en su base. Junto a JUGAR parpadea un cursor ▶ cada 0.5 s, sin transición suave. |
| `MENU-04` | El menú conserva sus cuatro acciones y destinos (JUGAR, RANKING, HISTORIAL, PERFIL) y sigue reenviando las peleas pendientes cada vez que se vuelve a él (`and-004`). |
| `MENU-05` | La fuente Press Start 2P (SIL Open Font License 1.1) va en `res/font/`, y su licencia en `assets/licenses/PressStart2P-OFL.txt`, dentro del APK. |
| `MENU-06` | El login usa la misma pantalla de título que el menú, con "Iniciar sesión con Google" como botón pixelado. Mientras carga muestra la barra de carga pixel, y los errores van en fuente pixel. |
| `MENU-07` | Ranking, Historial y Perfil comparten un marco: escenario al azar muy oscurecido, "Atrás" y la acción como botones pixelados, y el título centrado en la pantalla. Las filas y las tarjetas son paneles pixelados, el avatar es cuadrado, y las vistas de carga, error, vacío y "sin conexión" usan el mismo estilo. |
| `MENU-08` | En la selección, el fondo es el escenario elegido (la entrada si está en "Al azar"). Las tarjetas son paneles pixelados, con borde amarillo en la elegida. El selector de escenario usa flechas pixel, y "Atrás" y "¡PELEAR!" son botones pixelados. |
| `MENU-09` | La victoria se muestra sobre el escenario de la pelea: el sprite del ganador mirando al panel, y un panel pixelado con el resultado, el estado del guardado, "REVANCHA" y "MENÚ PRINCIPAL". |
| `MENU-10` | En la pelea, el nombre de cada luchador va sobre su barra, debajo de la barra de estado del teléfono. Las barras de vida y energía son pixeladas, y las del rival se vacían hacia la derecha. Los controles tienen el borde pixel y siguen siendo translúcidos. El letrero final va en fuente pixel. |

## 4. Diseño

**Archivos**
```
ui/Retro.kt                                  # nuevo: fuente, botones, paneles, fondo, logo, flechas, carga, avatar
ui/MenuScreen.kt                             # mod: pantalla de título
ui/LoginScreen.kt                            # mod: MENU-06
ui/components/StateViews.kt                  # mod: marco y vistas de estado (MENU-07)
ui/RankingScreen.kt, HistoryScreen.kt, ProfileScreen.kt  # mod: MENU-07
ui/CharacterSelectScreen.kt                  # mod: MENU-08
ui/VictoryScreen.kt, ui/AppNavigation.kt     # mod: MENU-09 (la victoria recibe el escenario)
ui/FightArenaScreen.kt                       # mod: MENU-10
entities/GameCatalog.kt                      # mod: Oswaldo mira a la izquierda (MENU-01)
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
- **Los textos no cambian.** Solo cambia cómo se ven. Así el inventario de textos de `and-005` sigue valiendo.
- **Marco en vez de rectángulo.** El borde de los paneles se dibuja como cuatro tiras, para que un relleno translúcido (los controles de la pelea) siga dejando ver lo de atrás.
- **Hacia dónde mira Oswaldo.** El error de `facesRight` también lo hacía pelear de espaldas al rival. El arreglo en el catálogo corrige el menú, la selección, la pelea y la victoria a la vez.

## 5. Criterios de aceptación
- **CA-1** (`MENU-01`): **Dado** que se abre la app, **entonces** el menú muestra un escenario y dos luchadores distintos mirándose, y al reabrir la app pueden ser otros.
- **CA-2** (`MENU-02`): **Dado** el menú, **entonces** el logo se ve nítido, con píxeles parejos, y el subtítulo está en fuente pixel.
- **CA-3** (`MENU-03`): **Dado** el menú, **cuando** se mantiene presionado un botón, **entonces** se hunde, y el cursor junto a JUGAR parpadea.
- **CA-4** (`MENU-04`): **Dado** el menú, **cuando** se toca cada botón, **entonces** abre la misma pantalla que antes.
- **CA-5** (`MENU-05`): **Dado** el APK, **entonces** incluye la fuente y `assets/licenses/PressStart2P-OFL.txt`.
- **CA-6** (`MENU-06` a `MENU-10`): **Dado** cada pantalla, **entonces** usa la fuente pixel, botones y paneles pixelados y un escenario de fondo, y nada de Material se ve igual que antes.
- **CA-7** (`MENU-01`, `MENU-10`): **Dado** cualquier par de luchadores, **entonces** se miran de frente en el menú y en la pelea.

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
| Recorrer selección, pelea, victoria, ranking, historial y perfil | manual | CA-6, CA-7 |

## 8. Tareas
- [x] Spec aprobada
- [x] Fuente, licencia y logo (`MENU-02`, `MENU-05`)
- [x] `Retro.kt` con el botón pixelado (`MENU-03`)
- [x] Pantalla de título (`MENU-01`, `MENU-04`)
- [x] Demás pantallas (`MENU-06` a `MENU-10`) y dirección de Oswaldo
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
- CA-6 y CA-7 (2026-12-06, mismo emulador):
  - Menú con Captain QT frente a Oswaldo, ya mirándose.
  - Ranking y Perfil, sin datos guardados, muestran el error en estilo pixel; Historial muestra el aviso "sin conexión" y las peleas pendientes.
  - Selección con las tarjetas y las flechas; pelea de Ulloa contra Oswaldo de frente, con los nombres debajo del reloj; derrota sobre "Turno Nocturno".
- Primera versión de los controles: el borde era un rectángulo lleno bajo el relleno y los botones se veían negros. Se cambió por un marco.
- **Pendiente:** no se probó en un teléfono 16:9. El login no se vio en el emulador, porque la sesión de prueba entra directo al menú.

## 10. Historial de revisiones

| Versión | Fecha | Autor | Cambio |
|---|---|---|---|
| v0.1 | 2026-12-06 | Persona 1 (con Claude Code) | Spec a partir del pedido de Persona 1, aprobada por Persona 1. Persona 2 la revisa en el PR. |
| v0.2 | 2026-12-06 | Persona 1 (con Claude Code) | Implementada, con notas de verificación. |
| v0.3 | 2026-12-06 | Persona 1 (con Claude Code) | El estilo se extiende a las demás pantallas (`MENU-06` a `MENU-10`) y los luchadores se miran de frente, a pedido de Persona 1. |
