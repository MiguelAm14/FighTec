# Generador de sonido

Genera los efectos y la música del juego (`docs/specs/and-008-sound.md`) en `app/src/main/res/raw/`. Todo se sintetiza con código: no hay audio de terceros ni licencias que cuidar.

## Requisitos
- Node 22 o mayor.
- `ffmpeg` en el `PATH`, con `libvorbis` (las compilaciones "full" lo traen).

## Uso
```bash
cd tools/sound
npm install
npm run render                  # los 25 archivos
npm run render -- ko menu       # solo los que contengan "ko" o "menu" en el nombre
```
Cada corrida da los mismos archivos: el ruido y el arpegio al azar usan una semilla fija.

## Qué hay
- `synth.mjs`: los instrumentos, los 17 efectos y las 8 pistas. Es el código de la muestra que aprobó Persona 1, y usa la Web Audio API, así que también corre en un navegador.
- `render.mjs`: genera cada sonido con `OfflineAudioContext` (paquete `node-web-audio-api`), lo guarda en WAV y lo pasa a OGG Vorbis mono con `ffmpeg`.

## Cambiar una pista
Cada pista de `TRACKS` tiene un acorde por compás (`chords`), la melodía (`mel`, en `nota:pasos`, donde un paso es una semicorchea y cada compás suma 16) y los patrones de bajo y batería (un carácter por paso). Después de editarla, se vuelve a generar con `npm run render -- music_<nombre>`.

Las pistas se generan dos veces seguidas y se guarda la segunda vuelta, para que el bucle no tenga salto.
