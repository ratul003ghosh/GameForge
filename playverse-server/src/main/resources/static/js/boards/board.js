// The game canvas: sizing, input, the animation loop, and the wooden desk every game sits on.
// Each game provides a renderer object (see paper.js and mat.js) with:
//   paper                      true for games drawn on a sheet of paper lying on the desk
//   tilt                       paper games: how far the sheet is turned on the desk (radians)
//   aspect(state, room)        width / height of the sheet (paper) or of the whole desk (flick games);
//                              room is the width / height of the space available
//   draw(ctx, w, h, board)     paint the sheet, or the whole desk
//   tag(player, board)         paper games: { text, chip } for the name tag above the player's pen
//   pointerDown/Move/Up(x, y, board)  optional input, in the same coordinates as draw()
//   key(event, board)          optional keyboard input
//   onState(state, prev)       optional: react to a new snapshot
//   onFrame(bodies)            optional: physics frames
//   busy()                     optional: true while an animation is running

import { paperRenderers } from './paper.js';
import { matRenderers } from './mat.js';

const RENDERERS = { ...paperRenderers, ...matRenderers };

export const FONT = 'Fredoka, "Segoe UI", system-ui, sans-serif';
export const EMOJI_FONT = '"Segoe UI Emoji", "Apple Color Emoji", "Noto Color Emoji", sans-serif';
export const INK = '#2B2A3D';      // ballpoint on paper
export const SUN = '#FFD23F';      // turn and highlighter yellow
export const PAPER = '#FBF7EC';    // cream notebook paper
export const BOT = '\u{1F916}';    // robot face, in front of bot names

export class Board {
  constructor(canvas, wrap, actions) {
    this.canvas = canvas;
    this.wrap = wrap;
    this.ctx = canvas.getContext('2d');
    this.actions = actions; // { move(move), flick(vx, vy) }
    this.state = null;
    this.renderer = null;
    this.game = null;
    this.cssW = 0;
    this.cssH = 0;
    this.sheet = null; // where the paper lies on the desk, for paper games
    this.frameRequested = false;

    new ResizeObserver(() => this.fit()).observe(wrap);
    canvas.addEventListener('pointerdown', (e) => this.pointer(e, 'pointerDown'));
    canvas.addEventListener('pointermove', (e) => this.pointer(e, 'pointerMove'));
    canvas.addEventListener('pointerup', (e) => this.pointer(e, 'pointerUp'));
    canvas.addEventListener('pointercancel', (e) => this.pointer(e, 'pointerUp'));
    canvas.addEventListener('pointerleave', (e) => this.pointer(e, 'pointerLeave'));
    canvas.addEventListener('keydown', (e) => {
      if (this.renderer?.key) this.renderer.key(e, this);
    });
  }

  setState(state) {
    const prev = this.state;
    if (state.game !== this.game) {
      this.game = state.game;
      this.renderer = RENDERERS[state.game] || null;
      this.ctx.clearRect(0, 0, this.canvas.width, this.canvas.height);
      this.renderer?.reset?.();
    }
    this.state = state;
    if (!this.renderer) return;
    this.renderer.onState?.(state, prev && prev.game === state.game ? prev : null, this);
    this.fit();
  }

  setFrame(bodies, hits) {
    this.renderer?.onFrame?.(bodies, hits, this);
    this.redraw();
  }

  // ---- helpers for renderers ----

  get me() {
    return this.state?.you;
  }

  isMyTurn() {
    return this.state && this.state.phase === 'PLAYING' && this.state.turnPlayerId === this.state.you;
  }

  player(id) {
    return this.state?.players.find((p) => p.id === id);
  }

  color(id) {
    const p = this.player(id);
    if (id === this.me) {
      try {
        const cfg = JSON.parse(localStorage.getItem('playverse_pen'));
        if (cfg?.bodyColor) return cfg.bodyColor;
      } catch {}
    }
    if (p && window.__playverseRoster && window.__playverseRoster[p.name]) {
      return window.__playverseRoster[p.name].bodyColor;
    }
    return p?.color || '#3B82F6';
  }

  initial(id) {
    const name = this.player(id)?.name || '?';
    return name.trim().charAt(0).toUpperCase();
  }

  /** Each seat gets its own kind of pen, keeping colors and models consistent across rounds */
  penStyle(id) {
    const p = this.player(id);
    if (id === this.me) {
      try {
        const cfg = JSON.parse(localStorage.getItem('playverse_pen'));
        if (cfg?.design) return cfg.design;
      } catch {}
    }
    if (p && window.__playverseRoster && window.__playverseRoster[p.name]) {
      return window.__playverseRoster[p.name].design || 'click';
    }
    const name = p?.name || id;
    const hash = name.split('').reduce((acc, c) => acc + c.charCodeAt(0), 0);
    return PEN_STYLES[hash % PEN_STYLES.length];
  }

  /** The name as shown on tags: a robot in front of bots. */
  tagName(id) {
    const p = this.player(id);
    if (!p) return '';
    return (p.bot || p.replacedByBot ? `${BOT} ` : '') + p.name;
  }

  turnId() {
    return this.state?.phase === 'PLAYING' ? this.state.turnPlayerId : null;
  }

