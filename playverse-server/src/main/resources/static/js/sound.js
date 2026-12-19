// Sound effects, synthesised with the Web Audio API (no audio files to download).
//
// Every sound is built from two ingredients:
//   ring()  a handful of sine "modes" that start instantly and die away, like a struck object
//   tick()  a very short burst of filtered noise, the click of the hit itself
// A pen knocking a pen rings both pens' materials at once. A small room reverb, a gentle
// compressor and stereo panning (from where the hit happened on the desk) glue it together.
// Two looping noise beds (a hiss and a low rumble) follow how fast pens are sliding.

const MATERIALS = {
  plastic: { modes: [1850, 3480, 5620, 8100], decay: [0.028, 0.018, 0.011, 0.007], gain: [1, 0.55, 0.35, 0.18], click: 0.5, clickHz: 3200 },
  wood: { modes: [980, 2150, 3720], decay: [0.016, 0.01, 0.007], gain: [1, 0.5, 0.25], click: 0.6, clickHz: 1500 },
  metal: { modes: [3900, 6650, 9200, 12100], decay: [0.18, 0.12, 0.08, 0.05], gain: [0.7, 0.5, 0.35, 0.2], click: 0.4, clickHz: 5000 },
  desk: { modes: [140, 330, 760], decay: [0.06, 0.04, 0.02], gain: [1, 0.5, 0.3], click: 0.6, clickHz: 600 },
};

const STORE_KEY = 'inkarena.sound';

class SoundBoard {
  constructor() {
    this.ctx = null;
    this.enabled = readSetting();
    this.listeners = new Set();
  }

  /** Browsers only allow audio after a tap or key press, so call this from input handlers. */
  unlock() {
    if (this.ctx) {
      if (this.ctx.state === 'suspended') this.ctx.resume().catch(() => {});
      return;
    }
    const Ctx = window.AudioContext || window.webkitAudioContext;
    if (!Ctx) return;
    try {
      this.ctx = new Ctx();
      this.buildGraph();
    } catch {
      this.ctx = null;
    }
  }

  buildGraph() {
    const c = this.ctx;
    const comp = c.createDynamicsCompressor();
    comp.threshold.value = -16;
    comp.knee.value = 14;
    comp.ratio.value = 4;
    comp.attack.value = 0.002;
    comp.release.value = 0.16;
    comp.connect(c.destination);
    this.master = c.createGain();
    this.master.gain.value = 0.85;
    this.master.connect(comp);

    // a short, bright "room": decaying noise used as a reverb impulse
    const len = Math.floor(c.sampleRate * 0.6);
    const ir = c.createBuffer(2, len, c.sampleRate);
    for (let ch = 0; ch < 2; ch++) {
      const data = ir.getChannelData(ch);
      for (let i = 0; i < len; i++) {
        const t = i / c.sampleRate;
        const fadeIn = t < 0.006 ? t / 0.006 : 1;
        const gap = t > 0.004 && t < 0.011 ? 0.4 : 1; // a little early-reflection gap
        data[i] = (Math.random() * 2 - 1) * Math.exp(-t / 0.1) * fadeIn * gap;
      }
    }
    this.room = c.createConvolver();
    this.room.buffer = ir;
    const roomTone = c.createBiquadFilter();
    roomTone.type = 'lowpass';
    roomTone.frequency.value = 5200;
    const roomLevel = c.createGain();
    roomLevel.gain.value = 0.2;
    this.room.connect(roomTone).connect(roomLevel).connect(this.master);

    // white noise for clicks, pink-ish noise for the sliding beds
    const n = c.sampleRate * 2;
    this.white = c.createBuffer(1, n, c.sampleRate);
    const w = this.white.getChannelData(0);
    for (let i = 0; i < n; i++) w[i] = Math.random() * 2 - 1;
    const pink = c.createBuffer(1, n, c.sampleRate);
    const p = pink.getChannelData(0);
    let b0 = 0;
    let b1 = 0;
    let b2 = 0;
    for (let i = 0; i < n; i++) {
      const x = Math.random() * 2 - 1;
      b0 = 0.99765 * b0 + x * 0.099;
      b1 = 0.963 * b1 + x * 0.2965;
      b2 = 0.57 * b2 + x * 1.0527;
      p[i] = (b0 + b1 + b2 + x * 0.1848) * 0.2;
    }
    const bed = (freq, q, type) => {
      const src = c.createBufferSource();
      src.buffer = pink;
      src.loop = true;
      const filter = c.createBiquadFilter();
      filter.type = type;
      filter.frequency.value = freq;
      filter.Q.value = q;
      const gain = c.createGain();
      gain.gain.value = 0;
      src.connect(filter).connect(gain).connect(this.master);
      src.start();
      return { filter, gain };
    };
    this.hiss = bed(1300, 0.7, 'bandpass');
    this.rumble = bed(340, 0.9, 'lowpass');
  }

