// Grand Rewind Championship UI, Scenario Preview, AI Debug Overlay & Story Rewards
import { api } from './api.js';
import { applyGameEnvironment } from './env-backgrounds.js';

const $ = (id) => document.getElementById(id);

const ROUND_META = {
  1: {
    svg: `<svg viewBox="0 0 36 36" width="28" height="28" aria-hidden="true"><rect x="3" y="3" width="30" height="30" rx="6" fill="#231D3A" stroke="#FBBF24" stroke-width="1.8"/><path d="M13 7v22M23 7v22M7 13h22M7 23h22" stroke="rgba(255,255,255,0.22)" stroke-width="1.5"/><path d="M8.5 8.5l3 3m0-3l-3 3" stroke="#FBBF24" stroke-width="2" stroke-linecap="round"/><circle cx="18" cy="18" r="2.5" fill="none" stroke="#34D399" stroke-width="2"/></svg>`,
    icon: '✕◯',
    opponentTitle: 'The Strategist',
    personaDesc: 'Sharp-eyed tactician of the classroom margin grid. Never misses an open line.',
    arenaLabel: 'Graph Paper Notebook',
    gameKey: 'TIC_TAC_TOE'
  },
  2: {
    svg: `<svg viewBox="0 0 36 36" width="28" height="28" aria-hidden="true"><rect x="3" y="3" width="30" height="30" rx="6" fill="#1C2436" stroke="#38BDF8" stroke-width="1.8"/><rect x="11" y="11" width="14" height="14" fill="rgba(56,189,248,0.22)" stroke="#38BDF8" stroke-width="2"/><circle cx="11" cy="11" r="2.2" fill="#F8FAFC"/><circle cx="25" cy="11" r="2.2" fill="#F8FAFC"/><circle cx="11" cy="25" r="2.2" fill="#F8FAFC"/><circle cx="25" cy="25" r="2.2" fill="#F8FAFC"/></svg>`,
    icon: '⬚',
    opponentTitle: 'The Architect',
    personaDesc: 'Patient territory planner who counts every chain before drawing a third edge.',
    arenaLabel: 'Blueprint Grid Pad',
    gameKey: 'DOTS_AND_BOXES'
  },
  3: {
    svg: `<svg viewBox="0 0 36 36" width="28" height="28" aria-hidden="true"><rect x="3" y="3" width="30" height="30" rx="6" fill="#2B1A2B" stroke="#FB7185" stroke-width="1.8"/><path d="M9 27L25 11l2 2L11 29z" fill="#FBBF24"/><path d="M11 9l16 16-2 2L9 11z" fill="#60A5FA"/></svg>`,
    icon: '⚔',
    opponentTitle: 'The Champion',
    personaDesc: 'Undefeated tabletop striker who reads bank angles and desk edges instinctively.',
    arenaLabel: 'Rewind Row Arena',
    gameKey: 'DESK_DUEL'
  }
};

const DESK_LABELS = {
  office: '🖥️ Office Desk',
  bench: '🏫 School Bench',
  round: '⭕ Round Table',
  donut: '🍩 Donut Table'
};

let champState = null;
let selectedRoundForBriefing = null;
let aiDebugEnabled = false;
let recordedRunRoundKeys = new Set();

function playerName() {
  const input = $('nameInput')?.value?.trim();
  if (input) return input;
  try {
    const raw = localStorage.getItem('playverse_pen_config');
    if (raw) {
      const cfg = JSON.parse(raw);
      if (cfg?.name) return cfg.name;
    }
  } catch {}
  return 'Kai';
}

function saveLocalBackup(state) {
  try {
    localStorage.setItem(`playverse_champ_${state.playerName.toLowerCase()}`, JSON.stringify(state));
  } catch {}
}

