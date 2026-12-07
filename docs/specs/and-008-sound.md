# and-008 · Efectos de sonido y música por escenario

| Campo | Valor |
|---|---|
| **Estado** | Implementada (v0.2) |
| **Etiqueta** | `SOUND` |
| **Responsable** | Persona 1 |
| **Revisor** | Persona 2 |
| **Rama** | `feature/android-sound-music` |
| **Rúbrica** | App Android (presentación del juego) |
| **Relacionado** | `and-002-fight-stats.md` (eventos de la pelea) · `and-006-arenas.md` (escenarios) · `and-007-retro-menu.md` (botones pixel) |

## 1. Contexto
El juego no tenía sonido. En el PR #20 se agregó uno solo, `hit1.mp3`, cuando un golpe conecta (el código ya citaba esta spec, que no existía). Faltan los demás golpes, el bloqueo, el salto, el especial, el KO, el resultado y la música. Persona 1 aprobó una muestra con una pista por escenario, un tema de menú, 14 efectos de pelea y resultado, y 3 de interfaz. Esta spec la lleva al juego.

## 2. Alcance
**Incluye**
- Doce efectos de la pelea, dos *jingles* de resultado y tres efectos de interfaz.
- Una pista en bucle por escenario (siete) y un tema para las pantallas de menú.
- Los audios se generan con código propio en `tools/sound/`, sin audio de terceros, y se pueden volver a generar con un comando.
- Reemplazar `hit1.mp3` por el golpe ligero.

**No incluye**
- Ajuste de volumen o botón de silencio dentro del juego: los agrega [`and-009-settings-difficulty.md`](and-009-settings-difficulty.md).
- Voz de anunciador, sonidos propios de cada personaje y vibración.
- Cambios en el backend o en el contrato.

## 3. Requisitos

| ID | Requisito |
|---|---|
| `SOUND-01` | Durante la pelea suenan: campana al empezar, puño y patada al aire al lanzarlos, lanzamiento del especial, salto, aterrizaje y KO. Suenan para los dos luchadores. "Especial listo" suena solo cuando se llena la energía del jugador. |
| `SOUND-02` | Un golpe que conecta suena según su tipo: puño → golpe ligero, patada → golpe fuerte, especial → impacto del especial. Si el defensor bloquea, suena el bloqueo en su lugar. |
| `SOUND-03` | `FightViewModel` publica los eventos en `sounds: SharedFlow<Sfx>`. `Sfx` es un `enum` de `entities` sin referencias a Android, así que se prueba sin emulador. La UI convierte cada `Sfx` en su audio. |
| `SOUND-04` | Cada escenario de `GameCatalog` tiene su propia pista, que suena en bucle durante la pelea y se detiene con el KO. |
| `SOUND-05` | El tema de menú suena en el login, el menú, la selección, el ranking, el historial y el perfil. No vuelve a empezar al pasar de una de esas pantallas a otra. |
| `SOUND-06` | La pantalla de resultado no tiene música: suena el *jingle* de victoria o el de derrota. La revancha empieza otra vez la pista del escenario, y volver al menú, el tema de menú. |
| `SOUND-07` | Los botones pixel suenan al tocarlos: "confirmar" en general, "atrás" en Atrás y Menú principal, y "mover" en las flechas de escenario, las tarjetas de personaje y ES / EN. Los controles de la pelea no hacen sonido de interfaz. |
| `SOUND-08` | La música se pausa cuando la app pasa a segundo plano y sigue donde iba al volver. |
| `SOUND-09` | Los audios son OGG Vorbis mono a 44.1 kHz en `res/raw/`: `sfx_<nombre>.ogg` y `music_<nombre>.ogg`. Los genera `tools/sound/` a partir del mismo código de la muestra, y las pistas se cortan para que el bucle no tenga salto. |

## 4. Diseño

**Archivos**
```
tools/sound/
├── package.json, package-lock.json   # nuevo: node-web-audio-api 2.3.0 (fijada), solo para generar
├── synth.mjs                         # nuevo: instrumentos, efectos y las 8 pistas (código de la muestra)
├── render.mjs                        # nuevo: OfflineAudioContext → WAV → ffmpeg → res/raw/*.ogg
└── README.md                         # nuevo: cómo volver a generar los audios
app/src/main/res/raw/
├── sfx_*.ogg (17), music_*.ogg (8)   # nuevos
└── hit1.mp3                          # se borra: lo reemplaza sfx_hit_light.ogg
app/src/main/java/com/example/fightec/
├── entities/Sfx.kt                   # nuevo: enum de los 17 efectos
├── entities/Soundtrack.kt            # nuevo: pista de cada arenaId y del menú
├── services/SoundPlayer.kt           # mod: SoundPool con todos los efectos, play(Sfx)
├── services/MusicPlayer.kt           # nuevo: MediaPlayer en bucle, play / stop / pause / resume
├── AppContainer.kt                   # mod: un SoundPlayer y un MusicPlayer para toda la app
├── MainActivity.kt                   # mod: los entrega a la UI y pausa la música en onStop
├── viewmodels/FightViewModel.kt      # mod: hitSounds → sounds (SOUND-01 a SOUND-03)
└── ui/                               # mod: AppNavigation (música por pantalla), FightArenaScreen,
                                      #      VictoryScreen, Retro (sonido de los botones) y pantallas
```

