// FighTec sound synthesizer (and-008). The same code as the sample Persona 1 approved,
// without the page: every function takes a Web Audio context, so it runs in a browser or in
// Node with node-web-audio-api. Randomness is seeded, so each render gives the same files.

/* ---------- music data ----------
 * chords: one chord per bar (16 steps of a 16th note).
 * mel: "note:steps" or "r:steps" (rest); "|" only separates bars for the reader.
 * bass.p and drums: one character per step. Bass: x root, o octave, f fifth.
 * Drums: k kick, s snare, h closed hat, o open hat, c clap. drums.f is the fill of the last bar.
 */
// Bass and pads use "sine": the sample asked for "tri", which is not an OscillatorType, so the
// browser kept the default sine. Sine is what Persona 1 heard and approved.
export const TRACKS = [
  {file: "entrada", arena: 1, title: "Primer round", bpm: 150,
    chords: "D A Bm G D A G A", lead: {w: "sq25", g: .16, vib: 12}, bass: {w: "sine", p: "x.o.x.o.x.o.x.o.", st: .8},
    arp: {w: "sq12", g: .045, oct: 5, rate: 16, mode: "up"},
    drums: {m: "k.h.s.h.k.k.s.hh", f: "k.h.s.h.s.s.ssss"},
    mel: "D5:2 F#5:2 A5:4 F#5:2 A5:2 D6:4|C#6:4 B5:2 A5:2 E5:4 r:2 A5:2|B5:2 A5:2 F#5:2 D5:2 F#5:4 B5:4|A5:6 G5:2 F#5:4 E5:4|D5:2 F#5:2 A5:4 F#5:2 A5:2 D6:4|E6:4 C#6:2 A5:2 E6:4 F#6:4|G6:4 F#6:2 E6:2 D6:4 B5:4|C#6:4 E6:4 A5:8"},
  {file: "pasillo", arena: 2, title: "Entre clases", bpm: 112, swing: .18,
    chords: "Em7 A7 Em7 A7 Gmaj7 A7 Bm7 A7", lead: {w: "sq50", g: .13, pluck: 1}, bass: {w: "sq50", p: "x..xf.o.x.x..of.", st: .45, g: .16},
    pad: {w: "sine", g: .035},
    drums: {m: "k.hks.hh.hk.s.ho", f: "k.hks.hh.hksssss"},
    mel: "r:2 E5:1 G5:1 r:1 A5:2 B5:1 r:2 D6:2 B5:2 A5:2|C#6:3 B5:1 A5:2 G5:2 r:2 E5:2 G5:2 A5:2|r:2 E5:1 G5:1 r:1 A5:2 B5:1 r:2 E6:2 D6:2 B5:2|C#6:2 D6:2 C#6:2 A5:4 r:6|F#6:3 D6:1 B5:2 G5:2 r:2 A5:2 B5:4|C#6:3 A5:1 E5:2 G5:2 r:2 A5:2 C#6:4|D6:2 B5:2 F#5:2 A5:2 B5:4 D6:2 E6:2|C#6:4 B5:2 A5:2 G5:2 E5:6"},
  {file: "cristal", arena: 3, title: "Vidrio naranja", bpm: 96,
    chords: "Dm Bb F C Dm Bb F C", lead: {w: "sine", g: .24, vib: 18, echo: .38}, bass: {w: "sine", p: "x.......x...o...", st: .9},
    arp: {w: "sq25", g: .04, oct: 5, rate: 16, mode: "updown"}, pad: {w: "sine", g: .03},
    drums: {m: "k...h...s...h...", f: "k...h...s...s.ss"},
    mel: "A5:6 F5:2 D5:4 E5:4|F5:6 D5:2 Bb4:8|A5:4 C6:4 A5:2 G5:2 F5:4|G5:8 E5:4 C5:4|D6:6 C6:2 A5:4 F5:4|G5:4 F5:4 D5:8|C6:4 A5:2 C6:2 F6:8|E6:6 D6:2 C6:4 G5:4"},
  {file: "noche", arena: 4, title: "Ronda nocturna", bpm: 126,
    chords: "Am Am F G Am Am Dm E", lead: {w: "sq50", g: .12, vib: 10, echo: .32}, bass: {w: "sine", p: "x.x.x.x.x.x.x.x.", st: .5},
    arp: {w: "sq12", g: .06, oct: 4, rate: 16, mode: "up"},
    drums: {m: "k.h.s.hkk.h.s.h.", f: "k.h.s.hkk.hsssss"},
    mel: "r:8 E5:2 A5:2 C6:4|B5:4 A5:4 E5:8|r:4 F5:2 A5:2 C6:4 E6:4|D6:8 B5:4 G5:4|r:8 E6:2 D6:2 C6:4|B5:2 C6:2 B5:4 A5:8|F5:4 A5:4 D6:4 F6:4|E6:8 G#5:4 B5:4"},
  {file: "atletismo", arena: 5, title: "Polvo en la pista", bpm: 152,
    chords: "E F E F Am Dm F E", lead: {w: "sq25", g: .15, vib: 22, echo: .2}, bass: {w: "sine", p: "x.xxx.xxx.xxx.xx", st: .6},
    drums: {m: "k.hhs.hhk.hhs.hh", f: "k.hhs.hhssss.sss"},
    mel: "E5:2 F5:2 G#5:4 A5:2 G#5:2 F5:2 E5:2|F5:4 A5:4 C6:4 B5:2 A5:2|G#5:6 F5:2 E5:8|r:4 C6:2 B5:2 A5:2 G#5:2 F5:2 G#5:2|A5:4 C6:4 E6:6 D6:2|F6:4 E6:2 D6:2 C6:4 A5:4|C6:2 B5:2 A5:2 G#5:2 A5:4 F5:4|E5:12 B4:2 D5:2"},
  {file: "beisbol", arena: 6, title: "Novena entrada", bpm: 132, swing: .22,
    chords: "Bb Gm Eb F Bb Gm Cm7 F7", lead: {w: "organ", g: .12}, bass: {w: "sine", p: "x...f...o...f...", st: .85},
    pad: {w: "sq25", g: .018},
    drums: {m: "k..hs.h.k.hhs.h.", f: "k..hc.h.k.hhcccc"},
    mel: "Bb4:2 D5:2 F5:2 Bb5:4 r:2 A5:2 Bb5:2|G5:4 D5:2 G5:2 Bb5:4 A5:2 G5:2|Eb5:2 G5:2 Bb5:2 Eb6:4 D6:2 C6:2 Bb5:2|C6:4 A5:4 F5:4 r:4|D6:2 r:2 D6:2 C6:2 Bb5:4 F5:4|G5:2 A5:2 Bb5:2 D6:2 G6:8|Eb6:4 D6:2 C6:2 Bb5:4 G5:4|A5:4 C6:4 Eb6:4 F6:4"},
  {file: "computo", arena: 7, title: "Error de compilación", bpm: 140,
    chords: "Cm Cm Ab Bb Cm Cm Fm G", lead: {w: "sq12", g: .15, crush: 1}, bass: {w: "sq25", p: "x.ox.ox.x.ox.oxo", st: .5, g: .13},
    arp: {w: "sq50", g: .035, oct: 5, rate: 16, mode: "rand"}, glitch: 1,
    drums: {m: "k.hoc.hok.hoc.ho", f: "k.hoc.hok.hocccc"},
    mel: "C5:1 r:1 C5:1 r:1 Eb5:2 G5:2 C6:2 r:2 Bb5:2 G5:2|Ab5:3 G5:3 Eb5:2 F5:4 G5:4|C6:1 r:1 C6:1 r:1 Eb6:2 C6:2 Ab5:4 G5:4|F5:4 G5:4 Bb5:4 D6:4|C6:1 r:1 C6:1 r:1 G5:2 Eb5:2 C5:2 r:2 D5:2 Eb5:2|G5:6 F5:2 Eb5:4 D5:4|Ab5:2 C6:2 F6:4 Eb6:2 C6:2 Ab5:4|B5:4 D6:4 G6:8"},
  {file: "menu", arena: null, title: "Torneo arcade", bpm: 138,
    chords: "G Em C D", lead: {w: "sq25", g: .15, vib: 10}, bass: {w: "sine", p: "x.o.x.o.x.o.x.o.", st: .8},
    arp: {w: "sq12", g: .04, oct: 5, rate: 8, mode: "up"},
    drums: {m: "k.h.s.h.k.h.s.h.", f: "k.h.s.h.k.hsssss"},
    mel: "G5:2 B5:2 D6:4 B5:2 D6:2 G6:4|E6:4 D6:2 B5:2 G5:4 B5:4|C6:4 E6:4 G6:4 E6:4|F#6:6 E6:2 D6:4 A5:4"},
];

