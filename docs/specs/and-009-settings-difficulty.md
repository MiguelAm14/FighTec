# and-009 · Ajustes de sonido y una CPU más difícil

| Campo | Valor |
|---|---|
| **Estado** | Implementada (v0.4) |
| **Etiqueta** | `TUNE` |
| **Responsable** | Persona 1 |
| **Revisor** | Persona 2 |
| **Rama** | `feature/android-settings` |
| **Rúbrica** | Ninguna: es un extra, fuera de la rúbrica |
| **Relacionado** | `and-002-fight-stats.md` (pruebas de la pelea) · `and-005-i18n.md` (textos) · `and-007-retro-menu.md` (botones pixel) · `and-008-sound.md` (efectos y música) |

## 1. Contexto
La CPU es fácil de vencer: pega al 80 % del daño del jugador, se mueve a poco más de la mitad de su velocidad y espera casi un segundo entre ataques. Además, `and-008` dejó fuera el control del sonido: solo se puede usar el volumen multimedia del teléfono. Esta spec hace la CPU más difícil, igual para todos, y agrega un botón para silenciar la música y una pantalla de ajustes con el volumen de la música y el de los efectos.

## 2. Alcance
**Incluye**
- Una CPU más agresiva, más rápida y que se defiende y castiga mejor. Hay una sola dificultad para todos.
- Un botón para silenciar y volver a activar la música, en el menú y en la pelea.
- Una pantalla **AJUSTES**, que se abre desde el menú, con el volumen de la música y el de los efectos.
- Guardar los ajustes en el teléfono, para que sigan al cerrar la app.

**No incluye**
- Un selector de dificultad. Persona 1 lo deja para otra spec, que tendrá que decidir cómo se ve en el ranking: hoy el resultado de la pelea no dice la dificultad (`API_CONTRACT.md` §5.4, `POST /fights`).
- Cambios en el jugador (velocidad, daño, energía), en el backend o en el contrato.
- Un botón para silenciar los efectos: para eso basta bajar su volumen a 0.
- Una pausa en la pelea.

## 3. Requisitos

