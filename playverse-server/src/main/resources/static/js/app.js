// InkArena web client: home, lobby and game screens.

import { ArenaSocket, socketUrl } from './net.js';
import { api } from './api.js';
import { Board } from './boards/board.js';
import { sound } from './sound.js';

const $ = (id) => document.getElementById(id);

const PENCIL = '\u270F\uFE0F';
const BOW = '\u{1F3F9}';
const HINTS = {
  TIC_TAC_TOE: `${PENCIL} Tap a square`,
  DOTS_AND_BOXES: `${PENCIL} Tap between dots`,
  BINGO: `${PENCIL} Call a number`,
  BULLSEYE: `${BOW} Pull back & release`,
  DESK_DUEL: `${BOW} Pull back & release`,
};

const NOTES = {
  TIC_TAC_TOE: 'Three in a row wins the round. On a keyboard, keys 1 to 9 pick a square.',
  DOTS_AND_BOXES: 'Draw one line a turn. Close a box to keep it and draw again. Most boxes wins.',
  BINGO: 'Call a number on your card; everyone circles it. Five lines (B-I-N-G-O) wins.',
  BULLSEYE: 'Rings score 10, 5, 3 and 1. A pen that stops before the dashed line is taken off the table.',
  DESK_DUEL: 'Pens that slide off the desk are out. The last pen on the desk wins the round.',
};

const TROPHY = '\u{1F3C6}';
const BOT_FACE = '\u{1F916}';
const REACTIONS = new Set(['\u{1F600}', '\u{1F602}', '\u{1F62E}', '\u{1F60E}', '\u{1F62D}', '\u{1F621}', '\u{1F44D}', '\u{1F525}']);

// ------------------------------------------------------------------ app state

const app = {
  me: null,             // { playerId, name, color }
  games: [],            // from /api/games; used for the lobby's start rules
  bots: 1,              // the stepper on the home page (the other choices live in the form's radio buttons)
  room: null,           // last ROOM message body
  state: null,          // last STATE message body
  over: null,           // last MATCH_OVER message
  view: 'home',
  paused: false,
  pendingJoin: new URLSearchParams(location.search).get('room'),
  wasInRoom: false,
};

const store = {
  get(key, fallback) {
    try {
      const value = localStorage.getItem(`inkarena.${key}`);
      return value === null ? fallback : JSON.parse(value);
    } catch {
      return fallback;
    }
  },
  set(key, value) {
    try {
      localStorage.setItem(`inkarena.${key}`, JSON.stringify(value));
    } catch {
      /* storage can be blocked; the app works without it */
    }
  },
};

const socket = new ArenaSocket(socketUrl());
const board = new Board($('board'), $('boardWrap'), {
  move: (move) => socket.send('MOVE', { move }),
  flick: (vx, vy) => socket.send('FLICK', { vx, vy }),
});

// ------------------------------------------------------------------ helpers

function el(tag, attrs = {}, ...children) {
  const node = document.createElement(tag);
  for (const [key, value] of Object.entries(attrs)) {
    if (value === undefined || value === null || value === false) continue;
    if (key === 'class') node.className = value;
    else if (key === 'style') node.setAttribute('style', value);
    else if (key.startsWith('on')) node.addEventListener(key.slice(2), value);
    else node.setAttribute(key, value === true ? '' : value);
  }
  for (const child of children.flat()) {
    if (child === null || child === undefined || child === false) continue;
    node.append(child instanceof Node ? child : document.createTextNode(String(child)));
  }
  return node;
}

function avatar(name, color) {
  const initial = (name || '?').trim().charAt(0).toUpperCase() || '?';
  return el('span', { class: 'avatar', style: `background:${color}`, 'aria-hidden': 'true' }, initial);
}

function toast(text, tone = '') {
  const node = el('div', { class: `toast ${tone}` }, text);
  $('toasts').append(node);
  setTimeout(() => node.remove(), tone === 'error' ? 4200 : 3000);
  while ($('toasts').children.length > 3) $('toasts').firstChild.remove();
}

function gameInfo(id) {
  return app.games.find((g) => g.id === id) || { id, name: id, minPlayers: 2, maxPlayers: 6, summary: '' };
}

function playersLabel(g) {
  return g.minPlayers === g.maxPlayers ? `${g.minPlayers} players` : `${g.minPlayers} to ${g.maxPlayers} players`;
}

function timeAgo(iso) {
  const seconds = Math.max(1, Math.round((Date.now() - new Date(iso).getTime()) / 1000));
  if (seconds < 60) return `${seconds}s ago`;
  if (seconds < 3600) return `${Math.round(seconds / 60)} min ago`;
  if (seconds < 86400) return `${Math.round(seconds / 3600)} h ago`;
  return new Date(iso).toLocaleDateString();
}

function isHost() {
  return app.room && app.me && app.room.hostId === app.me.playerId;
}