async function loadChampionship(forceFreshOnNewLogin = false) {
  try {
    const hasSession = sessionStorage.getItem('playverse_tab_session');
    if (forceFreshOnNewLogin && !hasSession) {
      sessionStorage.setItem('playverse_tab_session', String(Date.now()));
      recordedRunRoundKeys.clear();
      champState = await api.startChampionship(playerName(), 'NORMAL');
    } else {
      champState = await api.championship(playerName());
    }
    saveLocalBackup(champState);
    renderChampLobby();
    updateHudPill();
  } catch {
    // Fallback to localStorage backup if server momentarily unreachable
    try {
      const raw = localStorage.getItem(`playverse_champ_${playerName().toLowerCase()}`);
      if (raw) {
        champState = JSON.parse(raw);
        renderChampLobby();
      }
    } catch {}
  }
}

function renderChampLobby() {
  if (!champState) return;
  $('champTotalPts').textContent = String(champState.totalPoints ?? 0);
  const pct = Math.min(100, Math.round(((champState.totalPoints ?? 0) / (champState.maxPoints || 9)) * 100));
  $('champProgressFill').style.width = `${pct}%`;

  const qualTag = $('champQualifyTag');
  if (champState.perfectChampionUnlocked && champState.totalPoints === 9) {
    qualTag.textContent = '👑 PERFECT CHAMPION (9/9) · Rewind Champion!';
    qualTag.className = 'pc-champ-qualify qualified';
  } else if (champState.runCompleted && champState.qualified) {
    qualTag.textContent = `🏆 Qualified! You are the Rewind Champion (${champState.totalPoints}/9)`;
    qualTag.className = 'pc-champ-qualify qualified';
  } else if (champState.runCompleted && !champState.qualified) {
    qualTag.textContent = `Scored ${champState.totalPoints}/9 (Need 5 pts). Retry Championship!`;
    qualTag.className = 'pc-champ-qualify failed';
  } else if (champState.totalPoints >= 5) {
    qualTag.textContent = `🏆 Qualified (${champState.totalPoints}/9 pts) — Finish remaining rounds!`;
    qualTag.className = 'pc-champ-qualify qualified';
  } else {
    qualTag.textContent = `Need ${Math.max(0, 5 - (champState.totalPoints ?? 0))} more pts to qualify as Rewind Champion`;
    qualTag.className = 'pc-champ-qualify';
  }

  // Difficulty chips (locked once Round 1 is completed or in progress)
  const runLocked = champState.rounds?.some((r) => r.status === 'COMPLETED' || r.status === 'IN_PROGRESS');
  $('champDiffLockNote').textContent = runLocked ? '(locked for active run)' : '(choose for this run)';
  const diffRow = $('champDiffRow');
  const diffs = [
    { id: 'EASY', label: '😊 Easy' },
    { id: 'NORMAL', label: '😐 Normal' },
    { id: 'HARD', label: '😈 Hard' }
  ];
  diffRow.innerHTML = diffs.map((d) => `
    <button type="button" class="pc-chip-btn ${champState.difficulty === d.id ? 'active' : ''}"
      data-diff="${d.id}" ${runLocked ? 'disabled' : ''}>${d.label}</button>
  `).join('');
  if (!runLocked) {
    diffRow.querySelectorAll('[data-diff]').forEach((btn) => {
      btn.addEventListener('click', async () => {
        champState = await api.startChampionship(playerName(), btn.dataset.diff);
        saveLocalBackup(champState);
        renderChampLobby();
      });
    });
  }

  // Round Cards
  const list = $('champRoundsList');
  list.replaceChildren();
  let nextPlayableRound = null;

  for (const r of champState.rounds || []) {
    const meta = ROUND_META[r.roundNumber];
    const isLocked = r.status === 'LOCKED';
    const isCompleted = r.status === 'COMPLETED';
    const isAvailable = r.status === 'AVAILABLE' || r.status === 'IN_PROGRESS';
    if (isAvailable && !nextPlayableRound) nextPlayableRound = r.roundNumber;

    const statusBadge = isCompleted
      ? `<span class="pc-r-badge completed">✅ Completed (+${r.points} pts)</span>`
      : isLocked
        ? `<span class="pc-r-badge locked">🔒 Locked</span>`
        : r.status === 'IN_PROGRESS'
          ? `<span class="pc-r-badge active">⚡ In Progress</span>`
          : `<span class="pc-r-badge available">🎯 Ready</span>`;

    const nativeHtml = isCompleted && r.nativeResult
      ? `<div class="pc-r-native">${escapeHtml(r.nativeResult)} · <b>${escapeHtml(r.outcome)}</b></div>`
      : `<div class="pc-r-native muted">${escapeHtml(meta.personaDesc)}</div>`;

    const scenarioMini = (r.roundNumber === 3 && champState.round3Scenario)
      ? `<div class="pc-r-scenario">🎲 Scenario: <b>${escapeHtml(champState.round3Scenario.title)}</b> (${DESK_LABELS[champState.round3Scenario.desk] || champState.round3Scenario.desk})</div>`
      : '';

    const card = document.createElement('div');
    card.className = `pc-champ-round-card status-${r.status.toLowerCase()}`;
    card.innerHTML = `
      <div class="pc-r-left">
        <div class="pc-r-icon">${meta.svg}</div>
        <div class="pc-r-info">
          <div class="pc-r-top">
            <span class="pc-r-num">Round ${r.roundNumber}</span>
            <strong>${escapeHtml(r.gameName)}</strong>
            <span class="pc-r-vs">vs ${escapeHtml(r.opponentName)}</span>
            ${statusBadge}
          </div>
          ${nativeHtml}
          ${scenarioMini}
        </div>
      </div>
      <div class="pc-r-right">
        ${isAvailable ? `<div class="pc-r-actions"><button type="button" class="pc-btn-ghost pc-btn-sm" data-skip-round="${r.roundNumber}" title="Skip Round ${r.roundNumber}">⏭ Skip</button><button type="button" class="pc-btn-save pc-btn-sm" data-play-round="${r.roundNumber}">▶ ${r.status === 'IN_PROGRESS' ? 'Resume' : 'Play'}</button></div>` : ''}
        ${isCompleted ? `<span class="pc-r-pts-pill">+${r.points}</span>` : ''}
      </div>
    `;
    list.append(card);
  }

  list.querySelectorAll('[data-play-round]').forEach((btn) => {
    btn.addEventListener('click', () => openBriefing(Number(btn.dataset.playRound)));
  });
  list.querySelectorAll('[data-skip-round]').forEach((btn) => {
    btn.addEventListener('click', () => skipChampionshipRound(Number(btn.dataset.skipRound)));
  });

  const contBtn = $('champContinueBtn');
  if (champState.runCompleted) {
    contBtn.textContent = '📊 View Final Summary';
    contBtn.onclick = () => showFinalSummary(champState, false);
  } else {
    const targetRound = nextPlayableRound || 1;
    contBtn.textContent = `▶ Play Round ${targetRound}`;
    contBtn.onclick = () => openBriefing(targetRound);
  }
}