  // ---- sizing & drawing ----

  fit() {
    if (!this.renderer || !this.state) return;
    const availW = Math.max(240, this.wrap.clientWidth - 8);
    const availH = Math.max(240, this.wrap.clientHeight - 14); // room for the desk's lip
    if (this.lastFittedGame === this.game
      && Math.abs(availW - (this.lastAvailW || 0)) < 2
      && Math.abs(availH - (this.lastAvailH || 0)) < 2
      && this.cssW > 0) {
      this.redraw();
      return;
    }
    this.lastFittedGame = this.game;
    this.lastAvailW = availW;
    this.lastAvailH = availH;
    const aspect = this.renderer.aspect(this.state, availW / availH);

    // Paper games: a desk wider than the sheet with everyone's pen beside it (landscape),
    // or a tall desk with the pens above and below the sheet (phones held upright).
    const paper = Boolean(this.renderer.paper);
    let deskAspect = aspect;
    if (paper) deskAspect = availW / availH >= 0.95 ? 1.34 : 0.64;
    let w = Math.min(availW, paper ? 1100 : 1440);
    let h = w / deskAspect;
    if (h > availH) {
      h = availH;
      w = h * deskAspect;
    }
    w = Math.floor(w);
    h = Math.floor(h);

    if (paper) {
      const landscape = deskAspect > 1;
      let sh = landscape ? h * 0.84 : w * 0.86 / aspect;
      let sw = sh * aspect;
      if (landscape && sw > w * 0.64) {
        sw = w * 0.64;
        sh = sw / aspect;
      }
      if (!landscape && sh > h * 0.62) {
        sh = h * 0.62;
        sw = sh * aspect;
      }
      this.sheet = { cx: w / 2, cy: h / 2 + (landscape ? 4 : 0), w: Math.floor(sw), h: Math.floor(sh), rot: this.renderer.tilt || 0, landscape };
    } else {
      this.sheet = null;
    }

    const dpr = window.devicePixelRatio || 1;
    if (w !== this.cssW || h !== this.cssH || this.canvas.width !== Math.round(w * dpr)) {
      this.cssW = w;
      this.cssH = h;
      this.canvas.style.width = `${w}px`;
      this.canvas.style.height = `${h}px`;
      this.canvas.width = Math.round(w * dpr);
      this.canvas.height = Math.round(h * dpr);
    }
    this.redraw();
  }

  redraw() {
    if (this.frameRequested) return;
    this.frameRequested = true;
    requestAnimationFrame(() => {
      this.frameRequested = false;
      this.draw();
      if (this.renderer?.busy?.()) this.redraw();
    });
  }

  draw() {
    if (!this.renderer || !this.state) return;
    const dpr = window.devicePixelRatio || 1;
    const ctx = this.ctx;
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    ctx.clearRect(0, 0, this.cssW, this.cssH);
    const sheet = this.sheet;
    if (!sheet) {
      this.renderer.draw(ctx, this.cssW, this.cssH, this);
      return;
    }
    drawDesk(ctx, this.cssW, this.cssH);
    const tags = drawPlayerPens(ctx, this);

    // the sheet, turned a little on the desk, with a soft shadow on the wood
    ctx.save();
    ctx.translate(sheet.cx, sheet.cy);
    ctx.rotate(sheet.rot);
    ctx.translate(-sheet.w / 2, -sheet.h / 2);
    ctx.save();
    ctx.shadowColor = 'rgba(45, 20, 0, .55)';
    ctx.shadowBlur = 22;
    ctx.shadowOffsetX = 4;
    ctx.shadowOffsetY = 10;
    ctx.fillStyle = PAPER;
    ctx.fillRect(0, 0, sheet.w, sheet.h);
    ctx.restore();
    ctx.beginPath();
    ctx.rect(0, 0, sheet.w, sheet.h);
    ctx.clip();
    this.renderer.draw(ctx, sheet.w, sheet.h, this);
    ctx.restore();

    for (const t of tags) tag(ctx, t.x, t.y, t);
  }

  pointer(event, kind) {
    if (!this.renderer?.[kind]) return;
    const rect = this.canvas.getBoundingClientRect();
    let x = event.clientX - rect.left;
    let y = event.clientY - rect.top;
    const s = this.sheet;
    if (s) {
      // into the sheet's own (turned) coordinates
      const dx = x - s.cx;
      const dy = y - s.cy;
      const c = Math.cos(-s.rot);
      const n = Math.sin(-s.rot);
      x = dx * c - dy * n + s.w / 2;
      y = dx * n + dy * c + s.h / 2;
    }
    if (kind === 'pointerDown') this.canvas.setPointerCapture?.(event.pointerId);
    this.renderer[kind](x, y, this, event);
    this.redraw();
  }
}

// ---------------------------------------------------------------- the desk

const woodCache = new Map();

/** The wooden desk, filling the given size. Painted once per size and then reused every frame. */
export function drawDesk(ctx, w, h, round = false) {
  const dpr = window.devicePixelRatio || 1;
  let deskStyle = 'office';
  try { deskStyle = localStorage.getItem('playverse_desk') || 'office'; } catch {}
  const key = `${w}x${h}@${dpr}:${round}:${deskStyle}`;
  if (!woodCache.has(key)) {
    if (woodCache.size > 6) woodCache.clear();
    woodCache.set(key, paintWood(w, h, dpr, round, deskStyle));
  }
  ctx.drawImage(woodCache.get(key), 0, 0, w, h);
}