// The option groups are plain radio buttons in index.html; the browser and CSS handle
// selecting and styling them. These helpers only read and set the values.
function picked(name) {
  return document.querySelector(`input[name="${name}"]:checked`)?.value;
}

function checkRadio(name, value) {
  const input = document.querySelector(`input[name="${name}"][value="${value}"]`);
  if (input) input.checked = true;
}

function setRadios(container, value, disabled = false) {
  container.querySelectorAll('input').forEach((input) => {
    input.checked = input.value === String(value);
    input.disabled = disabled;
  });
}

function readPick() {
  const ai = window.__playverseAiState;
  if (ai) {
    return {
      game: ai.game || 'DESK_DUEL',
      bots: ai.bots ? ai.bots.length : app.bots,
      difficulty: ai.diff || 'NORMAL',
      rounds: Number(ai.rounds) || 3,
      mode: ai.mode || 'classic',
      desk: ai.desk || 'office',
      timer: ai.timer === 'off' ? 0 : (Number(ai.timer) || 15),
      teams: ai.teams || 'ffa',
      scenarioSeed: ai.scenarioSeed ?? null,
      scenarioPolicy: ai.scenarioPolicy || 'FREE_PLAY',
      autoScenario: Boolean(ai.autoScenario),
      opponentName: ai.opponentName || null,
      personality: ai.personality || 'BALANCED',
      championshipRound: Number(ai.championshipRound) || 0,
      championshipRunId: ai.championshipRunId || null
    };
  }
  return {
    game: picked('game'),
    bots: app.bots,
    difficulty: picked('level') || 'NORMAL',
    rounds: Number(picked('rounds')) || 3,
    mode: 'classic',
    desk: 'office',
    timer: 15,
    teams: 'ffa'
  };
}

function syncHost() {
  document.body.toggleAttribute('data-host', Boolean(isHost()));
}

function hello() {
  const name = $('nameInput').value.trim() || store.get('name', '') || 'Player';
  socket.send('HELLO', { name, color: picked('ink') });
}

// ------------------------------------------------------------------ views

function show(view) {
  app.view = view;
  $('stage').dataset.view = view; // CSS decides what is visible and how it is laid out
  if (view === 'home') {
    $('matchOver').hidden = true;
    refreshHome();
  }
  if (view === 'game') board.fit();
}

// ------------------------------------------------------------------ home

function botRange() {
  const game = document.querySelector('input[name="game"]:checked');
  return { min: Math.max(1, Number(game.dataset.min) - 1), max: Number(game.dataset.max) - 1 };
}

function clampBots() {
  const { min, max } = botRange();
  app.bots = Math.min(max, Math.max(min, app.bots));
  $('botsValue').textContent = app.bots;
  $('botsMinus').disabled = app.bots <= min;
  $('botsPlus').disabled = app.bots >= max;
}

async function refreshHome() {
  if (app.view !== 'home') return;
  try {
    const [rooms, leaders, recent] = await Promise.all([api.rooms(), api.leaderboard(), api.recentMatches()]);
    renderRooms(rooms);
    renderLeaders(leaders);
    renderRecent(recent);
    refreshHeroLive();
  } catch {
    /* the lists stay as they were; the connection pill shows the problem */
  }
}

async function refreshHeroLive() {
  const node = $('heroLive');
  try {
    const s = await api.serverStatus();
    const online = s.connections.tcp + s.connections.websocket;
    const rooms = s.rooms.total;
    node.textContent = `${online} ${online === 1 ? 'player' : 'players'} online, ${rooms} ${rooms === 1 ? 'room' : 'rooms'} open`;
    node.hidden = false;
  } catch {
    node.hidden = true;
  }
}

function renderRooms(rooms) {
  const list = $('roomList');
  list.replaceChildren();
  if (!rooms.length) {
    list.append(el('li', { class: 'empty' }, 'No public rooms right now. Open one and it shows up here.'));
    return;
  }
  for (const r of rooms) {
    list.append(el('li', {},
      el('span', { class: 'code' }, r.code),
      el('span', { class: 'what' }, `${r.gameName}, hosted by ${r.host}`, el('br'), `${r.players} of ${r.maxPlayers} seats taken`),
      el('button', { class: 'btn btn-small', type: 'button', onclick: () => joinRoom(r.code) }, 'Join')));
  }
}

function renderLeaders(rows) {
  const list = $('leaderboard');
  list.replaceChildren();
  if (!rows.length) {
    list.append(el('li', { class: 'empty', style: 'grid-template-columns:1fr' }, 'Finish a match to get on the board.'));
    return;
  }
  for (const row of rows) {
    list.append(el('li', {},
      el('span', {}, row.name),
      el('span', { class: 'wins' }, `${row.won} ${row.won === 1 ? 'win' : 'wins'} `, el('span', { class: 'rate' }, `of ${row.played}`))));
  }
}