function openBriefing(roundNumber) {
  if (!champState) return;
  const round = champState.rounds.find((r) => r.roundNumber === roundNumber);
  if (!round || round.status === 'LOCKED' || round.status === 'COMPLETED') return;

  selectedRoundForBriefing = roundNumber;
  const meta = ROUND_META[roundNumber];
  const sc = roundNumber === 3 ? champState.round3Scenario : null;

  $('scenarioPreviewTitle').textContent = `${meta.icon} Round ${roundNumber}: ${round.gameName}`;
  const body = $('scenarioBriefingBody');

  if (sc) {
    body.innerHTML = `
      <div class="pc-brief-opp">
        <span class="pc-brief-tag">CHAMPIONSHIP FINALE</span>
        <h3>${escapeHtml(round.opponentName)} <small>(${escapeHtml(sc.personality)} AI · ${escapeHtml(champState.difficulty)})</small></h3>
        <p>${escapeHtml(meta.personaDesc)}</p>
      </div>
      <div class="pc-brief-grid">
        <div><span>Scenario</span><strong>${escapeHtml(sc.title)}</strong></div>
        <div><span>Arena Desk</span><strong>${DESK_LABELS[sc.desk] || sc.desk}</strong></div>
        <div><span>Mode</span><strong>🏆 ${escapeHtml(sc.mode.toUpperCase())} (Fair Tournament)</strong></div>
        <div><span>Formation</span><strong>${escapeHtml(sc.formation.replace(/_/g, ' '))}</strong></div>
      </div>
      <p class="pc-brief-desc">${escapeHtml(sc.description)}</p>
      <div class="pc-brief-seed-row">
        <label for="champSeedInput">Reproducible Seed:</label>
        <input id="champSeedInput" class="pc-text-input pc-seed-input" value="${escapeHtml(String(sc.seed))}">
      </div>
    `;
  } else {
    body.innerHTML = `
      <div class="pc-brief-opp">
        <span class="pc-brief-tag">ROUND ${roundNumber} OF 3</span>
        <h3>${escapeHtml(round.opponentName)} <small>(${escapeHtml(round.personality)} AI · ${escapeHtml(champState.difficulty)})</small></h3>
        <p>${escapeHtml(meta.personaDesc)}</p>
      </div>
      <div class="pc-brief-grid">
        <div><span>Game</span><strong>${meta.icon} ${escapeHtml(round.gameName)}</strong></div>
        <div><span>Setting</span><strong>${escapeHtml(meta.arenaLabel)}</strong></div>
        <div><span>Win Reward</span><strong>+3 Championship Points</strong></div>
        <div><span>Draw Reward</span><strong>+1 Championship Point</strong></div>
      </div>
    `;
  }

  $('champLobbyModal').hidden = true;
  $('scenarioPreviewModal').hidden = false;
}