function paintWood(w, h, dpr, round, deskStyle = 'office') {
  const canvas = document.createElement('canvas');
  canvas.width = Math.round(w * dpr);
  canvas.height = Math.round(h * dpr);
  const g = canvas.getContext('2d');
  g.scale(dpr, dpr);

  // Planks run along the long side of the desk (across, on a round table).
  const vertical = !round && h > w * 1.15;
  if (vertical) {
    g.translate(w, 0);
    g.rotate(Math.PI / 2);
  }
  const L = vertical ? h : w;
  const S = vertical ? w : h;
  const rand = seeded(round ? 23 : 11);

  const palettes = {
    office: ['#A39584', '#8B7D6C'],
    round: ['#8B8075', '#73685E'],
    bench: ['#D2BF9E', '#BCA682'],
    donut: ['#E5E8EC', '#C8CED6']
  };
  const [c1, c2] = palettes[deskStyle] || palettes.office;
  const base = g.createLinearGradient(0, 0, L, S);
  base.addColorStop(0, c1);
  base.addColorStop(1, c2);
  g.fillStyle = base;
  g.fillRect(0, 0, L, S);

  if (deskStyle === 'donut') {
    // White/grey marble veins (Pic 1)
    g.setTransform(dpr, 0, 0, dpr, 0, 0);
    for (let v = 0; v < 26; v++) {
      let vx = rand() * w;
      let vy = rand() * h;
      let ang = rand() * Math.PI * 2;
      g.beginPath();
      g.moveTo(vx, vy);
      for (let s = 0; s < 14; s++) {
        ang += (rand() - 0.5) * 1.1;
        vx += Math.cos(ang) * (w * 0.05 + rand() * 24);
        vy += Math.sin(ang) * (h * 0.05 + rand() * 24);
        g.lineTo(vx, vy);
      }
      g.strokeStyle = `rgba(90, 98, 112, ${0.14 + rand() * 0.2})`;
      g.lineWidth = 0.9 + rand() * 1.6;
      g.stroke();
    }
    const sheen = g.createRadialGradient(w * 0.4, h * 0.35, 10, w * 0.5, h * 0.5, Math.max(w, h) * 0.65);
    sheen.addColorStop(0, 'rgba(255, 255, 255, 0.25)');
    sheen.addColorStop(1, 'rgba(30, 35, 50, 0.24)');
    g.fillStyle = sheen;
    g.fillRect(0, 0, w, h);
    return canvas;
  }

  const rows = Math.max(3, Math.round(S / 88));
  const rowH = S / rows;
  for (let r = 0; r < rows; r++) {
    const y0 = r * rowH;
    let x = -rand() * L * 0.45;
    while (x < L) {
      const len = L * (0.36 + rand() * 0.5);
      const x0 = Math.max(0, x);
      const x1 = Math.min(L, x + len);
      // each plank a slightly different tone
      const tone = (rand() - 0.5) * 0.2;
      g.fillStyle = tone > 0 ? `rgba(255, 214, 160, ${tone})` : `rgba(70, 30, 5, ${-tone})`;
      g.fillRect(x0, y0, x1 - x0, rowH);
      // grain
      const lines = Math.round(rowH / 3.6);
      for (let i = 0; i < lines; i++) {
        const gy = y0 + ((i + rand()) * rowH) / lines;
        const amp = 0.8 + rand() * 2.6;
        const freq = 0.004 + rand() * 0.009;
        const phase = rand() * 6.3;
        g.beginPath();
        for (let gx = x0; gx <= x1 + 8; gx += 8) {
          const yy = gy + Math.sin(gx * freq + phase) * amp + Math.sin(gx * freq * 3.3 + phase) * amp * 0.3;
          if (gx === x0) g.moveTo(gx, yy);
          else g.lineTo(Math.min(gx, x1), yy);
        }
        g.strokeStyle = `rgba(82, 38, 10, ${0.08 + rand() * 0.16})`;
        g.lineWidth = 0.6 + rand() * 1.2;
        g.stroke();
      }
      if (x1 < L) {
        g.fillStyle = 'rgba(50, 22, 4, .6)';
        g.fillRect(x1 - 1, y0, 2, rowH);
        g.fillStyle = 'rgba(255, 220, 170, .12)';
        g.fillRect(x1 + 1, y0, 1, rowH);
      }
      x += len;
    }
    if (r > 0) {
      g.fillStyle = 'rgba(50, 22, 4, .66)';
      g.fillRect(0, y0 - 1, L, 2.2);
      g.fillStyle = 'rgba(255, 220, 170, .14)';
      g.fillRect(0, y0 + 1.2, L, 1);
    }
  }
  // a coffee-cup ring someone left behind
  g.setTransform(dpr, 0, 0, dpr, 0, 0);
  const ringR = Math.min(w, h) * 0.055;
  g.beginPath();
  g.arc(w * 0.82, h * 0.27, ringR, 0, Math.PI * 2);
  g.strokeStyle = 'rgba(60, 25, 5, .16)';
  g.lineWidth = ringR * 0.16;
  g.stroke();

  if (deskStyle === 'bench') {
    g.save();
    g.strokeStyle = 'rgba(40, 50, 75, 0.22)';
    g.fillStyle = 'rgba(40, 50, 75, 0.22)';
    g.font = `700 ${Math.max(12, Math.round(w * 0.018))}px Fredoka, sans-serif`;
    g.save();
    g.translate(w * 0.22, h * 0.24);
    g.rotate(-0.12);
    g.fillText('A + R', 0, 0);
    g.restore();
    // Tic-tac-toe doodle
    const tx = w * 0.54, ty = h * 0.21, ts = Math.max(14, w * 0.025);
    g.lineWidth = 1.6;
    g.beginPath();
    g.moveTo(tx - ts * 0.3, ty - ts); g.lineTo(tx - ts * 0.3, ty + ts);
    g.moveTo(tx + ts * 0.3, ty - ts); g.lineTo(tx + ts * 0.3, ty + ts);
    g.moveTo(tx - ts, ty - ts * 0.3); g.lineTo(tx + ts, ty - ts * 0.3);
    g.moveTo(tx - ts, ty + ts * 0.3); g.lineTo(tx + ts, ty + ts * 0.3);
    g.stroke();
    g.fillText('PLAYVERSE 2026', w * 0.72, h * 0.82);
    g.restore();
  }

  // lamp light in the middle, darker towards the edges
  const light = g.createRadialGradient(w * 0.45, h * 0.4, Math.min(w, h) * 0.12, w * 0.5, h * 0.5, Math.max(w, h) * 0.75);
  light.addColorStop(0, `rgba(255, 205, 150, ${round ? 0.16 : 0.1})`);
  light.addColorStop(1, `rgba(35, 12, 0, ${round ? 0.3 : 0.45})`);
  g.fillStyle = light;
  g.fillRect(0, 0, w, h);

  if (round) {
    // cut out the round table top, with a bevelled rim
    const r = Math.min(w, h) / 2;
    g.globalCompositeOperation = 'destination-in';
    g.beginPath();
    g.arc(w / 2, h / 2, r - 1, 0, Math.PI * 2);
    g.fill();
    g.globalCompositeOperation = 'source-over';
    const rim = g.createRadialGradient(w / 2, h / 2, r * 0.86, w / 2, h / 2, r);
    rim.addColorStop(0, 'rgba(30, 10, 0, 0)');
    rim.addColorStop(1, 'rgba(30, 10, 0, .3)');
    g.fillStyle = rim;
    g.fill();
    g.strokeStyle = 'rgba(255, 228, 190, .45)';
    g.lineWidth = 1.5;
    g.beginPath();
    g.arc(w / 2, h / 2, r - 1.5, 0, Math.PI * 2);
    g.stroke();
  } else {
    g.strokeStyle = 'rgba(255, 228, 190, .3)';
    g.lineWidth = 2;
    g.beginPath();
    g.roundRect(1, 1, w - 2, h - 2, 14);
    g.stroke();
  }
  return canvas;
}