| ID | Requisito |
|---|---|
| `TUNE-01` | La CPU pega con el mismo daño que el jugador (multiplicador 0.8 → 1.0). |
| `TUNE-02` | La CPU ataca más seguido y se mueve más rápido: espera 24 cuadros entre ataques en lugar de 50 (más 14 en lugar de 20 tras una patada o un especial), camina a 4.5 en lugar de 3.5 (el jugador camina a 6) y elige la patada el 35 % de las veces en lugar del 30 %. |
| `TUNE-03` | La CPU se defiende más: la probabilidad por cuadro de bloquear un ataque del jugador sube de 0.06 a 0.10, y la de esquivarlo saltando sigue en 0.08. Se defiende siempre que el ataque del jugador la alcance, también mientras se acerca. Antes solo se defendía parada a su distancia de puño (88), y el puño del jugador llega a 110. |
| `TUNE-04` | La CPU castiga: si el ataque del jugador falla o la CPU lo bloquea, y el jugador queda a alcance de puño, la CPU contraataca con un puño en cuanto puede, sin esperar su tiempo entre ataques. Esto pasa con probabilidad 0.5, sorteada una vez por cada ataque del jugador. |
| `TUNE-05` | La CPU es más difícil y sigue siendo vencible. En una simulación con semilla fija, un jugador que solo avanza y golpea, con ritmo fijo o irregular, gana menos peleas que contra la CPU de hoy y no más de tres cuartas partes. Es un nivel 4 de 10: más difícil que hoy, sin llegar a castigar a quien empieza. Un jugador que bloquea y contraataca gana al menos el 25 % (ver §4, *Prueba de balance*). |
| `TUNE-06` | El menú tiene un botón **AJUSTES** junto a RANKING, HISTORIAL y PERFIL. Abre una pantalla con Atrás que vuelve al menú, y en ella sigue sonando el tema de menú (`SOUND-05`). |
| `TUNE-07` | La pantalla de ajustes tiene dos controles de volumen, **MÚSICA** y **EFECTOS**, de 0 a 100 % en pasos de 10. Cada uno es una barra pixel de 10 bloques con botones ◀ y ▶, y muestra el porcentaje. Un cambio se aplica al momento: la música se oye con el nuevo volumen, y en EFECTOS el sonido "mover" del botón suena ya con el volumen nuevo, como muestra. |
| `TUNE-08` | Un botón con una bocina pixel silencia la música; tachada, indica que está silenciada. Está en el menú (junto a ES / EN), en la barra superior de la pelea y en la fila MÚSICA de los ajustes. Al silenciarla, la pista sigue corriendo a volumen 0, así que al activarla otra vez sigue donde iba. Los efectos no se silencian. Subir la música con ▶ también la activa. |
| `TUNE-09` | En la pelea, el botón de silencio no hace sonido de interfaz (`SOUND-07`) y no detiene la pelea. |
| `TUNE-10` | Los ajustes se guardan en DataStore y se aplican al abrir la app, antes del primer sonido. Por defecto: música 100 %, efectos 100 %, sin silencio, que es como suena hoy. Si el archivo no se puede leer, se usan los valores por defecto. |
| `TUNE-11` | El porcentaje se convierte en volumen con la curva `(v / 100)²`, para que 50 % suene más o menos a la mitad. 0 % es silencio. La curva es una función sin Android, así que se prueba sin emulador. |
| `TUNE-12` | Los textos nuevos están en español e inglés (`I18N`), con descripción para lectores de pantalla en los botones que solo tienen ícono. |
| `TUNE-13` | Guardia de combo: si la CPU recibió 2 golpes seguidos sin recuperarse entre uno y otro, bloquea el siguiente. Así un golpe que llega mientras sigue aturdida no la deja encerrada, y el bloqueo abre el castigo de `TUNE-04`. |

## 4. Diseño

**Archivos**
```
app/src/main/java/com/example/fightec/
├── entities/CpuTuning.kt            # nuevo: los números de la CPU (TUNE-01 a TUNE-04, TUNE-13)
├── entities/AudioSettings.kt        # nuevo: volúmenes, silencio, pasos y curva (TUNE-07, TUNE-08, TUNE-11)
├── repositories/SettingsRepository.kt  # nuevo: DataStore "settings" → StateFlow<AudioSettings> (TUNE-10)
├── services/MusicPlayer.kt          # mod: setVolume(gain), también para la pista que empieza después
├── services/SoundPlayer.kt          # mod: volumen de los efectos en play()
├── AppContainer.kt                  # mod: SettingsRepository y aplica los ajustes a los dos reproductores
├── viewmodels/FightViewModel.kt     # mod: usa CpuTuning, defensa al alcance, castigo y guardia de combo
├── viewmodels/SettingsViewModel.kt  # nuevo: ajustes y acciones, para la pantalla y el botón de silencio
└── ui/
    ├── SettingsScreen.kt            # nuevo: pantalla AJUSTES (TUNE-06, TUNE-07)
    ├── Retro.kt                     # mod: MuteButton (bocina pixel) y PixelVolumeMeter
    ├── MenuScreen.kt                # mod: botón AJUSTES y botón de silencio junto a ES / EN
    ├── FightArenaScreen.kt          # mod: botón de silencio entre las dos barras de vida
    └── AppNavigation.kt             # mod: ruta "settings" y espera a leer los ajustes
app/src/main/res/values/strings.xml, values-en/strings.xml   # mod: textos nuevos (TUNE-12)
```

**La CPU** (`TUNE-01` a `TUNE-04`, `TUNE-13`)

Los números de la CPU pasan de constantes de `FightViewModel` a `CpuTuning`, una `data class` de `entities` que `FightViewModel` recibe con un valor por defecto. Así, la prueba de balance compara la CPU nueva con la de hoy en la misma corrida.