  ready() {
    return this.enabled && this.ctx && this.ctx.state === 'running';
  }

  setEnabled(on) {
    this.enabled = on;
    try {
      localStorage.setItem(STORE_KEY, on ? '1' : '0');
    } catch {
      /* the setting just won't be remembered */
    }
    if (!on) this.slide(0, 0);
    this.listeners.forEach((fn) => fn(on));
  }

  onChange(fn) {
    this.listeners.add(fn);
  }

  /** An output with optional stereo position (-1 left .. 1 right) and reverb send. */
  bus(pan = 0, wet = 0) {
    const c = this.ctx;
    const input = c.createGain();
    let out = input;
    if (pan && c.createStereoPanner) {
      const panner = c.createStereoPanner();
      panner.pan.value = Math.max(-1, Math.min(1, pan));
      input.connect(panner);
      out = panner;
    }
    out.connect(this.master);
    if (wet) {
      const send = c.createGain();
      send.gain.value = wet;
      out.connect(send).connect(this.room);
    }
    return input;
  }

  ring(dest, at, freqs, decays, gains, level, pitch = 1, upper = 1) {
    const c = this.ctx;
    freqs.forEach((f, i) => {
      const peak = level * gains[i] * (i >= 2 ? upper : 1);
      if (peak < 0.002) return;
      const osc = c.createOscillator();
      const amp = c.createGain();
      osc.frequency.value = f * pitch * (1 + (Math.random() - 0.5) * 0.025);
      amp.gain.setValueAtTime(0, at);
      amp.gain.linearRampToValueAtTime(peak, at + 0.0012);
      amp.gain.setTargetAtTime(0, at + 0.0012, decays[i]);
      osc.connect(amp).connect(dest);
      osc.start(at);
      osc.stop(at + 0.002 + decays[i] * 7);
    });
  }

  tick(dest, at, level, freq, decay, type = 'highpass') {
    const c = this.ctx;
    const src = c.createBufferSource();
    src.buffer = this.white;
    const filter = c.createBiquadFilter();
    filter.type = type;
    filter.frequency.value = freq;
    if (type === 'bandpass') filter.Q.value = 1.2;
    const amp = c.createGain();
    amp.gain.setValueAtTime(level, at);
    amp.gain.setTargetAtTime(0, at, decay);
    src.connect(filter).connect(amp).connect(dest);
    src.start(at, Math.random() * 1.5);
    src.stop(at + decay * 9 + 0.01);
  }

  marimba(dest, at, freq, level) {
    this.ring(dest, at, [freq, freq * 3.93, freq * 9.2], [0.32, 0.1, 0.04], [1, 0.28, 0.08], level);
  }

  /** Two things knocking together. strength is 0..1, pan is -1..1. */
  impact(strength, pan = 0, a = 'plastic', b = 'plastic') {
    if (!this.ready()) return;
    const at = this.ctx.currentTime + 0.002;
    const level = 0.1 + 0.5 * Math.pow(strength, 0.8);
    const bright = 0.25 + 0.75 * strength;
    const out = this.bus(pan, 0.3);
    const ma = MATERIALS[a] || MATERIALS.plastic;
    const mb = MATERIALS[b] || MATERIALS.plastic;
    this.ring(out, at, ma.modes, ma.decay, ma.gain, level * 0.5, 0.96 + Math.random() * 0.08, bright);
    this.ring(out, at, mb.modes, mb.decay, mb.gain, level * 0.5, 0.96 + Math.random() * 0.08, bright);
    this.tick(out, at, level * (ma.click + mb.click) * 0.45, (ma.clickHz + mb.clickHz) / 2, 0.0022);
  }

  /** A pen dropping off the edge: a scrape, then a few bounces on the floor. */
  fallOff(pan = 0, material = 'plastic') {
    if (!this.ready()) return;
    const now = this.ctx.currentTime;
    const out = this.bus(pan, 0.55);
    const m = MATERIALS[material] || MATERIALS.plastic;
    const floor = MATERIALS.desk;
    this.tick(out, now, 0.04, 700, 0.06, 'bandpass');
    [[0.42, 1], [0.6, 0.45], [0.7, 0.22], [0.76, 0.1]].forEach(([delay, k]) => {
      const at = now + delay + Math.random() * 0.02;
      this.ring(out, at, m.modes, m.decay, m.gain, 0.42 * k, 0.9 + Math.random() * 0.15, k);
      this.ring(out, at, floor.modes, floor.decay, floor.gain, 0.5 * k, 1);
      this.tick(out, at, 0.35 * k, 2400, 0.003);
    });
  }