async function launchSelectedChampionshipRound() {
  if (!champState || !selectedRoundForBriefing) return;
  const roundNum = selectedRoundForBriefing;
  const round = champState.rounds.find((r) => r.roundNumber === roundNum);
  const meta = ROUND_META[roundNum];
  const sc = roundNum === 3 ? champState.round3Scenario : null;

  let seedToUse = sc ? String(sc.seed) : null;
  const seedInput = $('champSeedInput');
  if (seedInput && seedInput.value.trim()) {
    seedToUse = seedInput.value.trim();
  }

  try {
    champState = await api.beginChampionshipRound(playerName(), roundNum);
    saveLocalBackup(champState);
  } catch {}

  const desk = sc ? sc.desk : 'bench';
  applyGameEnvironment(desk);

  const pName = playerName();
  let penCfg = { name: pName, design: 'mechanical', bodyColor: '#FFD23F', trimColor: '#D4AF37', pattern: 'plain', sticker: '' };
  try {
    const raw = localStorage.getItem('playverse_pen_config');
    if (raw) penCfg = { ...penCfg, ...JSON.parse(raw), name: pName };
  } catch {}

  const oppColors = { 1: '#1E88E5', 2: '#00897B', 3: '#D7263D' };
  const roster = {};
  roster[pName] = penCfg;
  roster[round.opponentName] = {
    name: round.opponentName,
    design: roundNum === 3 ? 'fountain' : 'click',
    bodyColor: oppColors[roundNum] || '#E53935',
    trimColor: '#D4AF37',
    pattern: roundNum === 3 ? 'galaxy' : 'stripes',
    sticker: roundNum === 3 ? '👑' : ''
  };
  window.__playverseRoster = roster;

  window.__playverseAiState = {
    game: meta.gameKey,
    mode: 'classic',
    desk,
    rounds: '1',
    timer: '15',
    teams: 'ffa',
    diff: champState.difficulty || 'NORMAL',
    bots: [{ name: round.opponentName, isAi: true }],
    scenarioSeed: seedToUse,
    scenarioPolicy: 'CHAMPIONSHIP',
    autoScenario: false,
    opponentName: round.opponentName,
    personality: sc ? sc.personality : round.personality,
    championshipRound: roundNum,
    championshipRunId: champState.activeRunId
  };

  $('scenarioPreviewModal').hidden = true;
  updateHudPill();
  document.getElementById('quickPlayBtn')?.click();
}

