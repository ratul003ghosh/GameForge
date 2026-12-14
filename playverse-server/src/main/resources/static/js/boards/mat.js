// Renderers for the flick games: Desk Duel (a wide wooden desk) and Bullseye (a round table
// with a target). The server runs the physics; we draw the frames it streams, smooth between
// them, and play the knocks, slides and falls as they happen.

import { drawDesk, drawPen, penHalo, tag, withAlpha, FONT, INK, SUN } from './board.js';
import { sound } from '../sound.js';

// target rings, outer to inner
const RING_FILLS = ['rgba(86, 152, 218, .72)', 'rgba(226, 233, 246, .78)', 'rgba(238, 128, 150, .88)', '#F2A65A'];
const TWEEN_MS = 36;
const FALL_MS = 520;
const FULL_POWER_DRAG = 40; // world units of pull-back for full power
const LIP = 8;              // px of table edge showing under the round table

function makeMatRenderer(kind) {
  const round = kind === 'BULLSEYE';
  return {
    kind,
    bodies: new Map(),
    sparks: [],
    aim: null,
    layout: null,
    lastFrameAt: 0,

    reset() {
      this.bodies.clear();
      this.sparks = [];
      this.aim = null;
    },

    aspect(state, room = 2) {
      const st = state.board;
      let deskStyle = 'office';
      try { deskStyle = localStorage.getItem('playverse_desk') || 'office'; } catch {}
      if (round || deskStyle === 'round' || deskStyle === 'donut' || st?.shape === 'round') return 1.0;
      // On a tall phone screen the wide desk is turned sideways so it fills the screen.
      this.turned = room < 0.85;
      return this.turned ? st.height / st.width : st.width / st.height;
    },

    onState(state) {
      const now = performance.now();
      const seen = new Set();
      const st = state.board;
      for (const b of st.bodies) {
        seen.add(b.id);
        const existing = this.bodies.get(b.id);
        if (!existing || !st.moving) {
          this.bodies.set(b.id, {
            owner: b.owner, x: b.x, y: b.y, a: b.a, fromX: b.x, fromY: b.y, fromA: b.a, t0: now,
            out: b.out, outAt: existing?.outAt ?? (b.out ? now - FALL_MS : 0),
          });
        }
      }
      for (const id of [...this.bodies.keys()]) {
        if (!seen.has(id)) this.bodies.delete(id);
      }
      if (!st.moving) sound.slide(0, 0);
      if (state.phase !== 'PLAYING' || state.turnPlayerId !== state.you) this.aim = null;
    },

    onFrame(frameBodies, hits, board) {
      const now = performance.now();
      const st = board.state?.board;
      const width = st?.width || 100;
      const dt = Math.max(0.016, Math.min(0.12, (now - this.lastFrameAt) / 1000));
      this.lastFrameAt = now;
      let fastest = 0;
      let spin = 0;
      const seen = new Set();
      for (const b of frameBodies) {
        seen.add(b.id);
        const cur = this.bodies.get(b.id);
        if (!cur) {
          this.bodies.set(b.id, { owner: b.owner, x: b.x, y: b.y, a: b.a, fromX: b.x, fromY: b.y, fromA: b.a, t0: now, out: b.out, outAt: b.out ? now : 0 });
          continue;
        }
        if (!b.out) {
          fastest = Math.max(fastest, Math.hypot(b.x - cur.x, b.y - cur.y) / dt);
          spin = Math.max(spin, Math.abs(angleDiff(cur.a, b.a)) / dt);
        }
        const p = position(cur, now);
        cur.fromX = p.x;
        cur.fromY = p.y;
        cur.fromA = p.a;
        cur.x = b.x;
        cur.y = b.y;
        cur.a = b.a;
        cur.t0 = now;
        if (b.out && !cur.out) {
          cur.out = true;
          cur.outAt = now;
          sound.fallOff(pan(cur.fromX, width));
        }
      }
      for (const id of [...this.bodies.keys()]) {
        if (!seen.has(id)) this.bodies.delete(id);
      }
      for (const hit of hits || []) {
        sound.impact(hit.i, pan(hit.x, width));
        const count = Math.min(8, Math.max(3, Math.round((hit.i || 0.5) * 7)));
        for (let k = 0; k < count; k++) {
          const ang = Math.random() * Math.PI * 2;
          const spd = 8 + Math.random() * 18;
          this.sparks.push({ x: hit.x, y: hit.y, vx: Math.cos(ang) * spd, vy: Math.sin(ang) * spd, t0: now });
        }
      }
      const max = st?.maxSpeed || 150;
      sound.slide(Math.min(1, fastest / max), Math.min(1, spin / 14));
    },

    busy() {
      const now = performance.now();
      for (const b of this.bodies.values()) {
        if (now - b.t0 < TWEEN_MS * 2) return true;
        if (b.out && now - b.outAt < FALL_MS) return true;
      }
      return Boolean(this.aim) || this.myTurn;
    },

    draw(ctx, w, h, board) {
      const st = board.state.board;
      const turned = !round && this.turned;
      const s = turned ? h / st.width : w / st.width;
      this.layout = { s, turned, w };
      // where a desk point ends up on screen (the desk may be turned a quarter turn)
      const screen = (x, y) => (turned ? { x: w - y * s, y: x * s } : { x: x * s, y: y * s });
      const spin = turned ? Math.PI / 2 : 0;
      ctx.save();
      if (turned) {
        ctx.translate(w, 0);
        ctx.rotate(Math.PI / 2);
      }
      this.myTurn = board.isMyTurn();
      const now = performance.now();
      const len = (st.penHalf + st.penRadius) * 2 * s;
      const turnId = board.turnId();

      if (round) {
        drawTable(ctx, w, st, s);
      } else {
        let deskStyle = 'office';
        try { deskStyle = localStorage.getItem('playverse_desk') || 'office'; } catch {}
        const dw = st.width * s;
        const dh = st.height * s;
        if (deskStyle === 'round' || deskStyle === 'donut' || st.shape === 'round') {
          const cx = dw / 2;
          const cy = dh / 2;
          const R = Math.min(dw, dh) * 0.485;
          const innerR = R * 0.29;

          // 3D beveled table lip underneath
          ctx.beginPath();
          ctx.arc(cx, cy + 8, R, 0, Math.PI * 2);
          ctx.fillStyle = deskStyle === 'donut' ? '#5A606C' : '#3E220D';
          ctx.fill();

          ctx.save();
          ctx.beginPath();
          ctx.arc(cx, cy, R, 0, Math.PI * 2, false);
          if (deskStyle === 'donut') {
            ctx.arc(cx, cy, innerR, 0, Math.PI * 2, true);
          }
          ctx.clip('evenodd');
          drawDesk(ctx, dw, dh, true);
          ctx.restore();

          // Outer table rim
          ctx.beginPath();
          ctx.arc(cx, cy, R, 0, Math.PI * 2);
          ctx.lineWidth = 3.5;
          ctx.strokeStyle = deskStyle === 'donut' ? 'rgba(255,255,255,0.6)' : 'rgba(30, 15, 5, 0.65)';
          ctx.stroke();

          // Inner donut hole rim & shadow
          if (deskStyle === 'donut') {
            ctx.beginPath();
            ctx.arc(cx, cy, innerR, 0, Math.PI * 2);
            ctx.lineWidth = 4;
            ctx.strokeStyle = 'rgba(60, 65, 75, 0.85)';
            ctx.stroke();

            ctx.beginPath();
            ctx.arc(cx, cy, innerR, 0, Math.PI * 2);
            ctx.fillStyle = 'rgba(10, 12, 18, 0.72)';
            ctx.fill();
          }
        } else {
          drawDesk(ctx, dw, dh);
        }
      }

      // Shrinking desk red border indicator
      if (st.mode === 'shrinking') {
        ctx.strokeStyle = 'rgba(239, 68, 68, 0.6)';
        ctx.lineWidth = 3;
        ctx.setLineDash([8, 6]);
        ctx.strokeRect(4, 4, st.width * s - 8, st.height * s - 8);
        ctx.setLineDash([]);
      }

      const tags = [];
      const isTeams = st.teams === 'teams' || window.__playverseAiState?.teams === 'teams';

      for (const [id, b] of this.bodies) {
        const p = position(b, now);
        let alpha = 1;
        let scale = 1;
        if (b.out) {
          const t = (now - b.outAt) / FALL_MS;
          if (t >= 1) continue;
          alpha = 1 - t;
          scale = 1 - t * 0.45;
        }

        const x = p.x * s;
        const y = p.y * s;

        // Draw obstacles in messy desk mode
        if (b.owner === 'obstacle') {
          ctx.save();
          ctx.translate(x, y);
          ctx.rotate(p.a);
          if (id === 'mug') {
            // Coffee mug
            ctx.beginPath();
            ctx.arc(0, 0, 7 * s, 0, Math.PI * 2);
            ctx.fillStyle = '#E2E8F0';
            ctx.fill();
            ctx.strokeStyle = '#94A3B8';
            ctx.lineWidth = 2;
            ctx.stroke();
            // Coffee inside
            ctx.beginPath();
            ctx.arc(0, 0, 5.2 * s, 0, Math.PI * 2);
            ctx.fillStyle = '#3E2723';
            ctx.fill();
          } else if (id === 'tape') {
            // Tape roll
            ctx.beginPath();
            ctx.arc(0, 0, 6 * s, 0, Math.PI * 2);
            ctx.fillStyle = 'rgba(255, 235, 150, 0.55)';
            ctx.fill();
            ctx.strokeStyle = '#D97706';
            ctx.lineWidth = 2.5;
            ctx.stroke();
            ctx.beginPath();
            ctx.arc(0, 0, 2.8 * s, 0, Math.PI * 2);
            ctx.fillStyle = '#F8FAFC';
            ctx.fill();
          } else {
            // Eraser
            ctx.fillStyle = '#F472B6';
            ctx.fillRect(-4 * s, -3.5 * s, 8 * s, 7 * s);
            ctx.strokeStyle = '#DB2777';
            ctx.lineWidth = 1.5;
            ctx.strokeRect(-4 * s, -3.5 * s, 8 * s, 7 * s);
          }
          ctx.restore();
          continue;
        }

        const turn = !round && id === turnId && !st.moving;

        // Team glow in teams mode
        if (isTeams && !b.out) {
          const teamIdx = board.state?.players?.findIndex(pl => pl.id === b.owner) ?? 0;
          const tColor = teamIdx % 2 === 0 ? 'rgba(59, 130, 246, 0.4)' : 'rgba(239, 68, 68, 0.4)';
          ctx.save();
          ctx.beginPath();
          ctx.arc(x, y, len * 0.45, 0, Math.PI * 2);
          ctx.fillStyle = tColor;
          ctx.shadowColor = teamIdx % 2 === 0 ? '#3B82F6' : '#EF4444';
          ctx.shadowBlur = 14;
          ctx.fill();
          ctx.restore();
        }

        if (turn) penHalo(ctx, x, y, len, p.a);
        drawPen(ctx, x, y, len * scale, p.a, board.color(b.owner), board.penStyle(b.owner), alpha);
        if (!b.out) {
          const at = screen(p.x, p.y);
          tags.push({ x: at.x, y: at.y - Math.abs(Math.sin(p.a + spin)) * len / 2 - 20, owner: b.owner, turn });
        }
      }

      // Bullseye: the next pen waits on the start spot, pointing at the target (or where you aim)
      let ready = null;
      if (round && turnId && !st.moving) {
        const shot = this.aim && this.myTurn ? launchVector(this.aim, this.penPos(board), st) : null;
        const a = shot ? Math.atan2(shot.dirY, shot.dirX) : 0;
        ready = { x: st.startX * s, y: st.startY * s, a };
        penHalo(ctx, ready.x, ready.y, len, a);
        drawPen(ctx, ready.x, ready.y, len, a, board.color(turnId), board.penStyle(turnId));
        tags.push({ x: ready.x, y: ready.y - Math.abs(Math.sin(a)) * len / 2 - 22, owner: turnId, turn: true });
      }

      if (this.aim && this.myTurn) drawAim(ctx, this.aim, this.penPos(board), st, s, board);

      // Draw crisp collision spark bursts
      if (this.sparks.length) {
        this.sparks = this.sparks.filter((sp) => now - sp.t0 < 320);
        for (const sp of this.sparks) {
          const dtS = (now - sp.t0) / 1000;
          const life = 1 - (now - sp.t0) / 320;
          ctx.globalAlpha = life;
          ctx.fillStyle = '#FDE047';
          ctx.beginPath();
          ctx.arc((sp.x + sp.vx * dtS) * s, (sp.y + sp.vy * dtS) * s, 2.2 * life, 0, Math.PI * 2);
          ctx.fill();
        }
        ctx.globalAlpha = 1;
      }

      ctx.restore();

      // name tags and the power read-out stay upright
      for (const t of tags) {
        if (!board.player(t.owner)) continue;
        tag(ctx, t.x, Math.max(16, t.y), {
          text: board.tagName(t.owner),
          rim: t.turn ? SUN : board.color(t.owner),
          turn: t.turn,
          pointer: t.turn,
        });
      }
      if (this.aim && this.myTurn) {
        const mineTag = tags.find((t) => t.owner === board.me && t.turn);
        drawPower(ctx, this.aim, this.penPos(board), st, mineTag ? Math.max(16, mineTag.y) - 26 : 30, screen);
      }
    },

    penPos(board) {
      const st = board.state.board;
      if (round) return { x: st.startX, y: st.startY, a: 0 };
      const mine = this.bodies.get(board.me);
      return mine ? { x: mine.x, y: mine.y, a: mine.a } : null;
    },

    toWorld(x, y) {
      const s = this.layout?.s || 1;
      if (this.layout?.turned) return { x: y / s, y: (this.layout.w - x) / s };
      return { x: x / s, y: y / s };
    },

    pointerDown(x, y, board) {
      if (!board.isMyTurn() || board.state.board.moving) return;
      const pen = this.penPos(board);
      if (!pen) return;
      const p = this.toWorld(x, y);
      const st = board.state.board;
      // grab anywhere along the pen (and a little around it)
      const reach = st.penRadius + 12;
      if (distanceToPen(p, pen, round ? 0 : st.penHalf) <= reach) {
        this.aim = { x: p.x, y: p.y };
      }
    },

    pointerMove(x, y) {
      if (this.aim) Object.assign(this.aim, this.toWorld(x, y));
    },

    pointerUp(x, y, board) {
      if (!this.aim) return;
      Object.assign(this.aim, this.toWorld(x, y));
      const shot = launchVector(this.aim, this.penPos(board), board.state.board);
      this.aim = null;
      if (shot && shot.speed >= 8 && board.isMyTurn()) board.actions.flick(shot.vx, shot.vy);
    },

    key(event) {
      if (event.key === 'Escape') this.aim = null;
    },
  };
}