  /** Continuous sliding noise; speed and spin are 0..1. Call with zeros to stop it. */
  slide(speed, spin) {
    if (!this.ctx || !this.hiss) return;
    const now = this.ctx.currentTime;
    const on = this.enabled && this.ctx.state === 'running';
    this.hiss.gain.gain.setTargetAtTime(on ? Math.min(0.3, speed * 0.3) : 0, now, 0.04);
    this.rumble.gain.gain.setTargetAtTime(on ? Math.min(0.45, spin * 0.42) : 0, now, 0.05);
    this.hiss.filter.frequency.setTargetAtTime(1000 + speed * 900, now, 0.05);
  }

  /** Named one-shot effects. */
  play(name, amount = 1) {
    if (!this.ready()) return;
    const at = this.ctx.currentTime + 0.002;
    try {
      switch (name) {
        case 'flick': { // a finger snapping the pen away
          const out = this.bus(0, 0.2);
          this.tick(out, at, 0.25 + amount * 0.3, 3800, 0.0018);
          this.ring(out, at, [160, 420], [0.025, 0.012], [1, 0.4], 0.18 + amount * 0.2);
          break;
        }
        case 'facet': {
          this.ring(this.bus(0, 0.1), at, [1150, 2600], [0.008, 0.005], [1, 0.4], 0.05 + amount * 0.08);
          break;
        }
        case 'ui': {
          this.ring(this.bus(0, 0), at, [2400, 5100], [0.006, 0.003], [1, 0.3], 0.06);
          break;
        }
        case 'turn': {
          this.ring(this.bus(0, 0.2), at, [1250, 3400], [0.03, 0.012], [1, 0.3], 0.08);
          break;
        }
        case 'myturn': { // two rising pings
          const out = this.bus(0, 0.2);
          this.ring(out, at, [1250, 3400], [0.03, 0.012], [1, 0.3], 0.12);
          this.ring(out, at + 0.09, [1660, 4500], [0.035, 0.012], [1, 0.3], 0.12);
          break;
        }
        case 'round': {
          const out = this.bus(0, 0.35);
          this.marimba(out, at, 392, 0.16);
          this.marimba(out, at + 0.13, 523, 0.18);
          break;
        }
        case 'win': {
          const out = this.bus(0, 0.35);
          [523, 659, 784].forEach((f, i) => this.marimba(out, at + i * 0.11, f, 0.2));
          break;
        }
        case 'fanfare': {
          const out = this.bus(0, 0.4);
          [523, 659, 784, 1047].forEach((f, i) => this.marimba(out, at + i * 0.12, f, 0.2));
          [523, 659, 784].forEach((f) => this.marimba(out, at + 0.62, f, 0.14));
          break;
        }
        case 'pick': { // a bright little bell
          this.ring(this.bus(0, 0.4), at, [2637, 6170, 9900], [0.32, 0.16, 0.07], [0.6, 0.25, 0.1], 0.2);
          break;
        }
        case 'tick': {
          this.ring(this.bus(0, 0.1), at, [3100, 5200], [0.006, 0.004], [1, 0.4], 0.12);
          break;
        }
        case 'timeout': {
          const out = this.bus(0, 0.2);
          this.ring(out, at, [900, 2400], [0.04, 0.015], [1, 0.3], 0.12);
          this.ring(out, at + 0.12, [700, 1900], [0.05, 0.015], [1, 0.3], 0.12);
          break;
        }
        case 'pop': { // chat bubble
          const out = this.bus(0, 0.1);
          const osc = this.ctx.createOscillator();
          const amp = this.ctx.createGain();
          osc.frequency.setValueAtTime(480, at);
          osc.frequency.exponentialRampToValueAtTime(980, at + 0.05);
          amp.gain.setValueAtTime(0.0001, at);
          amp.gain.exponentialRampToValueAtTime(0.09, at + 0.005);
          amp.gain.exponentialRampToValueAtTime(0.0001, at + 0.08);
          osc.connect(amp).connect(out);
          osc.start(at);
          osc.stop(at + 0.1);
          break;
        }
        case 'scribble': { // pen scratching on paper
          const out = this.bus(0, 0.15);
          for (let i = 0; i < 4; i++) {
            this.tick(out, at + i * 0.055 + Math.random() * 0.02, 0.05 + Math.random() * 0.04, 2600 + Math.random() * 1800, 0.018, 'bandpass');
          }
          break;
        }
        case 'stamp': { // a heavy thump: knockout
          const out = this.bus(0, 0.25);
          this.ring(out, at, [92, 210], [0.05, 0.03], [1, 0.4], 0.45);
          this.tick(out, at, 0.32, 1100, 0.014, 'bandpass');
          break;
        }
        default:
          break;
      }
    } catch {
      /* a sound failing must never break the game */
    }
  }
}

function readSetting() {
  try {
    return localStorage.getItem(STORE_KEY) !== '0';
  } catch {
    return true;
  }
}

export const sound = new SoundBoard();

// Any first tap or key press anywhere unlocks audio.
for (const type of ['pointerdown', 'keydown']) {
  window.addEventListener(type, () => sound.unlock(), { capture: true, passive: true });
}