// ---------------------------------------------------------------- paper

/**
 * Cream notebook paper filling (0, 0, w, h).
 * lined: ruled lines, a red margin and punch holes. Otherwise graph paper with squares of `step`.
 */
export function drawPaper(ctx, w, h, { lined = false, step = 20 } = {}) {
  ctx.save();
  const tint = ctx.createLinearGradient(0, 0, w, h);
  tint.addColorStop(0, '#FDFBF4');
  tint.addColorStop(1, '#F3EEDF');
  ctx.fillStyle = tint;
  ctx.fillRect(0, 0, w, h);
  ctx.lineWidth = 1;
  ctx.beginPath();
  if (lined) {
    const gap = Math.max(12, h / 30);
    for (let y = gap * 1.6; y < h - gap * 0.3; y += gap) {
      ctx.moveTo(0, Math.round(y) + 0.5);
      ctx.lineTo(w, Math.round(y) + 0.5);
    }
    ctx.strokeStyle = 'rgba(110, 150, 210, .3)';
    ctx.stroke();
    ctx.beginPath();
    ctx.moveTo(Math.round(w * 0.11) + 0.5, 0);
    ctx.lineTo(Math.round(w * 0.11) + 0.5, h);
    ctx.strokeStyle = 'rgba(232, 110, 125, .55)';
    ctx.lineWidth = 1.3;
    ctx.stroke();
    // punch holes
    for (const fy of [0.19, 0.5, 0.81]) {
      ctx.beginPath();
      ctx.arc(w * 0.052, h * fy, Math.max(4, w * 0.016), 0, Math.PI * 2);
      ctx.fillStyle = '#CFCAC0';
      ctx.fill();
      ctx.strokeStyle = 'rgba(0, 0, 0, .08)';
      ctx.stroke();
    }
  } else {
    for (let x = step; x < w; x += step) {
      ctx.moveTo(Math.round(x) + 0.5, 0);
      ctx.lineTo(Math.round(x) + 0.5, h);
    }
    for (let y = step; y < h; y += step) {
      ctx.moveTo(0, Math.round(y) + 0.5);
      ctx.lineTo(w, Math.round(y) + 0.5);
    }
    ctx.strokeStyle = 'rgba(110, 150, 210, .2)';
    ctx.stroke();
  }
  // a faint fold shadow at the edges
  const edge = ctx.createLinearGradient(0, 0, w, 0);
  edge.addColorStop(0, 'rgba(120, 90, 40, .06)');
  edge.addColorStop(0.04, 'rgba(120, 90, 40, 0)');
  edge.addColorStop(0.96, 'rgba(120, 90, 40, 0)');
  edge.addColorStop(1, 'rgba(120, 90, 40, .08)');
  ctx.fillStyle = edge;
  ctx.fillRect(0, 0, w, h);
  ctx.restore();
}