async function skipChampionshipRound(roundNumber) {
  if (!champState) return;
  const round = champState.rounds?.find((r) => r.roundNumber === roundNumber);
  if (!round || round.status === 'LOCKED' || round.status === 'COMPLETED') return;

  const dedupKey = `${champState.activeRunId || 'run'}:${roundNumber}`;
  recordedRunRoundKeys.add(dedupKey);
  try {
    champState = await api.recordChampionshipResult({
      player: playerName(),
      runId: champState.activeRunId,
      round: roundNumber,
      outcome: 'LOSS',
      nativeResult: 'Skipped round'
    });
    saveLocalBackup(champState);
  } catch {}

  $('gameMenu')?.hidePopover?.();
  if (window.inkarena?.app) window.inkarena.app.paused = false;
  if (window.inkarena?.app?.room) {
    window.__playverseAiState = null;
    window.inkarena.socket.send('LEAVE_ROOM');
  }
  updateHudPill();
  renderChampLobby();

  if (roundNumber >= 3 || champState?.runCompleted) {
    $('champLobbyModal').hidden = true;
    showFinalSummary(champState, champState?.newlyAwardedFragment);
  } else {
    $('champLobbyModal').hidden = false;
  }
}

function updateHudPill() {
  const pill = $('champHudPill');
  const menuSkip = $('menuSkipRoundBtn');
  if (!pill) return;
  const ai = window.__playverseAiState;
  if (ai && ai.championshipRound > 0 && champState) {
    $('champHudRound').textContent = String(ai.championshipRound);
    $('champHudPts').textContent = String(champState.totalPoints ?? 0);
    pill.hidden = false;
    if (menuSkip) menuSkip.hidden = false;
  } else {
    pill.hidden = true;
    if (menuSkip) menuSkip.hidden = true;
  }
}

function updateAiDebug(st) {
  const panel = $('aiDebugPanel');
  if (!panel) return;
  if (!aiDebugEnabled || !st?.board?.aiDebug) {
    panel.hidden = true;
    return;
  }
  const d = st.board.aiDebug;
  if (!d.difficulty && !d.turnState) {
    panel.hidden = true;
    return;
  }
  panel.hidden = false;
  panel.innerHTML = `
    <div class="pc-dbg-head">🛠️ Pen Fight AI Debug</div>
    <div><span>Difficulty:</span> <b>${escapeHtml(d.difficulty || '-')}</b> (${escapeHtml(d.personality || 'BALANCED')})</div>
    <div><span>Turn State:</span> <b>${escapeHtml(d.turnState || '-')}</b></div>
    <div><span>Target:</span> <b>${escapeHtml(d.target || '-')}</b></div>
    <div><span>Candidates:</span> <b>${d.candidatesEvaluated ?? 0}</b></div>
    <div><span>Shot:</span> <b>${d.selectedAngleDeg ?? 0}°</b> @ <b>${d.selectedPowerPct ?? 0}%</b></div>
    <div><span>Score:</span> <b>${d.evaluationScore ?? 0}</b> ${d.expectedKnockout ? '💥 Expected KO' : ''}</div>
  `;
}

function deriveChampionshipOutcome(over, state, me) {
  const myId = me?.playerId;
  const winnerIds = over.winnerIds || [];
  const isDraw = winnerIds.length === 0 || winnerIds.length > 1;
  const iWon = myId && winnerIds.length === 1 && winnerIds[0] === myId;
  const outcome = isDraw ? 'DRAW' : (iWon ? 'WIN' : 'LOSS');

  const roundNum = Number(over.championshipRound);
  const myRow = over.standings?.find((s) => s.playerId === myId);
  const oppRow = over.standings?.find((s) => s.playerId !== myId);
  const myName = myRow?.name || playerName();
  const oppName = oppRow?.name || ROUND_META[roundNum]?.opponentTitle || 'Opponent';

  let nativeResult = over.outcomeSummary || '';
  if (roundNum === 1) {
    nativeResult = outcome === 'WIN' ? `${myName} won (3 in a row)`
      : (outcome === 'DRAW' ? `${myName} & ${oppName} drew` : `${oppName} won (3 in a row)`);
  } else if (roundNum === 2) {
    const boxes = over.nativeStats?.boxCounts || state?.board?.boxCounts || {};
    const myBoxes = boxes[myId] ?? myRow?.points ?? 0;
    const oppBoxes = oppRow ? (boxes[oppRow.playerId] ?? oppRow.points ?? 0) : 0;
    nativeResult = `${myName} captured ${myBoxes} boxes · ${oppName} captured ${oppBoxes} boxes`;
  } else if (roundNum === 3) {
    const kos = over.nativeStats?.knockouts || state?.board?.knockouts || {};
    const myKo = kos[myId] ?? 0;
    const oppKo = oppRow ? (kos[oppRow.playerId] ?? 0) : 0;
    const koText = `${myName} ${myKo} KO · ${oppName} ${oppKo} KO`;
    nativeResult = `${outcome === 'WIN' ? `${myName} won the desk` : (outcome === 'DRAW' ? 'Draw duel' : `${oppName} won the desk`)} (${koText})`;
  }

  return { outcome, nativeResult, myName, oppName, roundNum };
}

