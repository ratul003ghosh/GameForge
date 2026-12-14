// Renderers for the paper games: Tic-Tac-Toe, Dots & Boxes and Bingo.

import { drawPaper, highlighter, penLine, seeded, withAlpha, BOT, FONT, INK } from './board.js';

const X_MARK = '\u2715';
const O_MARK = '\u25EF';

function botPrefix(p) {
  return p.bot || p.replacedByBot ? `${BOT} ` : '';
}

const DRAW_MS = 260;

// ================================================================== Tic-Tac-Toe

const ticTacToe = {
  paper: true,
  tilt: -0.012,
  hover: -1,
  born: new Map(), // cell -> time the mark appeared (for the draw-in animation)
  layout: null,

  reset() {
    this.hover = -1;
    this.born.clear();
  },

  aspect() {
    return 1;
  },

  tag(p, board) {
    const b = board.state.board;
    const mark = p.id === b.x ? X_MARK : p.id === b.o ? O_MARK : '';
    return { text: `${botPrefix(p)}${mark ? `${mark} ` : ''}${p.name}` };
  },

  onState(state, prev) {
    const now = performance.now();
    if (!prev || prev.round !== state.round) {
      this.born.clear();
      return;
    }
    state.board.board.forEach((owner, i) => {
      if (owner && !prev.board.board[i]) this.born.set(i, now);
    });
  },

  busy() {
    const now = performance.now();
    return [...this.born.values()].some((t) => now - t < DRAW_MS * 2);
  },

  draw(ctx, w, h, board) {
    const s = Math.min(w, h);
    drawPaper(ctx, w, h, { lined: true });
    const m = s * 0.13;
    const cell = (s - 2 * m) / 3;
    this.layout = { m, cell };
    const state = board.state;
    const b = state.board;
    const rand = seeded(state.round * 97 + 13);

    // Winning line goes under the marks, like a highlighter on paper.
    if (b.winLine) {
      const [a, , c] = b.winLine;
      const p1 = center(a, m, cell);
      const p2 = center(c, m, cell);
      const dx = (p2.x - p1.x) * 0.12;
      const dy = (p2.y - p1.y) * 0.12;
      highlighter(ctx, p1.x - dx, p1.y - dy, p2.x + dx, p2.y + dy, cell * 0.42);
    }

    ctx.strokeStyle = withAlpha(INK, 0.92);
    ctx.lineWidth = Math.max(2.2, s * 0.0095);
    ctx.lineCap = 'round';
    for (let i = 1; i <= 2; i++) {
      penLine(ctx, m + cell * i, m * 0.7, m + cell * i, s - m * 0.7, rand, cell * 0.06);
      penLine(ctx, m * 0.86, m + cell * i, s - m * 0.7, m + cell * i, rand, cell * 0.06);
    }

    const now = performance.now();
    b.board.forEach((owner, i) => {
      if (!owner) return;
      const t = this.born.has(i) ? Math.min(1, (now - this.born.get(i)) / DRAW_MS) : 1;
      drawMark(ctx, i, owner === b.x, board.color(owner), m, cell, t, seeded(i * 31 + state.round));
    });

    if (board.isMyTurn() && this.hover >= 0 && !b.board[this.hover]) {
      ctx.globalAlpha = 0.28;
      drawMark(ctx, this.hover, board.me === b.x, board.color(board.me), m, cell, 1, seeded(this.hover));
      ctx.globalAlpha = 1;
    }
  },

  cellAt(x, y) {
    if (!this.layout) return -1;
    const { m, cell } = this.layout;
    const c = Math.floor((x - m) / cell);
    const r = Math.floor((y - m) / cell);
    return c >= 0 && c < 3 && r >= 0 && r < 3 ? r * 3 + c : -1;
  },

  pointerMove(x, y) {
    this.hover = this.cellAt(x, y);
  },

  pointerLeave() {
    this.hover = -1;
  },

  pointerUp(x, y, board) {
    const cell = this.cellAt(x, y);
    if (cell >= 0 && board.isMyTurn() && !board.state.board.board[cell]) {
      board.actions.move({ cell });
    }
  },

  key(event, board) {
    const n = parseInt(event.key, 10);
    if (n >= 1 && n <= 9 && board.isMyTurn() && !board.state.board.board[n - 1]) {
      board.actions.move({ cell: n - 1 });
    }
  },
};