// ---------------------------------------------------------------- players' pens beside the sheet

/** Draws each player's pen next to the paper and returns where their name tags go. */
function drawPlayerPens(ctx, board) {
  const st = board.state;
  const sheet = board.sheet;
  const players = st.players;
  const turnId = board.turnId();
  const W = board.cssW;
  const H = board.cssH;
  const sides = [players.filter((_, i) => i % 2 === 0), players.filter((_, i) => i % 2 === 1)];
  const tags = [];
  sides.forEach((list, side) => {
    list.forEach((p, i) => {
      const index = players.indexOf(p);
      const jiggle = (seeded(index * 17 + 3)() - 0.5) * 0.16;
      let cx;
      let cy;
      let len;
      let angle;
      if (sheet.landscape) {
        // standing up on the left and right of the sheet, tip down
        const gutter = W / 2 - sheet.w / 2;
        cx = side === 0 ? gutter / 2 : W - gutter / 2;
        const slot = (H - 40) / list.length;
        len = Math.min(H * 0.24, slot * 0.6, gutter * 0.95);
        cy = 40 + slot * (i + 0.5) + len * 0.1;
        angle = Math.PI / 2 + jiggle + (side === 0 ? 0.06 : -0.06);
      } else {
        // lying across, above and below the sheet
        const band = H / 2 - sheet.h / 2;
        const slot = W / list.length;
        len = Math.min(W * 0.34, slot * 0.68);
        cx = slot * (i + 0.5);
        cy = side === 0 ? band * 0.62 : H - band * 0.42;
        angle = jiggle * 0.6 + (side === 0 ? 0.08 : -0.06);
      }
      const turn = p.id === turnId;
      if (turn) penHalo(ctx, cx, cy, len, angle);
      drawPen(ctx, cx, cy, len, angle, p.color, board.penStyle(p.id));
      const info = board.renderer.tag?.(p, board) || {};
      const above = sheet.landscape ? cy - len / 2 - 18 : cy - Math.max(16, len * 0.07) - 17;
      // keep the tag mostly on the wood beside the sheet; long names may overlap its edge a little
      const sheetLeft = sheet.cx - sheet.w / 2 + 34;
      const sheetRight = sheet.cx + sheet.w / 2 - 34;
      const bounds = sheet.landscape ? (side === 0 ? { min: 4, max: sheetLeft } : { min: sheetRight, max: W - 4 }) : { min: 4, max: W - 4 };
      tags.push({ x: cx, y: above, text: info.text ?? board.tagName(p.id), chip: info.chip, rim: turn ? SUN : p.color, turn, pointer: false, ...bounds });
    });
  });
  return tags;
}

/** The glowing yellow outline around the pen whose turn it is. */
export function penHalo(ctx, cx, cy, len, angle) {
  ctx.save();
  ctx.translate(cx, cy);
  ctx.rotate(angle);
  const wide = Math.max(14, len * 0.15);
  ctx.beginPath();
  ctx.roundRect(-len / 2 - wide * 0.35, -wide / 2, len + wide * 0.7, wide, wide / 2);
  ctx.fillStyle = 'rgba(255, 210, 63, .12)';
  ctx.fill();
  ctx.strokeStyle = SUN;
  ctx.lineWidth = 2.2;
  ctx.shadowColor = 'rgba(255, 210, 63, .7)';
  ctx.shadowBlur = 10;
  ctx.stroke();
  ctx.restore();
}

// ---------------------------------------------------------------- pens

const PEN_STYLES = ['click', 'gel', 'mechanical', 'click2', 'gel2', 'fountain'];

function drawFountain(ctx, W, len, color) {
  const top = -len / 2;
  const gripStart = len / 2 - len * 0.28;
  const nibStart = len / 2 - len * 0.12;

  // Cap / Top finial (gold/silver)
  ctx.fillStyle = cylinder(ctx, W * 0.7, '#D4AF37');
  ctx.beginPath();
  ctx.roundRect(-W * 0.35, top - len * 0.02, W * 0.7, len * 0.05, 3);
  ctx.fill();

  // Barrel
  ctx.beginPath();
  ctx.roundRect(-W / 2, top + len * 0.03, W, gripStart - top, [W / 2, W / 2, 2, 2]);
  ctx.fillStyle = cylinder(ctx, W, color);
  ctx.fill();

  // Gold Clip
  ctx.beginPath();
  ctx.roundRect(-W * 0.8, top + len * 0.06, W * 0.34, len * 0.32, W * 0.15);
  ctx.fillStyle = '#E5C058';
  ctx.fill();

  // Metallic section grip
  const grip = ctx.createLinearGradient(-W / 2, 0, W / 2, 0);
  grip.addColorStop(0, '#555');
  grip.addColorStop(0.5, '#222');
  grip.addColorStop(1, '#111');
  ctx.fillStyle = grip;
  ctx.fillRect(-W * 0.44, gripStart, W * 0.88, nibStart - gripStart);

  // Gold nib
  ctx.beginPath();
  ctx.moveTo(-W * 0.4, nibStart);
  ctx.lineTo(W * 0.4, nibStart);
  ctx.lineTo(0, len / 2);
  ctx.closePath();
  ctx.fillStyle = '#E6C65A';
  ctx.fill();
  ctx.strokeStyle = '#997E25';
  ctx.lineWidth = 0.8;
  ctx.stroke();
}