async function handleChampionshipMatchOver(detail) {
  const { over, state, me } = detail;
  const { outcome, nativeResult, roundNum } = deriveChampionshipOutcome(over, state, me);
  const dedupKey = `${over.championshipRunId || 'run'}:${roundNum}`;
  const earned = outcome === 'WIN' ? 3 : (outcome === 'DRAW' ? 1 : 0);

  if (!recordedRunRoundKeys.has(dedupKey)) {
    recordedRunRoundKeys.add(dedupKey);
    try {
      champState = await api.recordChampionshipResult({
        player: playerName(),
        runId: over.championshipRunId || champState?.activeRunId,
        round: roundNum,
        outcome,
        nativeResult
      });
      saveLocalBackup(champState);
    } catch {}
  }

  updateHudPill();
  showRoundResultModal(roundNum, outcome, nativeResult, earned);
}

function showRoundResultModal(roundNum, outcome, nativeResult, earned) {
  const meta = ROUND_META[roundNum];
  const opp = meta?.opponentTitle || 'Opponent';
  const total = champState?.totalPoints ?? earned;
  const badgeClass = outcome.toLowerCase();
  const outcomeTitle = outcome === 'WIN' ? '🏆 Victory!' : (outcome === 'DRAW' ? '🤝 Draw Match' : '💔 Defeat');

  $('champResultTitle').textContent = `Round ${roundNum} · ${outcomeTitle}`;
  const body = $('champResultBody');
  body.innerHTML = `
    <div class="pc-res-card ${badgeClass}">
      <div class="pc-res-status">${outcomeTitle} vs ${escapeHtml(opp)}</div>
      <div class="pc-res-split">
        <div class="pc-res-box">
          <span class="pc-res-label">A. NATIVE MATCH RESULT</span>
          <strong>${escapeHtml(nativeResult)}</strong>
        </div>
        <div class="pc-res-box">
          <span class="pc-res-label">B. CHAMPIONSHIP POINTS</span>
          <strong>+${earned} pt${earned === 1 ? '' : 's'}</strong>
        </div>
      </div>
      <div class="pc-res-overall">
        Overall Championship Score: <strong>${total} / 9 pts</strong>
        <span>${total >= 5 ? '✅ Qualified as Rewind Champion!' : `Need ${5 - total} more pts to qualify`}</span>
      </div>
    </div>
  `;

  const actions = $('champResultActions');
  actions.replaceChildren();
  const backBtn = document.createElement('button');
  backBtn.type = 'button';
  backBtn.className = 'pc-btn-ghost';
  backBtn.textContent = '🏠 Championship Lobby';
  backBtn.onclick = () => {
    $('champResultModal').hidden = true;
    window.__playverseAiState = null;
    updateHudPill();
    window.inkarena?.socket?.send('LEAVE_ROOM');
    renderChampLobby();
    $('champLobbyModal').hidden = false;
  };
  actions.append(backBtn);

  const nextBtn = document.createElement('button');
  nextBtn.type = 'button';
  nextBtn.className = 'pc-btn-save';
  if (roundNum < 3) {
    nextBtn.textContent = `▶ Continue to Round ${roundNum + 1}`;
    nextBtn.onclick = () => {
      $('champResultModal').hidden = true;
      window.inkarena?.socket?.send('LEAVE_ROOM');
      openBriefing(roundNum + 1);
    };
  } else {
    nextBtn.textContent = '🏆 Championship Summary & Rewards';
    nextBtn.onclick = () => showFinalSummary(champState, champState?.newlyAwardedFragment);
  }
  actions.append(nextBtn);

  $('champResultModal').hidden = false;
}