| Campo de `CpuTuning` | Hoy | Nuevo |
|---|---|---|
| `damageMult` | 0.8 | 1.0 |
| `speed` | 3.5 | 4.5 |
| `cooldown` | 50 | 24 |
| `extraWait` (patada y especial) | 20 | 14 |
| `kickChance` | 0.30 | 0.35 |
| `jumpChance` | 0.008 | 0.008 |
| `dodgeChance` | 0.08 | 0.08 |
| `blockChance` | 0.06 | 0.10 |
| `blockFrames` | 30 | 30 |
| `defendsInReach` | — (`false`) | `true` |
| `punishChance` | — (0) | 0.5 |
| `comboLimit` | — (sin límite) | 2 |

**Castigo** (`TUNE-04`): cuando termina la ventana de golpe de un ataque del jugador sin que la CPU haya sido golpeada (falló o lo bloqueó), se sortea una vez si la CPU castiga. Si gana el sorteo, la CPU está en el piso, no está herida y el jugador está a alcance de puño, la CPU deja de bloquear y lanza un puño ignorando su `cooldown`. Si en ese momento no puede (por ejemplo, porque está en el aire), el castigo se pierde.

**Guardia de combo** (`TUNE-13`): un golpe deja a la CPU aturdida 20 cuadros, y el puño repetido del jugador vuelve a conectar a los 19. Sin la guardia, quien aprieta puño sin parar la deja encerrada: la CPU nunca tiene un cuadro libre para defenderse, y por eso ninguno de los otros cambios bastaba (§9). La CPU cuenta los golpes que recibe sin un cuadro libre entre ellos; con `comboLimit` golpes, el siguiente que llega mientras sigue aturdida cuenta como bloqueado.

**Prueba de balance** (`TUNE-05`): `FightBalanceTest` juega 200 peleas por cada combinación de bot y CPU, con `Random(semilla)` y avanzando con `tick()`, sin reloj real:
- **Golpeador:** camina hacia la CPU y aprieta puño en cada cuadro.
- **Golpeador irregular:** igual, pero aprieta puño en uno de cada siete cuadros, al azar. Un ritmo fijo podría coincidir con un `cooldown` en particular, y una persona no lo mantiene.
- **Cuidadoso:** bloquea mientras la CPU ataca a alcance de patada. Si no, se acerca a alcance de puño y golpea, y usa el especial cuando tiene la energía llena.

Cada bot juega contra la CPU de hoy (los valores de la columna "Hoy", definidos en la prueba) y contra la nueva. Las cifras medidas quedan en §9. Si el Cuidadoso no llega al 25 %, se suaviza la CPU antes del PR y se anota en el historial.

**Ajustes de sonido** (`TUNE-07` a `TUNE-11`)

```kotlin
data class AudioSettings(
    val musicVolume: Int = 100,   // 0..100, en pasos de 10
    val sfxVolume: Int = 100,
    val musicMuted: Boolean = false
) {
    val musicGain: Float get() = if (musicMuted) 0f else gain(musicVolume)
    val sfxGain: Float get() = gain(sfxVolume)
}
// AudioSettings.gain(volume: Int): Float   // (v / 100)², con v acotado a 0..100
```

`AudioSettings` también tiene las acciones (`musicUp()`, `musicDown()`, `sfxUp()`, `sfxDown()` y `toggleMute()`), que devuelven una copia acotada a 0..100, así que la lógica de los pasos se prueba sin Android. `SettingsRepository` guarda los tres valores en el DataStore `settings`, separado del de `auth`. `AppContainer` escucha sus cambios en el hilo principal y llama a `musicPlayer.setVolume(musicGain)` y `soundPlayer.volume = sfxGain`.