/**
 * A pen lying on the desk, centred on (cx, cy), `len` long, pointing its tip along `angle`.
 * Styles: click (a ballpoint with a clip and grip), gel (clear barrel showing the ink),
 * fountain (executive pen with gold nib). The "2" variants have stripes.
 */
export function drawPen(ctx, cx, cy, len, angle, color, style = 'click', alpha = 1) {
  const W = Math.max(4.5, len * 0.068);
  const top = -len / 2;
  ctx.save();
  ctx.globalAlpha = alpha;
  ctx.translate(cx, cy);
  ctx.rotate(angle - Math.PI / 2); // draw along +y (tip at the bottom), then turn into place

  // shadow on the wood
  ctx.save();
  ctx.shadowColor = 'rgba(30, 10, 0, .55)';
  ctx.shadowBlur = W * 1.2;
  ctx.shadowOffsetX = W * 0.5;
  ctx.shadowOffsetY = W * 0.6;
  ctx.beginPath();
  ctx.roundRect(-W / 2, top, W, len * 0.88, W / 2);
  ctx.fillStyle = '#000';
  ctx.fill();
  ctx.restore();

  const base = style.replace('2', '');
  const striped = style.endsWith('2');
  if (base === 'custom_pencil') drawPencil(ctx, W, len, color);
  else if (base === 'gel') drawGel(ctx, W, len, color);
  else if (base === 'fountain') drawFountain(ctx, W, len, color);
  else drawClick(ctx, W, len, color);
  if (striped) {
    ctx.save();
    ctx.beginPath();
    ctx.rect(-W / 2, top + len * 0.1, W, len * 0.5);
    ctx.clip();
    ctx.fillStyle = 'rgba(255, 255, 255, .55)';
    for (let y = top + len * 0.12; y < top + len * 0.6; y += W * 1.4) {
      ctx.beginPath();
      ctx.moveTo(-W / 2, y);
      ctx.lineTo(W / 2, y + W * 0.7);
      ctx.lineTo(W / 2, y + W * 1.05);
      ctx.lineTo(-W / 2, y + W * 0.35);
      ctx.fill();
    }
    ctx.restore();
  }
  ctx.restore();
}

function cylinder(ctx, W, color, light = 0.4, dark = -0.4) {
  const g = ctx.createLinearGradient(-W / 2, 0, W / 2, 0);
  g.addColorStop(0, shade(color, light));
  g.addColorStop(0.42, color);
  g.addColorStop(1, shade(color, dark));
  return g;
}

function drawClick(ctx, W, len, color) {
  const top = -len / 2;
  const gripStart = len / 2 - len * 0.3;
  const coneStart = len / 2 - len * 0.11;
  // plunger
  ctx.fillStyle = cylinder(ctx, W * 0.5, '#D9DEE8');
  ctx.beginPath();
  ctx.roundRect(-W * 0.25, top - len * 0.03, W * 0.5, len * 0.06, 2);
  ctx.fill();
  // barrel
  ctx.beginPath();
  ctx.roundRect(-W / 2, top + len * 0.02, W, gripStart - top, [W / 2, W / 2, 2, 2]);
  ctx.fillStyle = cylinder(ctx, W, color);
  ctx.fill();
  // clip
  ctx.beginPath();
  ctx.roundRect(-W * 0.78, top + len * 0.05, W * 0.32, len * 0.3, W * 0.15);
  ctx.fillStyle = '#E3E7EF';
  ctx.fill();
  ctx.fillStyle = 'rgba(0, 0, 0, .2)';
  ctx.fillRect(-W * 0.5, top + len * 0.05, W * 0.08, len * 0.3);
  // shine
  ctx.fillStyle = 'rgba(255, 255, 255, .35)';
  ctx.fillRect(-W * 0.22, top + len * 0.08, W * 0.14, gripStart - top - len * 0.1);
  // rubber grip
  const grip = ctx.createLinearGradient(-W / 2, 0, W / 2, 0);
  grip.addColorStop(0, '#55506B');
  grip.addColorStop(0.5, '#2A2635');
  grip.addColorStop(1, '#141119');
  ctx.fillStyle = grip;
  ctx.fillRect(-W * 0.47, gripStart, W * 0.94, coneStart - gripStart);
  ctx.strokeStyle = 'rgba(255, 255, 255, .13)';
  ctx.lineWidth = 1;
  ctx.beginPath();
  for (let y = gripStart + 2.5; y < coneStart - 1; y += 3) {
    ctx.moveTo(-W * 0.47, y);
    ctx.lineTo(W * 0.47, y);
  }
  ctx.stroke();
  metalTip(ctx, W, len, coneStart, color);
}