function renderRecent(rows) {
  const list = $('recentMatches');
  list.replaceChildren();
  if (!rows.length) {
    list.append(el('li', { class: 'empty' }, 'Nothing yet.'));
    return;
  }
  for (const m of rows.slice(0, 6)) {
    list.append(el('li', {},
      el('strong', {}, m.winners || 'Draw'), m.winners ? ' won ' : ' in ', m.gameName,
      el('br'), el('span', { class: 'when' }, `${m.players}. ${timeAgo(m.finishedAt)}`)));
  }
}

function joinRoom(code) {
  const clean = (code || '').trim().toUpperCase();
  if (clean.length !== 5) {
    toast('Room codes have 5 letters.', 'error');
    return;
  }
  saveName();
  hello();
  socket.send('JOIN_ROOM', { code: clean });
}

function saveName() {
  const name = $('nameInput').value.trim();
  if (name) store.set('name', name);
}

// ------------------------------------------------------------------ lobby

function renderLobby() {
  const room = app.room;
  const host = isHost();
  const codeNode = $('lobbyCode');
  if (codeNode.dataset.code !== room.code) {
    codeNode.dataset.code = room.code;
    codeNode.setAttribute('aria-label', room.code.split('').join(' '));
    codeNode.replaceChildren(...room.code.split('').map((ch) => el('span', { class: 'tile', 'aria-hidden': 'true' }, ch)));
  }
  $('seatCount').textContent = `${room.players.length} of ${room.maxSeats}`;

  const seats = $('seatList');
  seats.replaceChildren();
  for (const p of room.players) {
    const tags = [];
    if (p.id === room.hostId) tags.push(el('span', { class: 'tag tag-host' }, 'Host'));
    tags.push(el('span', { class: 'tag' }, p.transport === 'TCP' ? 'Desktop app' : p.transport === 'BOT' ? 'Bot' : 'Browser'));
    const remove = host && p.id !== room.hostId
      ? el('button', { class: 'btn btn-quiet btn-small', type: 'button', onclick: () => socket.send('REMOVE_PLAYER', { playerId: p.id }) }, 'Remove')
      : el('span');
    seats.append(el('li', {},
      avatar(p.name, p.color),
      el('span', { class: 'seat-name' }, p.name, p.id === app.me?.playerId ? el('span', { class: 'you' }, 'You') : null),
      el('span', { class: 'seat-tags' }, ...tags),
      remove));
  }

  setRadios($('lobbyGames'), room.settings.game, !host);
  setRadios($('lobbyLevel'), room.settings.difficulty, !host);
  setRadios($('lobbyRounds'), room.settings.rounds, !host);
  $('lobbyPublic').checked = room.settings.isPublic;
  $('lobbyPublic').disabled = !host;

  syncHost();
  $('addBotBtn').disabled = room.players.length >= room.maxSeats;

  const g = gameInfo(room.settings.game);
  const count = room.players.length;
  const ok = count >= g.minPlayers && count <= g.maxPlayers;
  $('startBtn').disabled = !ok;
  if (!host) {
    $('startHint').textContent = 'Waiting for the host to start the match.';
  } else if (ok) {
    $('startHint').textContent = `${g.name} with ${count} players. Ready when you are.`;
  } else if (count < g.minPlayers) {
    $('startHint').textContent = `${g.name} needs ${playersLabel(g)}. Invite a friend or add a bot.`;
  } else {
    $('startHint').textContent = `${g.name} is for ${playersLabel(g)}. Remove ${count - g.maxPlayers} to start.`;
  }
}

// ------------------------------------------------------------------ game