**Pantalla AJUSTES**
```
┌──────────────────────────────────────────────┐
│ [ATRÁS]               AJUSTES                │
│                                              │
│   MÚSICA    ◀ ■■■■■■■□□□ ▶   70 %   [🔈]     │
│   EFECTOS   ◀ ■■■■■■■■■■ ▶  100 %            │
└──────────────────────────────────────────────┘
```
El fondo y el panel son los de las otras pantallas de lista (`and-007`). Los botones ◀ y ▶ hacen el sonido "mover". La barra tiene la descripción de estado para lectores de pantalla ("70 %").

**Decisiones**
1. **Una sola dificultad.** Un selector partiría el ranking en victorias que no se pueden comparar, y cambiarlo pediría un campo nuevo en el contrato.
2. **Silenciar es volumen 0, no pausa.** La pista sigue avanzando, así que al activarla otra vez no empieza desde el principio. Pausar la música sigue reservado al segundo plano (`SOUND-08`).
3. **Pasos de 10 con ◀ ▶, no un deslizador libre.** Encaja con el estilo pixel, se usa bien con el dedo y con lectores de pantalla, y no escribe en DataStore en cada movimiento del dedo.
4. **Curva cuadrática.** `MediaPlayer.setVolume` y `SoundPool.play` reciben una amplitud lineal; con una escala lineal, de 100 % a 50 % casi no se nota la diferencia.
5. **Probabilidades menores que 0.99.** Las pruebas de `and-002` y `and-008` usan un `Random` que siempre da 0.99 para que la CPU nunca bloquee ni esquive. Todas las probabilidades de `CpuTuning`, el castigo incluido, quedan por debajo, así que esas pruebas siguen probando lo mismo.

## 5. Criterios de aceptación
- **CA-1** (`TUNE-01`, `TUNE-02`): **Dado** el `CpuTuning` por defecto, **entonces** tiene los valores de la columna "Nuevo", y un puño de la CPU que conecta quita 10 de vida.
- **CA-2** (`TUNE-04`): **Dado** que la CPU bloquea un puño del jugador y el sorteo del castigo sale a favor, **cuando** termina la ventana de golpe, **entonces** la CPU lanza un puño aunque su `cooldown` no haya llegado a 0. **Dado** que el sorteo sale en contra, **entonces** espera su `cooldown`.
- **CA-3** (`TUNE-05`): **Dado** 200 peleas con semilla fija, **entonces** cada Golpeador gana menos contra la CPU nueva que contra la de hoy y no más de 150, y el Cuidadoso gana al menos 50 contra la nueva.
- **CA-4** (`TUNE-07`, `TUNE-11`): **Dado** `AudioSettings`, **entonces** `gain(0) = 0`, `gain(50) = 0.25` y `gain(100) = 1`, y los pasos no bajan de 0 ni pasan de 100.
- **CA-5** (`TUNE-08`): **Dado** la música silenciada a 70 %, **entonces** `musicGain = 0`, y al activarla vuelve a 70 %. **Dado** que está silenciada, **cuando** se toca ▶, **entonces** deja de estar silenciada y queda en 80 %.
- **CA-6** (`TUNE-06`, `TUNE-07`): **Dado** el menú, **cuando** se abre AJUSTES y se baja la música, **entonces** el tema de menú no se corta y se oye más bajo. **Cuando** se baja EFECTOS, el sonido de ◀ suena más bajo.
- **CA-7** (`TUNE-08`, `TUNE-09`): **Dado** una pelea con música, **cuando** se toca la bocina, **entonces** la música se calla, los golpes se siguen oyendo, la pelea no se detiene y no suena "confirmar". Al tocarla otra vez, la pista sigue donde iba.
- **CA-8** (`TUNE-10`): **Dado** música 30 % y efectos 60 %, **cuando** se cierra la app y se vuelve a abrir, **entonces** los ajustes siguen así y el tema de menú empieza ya a 30 %.
- **CA-9** (`TUNE-12`): **Dado** la app en inglés, **entonces** la pantalla dice SETTINGS, MUSIC y SFX, y la bocina se anuncia como "Mute music" o "Unmute music".
- **CA-10** (`TUNE-13`): **Dado** que la CPU no se defiende y el jugador encadena puños, **entonces** los dos primeros golpes le quitan 10 de vida cada uno y el tercero, que llega mientras sigue aturdida, le quita solo lo de un bloqueo (2).