**Eventos de la pelea** (`SOUND-01`, `SOUND-02`)

| `Sfx` | Cuándo |
|---|---|
| `FIGHT_START` | Primer cuadro de la pelea, y otra vez tras `resetFight()` |
| `PUNCH_SWING`, `KICK_SWING`, `SPECIAL_CAST` | Al empezar el ataque (jugador o CPU) |
| `HIT_LIGHT`, `HIT_HEAVY`, `SPECIAL_HIT` | Golpe que conecta, según su tipo |
| `BLOCK` | Golpe que conecta contra un bloqueo |
| `JUMP`, `LAND` | Al despegar y al tocar el piso |
| `ENERGY_FULL` | La energía del jugador llega a 100 |
| `KO` | El cuadro en que se decide el ganador |
| `VICTORY`, `DEFEAT` | Al abrir la pantalla de resultado |
| `UI_MOVE`, `UI_CONFIRM`, `UI_BACK` | Botones pixel (`SOUND-07`) |

**Pistas** (`SOUND-04`, `SOUND-05`)

| Archivo | Escenario | Título | Tempo y tonalidad |
|---|---|---|---|
| `music_entrada.ogg` | 1 · Puerta del Tec | Primer round | 150 BPM, Re mayor |
| `music_pasillo.ogg` | 2 · Pasillo del 19 | Entre clases | 112 BPM, Mi dórico |
| `music_cristal.ogg` | 3 · Cristal al Atardecer | Vidrio naranja | 96 BPM, Re menor |
| `music_noche.ogg` | 4 · Turno Nocturno | Ronda nocturna | 126 BPM, La menor |
| `music_atletismo.ogg` | 5 · La Tolvanera | Polvo en la pista | 152 BPM, Mi frigio dominante |
| `music_beisbol.ogg` | 6 · Diamante al Ocaso | Novena entrada | 132 BPM, Si bemol mayor |
| `music_computo.ogg` | 7 · Lab 404 | Error de compilación | 140 BPM, Do menor |
| `music_menu.ogg` | Menú y pantallas de lista | Torneo arcade | 138 BPM, Sol mayor |

**Decisiones**
1. **Efectos en `SoundPool`, música en `MediaPlayer`.** `SoundPool` carga los efectos una vez y los dispara sin demora; no sirve para audios largos. `MediaPlayer` con `isLooping` reproduce la pista sin agregar dependencias. Si el bucle tuviera un hueco audible en algún teléfono, la alternativa es Media3 ExoPlayer.
2. **Un reproductor para toda la app**, en `AppContainer`, y no uno por pantalla: así el tema de menú sigue entre pantallas y los efectos no se recargan en cada pelea.
3. **La música la decide la ruta** en `AppNavigation`: `fight/…` → pista del escenario, `victory/…` → nada, cualquier otra → tema de menú. `FightArenaScreen` solo la detiene con el KO.
4. **Audios generados, no grabados.** `synth.mjs` es el código de la muestra que aprobó Persona 1, y corre en Node con `node-web-audio-api`, una implementación de la Web Audio API. Cada pista se genera dos veces seguidas y se guarda la segunda vuelta: así trae las colas de la primera y el bucle no tiene salto. La mezcla (compresor y volúmenes) es la de la muestra, así que el juego reproduce todo a volumen 1.
5. **Sin licencias de terceros:** la música y los efectos son originales y los produce el código del repositorio.

## 5. Criterios de aceptación
- **CA-1** (`SOUND-01`, `SOUND-03`): **Dado** una pelea, **cuando** el jugador lanza un puño, salta y cae, **entonces** `sounds` publica `PUNCH_SWING`, `JUMP` y `LAND`, en ese orden, y `FIGHT_START` una sola vez al principio.
- **CA-2** (`SOUND-02`): **Dado** que el golpe de la CPU conecta, **entonces** se publica `HIT_LIGHT`, o `BLOCK` si el jugador está bloqueando.
- **CA-3** (`SOUND-01`): **Dado** que la pelea termina, **entonces** `KO` se publica una sola vez, aunque el bucle siga corriendo para la pose de victoria.
- **CA-4** (`SOUND-01`): **Dado** que la energía del jugador llega a 100, **entonces** `ENERGY_FULL` se publica una vez, y otra vez solo si se gasta y se vuelve a llenar.
- **CA-5** (`SOUND-04`, `SOUND-09`): **Dado** el catálogo, **entonces** cada escenario tiene una pista distinta, y cada `Sfx` y cada pista tienen su archivo en `res/raw/`.
- **CA-6** (`SOUND-04` a `SOUND-06`): **Dado** la app abierta, **cuando** se va del menú al ranking y de vuelta, **entonces** el tema de menú no se corta. **Cuando** empieza una pelea, suena la pista de su escenario, que se detiene con el KO; en el resultado suena el *jingle*, y al volver al menú, el tema de menú.
- **CA-7** (`SOUND-07`): **Dado** el menú, **cuando** se tocan JUGAR, Atrás y una flecha de escenario, **entonces** suenan "confirmar", "atrás" y "mover".
- **CA-8** (`SOUND-08`): **Dado** la música sonando, **cuando** se va a la pantalla de inicio del teléfono, **entonces** se calla, y al volver sigue.
- **CA-9** (`SOUND-09`): **Dado** `tools/sound/`, **cuando** se corre `npm run render`, **entonces** se regeneran los 25 archivos de `res/raw/` y el APK los usa sin cambios de código.