function renderGame() {
  const st = app.state;
  if (!st) return;
  const g = gameInfo(st.game);
  const humanCount = st.players.filter((p) => !p.bot && !p.replacedByBot).length;
  const isSolo = humanCount <= 1;
  document.body.dataset.solo = isSolo ? '1' : '0';
  $('gameTitle').textContent = g.name;
  $('menuGame').textContent = isSolo ? '⏸️ Paused' : `☰ ${g.name}`;
  $('boardFrame').dataset.kind = st.game === 'BULLSEYE' ? 'ROUND' : st.game === 'DESK_DUEL' ? 'PHYSICS' : 'PAPER';
  $('roundTag').textContent = `${st.game === 'BULLSEYE' ? 'End' : 'Round'} ${st.round} of ${st.totalRounds}`;

  if (st.phase === 'PLAYING' && app.announcedRound !== st.round) {
    app.announcedRound = st.round;
    app.boomRound = 0;
    callout(`🏁 Round ${st.round}!`, 'good');
  } else if ((st.phase === 'ROUND_OVER' || st.phase === 'MATCH_OVER') && app.boomRound !== st.round) {
    app.boomRound = st.round;
    const winnerId = st.outcome?.winners?.[0];
    const wName = winnerId ? st.players.find((p) => p.id === winnerId)?.name : '';
    const subText = st.outcome?.summary || (wName ? `${wName} wins the round!` : 'Round complete!');
    callout('💥 BOOM!', 'good', subText);
  }

  // turn pill and hint
  const turn = st.players.find((p) => p.id === st.turnPlayerId);
  const mine = st.phase === 'PLAYING' && st.turnPlayerId === st.you;
  let text = '';
  let dot = null;
  if (mine) {
    text = 'Your Turn';
    dot = turn;
  } else if (st.phase === 'PLAYING' && turn) {
    text = turn.bot || turn.replacedByBot ? `${turn.name} thinking` : `${turn.name}'s Turn`;
    dot = turn;
  } else if (st.phase === 'MOVING') {
    text = 'In Motion';
  } else if (st.phase === 'ROUND_OVER' || st.phase === 'MATCH_OVER') {
    const isWin = st.outcome?.winners?.includes(st.you);
    text = isWin ? 'Round Won' : 'Round Over';
  }
  $('turnBanner').classList.toggle('mine', mine);
  $('turnPill').hidden = !text;
  $('turnText').textContent = text;
  $('turnDot').hidden = !dot;
  if (dot) $('turnDot').style.background = dot.color;
  $('hintPill').hidden = false;
  $('hintPill').classList.toggle('is-visible', mine);
  $('hintPill').textContent = mine ? HINTS[st.game] : '\u00A0';

  // players along the bottom
  const strip = $('scoreStrip');
  strip.replaceChildren();
  const alive = st.board.alive ? new Set(st.board.alive) : null;
  const isTeams = st.board?.teams === 'teams' || window.__playverseAiState?.teams === 'teams';

  for (let idx = 0; idx < st.players.length; idx++) {
    const p = st.players[idx];
    const classes = [p.id === st.turnPlayerId && st.phase === 'PLAYING' ? 'turn' : '', alive && !alive.has(p.id) ? 'out' : ''].join(' ').trim();
    const teamBadge = isTeams
      ? el('span', { class: `score-team-badge ${idx % 2 === 0 ? 'score-team-blue' : 'score-team-red'}` },
          idx % 2 === 0 ? '🔵 Blue' : '🔴 Red')
      : null;

    strip.append(el('li', { class: classes || null, 'data-player': p.id },
      teamBadge,
      el('span', { class: 'dot', style: `background:${p.color}`, 'aria-hidden': 'true' }),
      el('span', { class: 'nm' }, p.bot || p.replacedByBot ? `${BOT_FACE}${p.name}` : p.name),
      el('span', { class: 'pts', title: scoreTitle(st.game) }, scoreText(st.game, p))));
  }

  // how to play, in the menu
  let notes = NOTES[st.game];
  if (st.game === 'DESK_DUEL') notes += ` Turn ${Math.min(st.board.turnsTaken + 1, st.board.turnLimit)} of ${st.board.turnLimit}.`;
  if (st.game === 'BINGO' && st.board.called.length) notes += ` Called so far: ${st.board.called.join(', ')}.`;
  $('boardNotes').textContent = notes;

  board.setState(st);
  updateTimer();
  window.dispatchEvent(new CustomEvent('playverse:state', { detail: st }));
}

function scoreText(game, p) {
  if (game === 'DOTS_AND_BOXES' || game === 'BULLSEYE') return String((p.points || 0) + (p.roundPoints || 0));
  return `${TROPHY}${p.wins}`;
}

function scoreTitle(game) {
  return game === 'DOTS_AND_BOXES' ? 'Boxes' : game === 'BULLSEYE' ? 'Points' : 'Rounds won';
}

// ------------------------------------------------------------------ sounds that follow the game

function playStateSounds(prev, st) {
  if (!prev || prev.game !== st.game || app.paused || st.paused) return;
  const b = st.board;
  const pb = prev.board;
  if (st.round !== prev.round) return; // the 'round' event plays its own sound
  // a mark on the paper
  if (st.game === 'TIC_TAC_TOE' && count(b.board) > count(pb.board)) sound.play('scribble');
  if (st.game === 'DOTS_AND_BOXES') {
    if (count(b.h) + count(b.v) > count(pb.h) + count(pb.v)) sound.play('scribble');
    if (count(b.boxes) > count(pb.boxes)) sound.play('pick');
  }
  if (st.game === 'BINGO' && b.called.length > pb.called.length) {
    sound.play('scribble');
    if ((b.myLines || []).length > (pb.myLines || []).length) sound.play('pick');
  }
  // flick games: off it goes, and later how the shot scored
  if (b.moving && !pb.moving) sound.play('flick', 0.8);
  if (st.game === 'BULLSEYE' && pb.moving && !b.moving && b.endPoints) {
    const gained = Math.max(0, ...Object.keys(b.endPoints).map((id) => (b.endPoints[id] || 0) - (pb.endPoints?.[id] || 0)));
    if (gained >= 10) sound.play('pick');
    else if (gained > 0) sound.play('facet', 1);
  }
  // round result
  if (st.phase === 'ROUND_OVER' && prev.phase !== 'ROUND_OVER') {
    sound.play(st.outcome?.winners?.length ? 'win' : 'timeout');
    return;
  }
  // whose turn
  if (st.phase === 'PLAYING' && (prev.phase !== 'PLAYING' || prev.turnPlayerId !== st.turnPlayerId)) {
    sound.play(st.turnPlayerId === st.you ? 'myturn' : 'turn');
  }
}