function drawPencil(ctx, W, len, color) {
  const top = -len / 2;
  const woodStart = len / 2 - len * 0.16;
  // eraser and its metal band
  ctx.fillStyle = cylinder(ctx, W, '#F28CA0', 0.3, -0.3);
  ctx.beginPath();
  ctx.roundRect(-W / 2, top, W, len * 0.07, [W / 2.5, W / 2.5, 0, 0]);
  ctx.fill();
  ctx.fillStyle = cylinder(ctx, W, '#C9CED8', 0.5, -0.45);
  ctx.fillRect(-W / 2, top + len * 0.065, W, len * 0.065);
  ctx.strokeStyle = 'rgba(0, 0, 0, .18)';
  ctx.lineWidth = 0.8;
  ctx.beginPath();
  ctx.moveTo(-W / 2, top + len * 0.09);
  ctx.lineTo(W / 2, top + len * 0.09);
  ctx.moveTo(-W / 2, top + len * 0.11);
  ctx.lineTo(W / 2, top + len * 0.11);
  ctx.stroke();
  // six-sided painted body: three visible faces
  const bodyTop = top + len * 0.13;
  const faces = [shade(color, 0.32), color, shade(color, -0.3)];
  faces.forEach((c, i) => {
    ctx.fillStyle = c;
    ctx.fillRect(-W / 2 + (i * W) / 3, bodyTop, W / 3 + 0.4, woodStart - bodyTop);
  });
  // sharpened wood and the lead
  ctx.beginPath();
  ctx.moveTo(-W / 2, woodStart);
  ctx.lineTo(W / 2, woodStart);
  ctx.lineTo(W * 0.14, len / 2 - len * 0.03);
  ctx.lineTo(-W * 0.14, len / 2 - len * 0.03);
  ctx.closePath();
  ctx.fillStyle = '#E8C493';
  ctx.fill();
  ctx.beginPath();
  ctx.moveTo(-W * 0.14, len / 2 - len * 0.03);
  ctx.lineTo(W * 0.14, len / 2 - len * 0.03);
  ctx.lineTo(0, len / 2);
  ctx.closePath();
  ctx.fillStyle = '#3A3A44';
  ctx.fill();
}

function drawGel(ctx, W, len, color) {
  const top = -len / 2;
  const gripStart = len / 2 - len * 0.27;
  const coneStart = len / 2 - len * 0.11;
  // coloured end cap
  ctx.beginPath();
  ctx.roundRect(-W / 2, top, W, len * 0.12, [W / 2, W / 2, 1, 1]);
  ctx.fillStyle = cylinder(ctx, W, color);
  ctx.fill();
  // clear barrel with the ink refill inside
  ctx.beginPath();
  ctx.rect(-W / 2, top + len * 0.12, W, gripStart - top - len * 0.12);
  ctx.fillStyle = 'rgba(238, 244, 255, .82)';
  ctx.fill();
  ctx.fillStyle = color;
  ctx.fillRect(-W * 0.14, top + len * 0.14, W * 0.28, gripStart - top - len * 0.14);
  ctx.fillStyle = 'rgba(255, 255, 255, .6)';
  ctx.fillRect(-W * 0.4, top + len * 0.14, W * 0.12, gripStart - top - len * 0.16);
  ctx.strokeStyle = 'rgba(80, 90, 120, .45)';
  ctx.lineWidth = 0.8;
  ctx.strokeRect(-W / 2, top + len * 0.12, W, gripStart - top - len * 0.12);
  // coloured clip
  ctx.beginPath();
  ctx.roundRect(-W * 0.78, top + len * 0.02, W * 0.3, len * 0.28, W * 0.15);
  ctx.fillStyle = shade(color, -0.15);
  ctx.fill();
  // translucent grip
  ctx.fillStyle = withAlpha(color, 0.55);
  ctx.fillRect(-W * 0.47, gripStart, W * 0.94, coneStart - gripStart);
  metalTip(ctx, W, len, coneStart, color);
}

function metalTip(ctx, W, len, coneStart, color) {
  const cone = ctx.createLinearGradient(-W / 2, 0, W / 2, 0);
  cone.addColorStop(0, '#F2F4F8');
  cone.addColorStop(0.5, '#C4CAD6');
  cone.addColorStop(1, '#8A91A3');
  ctx.beginPath();
  ctx.moveTo(-W * 0.44, coneStart);
  ctx.lineTo(W * 0.44, coneStart);
  ctx.lineTo(W * 0.1, len / 2 - 1);
  ctx.lineTo(-W * 0.1, len / 2 - 1);
  ctx.closePath();
  ctx.fillStyle = cone;
  ctx.fill();
  ctx.beginPath();
  ctx.arc(0, len / 2, Math.max(1.2, W * 0.13), 0, Math.PI * 2);
  ctx.fillStyle = color;
  ctx.fill();
}