function center(i, m, cell) {
  return { x: m + (i % 3) * cell + cell / 2, y: m + Math.floor(i / 3) * cell + cell / 2 };
}

function drawMark(ctx, i, isX, color, m, cell, t, rand) {
  const { x, y } = center(i, m, cell);
  const r = cell * 0.3;
  ctx.save();
  ctx.strokeStyle = color;
  ctx.lineWidth = Math.max(3, cell * 0.075);
  ctx.lineCap = 'round';
  if (isX) {
    penLine(ctx, x - r, y - r, x + r, y + r, rand, r * 0.12, Math.min(1, t * 2));
    if (t > 0.5) penLine(ctx, x + r, y - r, x - r, y + r, rand, r * 0.12, (t - 0.5) * 2);
  } else {
    const start = -Math.PI / 2 + (rand() - 0.5) * 0.6;
    ctx.beginPath();
    ctx.ellipse(x, y, r * 1.02, r * 0.94, rand() * 0.4, start, start + Math.PI * 2.08 * t);
    ctx.stroke();
  }
  ctx.restore();
}

// ================================================================== Dots & Boxes

const dots = {
  paper: true,
  tilt: -0.01,
  hover: null,
  layout: null,

  reset() {
    this.hover = null;
  },

  aspect() {
    return 1;
  },

  tag(p) {
    return { text: botPrefix(p) + p.name, chip: String(p.roundPoints ?? 0) };
  },

  draw(ctx, w, h, board) {
    const s = Math.min(w, h);
    const b = board.state.board;
    const n = b.size;
    drawPaper(ctx, w, h, { step: s / (n * 4) });
    const m = s * 0.11;
    const gap = (s - 2 * m) / n;
    this.layout = { m, gap, n };
    const pos = (r, c) => ({ x: m + c * gap, y: m + r * gap });

    // claimed boxes
    b.boxes.forEach((owner, i) => {
      if (!owner) return;
      const r = Math.floor(i / n);
      const c = i % n;
      const p = pos(r, c);
      ctx.fillStyle = withAlpha(board.color(owner), 0.16);
      ctx.fillRect(p.x + 3, p.y + 3, gap - 6, gap - 6);
      ctx.fillStyle = board.color(owner);
      ctx.font = `600 ${Math.round(gap * 0.46)}px ${FONT}`;
      ctx.textAlign = 'center';
      ctx.textBaseline = 'middle';
      ctx.fillText(board.initial(owner), p.x + gap / 2, p.y + gap / 2 + gap * 0.03);
    });

    // last line, highlighted
    if (b.last) {
      const seg = segment(b.last.orient, b.last.index, n, pos);
      highlighter(ctx, seg.x1, seg.y1, seg.x2, seg.y2, gap * 0.28);
    }

    ctx.lineCap = 'round';
    const lineWidth = Math.max(3, gap * 0.075);
    const drawSet = (arr, orient) => arr.forEach((owner, i) => {
      if (!owner) return;
      const seg = segment(orient, i, n, pos);
      ctx.strokeStyle = board.color(owner);
      ctx.lineWidth = lineWidth;
      penLine(ctx, seg.x1, seg.y1, seg.x2, seg.y2, seeded(i * 7 + orient.charCodeAt(0)), gap * 0.05);
    });
    drawSet(b.h, 'H');
    drawSet(b.v, 'V');

    if (this.hover && board.isMyTurn()) {
      const seg = segment(this.hover.orient, this.hover.index, n, pos);
      ctx.save();
      ctx.strokeStyle = withAlpha(board.color(board.me), 0.55);
      ctx.lineWidth = lineWidth;
      ctx.setLineDash([lineWidth * 1.2, lineWidth * 1.4]);
      ctx.beginPath();
      ctx.moveTo(seg.x1, seg.y1);
      ctx.lineTo(seg.x2, seg.y2);
      ctx.stroke();
      ctx.restore();
    }

    ctx.fillStyle = INK;
    for (let r = 0; r <= n; r++) {
      for (let c = 0; c <= n; c++) {
        const p = pos(r, c);
        ctx.beginPath();
        ctx.arc(p.x, p.y, Math.max(3.5, gap * 0.06), 0, Math.PI * 2);
        ctx.fill();
      }
    }
  },

  lineAt(x, y, board) {
    if (!this.layout) return null;
    const { m, gap, n } = this.layout;
    const b = board.state.board;
    const pos = (r, c) => ({ x: m + c * gap, y: m + r * gap });
    let best = null;
    let bestDist = gap * 0.32;
    const check = (orient, arr) => arr.forEach((owner, i) => {
      if (owner) return;
      const seg = segment(orient, i, n, pos);
      const d = distToSegment(x, y, seg);
      if (d < bestDist) {
        bestDist = d;
        best = { orient, index: i };
      }
    });
    check('H', b.h);
    check('V', b.v);
    return best;
  },

  pointerMove(x, y, board) {
    this.hover = this.lineAt(x, y, board);
  },

  pointerLeave() {
    this.hover = null;
  },

  pointerUp(x, y, board) {
    const line = this.lineAt(x, y, board);
    if (line && board.isMyTurn()) {
      board.actions.move(line);
      this.hover = null;
    }
  },
};