function count(list) {
  return (list || []).filter(Boolean).length;
}

// big announcements over the desk
function callout(text, tone = '', sub = '') {
  const layer = $('callouts');
  const node = el('div', { class: `callout ${tone}` },
    text,
    sub ? el('div', { class: 'pc-callout-sub' }, sub) : null
  );
  layer.append(node);
  setTimeout(() => node.remove(), 1800);
  while (layer.children.length > 2) layer.firstChild.remove();
}

// a reaction floating up from a player's name at the bottom
function bubble(playerId, emoji) {
  const pill = $('scoreStrip').querySelector(`[data-player="${CSS.escape(playerId)}"]`);
  if (!pill) return;
  const node = el('span', { class: 'bubble', 'aria-hidden': 'true' }, emoji);
  pill.append(node);
  setTimeout(() => node.remove(), 1900);
}

let clockOffset = 0;
let turnTotalMs = 1;
let turnKey = null;
let lastTick = 99;

function updateTimer() {
  const st = app.state;
  const node = $('turnTimer');
  if (!st || st.phase !== 'PLAYING' || app.paused || st.paused || !st.turnEndsAt) {
    node.textContent = (app.paused || st?.paused) ? '⏸' : '';
    node.classList.remove('low');
    turnKey = null;
    return;
  }
  const leftMs = Math.max(0, st.turnEndsAt - (Date.now() + clockOffset));
  const key = `${st.round}:${st.turnEndsAt}`;
  if (key !== turnKey) {
    turnKey = key;
    lastTick = 99;
    turnTotalMs = Math.max(1000, leftMs);
  }
  const left = Math.ceil(leftMs / 1000);
  if (st.turnPlayerId === st.you && left <= 3 && left > 0 && left < lastTick) sound.play('tick');
  lastTick = left;
  node.textContent = String(left);
  node.style.setProperty('--p', String(Math.min(100, (leftMs / turnTotalMs) * 100).toFixed(1)));
  node.classList.toggle('low', left <= 5);
}

setInterval(updateTimer, 250);

function renderMatchOver() {
  const over = app.over;
  if (!over) return;
  const me = app.me?.playerId;
  const winners = over.standings.filter((s) => s.place === 1);
  const g = gameInfo(over.game);
  $('overTitle').textContent = winners.length > 1 ? '🏆 Shared win!'
    : `🏆 ${winners[0]?.name || 'Player'} wins the match!`;
  const played = app.state?.round ?? 1;
  const unit = over.game === 'BULLSEYE' ? 'end' : 'round';
  const gName = over.game === 'DESK_DUEL' ? 'Pen Fight' : g.name;
  $('overSub').textContent = `⚔️ ${gName} · ${played} ${unit}${played === 1 ? '' : 's'} played`;

  const podium = $('overPodium');
  if (podium) {
    podium.replaceChildren();
    const top3 = over.standings.slice(0, 3);
    const ordered = top3.length >= 2
      ? [top3[1], top3[0], top3[2]].filter(Boolean)
      : top3;
    const medals = { 1: '🥇', 2: '🥈', 3: '🥉' };
    for (const s of ordered) {
      const score = g.scoring === 'POINTS' ? `${s.points} pts` : `${s.wins} ${s.wins === 1 ? 'win' : 'wins'}`;
      const col = el('div', { class: `pc-podium-col place-${s.place}` },
        el('div', { class: 'pc-podium-pen', style: `--pen-c:${s.color || '#FDD835'}` }),
        el('div', { class: 'pc-podium-name' }, s.name),
        el('div', { class: 'pc-podium-bar' },
          el('span', { class: 'pc-podium-medal' }, medals[s.place] || `#${s.place}`)
        ),
        el('div', { class: 'pc-podium-score' }, score)
      );
      podium.append(col);
    }
  }

  const awards = $('overAwards');
  if (awards) {
    awards.replaceChildren();
    const w = winners[0];
    if (w) {
      awards.append(
        el('div', { class: 'pc-award-row' },
          el('span', { class: 'pc-award-icon' }, '🏅'),
          el('div', {},
            el('div', { class: 'pc-award-title' }, 'Match champion'),
            el('div', { class: 'pc-award-sub' }, `${w.name}, ${w.wins} ${w.wins === 1 ? 'win' : 'wins'}`)
          )
        ),
        el('div', { class: 'pc-award-row' },
          el('span', { class: 'pc-award-icon' }, '🥇'),
          el('div', {},
            el('div', { class: 'pc-award-title' }, 'Last one standing'),
            el('div', { class: 'pc-award-sub' }, `${w.name}, ${played} ${unit}${played === 1 ? '' : 's'}`)
          )
        )
      );
    }
  }

  const list = $('standings');
  list.replaceChildren();
  for (const s of over.standings) {
    const score = g.scoring === 'POINTS' ? `${s.points} pts` : `${s.wins} ${s.wins === 1 ? 'win' : 'wins'}`;
    list.append(el('li', { class: s.place === 1 ? 'first' : null },
      el('span', { class: 'place' }, s.place),
      avatar(s.name, s.color || '#6F7E9B'),
      el('span', { class: 'nm' }, s.name, s.playerId === me ? ' (you)' : ''),
      el('span', { class: 'score' }, score)));
  }
  const host = isHost();
  syncHost();
  $('overWait').textContent = host ? '' : 'Waiting for the host to start another match.';
  $('matchOver').hidden = false;
  $('rematchBtn').focus();
}