function position(b, now) {
  const t = Math.min(1, (now - b.t0) / TWEEN_MS);
  return {
    x: b.fromX + (b.x - b.fromX) * t,
    y: b.fromY + (b.y - b.fromY) * t,
    a: b.fromA + angleDiff(b.fromA, b.a) * t,
  };
}

function angleDiff(from, to) {
  let d = (to - from) % (Math.PI * 2);
  if (d > Math.PI) d -= Math.PI * 2;
  if (d < -Math.PI) d += Math.PI * 2;
  return d;
}

function pan(x, width) {
  return Math.max(-1, Math.min(1, (x / width) * 2 - 1)) * 0.8;
}

function distanceToPen(p, pen, half) {
  const ux = Math.cos(pen.a);
  const uy = Math.sin(pen.a);
  const t = Math.max(-half, Math.min(half, (p.x - pen.x) * ux + (p.y - pen.y) * uy));
  return Math.hypot(p.x - (pen.x + ux * t), p.y - (pen.y + uy * t));
}

function launchVector(aim, pen, st) {
  if (!pen) return null;
  const sign = window.__playversePushAim ? -1 : 1;
  const dx = (pen.x - aim.x) * sign;
  const dy = (pen.y - aim.y) * sign;
  const len = Math.hypot(dx, dy);
  if (len < 0.5) return null;
  const speed = Math.min(st.maxSpeed, (len / FULL_POWER_DRAG) * st.maxSpeed);
  return { vx: (dx / len) * speed, vy: (dy / len) * speed, speed, dirX: dx / len, dirY: dy / len };
}