## 6. Seguridad y no funcionales
- Los ajustes no se envían al backend ni llevan datos personales. El respaldo automático de Android los copia como al resto de la app, y no hace falta excluirlos.
- Un error al leer o escribir DataStore deja los valores por defecto o los últimos aplicados: nunca cierra la app.
- Los botones del menú caben en una fila en un teléfono horizontal de 640 dp de ancho. Si no caben, AJUSTES pasa a ser un botón pequeño junto a ES / EN, y se anota en §9.
- La prueba de balance tarda menos de 10 s en el CI.

## 7. Plan de pruebas

| Prueba | Tipo | Criterio |
|---|---|---|
| `FightDifficultyTest`: valores por defecto y daño del puño | unitaria | CA-1 |
| `FightDifficultyTest`: castigo con el sorteo a favor y en contra | unitaria | CA-2 |
| `FightDifficultyTest`: guardia de combo | unitaria | CA-10 |
| `FightBalanceTest`: los dos Golpeadores y el Cuidadoso contra la CPU de hoy y la nueva | unitaria | CA-3 |
| `AudioSettingsTest`: curva, pasos, silencio y ▶ que activa la música | unitaria | CA-4, CA-5 |
| `StringsTest` (existente): las mismas claves en los dos idiomas | unitaria | CA-9 |
| `FightViewModelTest` y `FightSoundTest` (existentes) siguen en verde | unitaria | Decisión 5 |
| Recorrido menú → ajustes → pelea, con silencio y volúmenes | manual | CA-6, CA-7 |
| Cerrar y abrir la app | manual | CA-8 |
| Jugar tres peleas contra la CPU nueva | manual | `TUNE-05` |

## 8. Tareas
- [x] Spec aprobada (Persona 1, 2026-12-07)
- [x] `CpuTuning`, valores nuevos, castigo y guardia de combo (`TUNE-01` a `TUNE-04`, `TUNE-13`)
- [x] `FightDifficultyTest` y `FightBalanceTest` (`TUNE-05`)
- [x] `AudioSettings`, `SettingsRepository` y volumen en los reproductores (`TUNE-10`, `TUNE-11`)
- [x] Pantalla AJUSTES, `PixelVolumeMeter` y `MuteButton` (`TUNE-06` a `TUNE-09`)
- [x] Textos en español e inglés (`TUNE-12`)
- [x] Pruebas en verde
- [ ] Verificación manual en un emulador o teléfono (CA-6 a CA-8): en emulador, todo menos lo que hay que escuchar (§9)
- [x] `and-008` §2 apunta a esta spec
- [x] Entrada en `docs/PROMPTS.md`, estado de la spec y fila del índice en `docs/specs/README.md`

## 9. Notas de implementación
1. **Balance medido** (`FightBalanceTest`, 200 peleas por fila):

   | Jugador | CPU de hoy | CPU nueva |
   |---|---|---|
   | Golpeador | 200 | 119 |
   | Golpeador irregular | 197 | 105 |
   | Cuidadoso | 200 | 200 |

   El Cuidadoso gana siempre porque bloquea en el mismo cuadro en que la CPU ataca, algo que una persona no hace. Por eso se usa como piso ("se puede ganar") y no como medida de dificultad.
