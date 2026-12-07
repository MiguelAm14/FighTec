// Renders every sound of and-008 to app/src/main/res/raw as mono OGG Vorbis (SOUND-09).
// Usage: npm run render            (all)
//        npm run render -- ko menu  (only the sounds whose name contains one of the words)
import {OfflineAudioContext} from "node-web-audio-api";
import {execFileSync} from "node:child_process";
import {mkdtempSync, rmSync, writeFileSync, statSync} from "node:fs";
import {tmpdir} from "node:os";
import {dirname, join, resolve} from "node:path";
import {fileURLToPath} from "node:url";
import {TRACKS, SFX, MUSIC_GAIN, SFX_GAIN, createSynth, masterChain, loopSeconds} from "./synth.mjs";

const RATE = 44100;
const OUT = resolve(dirname(fileURLToPath(import.meta.url)), "../../app/src/main/res/raw");
const only = process.argv.slice(2);
const wanted = name => only.length == 0 || only.some(w => name.includes(w));

/** Renders `seconds` of audio; `schedule(synth, dest)` adds the notes. Returns mono samples. */
async function render(seconds, level, schedule) {
  const ctx = new OfflineAudioContext(1, Math.ceil(seconds * RATE), RATE);
  const dest = masterChain(ctx, level);
  schedule(createSynth(ctx), dest);
  const buffer = await ctx.startRendering();
  return buffer.getChannelData(0);
}

/** Cuts the silence at the end (below -60 dB) and fades the last 5 ms, so nothing clicks. */
function trimTail(samples) {
  let end = samples.length;
  while (end > 1 && Math.abs(samples[end - 1]) < .001) end--;
  const out = samples.slice(0, Math.min(samples.length, end + Math.round(.01 * RATE)));
  const fade = Math.min(out.length, Math.round(.005 * RATE));
  for (let i = 0; i < fade; i++) out[out.length - 1 - i] *= i / fade;
  return out;
}

function wav(samples) {
  const data = Buffer.alloc(samples.length * 2);
  samples.forEach((v, i) => data.writeInt16LE(Math.round(Math.max(-1, Math.min(1, v)) * 32767), i * 2));
  const head = Buffer.alloc(44);
  head.write("RIFF", 0); head.writeUInt32LE(36 + data.length, 4); head.write("WAVE", 8);
  head.write("fmt ", 12); head.writeUInt32LE(16, 16); head.writeUInt16LE(1, 20); head.writeUInt16LE(1, 22);
  head.writeUInt32LE(RATE, 24); head.writeUInt32LE(RATE * 2, 28); head.writeUInt16LE(2, 32); head.writeUInt16LE(16, 34);
  head.write("data", 36); head.writeUInt32LE(data.length, 40);
  return Buffer.concat([head, data]);
}

const tmp = mkdtempSync(join(tmpdir(), "fightec-sound-"));
function save(name, samples) {
  // Effects stacked at the same instant can pass full scale; bring them under it instead of clipping
  const top = samples.reduce((m, v) => Math.max(m, Math.abs(v)), 0);
  if (top > .98) samples = samples.map(v => v * .98 / top);
  const src = join(tmp, name + ".wav"), dst = join(OUT, name + ".ogg");
  writeFileSync(src, wav(samples));
  // -map_metadata -1 and -fflags +bitexact keep the files the same in every run
  execFileSync("ffmpeg", ["-y", "-loglevel", "error", "-i", src, "-map_metadata", "-1", "-fflags", "+bitexact",
    "-c:a", "libvorbis", "-q:a", "4", "-ac", "1", dst]);
  const peak = samples.reduce((m, v) => Math.max(m, Math.abs(v)), 0);
  console.log(`${name.padEnd(22)} ${(samples.length / RATE).toFixed(2).padStart(6)} s  peak ${peak.toFixed(2)}  ${(statSync(dst).size / 1024).toFixed(0).padStart(4)} KB`);
}

try {
  for (const [id, seconds] of Object.entries(SFX)) {
    const name = "sfx_" + id;
    if (!wanted(name)) continue;
    save(name, trimTail(await render(seconds, SFX_GAIN, (s, d) => s.FX[id](d, .005))));
  }
  for (const tr of TRACKS) {
    const name = "music_" + tr.file;
    if (!wanted(name)) continue;
    // Two passes, keeping the second: it starts with the echoes and tails of the first,
    // exactly as when the player jumps from the end back to the start (seamless loop).
    const loop = Math.round(loopSeconds(tr) * RATE);
    const both = await render(2 * loop / RATE, MUSIC_GAIN, (s, d) => s.song(tr, d, 0, 2));
    save(name, both.slice(loop, 2 * loop));
  }
} finally {
  rmSync(tmp, {recursive: true, force: true});
}