function showFinalSummary(state, animateReward) {
  if (!state) return;
  const qualified = state.qualified;
  const perfect = state.totalPoints === 9;

  $('champResultTitle').textContent = perfect
    ? '👑 PERFECT REWIND CHAMPION!'
    : (qualified ? '🏆 REWIND CHAMPION!' : '📓 Championship Complete');

  const roundRows = (state.rounds || []).map((r) => `
    <div class="pc-sum-row">
      <span>Round ${r.roundNumber}: <b>${escapeHtml(r.gameName)}</b> vs ${escapeHtml(r.opponentName)}</span>
      <span>${escapeHtml(r.nativeResult || r.outcome || '-')}</span>
      <strong>+${r.points} pts</strong>
    </div>
  `).join('');

  const rewardHtml = qualified && state.reward ? `
    <div class="pc-fragment-reveal ${animateReward ? 'animate-glow' : ''}">
      <div class="pc-frag-icon">✨💎</div>
      <div class="pc-frag-text">
        <div class="pc-frag-title">${escapeHtml(state.reward.fragmentName)} Acquired!</div>
        <div class="pc-frag-ability">Unlocks future ability in <b>The Veil</b>: <strong>${escapeHtml(state.reward.abilityName)}</strong> — ${escapeHtml(state.reward.abilityDescription)}</div>
      </div>
    </div>
    <div class="pc-handwritten-note">
      <div class="pc-note-head">✉️ ${escapeHtml(state.reward.noteTitle)}</div>
      <p>"${escapeHtml(state.reward.noteText)}"</p>
    </div>
  ` : `
    <div class="pc-retry-box">
      You scored <strong>${state.totalPoints}/9</strong> points. At least <strong>5/9 points</strong> are needed to become the Rewind Champion and claim the Echo Fragment.
    </div>
  `;

  $('champResultBody').innerHTML = `
    <div class="pc-sum-score">Final Score: <strong>${state.totalPoints} / 9 pts</strong> ${perfect ? '· 👑 Perfect Champion' : ''}</div>
    <div class="pc-sum-table">${roundRows}</div>
    ${rewardHtml}
  `;

  const actions = $('champResultActions');
  actions.replaceChildren();

  const lobbyBtn = document.createElement('button');
  lobbyBtn.type = 'button';
  lobbyBtn.className = 'pc-btn-ghost';
  lobbyBtn.textContent = '🏠 Back to Lobby';
  lobbyBtn.onclick = () => {
    $('champResultModal').hidden = true;
    window.__playverseAiState = null;
    updateHudPill();
    window.inkarena?.socket?.send('LEAVE_ROOM');
    renderChampLobby();
    $('champLobbyModal').hidden = false;
  };
  actions.append(lobbyBtn);

  const retryBtn = document.createElement('button');
  retryBtn.type = 'button';
  retryBtn.className = 'pc-btn-save';
  retryBtn.textContent = '🔄 Play New Championship';
  retryBtn.onclick = async () => {
    recordedRunRoundKeys.clear();
    champState = await api.startChampionship(playerName(), state.difficulty || 'NORMAL');
    saveLocalBackup(champState);
    $('champResultModal').hidden = true;
    window.inkarena?.socket?.send('LEAVE_ROOM');
    renderChampLobby();
    $('champLobbyModal').hidden = false;
  };
  actions.append(retryBtn);

  $('champResultModal').hidden = false;
}