function segment(orient, index, n, pos) {
  if (orient === 'H') {
    const r = Math.floor(index / n);
    const c = index % n;
    const a = pos(r, c);
    const b = pos(r, c + 1);
    return { x1: a.x, y1: a.y, x2: b.x, y2: b.y };
  }
  const r = Math.floor(index / (n + 1));
  const c = index % (n + 1);
  const a = pos(r, c);
  const b = pos(r + 1, c);
  return { x1: a.x, y1: a.y, x2: b.x, y2: b.y };
}

function distToSegment(px, py, s) {
  const dx = s.x2 - s.x1;
  const dy = s.y2 - s.y1;
  const t = Math.max(0, Math.min(1, ((px - s.x1) * dx + (py - s.y1) * dy) / (dx * dx + dy * dy)));
  return Math.hypot(px - (s.x1 + t * dx), py - (s.y1 + t * dy));
}

// ================================================================== Bingo

const BINGO_LINES = (() => {
  const lines = [];
  for (let i = 0; i < 5; i++) lines.push([0, 1, 2, 3, 4].map((j) => i * 5 + j));
  for (let i = 0; i < 5; i++) lines.push([0, 1, 2, 3, 4].map((j) => j * 5 + i));
  lines.push([0, 6, 12, 18, 24]);
  lines.push([4, 8, 12, 16, 20]);
  return lines;
})();