// ------------------------------------------------------------------ chat

function addChatLine(node, fromSomeone = false) {
  const log = $('chatLog');
  log.append(node);
  if (fromSomeone && app.view === 'game' && !$('chatToggle').checked) $('chatUnread').hidden = false;
  while (log.children.length > 150) log.firstChild.remove();
  log.scrollTop = log.scrollHeight;
}

// ------------------------------------------------------------------ server monitor

let monitorTimer = null;

async function refreshMonitor() {
  try {
    const s = await api.serverStatus();
    const stats = $('monitorStats');
    stats.replaceChildren();
    const add = (label, value) => stats.append(el('div', {}, el('dt', {}, label), el('dd', {}, value)));
    add('Desktop (TCP)', s.connections.tcp);
    add('Browser (WebSocket)', s.connections.websocket);
    add('Rooms open', s.rooms.total);
    add('Rooms playing', s.rooms.playing);
    add('JVM threads', s.threads.jvmLive);
    add('Bot moves computed', s.threads.aiWorkers.completedTasks);
    const bars = $('threadBars');
    bars.replaceChildren();
    const entries = Object.entries(s.threads.byRole);
    const max = Math.max(1, ...entries.map(([, n]) => n));
    for (const [role, n] of entries) {
      bars.append(el('li', {}, el('span', {}, role), el('b', {}, n),
        el('span', { class: 'bar' }, el('i', { style: `width:${(n / max) * 100}%` }))));
    }
  } catch {
    /* try again on the next tick */
  }
}

// The drawer itself is a native popover (see index.html); we only poll while it is open.
$('monitor').addEventListener('toggle', (e) => {
  clearInterval(monitorTimer);
  if (e.newState === 'open') {
    refreshMonitor();
    monitorTimer = setInterval(refreshMonitor, 2000);
  }
});

// ------------------------------------------------------------------ socket events

socket.on('state', ({ state }) => {
  const pill = $('connPill');
  pill.dataset.state = state;
  pill.textContent = state === 'online' ? 'Connected' : state === 'offline' ? 'Reconnecting' : 'Connecting';
  const ready = state === 'online' && Boolean(app.me);
  $('quickPlayBtn').disabled = !ready;
  $('createRoomBtn').disabled = !ready;
});

socket.on('open', () => {
  app.me = null;
  hello();
});

socket.on('close', () => {
  app.me = null;
  $('quickPlayBtn').disabled = true;
  $('createRoomBtn').disabled = true;
  if (app.room) app.wasInRoom = true;
});

socket.on('WELCOME', (msg) => {
  app.me = msg;
  $('quickPlayBtn').disabled = false;
  $('createRoomBtn').disabled = false;
  if (app.wasInRoom) {
    app.wasInRoom = false;
    app.room = null;
    app.state = null;
    show('home');
    toast('The connection dropped, so you left the room. A bot finished your seat.', 'error');
  }
  if (app.pendingJoin) {
    const code = app.pendingJoin.toUpperCase();
    app.pendingJoin = null;
    history.replaceState(null, '', location.pathname);
    if (store.get('name', '')) {
      socket.send('JOIN_ROOM', { code });
    } else {
      $('joinCode').value = code;
      $('nameInput').focus();
      toast(`Add your name, then press Join room to enter ${code}.`);
    }
  }
});

socket.on('ROOM', (msg) => {
  const firstTime = !app.room || app.room.code !== msg.room.code;
  app.room = msg.room;
  if (firstTime) {
    $('chatLog').replaceChildren();
    addChatLine(el('li', { class: 'system' }, `You're in room ${msg.room.code}.`));
  }
  if (msg.room.status === 'LOBBY') {
    app.state = null;
    app.over = null;
    app.announcedRound = 0;
    $('matchOver').hidden = true;
    renderLobby();
    show('lobby');
  } else if (msg.room.status === 'PLAYING') {
    $('matchOver').hidden = true;
    if (app.view !== 'game') show('game');
  } else if (msg.room.status === 'FINISHED' && app.over) {
    renderMatchOver();
  }
});