function renderJournal() {
  const body = $('journalBody');
  if (!champState) {
    body.innerHTML = '<p class="muted">Play the Grand Rewind Championship to uncover Kai\'s relics and notes.</p>';
    return;
  }
  const reward = champState.reward;
  const owned = Boolean(reward?.owned);
  body.innerHTML = `
    <div class="pc-journal-entry">
      <div class="pc-j-title">🏆 Achievements</div>
      <p>Rewind Champion (5+ pts): <b>${champState.qualified || owned ? '✅ Unlocked' : '🔒 Locked'}</b></p>
      <p>Perfect Champion (9/9 pts): <b>${champState.perfectChampionUnlocked ? '👑 Unlocked' : '🔒 Locked'}</b></p>
    </div>
    <div class="pc-journal-entry">
      <div class="pc-j-title">💎 Relics</div>
      ${owned ? `
        <div class="pc-fragment-reveal">
          <div class="pc-frag-icon">✨💎</div>
          <div class="pc-frag-text">
            <div class="pc-frag-title">${escapeHtml(reward.fragmentName)}</div>
            <div class="pc-frag-ability">Ability: <b>${escapeHtml(reward.abilityName)}</b> — ${escapeHtml(reward.abilityDescription)}</div>
          </div>
        </div>
      ` : '<p class="muted">Complete the Grand Rewind Championship with at least 5/9 points to earn Echo Fragment – Fragment 01.</p>'}
    </div>
    <div class="pc-journal-entry">
      <div class="pc-j-title">✉️ Mysterious Notes</div>
      ${owned ? `
        <div class="pc-handwritten-note">
          <div class="pc-note-head">${escapeHtml(reward.noteTitle)}</div>
          <p>"${escapeHtml(reward.noteText)}"</p>
        </div>
      ` : '<p class="muted">No handwritten notes discovered yet.</p>'}
    </div>
  `;
}

function escapeHtml(str) {
  return String(str ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}

document.addEventListener('DOMContentLoaded', () => {
  $('openChampLobbyBtn')?.addEventListener('click', async () => {
    await loadChampionship();
    $('champLobbyModal').hidden = false;
  });
  $('closeChampLobbyBtn')?.addEventListener('click', () => { $('champLobbyModal').hidden = true; });
  $('champResetBtn')?.addEventListener('click', async () => {
    recordedRunRoundKeys.clear();
    champState = await api.startChampionship(playerName(), champState?.difficulty || 'NORMAL');
    saveLocalBackup(champState);
    renderChampLobby();
  });

  $('closeScenarioModalBtn')?.addEventListener('click', () => { $('scenarioPreviewModal').hidden = true; });
  $('scenarioBackBtn')?.addEventListener('click', () => {
    $('scenarioPreviewModal').hidden = true;
    $('champLobbyModal').hidden = false;
  });
  $('scenarioLaunchBtn')?.addEventListener('click', launchSelectedChampionshipRound);

  $('closeChampResultBtn')?.addEventListener('click', () => { $('champResultModal').hidden = true; });

  const openJournal = async () => {
    await loadChampionship();
    renderJournal();
    $('champLobbyModal').hidden = true;
    $('journalModal').hidden = false;
  };
  $('openJournalBtn')?.addEventListener('click', openJournal);
  $('champJournalBtn')?.addEventListener('click', openJournal);
  $('closeJournalBtn')?.addEventListener('click', () => { $('journalModal').hidden = true; });
  $('journalBackBtn')?.addEventListener('click', () => { $('journalModal').hidden = true; });

  const handleSkipInGame = () => {
    const r = Number(window.__playverseAiState?.championshipRound || champState?.currentRound || 0);
    if (r >= 1 && r <= 3) skipChampionshipRound(r);
  };
  $('hudSkipRoundBtn')?.addEventListener('click', handleSkipInGame);
  $('menuSkipRoundBtn')?.addEventListener('click', handleSkipInGame);

  const dbgBtn = $('menuAiDebugBtn');
  if (dbgBtn) {
    if (new URLSearchParams(location.search).get('debug') === '1') {
      aiDebugEnabled = true;
      dbgBtn.textContent = '🛠️ AI Debug: On';
    }
    dbgBtn.addEventListener('click', () => {
      aiDebugEnabled = !aiDebugEnabled;
      dbgBtn.textContent = aiDebugEnabled ? '🛠️ AI Debug: On' : '🛠️ AI Debug: Off';
      updateAiDebug(window.inkarena?.app?.state);
    });
  }

  window.addEventListener('playverse:state', (e) => {
    updateHudPill();
    updateAiDebug(e.detail);
  });
  window.addEventListener('playverse:match-over', (e) => {
    handleChampionshipMatchOver(e.detail);
  });

  loadChampionship(true);
});