// ---------------------------------------------------------------- Bullseye's round table

function drawTable(ctx, w, st, s) {
  const r = w / 2;
  // the table's edge peeking out underneath
  ctx.beginPath();
  ctx.arc(r, r + LIP, r - 1, 0, Math.PI * 2);
  ctx.fillStyle = '#4A2A12';
  ctx.fill();
  drawDesk(ctx, w, w, true);

  const t = st.target;
  const rings = [...t.rings].reverse(); // outer first
  rings.forEach((ring, i) => {
    ctx.beginPath();
    ctx.arc(t.x * s, t.y * s, ring.r * s, 0, Math.PI * 2);
    ctx.fillStyle = RING_FILLS[i];
    ctx.fill();
    ctx.lineWidth = 1.5;
    ctx.strokeStyle = 'rgba(255, 255, 255, .7)';
    ctx.stroke();
  });
  // ring values at the top of each band; 10 in the middle
  ctx.fillStyle = withAlpha(INK, 0.85);
  ctx.textAlign = 'center';
  ctx.textBaseline = 'middle';
  const sorted = [...t.rings];
  sorted.forEach((ring, i) => {
    ctx.font = `700 ${Math.max(9, Math.round(2.4 * s))}px ${FONT}`;
    if (i === 0) {
      ctx.fillText(String(ring.points), t.x * s, t.y * s + 0.5);
      return;
    }
    const inner = sorted[i - 1].r;
    ctx.fillText(String(ring.points), t.x * s, (t.y - (inner + ring.r) / 2) * s + 1);
  });

  // the dashed line a pen must cross
  const dx = st.lineX - st.width / 2;
  const half = Math.sqrt(Math.max(0, (st.width / 2) ** 2 - dx * dx)) - 3;
  ctx.save();
  ctx.setLineDash([7, 6]);
  ctx.strokeStyle = 'rgba(255, 255, 255, .72)';
  ctx.lineWidth = 1.6;
  ctx.beginPath();
  ctx.moveTo(st.lineX * s, (st.height / 2 - half) * s);
  ctx.lineTo(st.lineX * s, (st.height / 2 + half) * s);
  ctx.stroke();
  ctx.restore();
}