/** Every effect and how long to render it, in seconds (the silence at the end is trimmed). */
export const SFX = {
  fight_start: 1.6, punch_swing: .2, kick_swing: .3, hit_light: .2, hit_heavy: .3, block: .2,
  jump: .2, land: .15, energy_full: .4, special_cast: .5, special_hit: .8, ko: 1.6,
  victory: 3.4, defeat: 3.6, ui_move: .1, ui_confirm: .25, ui_back: .2,
};

/** Levels of the sample's mixer at its default sliders (music 70, effects 85), with its x^1.5 curve. */
export const MUSIC_GAIN = .7 ** 1.5;
export const SFX_GAIN = .85 ** 1.5;

const PC = {C: 0, D: 2, E: 4, F: 5, G: 7, A: 9, B: 11};
const midi = s => {
  const m = /^([A-G])([#b]?)(\d)$/.exec(s);
  return 12 * (+m[3] + 1) + PC[m[1]] + (m[2] == "#" ? 1 : m[2] == "b" ? -1 : 0);
};
const hz = m => 440 * 2 ** ((m - 69) / 12);
const QUAL = {"": [0, 4, 7], m: [0, 3, 7], "7": [0, 4, 7, 10], m7: [0, 3, 7, 10], maj7: [0, 4, 7, 11], dim: [0, 3, 6]};
function chord(name, oct) {
  const m = /^([A-G][#b]?)(maj7|m7|m|7|dim)?$/.exec(name);
  const r = midi(m[1] + oct);
  return {root: r, notes: QUAL[m[2] || ""].map(i => r + i)};
}
export function parseMelody(text) {
  const ev = {};
  let s = 0;
  for (const tok of text.replace(/\|/g, " ").split(/\s+/).filter(Boolean)) {
    const [n, l] = tok.split(":");
    if (n != "r") ev[s] = {m: midi(n), len: +l};
    s += +l;
  }
  return {ev, len: s};
}
/** Length of one pass of the loop, in seconds. */
export const loopSeconds = tr => tr.chords.split(" ").length * 16 * 60 / tr.bpm / 4;

/** Park–Miller generator, so the noise and the random arpeggio are the same in every render. */
function seeded(seed) {
  let s = seed;
  return () => (s = s * 16807 % 2147483647) / 2147483647;
}

/** The sample's master chain: gain 0.9 into a compressor. Returns the node to connect into. */
export function masterChain(ctx, level) {
  const comp = ctx.createDynamicsCompressor();
  comp.threshold.value = -14;
  comp.ratio.value = 4;
  const master = ctx.createGain();
  master.gain.value = .9;
  const bus = ctx.createGain();
  bus.gain.value = level;
  bus.connect(master);
  master.connect(comp);
  comp.connect(ctx.destination);
  return bus;
}

export function createSynth(ctx) {
  const rnd = seeded(20261207);
  const noiseBuf = ctx.createBuffer(1, ctx.sampleRate, ctx.sampleRate);
  const nd = noiseBuf.getChannelData(0);
  for (let i = 0; i < nd.length; i++) nd[i] = rnd() * 2 - 1;

  const waves = {};
  for (const [k, duty] of [["sq12", .125], ["sq25", .25], ["sq50", .5]]) {
    const n = 40, re = new Float32Array(n), im = new Float32Array(n);
    for (let i = 1; i < n; i++) re[i] = 2 * Math.sin(i * Math.PI * duty) / (i * Math.PI);
    waves[k] = ctx.createPeriodicWave(re, im);
  }

  function osc(wave, f, t) {
    const o = ctx.createOscillator();
    if (waves[wave]) o.setPeriodicWave(waves[wave]); else o.type = wave;
    o.frequency.setValueAtTime(f, t);
    return o;
  }
  function voice(dest, wave, f, t, dur, g, o = {}) {
    const v = ctx.createGain(), a = o.a ?? .006, r = o.r ?? .05;
    v.gain.setValueAtTime(0, t);
    v.gain.linearRampToValueAtTime(g, t + a);
    if (o.pluck) v.gain.setTargetAtTime(0, t + a, dur * .35);
    else { v.gain.setTargetAtTime(g * .75, t + a, .08); v.gain.setTargetAtTime(0, t + dur, r); }
    const list = [];
    if (wave == "organ") {
      list.push(osc("sq50", f, t));
      const o2 = osc("sq25", f * 2, t), g2 = ctx.createGain();
      g2.gain.value = .45;
      o2.connect(g2); g2.connect(v); o2.start(t); o2.stop(t + dur + r * 6);
    } else list.push(osc(wave, f, t));
    for (const x of list) {
      if (o.vib && dur > .22) {
        const l = ctx.createOscillator(), lg = ctx.createGain();
        l.frequency.value = 5.6;
        lg.gain.setValueAtTime(0, t);
        lg.gain.linearRampToValueAtTime(o.vib, t + Math.min(.3, dur * .6));
        l.connect(lg); lg.connect(x.detune); l.start(t); l.stop(t + dur + r * 6);
      }
      x.connect(v); x.start(t); x.stop(t + dur + r * 6);
    }
    v.connect(dest);
  }
  function noise(dest, t, dur, g, type, f0, f1, q = 1) {
    const s = ctx.createBufferSource();
    s.buffer = noiseBuf; s.loop = true;
    const fl = ctx.createBiquadFilter();
    fl.type = type; fl.Q.value = q;
    fl.frequency.setValueAtTime(f0, t);
    if (f1) fl.frequency.exponentialRampToValueAtTime(f1, t + dur);
    const v = ctx.createGain();
    v.gain.setValueAtTime(g, t);
    v.gain.exponentialRampToValueAtTime(.001, t + dur);
    s.connect(fl); fl.connect(v); v.connect(dest);
    s.start(t, rnd() * .5); s.stop(t + dur + .02);
  }
  function sweep(dest, wave, f0, f1, t, dur, g) {
    const o = osc(wave, f0, t);
    o.frequency.exponentialRampToValueAtTime(f1, t + dur);
    const v = ctx.createGain();
    v.gain.setValueAtTime(g, t);
    v.gain.exponentialRampToValueAtTime(.001, t + dur);
    o.connect(v); v.connect(dest); o.start(t); o.stop(t + dur + .02);
  }
  function drum(dest, ch, t) {
    if (ch == "k") sweep(dest, "sine", 150, 42, t, .22, .85);
    if (ch == "s") { noise(dest, t, .16, .32, "highpass", 1300); sweep(dest, "triangle", 210, 150, t, .08, .3); }
    if (ch == "h") noise(dest, t, .035, .13, "highpass", 7500);
    if (ch == "o") noise(dest, t, .18, .1, "highpass", 7000);
    if (ch == "c") for (const d of [0, .011, .022]) noise(dest, t + d, d == .022 ? .16 : .012, .3, "bandpass", 1400, 0, 1.5);
  }

  /** Schedules `loops` passes of a track from time t0 into dest. */
  function song(tr, dest, t0, loops) {
    const lead = ctx.createGain();
    let leadOut = lead;
    if (tr.lead.crush) {
      const ws = ctx.createWaveShaper(), c = new Float32Array(1024);
      for (let i = 0; i < 1024; i++) c[i] = Math.round((i / 511.5 - 1) * 5) / 5;
      ws.curve = c; lead.connect(ws); leadOut = ws;
    }
    leadOut.connect(dest);
    const d16 = 60 / tr.bpm / 4;
    if (tr.lead.echo) {
      const dl = ctx.createDelay(1), fb = ctx.createGain(), wet = ctx.createGain();
      dl.delayTime.value = d16 * 3; fb.gain.value = tr.lead.echo; wet.gain.value = .5;
      leadOut.connect(dl); dl.connect(fb); fb.connect(dl); dl.connect(wet); wet.connect(dest);
    }
    const chords = tr.chords.split(" "), mel = parseMelody(tr.mel), len = chords.length * 16;
    let arpSeed = 7;
    const lastNote = i => { for (let j = i; j >= 0; j--) if (mel.ev[j]) return mel.ev[j].m; return null; };

    for (let n = 0; n < len * loops; n++) {
      const i = n % len, bar = Math.floor(i / 16), s = i % 16, last = bar == chords.length - 1;
      const t = t0 + n * d16 + (s % 2 && tr.swing ? tr.swing * d16 : 0);
      const ch = chord(chords[bar], 3);
      const dp = (last ? tr.drums.f : tr.drums.m)[s];
      if (dp != ".") drum(dest, dp, t);
      const bp = tr.bass.p[s];
      if (bp != ".") {
        let gap = 1;
        while (gap < 16 && tr.bass.p[(s + gap) % 16] == ".") gap++;
        const m = ch.root - 12 + (bp == "o" ? 12 : bp == "f" ? 7 : 0);
        voice(dest, tr.bass.w, hz(m), t, gap * d16 * tr.bass.st, tr.bass.g || .24, {r: .03});
      }
      if (tr.arp && s % (16 / tr.arp.rate) == 0) {
        const ns = chord(chords[bar], tr.arp.oct).notes, k = s / (16 / tr.arp.rate);
        let idx;
        if (tr.arp.mode == "up") idx = k % ns.length;
        else if (tr.arp.mode == "updown") { const p = ns.length * 2 - 2, q = k % p; idx = q < ns.length ? q : p - q; }
        else { arpSeed = arpSeed * 16807 % 2147483647; idx = arpSeed % ns.length; }
        voice(dest, tr.arp.w, hz(ns[idx]), t, d16 * .7, tr.arp.g, {pluck: 1});
      }
      if (tr.pad && s == 0) for (const m of chord(chords[bar], 4).notes) voice(dest, tr.pad.w, hz(m), t, d16 * 15, tr.pad.g, {a: .25, r: .2});
      const e = mel.ev[i];
      if (tr.glitch && (bar == 3 || bar == 7) && s >= 12) {
        const held = lastNote(i);
        if (held) for (let k = 0; k < 2; k++) voice(lead, "sq12", hz(held + (k ? 12 : 0)), t + k * d16 / 2, d16 * .4, tr.lead.g, {a: .002, r: .01});
      } else if (e) voice(lead, tr.lead.w, hz(e.m), t, e.len * d16 * .92, tr.lead.g, {vib: tr.lead.vib, pluck: tr.lead.pluck});
    }
  }

  const FX = {
    fight_start: (d, t) => {
      for (const [f, g] of [[880, .3], [1318, .18], [2093, .08]]) {
        const o = osc("sine", f, t), v = ctx.createGain();
        v.gain.setValueAtTime(g, t); v.gain.exponentialRampToValueAtTime(.001, t + 1.4);
        o.connect(v); v.connect(d); o.start(t); o.stop(t + 1.5);
      }
      noise(d, t, .05, .3, "highpass", 3000);
    },
    punch_swing: (d, t) => noise(d, t, .12, .5, "bandpass", 700, 2600, 1.2),
    kick_swing: (d, t) => noise(d, t, .2, .6, "bandpass", 380, 1400, 1),
    hit_light: (d, t) => { noise(d, t, .07, .7, "lowpass", 3500); sweep(d, "sine", 190, 60, t, .09, .9); sweep(d, "sq50", 520, 180, t, .03, .15); },
    hit_heavy: (d, t) => { noise(d, t, .14, .8, "lowpass", 2400, 600); sweep(d, "sine", 140, 38, t, .18, 1); sweep(d, "sq25", 260, 70, t, .08, .25); },
    block: (d, t) => { sweep(d, "sq50", 540, 500, t, .09, .18); sweep(d, "sq50", 810, 760, t, .07, .12); noise(d, t, .05, .35, "highpass", 4000); sweep(d, "sine", 120, 80, t, .05, .4); },
    jump: (d, t) => sweep(d, "sq25", 280, 760, t, .13, .22),
    land: (d, t) => { sweep(d, "sine", 120, 48, t, .09, .7); noise(d, t, .05, .25, "lowpass", 900); },
    energy_full: (d, t) => [72, 76, 79, 84, 88].forEach((m, k) => voice(d, "sq12", hz(m), t + k * .045, .06, .2, {pluck: 1})),
    special_cast: (d, t) => { sweep(d, "sawtooth", 180, 1300, t, .42, .22); noise(d, t, .42, .25, "bandpass", 500, 4000, 2); },
    special_hit: (d, t) => { sweep(d, "sine", 95, 28, t, .6, 1); noise(d, t, .5, .9, "lowpass", 5000, 200); sweep(d, "sq25", 330, 55, t, .25, .25); },
    ko: (d, t) => {
      FX.hit_heavy(d, t);
      sweep(d, "sawtooth", 700, 70, t + .05, .9, .2);
      [0, .25, .5].forEach((x, k) => noise(d, t + .1 + x, .3, .25 / (k + 1), "lowpass", 1800 - k * 500));
    },
    victory: (d, t) => {
      for (const [m, x, l] of [[67, 0, .1], [72, .1, .1], [76, .2, .1], [79, .3, .1], [84, .42, .5], [79, 1, .12], [84, 1.12, .9]])
        voice(d, "sq25", hz(m), t + x, l, .2, {vib: l > .4 ? 12 : 0});
      for (const m of [48, 55, 60, 64]) voice(d, "sine", hz(m), t + 1.12, .9, .12, {r: .3});
      noise(d, t + 1.12, .4, .25, "highpass", 6000);
    },
    defeat: (d, t) => {
      [[64, 0, .3], [63, .32, .3], [62, .64, .3], [61, .96, 1]].forEach(([m, x, l]) => voice(d, "sq50", hz(m), t + x, l, .16, {vib: l > .5 ? 25 : 0}));
      voice(d, "sine", hz(37), t + .96, 1, .3, {r: .4});
    },
    ui_move: (d, t) => voice(d, "sq50", 1180, t, .03, .12, {pluck: 1}),
    ui_confirm: (d, t) => { voice(d, "sq25", hz(81), t, .06, .16, {pluck: 1}); voice(d, "sq25", hz(88), t + .06, .12, .16, {pluck: 1}); },
    ui_back: (d, t) => { voice(d, "sq25", hz(76), t, .05, .14, {pluck: 1}); voice(d, "sq25", hz(69), t + .05, .08, .14, {pluck: 1}); },
  };

  return {song, FX};
}