// ---------------------------------------------------------------- name tags

/**
 * A name tag: a dark pill with a coloured rim, centred on (x, y).
 * opts: text, rim, turn (bold yellow), chip (small dark pill on the right), pointer (arrow below).
 */
export function tag(ctx, x, y, { text, rim, turn = false, chip = null, pointer = false, min = 4, max = null }) {
  ctx.save();
  if (max === null) max = ctx.canvas.width / (window.devicePixelRatio || 1) - 4;
  const size = turn ? 11.5 : 10.5;
  ctx.font = `700 10px ${FONT}`;
  const cw = chip ? Math.max(14, ctx.measureText(chip).width + 8) : 0;
  ctx.font = `700 ${size}px ${FONT}`;
  // squeeze long names so the tag fits the space it has
  const room = max - min - 16 - (chip ? cw + 4 : 0);
  const tw = Math.max(24, Math.min(ctx.measureText(text).width, 130, room));
  const ph = turn ? 21 : 19;
  const pw = tw + 16 + (chip ? cw + 4 : 0);
  const left = Math.max(min, Math.min(max - pw, x - pw / 2));
  ctx.shadowColor = 'rgba(0, 0, 0, .35)';
  ctx.shadowBlur = 6;
  ctx.shadowOffsetY = 2;
  ctx.beginPath();
  ctx.roundRect(left, y - ph / 2, pw, ph, ph / 2);
  ctx.fillStyle = 'rgba(30, 22, 58, .94)';
  ctx.fill();
  ctx.shadowColor = 'transparent';
  ctx.lineWidth = turn ? 2.6 : 2.2;
  ctx.strokeStyle = rim;
  ctx.stroke();
  if (pointer) {
    ctx.beginPath();
    ctx.moveTo(x - 6, y + ph / 2 + 1);
    ctx.lineTo(x + 6, y + ph / 2 + 1);
    ctx.lineTo(x, y + ph / 2 + 8);
    ctx.closePath();
    ctx.fillStyle = rim;
    ctx.fill();
  }
  ctx.fillStyle = '#FFFFFF';
  ctx.textAlign = 'left';
  ctx.textBaseline = 'middle';
  ctx.font = `700 ${size}px ${FONT}, ${EMOJI_FONT}`;
  ctx.fillText(text, left + 11, y + 1, tw);
  if (chip) {
    const cx = left + 11 + tw + 6;
    ctx.beginPath();
    ctx.roundRect(cx, y - 8.5, cw, 17, 8.5);
    ctx.fillStyle = 'rgba(255, 255, 255, .13)';
    ctx.fill();
    ctx.fillStyle = '#FFFFFF';
    ctx.font = `700 11px ${FONT}`;
    ctx.textAlign = 'center';
    ctx.fillText(chip, cx + cw / 2, y + 1);
  }
  ctx.restore();
}

// ---------------------------------------------------------------- drawing helpers

/** Small deterministic random generator so hand-drawn lines look the same every frame. */
export function seeded(seed) {
  let a = seed >>> 0;
  return () => {
    a = (a + 0x6d2b79f5) >>> 0;
    let t = a;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

/** A slightly wobbly pen line. `progress` (0..1) draws only part of it, for animations. */
export function penLine(ctx, x1, y1, x2, y2, rand, wobble, progress = 1) {
  const mx = (x1 + x2) / 2 + (rand() - 0.5) * wobble;
  const my = (y1 + y2) / 2 + (rand() - 0.5) * wobble;
  ctx.beginPath();
  ctx.moveTo(x1, y1);
  if (progress >= 1) {
    ctx.quadraticCurveTo(mx, my, x2, y2);
  } else {
    const steps = 16;
    for (let i = 1; i <= Math.ceil(steps * progress); i++) {
      const t = Math.min(i / steps, progress);
      const x = (1 - t) * (1 - t) * x1 + 2 * (1 - t) * t * mx + t * t * x2;
      const y = (1 - t) * (1 - t) * y1 + 2 * (1 - t) * t * my + t * t * y2;
      ctx.lineTo(x, y);
    }
  }
  ctx.stroke();
}

/** Thick translucent highlighter stroke. */
export function highlighter(ctx, x1, y1, x2, y2, width, color = SUN) {
  ctx.save();
  ctx.globalAlpha = 0.6;
  ctx.strokeStyle = color;
  ctx.lineCap = 'round';
  ctx.lineWidth = width;
  ctx.beginPath();
  ctx.moveTo(x1, y1);
  ctx.lineTo(x2, y2);
  ctx.stroke();
  ctx.restore();
}

export function withAlpha(hex, alpha) {
  const n = parseInt(hex.slice(1), 16);
  return `rgba(${(n >> 16) & 255}, ${(n >> 8) & 255}, ${n & 255}, ${alpha})`;
}

/** Lighten (amount > 0) or darken (amount < 0) a #RRGGBB colour. */
export function shade(hex, amount) {
  const n = parseInt(hex.slice(1), 16);
  const mix = (c) => Math.round(amount > 0 ? c + (255 - c) * amount : c * (1 + amount));
  return `rgb(${mix((n >> 16) & 255)}, ${mix((n >> 8) & 255)}, ${mix(n & 255)})`;
}