// ---------------------------------------------------------------- aiming

function drawAim(ctx, aim, pen, st, s, board) {
  const shot = launchVector(aim, pen, st);
  if (!shot) return;
  const cx = pen.x * s;
  const cy = pen.y * s;
  ctx.save();
  // the rubber band back to the finger
  ctx.strokeStyle = 'rgba(255, 255, 255, .85)';
  ctx.lineWidth = 2;
  ctx.beginPath();
  ctx.moveTo(cx, cy);
  ctx.lineTo(aim.x * s, aim.y * s);
  ctx.stroke();
  ctx.beginPath();
  ctx.arc(aim.x * s, aim.y * s, 6, 0, Math.PI * 2);
  ctx.fillStyle = '#FACC15';
  ctx.fill();
  ctx.lineWidth = 2;
  ctx.strokeStyle = '#1E1B2E';
  ctx.stroke();

  // where the pen would stop if it hits nothing: white dotted trail + ghost pen or red X
  const distance = (shot.speed * shot.speed) / (2 * st.friction);
  const endWx = pen.x + shot.dirX * distance;
  const endWy = pen.y + shot.dirY * distance;
  const offDesk = endWx < 0 || endWx > st.width || endWy < 0 || endWy > st.height;

  const steps = Math.max(4, Math.round((distance * s) / 13));
  ctx.fillStyle = '#FFFFFF';
  for (let i = 1; i <= steps; i++) {
    const t = i / steps;
    const px = cx + shot.dirX * distance * s * t;
    const py = cy + shot.dirY * distance * s * t;
    ctx.globalAlpha = 0.92 - t * 0.45;
    ctx.beginPath();
    ctx.arc(px, py, 2.5, 0, Math.PI * 2);
    ctx.fill();
  }

  const ex = endWx * s;
  const ey = endWy * s;
  if (offDesk) {
    ctx.globalAlpha = 0.95;
    ctx.strokeStyle = '#EF4444';
    ctx.lineWidth = 3.2;
    ctx.lineCap = 'round';
    ctx.beginPath();
    ctx.moveTo(ex - 7, ey - 7); ctx.lineTo(ex + 7, ey + 7);
    ctx.moveTo(ex + 7, ey - 7); ctx.lineTo(ex - 7, ey + 7);
    ctx.stroke();
  } else if (board) {
    const len = (st.penHalf + st.penRadius) * 2 * s;
    drawPen(ctx, ex, ey, len, pen.a, board.color(board.me), board.penStyle(board.me), 0.34);
  }
  ctx.globalAlpha = 1;
  ctx.restore();
}

function drawPower(ctx, aim, pen, st, y, screen) {
  const shot = launchVector(aim, pen, st);
  if (!shot) return;
  const pct = Math.round((shot.speed / st.maxSpeed) * 100);
  ctx.save();
  ctx.font = `700 13px ${FONT}`;
  ctx.textAlign = 'center';
  ctx.textBaseline = 'middle';
  ctx.lineWidth = 3;
  ctx.strokeStyle = 'rgba(20, 16, 40, .92)';
  const x = screen(pen.x, pen.y).x;
  y = Math.max(12, y);
  ctx.strokeText(`${pct}%`, x, y);
  ctx.fillStyle = pct >= 90 ? '#FF8A5B' : '#22C55E';
  ctx.fillText(`${pct}%`, x, y);
  ctx.restore();
}

const deskDuel = makeMatRenderer('DESK_DUEL');

export const matRenderers = {
  BULLSEYE: makeMatRenderer('BULLSEYE'),
  DESK_DUEL: deskDuel,
  PEN_FIGHT: deskDuel,
};