socket.on('STATE', (msg) => {
  const prev = app.state;
  app.state = msg.state;
  playStateSounds(prev, msg.state);
  clockOffset = msg.state.serverTime - Date.now();
  if (app.view !== 'game') show('game');
  renderGame();
});

socket.on('FRAME', (msg) => board.setFrame(msg.bodies, msg.hits));

const CALLOUT_ICONS = {
  out: '\u{1F4A5} ', bullseye: '\u{1F3AF} ', box: '\u2705 ', short: '\u{1F6AB} ', skip: '\u23F0 ', roundOver: '\u{1F3C1} ', round: '', shrink: '\u26A0\uFE0F '
};

socket.on('EVENT', (msg) => {
  const mine = msg.playerId === app.me?.playerId;
  const good = ['roundOver', 'bullseye', 'box'].includes(msg.kind) && mine;
  addChatLine(el('li', { class: 'event' }, msg.text));
  if (!app.paused) {
    if (msg.kind === 'out') sound.play('stamp');
    if (msg.kind === 'skip') sound.play('timeout');
    if (msg.kind === 'round') sound.play('round');
    if (msg.kind === 'shrink') sound.play('timeout');
  }
  if (app.view === 'game' && msg.kind in CALLOUT_ICONS) {
    if (msg.kind === 'out') {
      callout(`💥 ${msg.text || 'Knockout!'}`, '', '- knockout -');
    } else if (msg.kind === 'roundOver') {
      callout('💥 BOOM!', 'good', msg.text || 'Round complete');
    } else if (msg.kind === 'round') {
      callout(`🏁 ${msg.text || 'Next round!'}`, 'good');
    } else if (msg.kind === 'shrink') {
      callout('⚠️ Desk Shrinking!', 'danger');
    } else {
      const shortLabels = {
        bullseye: 'Bullseye!',
        box: 'Box closed!',
        short: 'Too short!',
        skip: 'Time up!',
      };
      const label = shortLabels[msg.kind] || msg.text;
      callout(CALLOUT_ICONS[msg.kind] + label, good ? 'good' : '');
    }
  } else if (msg.kind !== 'start' && msg.kind !== 'round' && msg.kind !== 'turn') {
    toast(msg.text, good ? 'good' : '');
  }
});

socket.on('CHAT_MESSAGE', (msg) => {
  if (msg.system) {
    addChatLine(el('li', { class: 'system' }, msg.text));
  } else {
    const fromSomeone = msg.from !== app.me?.playerId;
    addChatLine(el('li', {}, el('span', { class: 'who', style: `color:${msg.color}` }, msg.name), msg.text), fromSomeone);
    if (REACTIONS.has(msg.text.trim())) bubble(msg.from, msg.text.trim());
    if (fromSomeone) sound.play('pop');
  }
});

socket.on('MATCH_OVER', (msg) => {
  app.over = msg;
  sound.play('fanfare');
  if (msg.championshipRound > 0) {
    window.dispatchEvent(new CustomEvent('playverse:match-over', { detail: { over: msg, state: app.state, me: app.me } }));
    return;
  }
  renderMatchOver();
});

socket.on('LEFT_ROOM', (msg) => {
  if (app.room && msg.code && msg.code !== app.room.code) return;
  app.paused = false;
  app.room = null;
  app.state = null;
  app.over = null;
  app.announcedRound = 0;
  syncHost();
  show('home');
});

socket.on('ERROR', (msg) => toast(msg.message, 'error'));

// ------------------------------------------------------------------ controls

$('nameInput').value = store.get('name', '');
$('nameInput').addEventListener('change', () => {
  saveName();
  if (app.me) hello();
});

$('botsMinus').addEventListener('click', () => { app.bots--; clampBots(); });
$('botsPlus').addEventListener('click', () => { app.bots++; clampBots(); });

// Remember the choices (the radio buttons themselves handle selecting)
$('gamePicker').addEventListener('change', (e) => { store.set('game', e.target.value); clampBots(); });
$('levelSeg').addEventListener('change', (e) => store.set('difficulty', e.target.value));
$('roundSeg').addEventListener('change', (e) => store.set('rounds', Number(e.target.value)));
$('inkRow').addEventListener('change', (e) => {
  store.set('ink', e.target.value);
  if (app.me) hello();
});

$('quickPlayBtn').addEventListener('click', () => {
  saveName();
  hello();
  socket.send('QUICK_PLAY', readPick());
});

$('createRoomBtn').addEventListener('click', () => {
  saveName();
  hello();
  // Friends fill the seats; the host can still add bots from the lobby.
  socket.send('CREATE_ROOM', { ...readPick(), bots: 0, isPublic: true });
});

$('joinForm').addEventListener('submit', (e) => {
  e.preventDefault();
  joinRoom($('joinCode').value);
});