2. **Por qué cambió la CPU de la v0.1** (v0.3): con los valores de la v0.1 el Golpeador seguía ganando 200 de 200. Un seguimiento cuadro por cuadro mostró el encierro descrito en §4. Después se midió cada ajuste por separado. Golpeador: guardia de combo 188, más la defensa al alcance 186, `cooldown` 24 119, `cooldown` 20 46. Con `comboLimit` 1 y `cooldown` 20, el Golpeador bajaba a 21.
3. **Nivel 4 de 10:** primero se implementó `cooldown` 20 (Golpeador 46 de 200, Golpeador irregular 79). Persona 1 pidió un nivel 4 de 10 y quedó en 24. Los valores más duros de la nota 2 sirven de punto de partida para los modos de dificultad de otra spec.
4. **`SettingsRepository` y no `SettingsStore` en `services/`:** en este proyecto los ViewModels solo usan repositorios, así que el almacén de ajustes pasó a `repositories/`. `gain` quedó en el `companion` de `AudioSettings`.
5. **Primer sonido:** `AppNavigation` muestra la pantalla de carga hasta leer la sesión y también los ajustes, así que la primera música ya suena con el volumen guardado (`TUNE-10`).
6. **Muestra de EFECTOS:** las flechas de esa fila no usan el sonido propio del botón, que sonaría con el volumen anterior. Al tocarlas, la pantalla toca "mover" con el volumen que devuelve el cambio.
7. **Pruebas:** `FightDifficultyTest` (6), `FightBalanceTest` (3) y `AudioSettingsTest` (6) pasan junto con las 26 anteriores: 41 en total. La prueba de balance tarda menos de 1 s.
8. **Verificación en emulador** (Pixel 9 con render por software, con un cambio local para saltar el inicio de sesión que no se subió):
   - La pantalla AJUSTES se ve como en §4, y el botón AJUSTES cabe en la fila del menú.
   - Música a 70 % y silenciada: la bocina se pone roja y tachada, y la barra se apaga. `dumpsys audio` muestra el `MediaPlayer` en `started` con `mutedState:clientVolume`, o sea que sigue corriendo en silencio (CA-5).
   - ▶ con la música silenciada la activa y la deja en 80 % (CA-5).
   - Música 80 % y efectos 60 % siguen así tras cerrar la app a la fuerza y volver a abrirla (CA-8).
   - En la pelea, la bocina silencia la pista del escenario y la pelea sigue hasta el KO (CA-7).
   - En inglés: SETTINGS, MUSIC, SFX y "Mute music" (CA-9).
9. **Sin verificar:** lo que hay que escuchar. Falta comprobar que el volumen baja de forma pareja, que la muestra de EFECTOS suena al volumen nuevo y que la bocina de la pelea no hace sonido (CA-6 y parte de CA-7). También faltan la pantalla en español y jugar tres peleas con una persona (`TUNE-05`). El teléfono conectado se desconectó al instalar y no se usó.

## 10. Historial de revisiones

| Versión | Fecha | Autor | Cambio |
|---|---|---|---|
| v0.1 | 2026-12-07 | Persona 1 (con Claude Code) | Borrador. Persona 1 eligió una sola dificultad más alta, silencio solo para la música, el botón en el menú y en la pelea, y volúmenes separados para música y efectos. |
| v0.2 | 2026-12-07 | Persona 1 (con Claude Code) | Aprobada por Persona 1. Los requisitos no cambian. |
| v0.3 | 2026-12-07 | Persona 1 (con Claude Code) | La prueba de balance mostró que el Golpeador ganaba 200 de 200 también con la CPU de v0.1, por el encierro descrito en §4. `TUNE-02`: `cooldown` 32 → 24, el nivel 4 de 10 que pidió Persona 1 (con 20 era más difícil, §9). `TUNE-03`: se defiende siempre que el ataque la alcance. Nuevo `TUNE-13` (guardia de combo). `TUNE-05` y CA-3 suman el Golpeador irregular y el tope de tres cuartas partes de las peleas. Nuevo CA-10. |
| v0.4 | 2026-12-07 | Persona 1 (con Claude Code) | Implementada: tareas, notas (§9) y pruebas. §4: el almacén es `SettingsRepository`, en `repositories/`. Persona 1 pidió un nivel 4 de 10, y el `cooldown` quedó en 24 (nota 3 de §9). Falta escuchar el sonido en un teléfono. |