## 6. Seguridad y no funcionales
- El APK crece unos 2 MB, por los audios.
- `node-web-audio-api` solo se usa para generar audios en la computadora: no entra al APK ni al CI.
- Si un audio no carga, el juego sigue sin ese sonido: ningún error de audio cierra la app.
- `MediaPlayer` se libera al cambiar de pista, para no acumular reproductores.

## 7. Plan de pruebas

| Prueba | Tipo | Criterio |
|---|---|---|
| `FightSoundTest`: inicio, puño, salto y aterrizaje | unitaria | CA-1 |
| `FightSoundTest`: golpe de la CPU con y sin bloqueo | unitaria | CA-2 |
| `FightSoundTest`: un solo KO | unitaria | CA-3 |
| `FightSoundTest`: especial listo | unitaria | CA-4 |
| `SoundAssetsTest`: pistas distintas y archivos en `res/raw/` | unitaria | CA-5 |
| Recorrido menú → ranking → pelea → resultado → menú | manual | CA-6, CA-7 |
| Pasar la app a segundo plano con música | manual | CA-8 |
| `npm run render` y `./gradlew assembleDebug` | herramienta y build | CA-9 |

## 8. Tareas
- [x] Spec aprobada (Persona 1 aprobó la muestra)
- [x] `tools/sound/` y los 25 audios (`SOUND-09`)
- [x] `Sfx`, `SoundPlayer` y eventos de `FightViewModel` (`SOUND-01` a `SOUND-03`)
- [x] `MusicPlayer`, `Soundtrack` y la música por pantalla (`SOUND-04` a `SOUND-06`, `SOUND-08`)
- [x] Sonido de los botones pixel (`SOUND-07`)
- [x] Pruebas en verde
- [ ] Verificación manual en un emulador o teléfono (CA-6 a CA-8): no había uno conectado
- [x] Entrada en `docs/PROMPTS.md` y fila del índice en `docs/specs/README.md`

## 9. Notas de implementación
1. **Audios:** 17 efectos (4 a 36 KB) y 8 pistas (de 7 a 20 s, 74 a 168 KB): 1.4 MB en total. `npm run render` tarda unos 40 s y da archivos idénticos en cada corrida (mismo SHA-1).
2. **Onda "tri":** la muestra pedía `"tri"` para el bajo y los acordes, que no es un tipo de onda válido. El navegador lo ignoraba y tocaba una onda seno. `node-web-audio-api` sí lo rechaza, y así se notó. Se cambió por `"sine"`, que es lo que Persona 1 escuchó y aprobó.
3. **Picos:** el impacto del especial pasaba del máximo (1.04). `render.mjs` baja cualquier efecto que pase de 0.98, en lugar de recortarlo. Los *jingles* se generan con 3.4 y 3.6 s para que su cola no se corte.
4. **`FIGHT_START`:** suena en el primer cuadro. `FightArenaScreen` empieza a escuchar `sounds` con `CoroutineStart.UNDISPATCHED` antes de llamar a `startFight()`, para no perderlo.
5. **Salto:** `jump()` ahora pide también `vy == 0`, para que dos toques en el mismo cuadro no suenen como dos saltos. El salto en sí no cambia.
6. **Resultado:** el *jingle* se guarda en un `rememberSaveable`, para no repetirlo si la actividad se recrea.
7. **Pruebas:** `FightSoundTest` (7) y `SoundAssetsTest` (4) pasan junto con las 15 que ya había. Se comprobó que `FightSoundTest` falla si se quita el sonido de aterrizaje.
8. **Sin verificar en pantalla:** no había emulador ni teléfono conectado. Faltan CA-6 a CA-8: la música por pantalla, los sonidos de los botones, el segundo plano y que el bucle no tenga salto en `MediaPlayer`.

## 10. Historial de revisiones

| Versión | Fecha | Autor | Cambio |
|---|---|---|---|
| v0.1 | 2026-12-07 | Persona 1 (con Claude Code) | Borrador a partir de la muestra que aprobó Persona 1 (los 8 temas y los 17 efectos, con los opcionales). Persona 2 la revisa en el PR. |
| v0.2 | 2026-12-07 | Persona 1 (con Claude Code) | Implementada: tareas, notas (§9) y pruebas. Los requisitos no cambian. Falta la verificación en un emulador o teléfono. |
| v0.3 | 2026-12-07 | Persona 1 (con Claude Code) | §2: el volumen y el silencio, que quedaban fuera, ahora los cubre `and-009`. Los requisitos no cambian. |