$('copyLinkBtn').addEventListener('click', async () => {
  const link = `${location.origin}${location.pathname}?room=${app.room.code}`;
  try {
    await navigator.clipboard.writeText(link);
    toast('Invite link copied');
  } catch {
    toast(`Share this link: ${link}`);
  }
});

$('leaveLobbyBtn').addEventListener('click', () => socket.send('LEAVE_ROOM'));
$('leaveGameBtn').addEventListener('click', () => {
  if (confirm('Leave this match? A bot will finish your seat.')) {
    app.paused = false;
    $('gameMenu').hidePopover?.();
    socket.send('LEAVE_ROOM');
  }
});

$('gameMenu')?.addEventListener('toggle', (e) => {
  const isSolo = document.body.dataset.solo === '1';
  if (e.newState === 'open' && isSolo && app.view === 'game') {
    app.paused = true;
    socket.send('PAUSE');
    updateTimer();
  } else if (e.newState === 'closed' && app.paused) {
    app.paused = false;
    socket.send('RESUME');
    updateTimer();
  }
});

// sound on/off, remembered in this browser
function syncSoundButtons(on) {
  $('soundBtn').setAttribute('aria-pressed', String(on));
  $('soundBtn').title = on ? 'Sound on' : 'Sound off';
  $('menuSound').textContent = on ? '\u{1F50A} Sound on' : '\u{1F507} Sound off';
}
sound.onChange(syncSoundButtons);
syncSoundButtons(sound.enabled);
const toggleSound = () => {
  sound.unlock();
  sound.setEnabled(!sound.enabled);
  sound.play('ui');
};
$('soundBtn').addEventListener('click', toggleSound);
$('menuSound').addEventListener('click', toggleSound);

$('fullBtn').addEventListener('click', () => {
  if (document.fullscreenElement) document.exitFullscreen?.();
  else document.documentElement.requestFullscreen?.().catch(() => toast('Full screen is not available here.'));
});

// reactions go out as tiny chat messages, so every player sees them pop up
$('reactTray').addEventListener('click', (e) => {
  const button = e.target.closest('button[data-emoji]');
  if (!button) return;
  socket.send('CHAT', { text: button.dataset.emoji });
  $('reactToggle').checked = false;
});
$('chatToggle').addEventListener('change', (e) => {
  if (e.target.checked) {
    $('chatUnread').hidden = true;
    $('reactToggle').checked = false;
    setTimeout(() => $('chatInput').focus(), 50);
  }
});

// a soft click for every button press
document.addEventListener('click', (e) => {
  if (e.target.closest('button, .chips label, .game-tile, .fab, .ink')) sound.play('ui');
});
$('overLeaveBtn').addEventListener('click', () => socket.send('LEAVE_ROOM'));
$('addBotBtn').addEventListener('click', () => socket.send('ADD_BOT'));
$('startBtn').addEventListener('click', () => socket.send('START_MATCH'));
$('rematchBtn').addEventListener('click', () => socket.send('REMATCH'));
$('toLobbyBtn').addEventListener('click', () => socket.send('BACK_TO_LOBBY'));

$('lobbyGames').addEventListener('change', (e) => { if (isHost()) socket.send('ROOM_SETTINGS', { game: e.target.value }); });
$('lobbyLevel').addEventListener('change', (e) => { if (isHost()) socket.send('ROOM_SETTINGS', { difficulty: e.target.value }); });
$('lobbyRounds').addEventListener('change', (e) => { if (isHost()) socket.send('ROOM_SETTINGS', { rounds: Number(e.target.value) }); });
$('lobbyPublic').addEventListener('change', (e) => socket.send('ROOM_SETTINGS', { isPublic: e.target.checked }));

$('chatForm').addEventListener('submit', (e) => {
  e.preventDefault();
  const text = $('chatInput').value.trim();
  if (!text) return;
  socket.send('CHAT', { text });
  $('chatInput').value = '';
});


// ------------------------------------------------------------------ start

async function boot() {
  // Restore the last choices; the defaults are the `checked` radio buttons in index.html.
  checkRadio('game', store.get('game', 'TIC_TAC_TOE'));
  checkRadio('level', store.get('difficulty', 'NORMAL'));
  checkRadio('rounds', store.get('rounds', 3));
  checkRadio('ink', store.get('ink', '#1F4FD1'));
  $('quickPlayBtn').disabled = true;
  $('createRoomBtn').disabled = true;
  try {
    app.games = await api.games();
  } catch {
    toast('Could not load the game list. Is the server running?', 'error');
  }
  clampBots();
  show('home');
  socket.connect();
  setInterval(refreshHome, 5000);
}

if (document.fonts?.load) {
  document.fonts.load('600 20px Fredoka').then(() => board.redraw()).catch(() => { });
}

// Handy in the browser console when demonstrating the project: inkarena.app.state
window.inkarena = { app, socket, board, sound };

boot();