const bingo = {
  paper: true,
  tilt: -0.014,
  hover: -1,
  layout: null,

  reset() {
    this.hover = -1;
  },

  aspect() {
    return 1 / 1.04;
  },

  tag(p) {
    const lines = Math.min(5, p.roundPoints ?? 0);
    return { text: botPrefix(p) + p.name, chip: '\u25CF'.repeat(lines) + '\u2022'.repeat(5 - lines) };
  },

  draw(ctx, w, h, board) {
    const b = board.state.board;
    drawPaper(ctx, w, h, { lined: true });
    const left = w * 0.15;            // clear of the red margin
    const cell = (w - left - w * 0.06) / 5;
    const head = h * 0.075;           // "Player's card" line
    const letters = head + cell * 0.62;
    const top = letters + cell * 0.5;
    this.layout = { m: left, cell, top };
    if (!b.card) return;

    const calledBy = new Map();
    b.called.forEach((num, i) => calledBy.set(num, b.callers[i]));
    const myLines = b.myLines || [];
    const me = board.player(board.me);

    // whose card this is, and the last number called
    ctx.textBaseline = 'middle';
    ctx.textAlign = 'left';
    ctx.fillStyle = withAlpha(INK, 0.85);
    ctx.font = `600 ${Math.round(Math.max(11, cell * 0.2))}px ${FONT}`;
    ctx.fillText(`${me ? me.name : 'Your'}'s card`, left - cell * 0.05, head);
    if (b.called.length) {
      const last = b.called[b.called.length - 1];
      ctx.textAlign = 'right';
      ctx.fillStyle = '#2F9E44';
      ctx.fillText(`Last call: ${last}`, w - w * 0.06, head);
    }

    // the big BINGO letters; one is crossed out for every line you finish
    ctx.textAlign = 'center';
    ctx.font = `700 ${Math.round(cell * 0.5)}px ${FONT}`;
    'BINGO'.split('').forEach((ch, i) => {
      const x = left + i * cell + cell / 2;
      ctx.fillStyle = INK;
      ctx.fillText(ch, x, letters);
      if (i < myLines.length) {
        ctx.strokeStyle = '#E5484D';
        ctx.lineWidth = Math.max(2.5, cell * 0.06);
        ctx.lineCap = 'round';
        penLine(ctx, x - cell * 0.26, letters + cell * 0.18, x + cell * 0.26, letters - cell * 0.18, seeded(i + 5), cell * 0.08);
      }
    });

    // completed lines, highlighted
    myLines.forEach((lineIndex) => {
      const cells = BINGO_LINES[lineIndex];
      const a = cellCenter(cells[0], left, top, cell);
      const z = cellCenter(cells[4], left, top, cell);
      const ex = (z.x - a.x) * 0.08;
      const ey = (z.y - a.y) * 0.08;
      highlighter(ctx, a.x - ex, a.y - ey, z.x + ex, z.y + ey, cell * 0.42);
    });

    // hover
    if (board.isMyTurn() && this.hover >= 0 && !calledBy.has(b.card[this.hover])) {
      const p = cellCenter(this.hover, left, top, cell);
      ctx.beginPath();
      ctx.arc(p.x, p.y, cell * 0.34, 0, Math.PI * 2);
      ctx.fillStyle = withAlpha(board.color(board.me), 0.14);
      ctx.fill();
    }

    // the hand-drawn grid, lines running a little past the corners
    ctx.strokeStyle = withAlpha(INK, 0.9);
    ctx.lineWidth = Math.max(1.8, cell * 0.03);
    ctx.lineCap = 'round';
    const rand = seeded(board.state.round * 3 + 1);
    const over = cell * 0.06;
    for (let i = 0; i <= 5; i++) {
      penLine(ctx, left + i * cell, top - over, left + i * cell + (rand() - 0.5) * 2, top + 5 * cell + over, rand, cell * 0.05);
      penLine(ctx, left - over, top + i * cell, left + 5 * cell + over, top + i * cell + (rand() - 0.5) * 2, rand, cell * 0.05);
    }

    // numbers; called ones get a circle in the caller's ink
    b.card.forEach((num, i) => {
      const p = cellCenter(i, left, top, cell);
      const caller = calledBy.get(num);
      if (caller) {
        const r = seeded(num * 13);
        const color = board.color(caller);
        ctx.beginPath();
        ctx.ellipse(p.x, p.y, cell * 0.33, cell * 0.31, r() * 0.5, 0, Math.PI * 2);
        ctx.fillStyle = withAlpha(color, 0.12);
        ctx.fill();
        ctx.strokeStyle = color;
        ctx.lineWidth = Math.max(2.2, cell * 0.05);
        const start = -Math.PI / 2 + (r() - 0.5);
        ctx.beginPath();
        ctx.ellipse(p.x, p.y, cell * 0.34, cell * 0.32, r() * 0.5, start, start + Math.PI * 2.1);
        ctx.stroke();
      }
      ctx.font = `700 ${Math.round(cell * 0.38)}px ${FONT}`;
      ctx.fillStyle = caller ? withAlpha(INK, 0.55) : INK;
      ctx.fillText(String(num), p.x, p.y + cell * 0.03);
    });
  },

  cellAt(x, y) {
    if (!this.layout) return -1;
    const { m, cell, top } = this.layout;
    const c = Math.floor((x - m) / cell);
    const r = Math.floor((y - top) / cell);
    return c >= 0 && c < 5 && r >= 0 && r < 5 ? r * 5 + c : -1;
  },

  pointerMove(x, y) {
    this.hover = this.cellAt(x, y);
  },

  pointerLeave() {
    this.hover = -1;
  },

  pointerUp(x, y, board) {
    const i = this.cellAt(x, y);
    const b = board.state.board;
    if (i < 0 || !board.isMyTurn() || !b.card) return;
    const number = b.card[i];
    if (!b.called.includes(number)) board.actions.move({ number });
  },
};

function cellCenter(i, m, top, cell) {
  return { x: m + (i % 5) * cell + cell / 2, y: top + Math.floor(i / 5) * cell + cell / 2 };
}

export const paperRenderers = {
  TIC_TAC_TOE: ticTacToe,
  DOTS_AND_BOXES: dots,
  DOTS_BOXES: dots,
  BINGO: bingo,
};
