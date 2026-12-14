// Pen Customizer & Home UI Enhancements
import { applyGameEnvironment } from './env-backgrounds.js';

const DESIGNS = [
  { id: 'click', name: 'Click Pen', desc: 'Retractable ballpoint with a chrome clip.' },
  { id: 'stick', name: 'Classic Stick Pen', desc: 'See-through barrel and a coloured cap.' },
  { id: 'gel', name: 'Gel Pen', desc: 'Clear barrel, rubber grip, bright ink.' },
  { id: 'fountain', name: 'Fountain Pen', desc: 'Glossy lacquer with metal trim and nib.' },
  { id: 'pencil', name: 'Pencil', desc: 'Painted wood, sharpened tip, pink eraser.' },
  { id: 'mechanical', name: 'Mechanical Pencil', desc: 'Metal tip, knurled grip and clip.' }
];

const PALETTE = [
  '#E53935', '#FB8C00', '#FDD835', '#43A047', '#00897B',
  '#1E88E5', '#1A237E', '#7E57C2', '#D81B60', '#8E24AA',
  '#212121', '#ECEFF1', '#90A4AE', '#6D4C41', '#D4AF37', '#B0BEC5'
];

const PATTERNS = [
  { id: 'plain', name: 'Plain' },
  { id: 'stripes', name: 'Stripes' },
  { id: 'dots', name: 'Dots' },
  { id: 'flames', name: 'Flames' },
  { id: 'galaxy', name: 'Galaxy' },
  { id: 'zigzag', name: 'Zigzag' },
  { id: 'rainbow', name: 'Rainbow' },
  { id: 'camo', name: 'Camo' },
  { id: 'carbon', name: 'Carbon' },
  { id: 'hearts', name: 'Hearts' }
];

const STICKERS = ['', '⭐', '🔥', '⚡', '👑', '💀', '🐯', '🌸', '🎯', '🚀', '💎', '🍀', '😎', '🦄'];

const DEFAULT_CONFIG = {
  name: 'Player',
  design: 'mechanical',
  bodyColor: '#FDD835',
  trimColor: '#D4AF37',
  pattern: 'plain',
  sticker: ''
};

function loadConfig() {
  try {
    const raw = localStorage.getItem('playverse_pen_config') || localStorage.getItem('inkarena_pen_config');
    return raw ? { ...DEFAULT_CONFIG, ...JSON.parse(raw) } : { ...DEFAULT_CONFIG };
  } catch {
    return { ...DEFAULT_CONFIG };
  }
}

function saveConfig(cfg) {
  try {
    localStorage.setItem('playverse_pen_config', JSON.stringify(cfg));
  } catch {}
}

let config = loadConfig();
let snapshot = { ...config };

function buildPatternDef(uid, body, pat) {
  if (pat === 'stripes') {
    return {
      def: `<pattern id="${uid}" width="10" height="10" patternUnits="userSpaceOnUse" patternTransform="rotate(35)">
        <rect width="10" height="10" fill="${body}"/><rect width="4" height="10" fill="rgba(255,255,255,0.34)"/>
      </pattern>`,
      fill: `url(#${uid})`
    };
  }
  if (pat === 'dots') {
    return {
      def: `<pattern id="${uid}" width="9" height="9" patternUnits="userSpaceOnUse">
        <rect width="9" height="9" fill="${body}"/><circle cx="4.5" cy="4.5" r="1.9" fill="rgba(255,255,255,0.5)"/>
      </pattern>`,
      fill: `url(#${uid})`
    };
  }
  if (pat === 'zigzag') {
    return {
      def: `<pattern id="${uid}" width="10" height="10" patternUnits="userSpaceOnUse">
        <rect width="10" height="10" fill="${body}"/><path d="M0 5 L5 0 L10 5 L5 10 Z" fill="none" stroke="rgba(255,255,255,0.42)" stroke-width="1.5"/>
      </pattern>`,
      fill: `url(#${uid})`
    };
  }
  if (pat === 'rainbow') {
    return {
      def: `<linearGradient id="${uid}" x1="0" y1="0" x2="1" y2="0">
        <stop offset="0%" stop-color="#FF595E"/><stop offset="25%" stop-color="#FFCA3A"/>
        <stop offset="50%" stop-color="#8AC926"/><stop offset="75%" stop-color="#1982C4"/>
        <stop offset="100%" stop-color="#6A4C93"/>
      </linearGradient>`,
      fill: `url(#${uid})`
    };
  }
  if (pat === 'galaxy') {
    return {
      def: `<linearGradient id="${uid}" x1="0" y1="0" x2="1" y2="0">
        <stop offset="0%" stop-color="#1E1B4B"/><stop offset="50%" stop-color="#6D28D9"/><stop offset="100%" stop-color="#EC4899"/>
      </linearGradient>`,
      fill: `url(#${uid})`
    };
  }
  if (pat === 'flames') {
    return {
      def: `<linearGradient id="${uid}" x1="0" y1="0" x2="1" y2="0">
        <stop offset="0%" stop-color="#D90429"/><stop offset="50%" stop-color="#EF233C"/><stop offset="100%" stop-color="#FFB703"/>
      </linearGradient>`,
      fill: `url(#${uid})`
    };
  }
  if (pat === 'camo') {
    return {
      def: `<pattern id="${uid}" width="16" height="16" patternUnits="userSpaceOnUse">
        <rect width="16" height="16" fill="#4A5D23"/><circle cx="4" cy="5" r="4" fill="#2D3A14"/><circle cx="12" cy="11" r="4" fill="#8D7B48"/>
      </pattern>`,
      fill: `url(#${uid})`
    };
  }
  if (pat === 'carbon') {
    return {
      def: `<pattern id="${uid}" width="6" height="6" patternUnits="userSpaceOnUse">
        <rect width="6" height="6" fill="#1F242D"/><rect width="3" height="3" fill="#2E3542"/><rect x="3" y="3" width="3" height="3" fill="#2E3542"/>
      </pattern>`,
      fill: `url(#${uid})`
    };
  }
  if (pat === 'hearts') {
    return {
      def: `<pattern id="${uid}" width="12" height="12" patternUnits="userSpaceOnUse">
        <rect width="12" height="12" fill="${body}"/><circle cx="4" cy="5" r="1.7" fill="#FF4D6D"/><circle cx="7" cy="5" r="1.7" fill="#FF4D6D"/><path d="M2.5 5.8 L5.5 9.2 L8.5 5.8 Z" fill="#FF4D6D"/>
      </pattern>`,
      fill: `url(#${uid})`
    };
  }
  return { def: '', fill: body };
}

function renderPenSVG(cfg, width = 180, showDetails = true) {
  const uid = 'p_' + Math.random().toString(36).slice(2, 8);
  const body = cfg.bodyColor || '#FDD835';
  const trim = cfg.trimColor || '#D4AF37';
  const pat = cfg.pattern || 'plain';
  const { def, fill } = buildPatternDef(uid, body, pat);

  let parts = '';
  const d = cfg.design || 'mechanical';

  if (d === 'click') {
    // Retractable ballpoint: plunger clicker on left, chrome clip, dark grip, silver cone
    parts = `
      <rect x="4" y="10" width="9" height="8" rx="3" fill="#D3D8E3"/>
      <rect x="11" y="7" width="96" height="14" rx="5" fill="${fill}"/>
      <rect x="14" y="8.5" width="90" height="3" rx="1.5" fill="#fff" opacity="0.32"/>
      <rect x="11" y="16" width="96" height="5" rx="2.5" fill="#000" opacity="0.2"/>
      <rect x="18" y="3.5" width="36" height="3.8" rx="1.9" fill="${trim}"/>
      <rect x="105" y="7.2" width="24" height="13.6" rx="2" fill="#2A2635"/>
      <path d="M129 7.8 L148 12.6 L148 15.4 L129 20.2 Z" fill="#D3D8E3"/>
      <circle cx="150" cy="14" r="1.8" fill="#1E293B"/>
    `;
  } else if (d === 'stick') {
    // Classic Stick Pen: end plug on left, slim barrel, long colored cap on right with molded clip
    parts = `
      <rect x="6" y="9" width="7" height="10" rx="2" fill="${trim}"/>
      <rect x="12" y="8.5" width="76" height="11" rx="2" fill="${fill}" opacity="0.88"/>
      <rect x="14" y="12.5" width="74" height="3" rx="1.5" fill="#1E293B" opacity="0.28"/>
      <rect x="84" y="6.5" width="60" height="15" rx="6" fill="${trim}"/>
      <rect x="88" y="8" width="52" height="3" rx="1.5" fill="#fff" opacity="0.35"/>
      <rect x="92" y="3" width="38" height="3.8" rx="1.9" fill="${trim}"/>
    `;
  } else if (d === 'gel') {
    // Gel Pen: clear outer tube showing inner ink core, cushioned rubber grip, fine needle tip
    parts = `
      <rect x="10" y="7.5" width="94" height="13" rx="5" fill="rgba(226,232,240,0.34)" stroke="rgba(255,255,255,0.45)" stroke-width="1"/>
      <rect x="14" y="11" width="88" height="6" rx="3" fill="${fill}"/>
      <rect x="20" y="3.5" width="32" height="3.6" rx="1.8" fill="rgba(226,232,240,0.65)"/>
      <rect x="102" y="7" width="28" height="14" rx="3" fill="${trim}"/>
      <path d="M107 7.5v13M112 7.5v13M117 7.5v13M122 7.5v13" stroke="rgba(0,0,0,0.28)" stroke-width="1.4"/>
      <path d="M130 8.5 L146 13 L146 15 L130 19.5 Z" fill="#D3D8E3"/>
      <line x1="146" y1="14" x2="154" y2="14" stroke="#94A3B8" stroke-width="1.6"/>
    `;
  } else if (d === 'fountain') {
    // Fountain Pen: glossy rounded lacquer barrel, gold center band, ornate split nib
    parts = `
      <rect x="8" y="6.5" width="102" height="15" rx="7.5" fill="${fill}"/>
      <rect x="14" y="8.2" width="92" height="3.2" rx="1.6" fill="#fff" opacity="0.38"/>
      <rect x="10" y="16" width="98" height="5" rx="2.5" fill="#000" opacity="0.25"/>
      <rect x="22" y="3" width="38" height="4" rx="2" fill="${trim}"/>
      <rect x="92" y="6.5" width="6" height="15" fill="${trim}"/>
      <rect x="110" y="8" width="18" height="12" rx="2" fill="#1E1B2E"/>
      <path d="M128 8.5 L154 14 L128 19.5 L132 14 Z" fill="${trim}"/>
      <line x1="136" y1="14" x2="153" y2="14" stroke="#1E1B2E" stroke-width="1.2"/>
      <circle cx="136" cy="14" r="1.4" fill="#1E1B2E"/>
    `;
  } else if (d === 'pencil') {
    // Wooden Pencil: pink eraser, silver ferrule band, hexagonal wood barrel, sharpened wood cone + graphite
    parts = `
      <rect x="6" y="7.5" width="13" height="13" rx="4" fill="#F48FB1"/>
      <rect x="17" y="7.2" width="11" height="13.6" fill="#CBD5E1"/>
      <line x1="20" y1="7.5" x2="20" y2="20.5" stroke="#64748B" stroke-width="1.2"/>
      <line x1="24" y1="7.5" x2="24" y2="20.5" stroke="#64748B" stroke-width="1.2"/>
      <rect x="28" y="7.5" width="96" height="13" fill="${fill}"/>
      <rect x="28" y="7.5" width="96" height="3.5" fill="#fff" opacity="0.25"/>
      <rect x="28" y="17" width="96" height="3.5" fill="#000" opacity="0.22"/>
      <polygon points="124,7.5 148,14 124,20.5" fill="#E6C29F"/>
      <polygon points="141,12 152,14 141,16" fill="#1E293B"/>
    `;
  } else {
    // Mechanical Pencil: metal push cap, chrome clip, knurled dark grip, stepped cone, thin lead
    parts = `
      <rect x="6" y="8.5" width="10" height="11" rx="3" fill="#CBD5E1"/>
      <rect x="14" y="7" width="90" height="14" rx="4" fill="${fill}"/>
      <rect x="16" y="8.5" width="86" height="3" rx="1.5" fill="#fff" opacity="0.34"/>
      <rect x="14" y="16" width="90" height="5" rx="2" fill="#000" opacity="0.22"/>
      <rect x="20" y="3.2" width="38" height="3.8" rx="1.9" fill="${trim}"/>
      <rect x="104" y="7" width="24" height="14" rx="1.5" fill="#2A2635"/>
      <path d="M107 7.5v13M110 7.5v13M113 7.5v13M116 7.5v13M119 7.5v13M122 7.5v13M125 7.5v13" stroke="#64748B" stroke-width="1"/>
      <path d="M128 7.5 L144 12 L144 16 L128 20.5 Z" fill="#CBD5E1"/>
      <line x1="144" y1="14" x2="155" y2="14" stroke="#94A3B8" stroke-width="1.4"/>
    `;
  }

  let overlay = '';
  if (showDetails) {
    const labelName = (cfg.name || 'Player').slice(0, 10);
    overlay += `<text x="66" y="16.5" text-anchor="middle" font-family="Fredoka, sans-serif" font-size="6.8" font-weight="700" fill="#111827" opacity="0.72">${labelName}</text>`;
    if (cfg.sticker) {
      overlay += `<text x="34" y="17.2" text-anchor="middle" font-size="9">${cfg.sticker}</text>`;
    }
  }

  return `<svg width="${width}" viewBox="0 0 160 28" aria-hidden="true">
    <defs>${def}</defs>
    ${parts}
    ${overlay}
  </svg>`;
}

function syncUI() {
  const designObj = DESIGNS.find(d => d.id === config.design) || DESIGNS[5];
  const homePreview = document.getElementById('homePenPreview');
  const modalPreview = document.getElementById('modalPenPreview');
  const homeName = document.getElementById('homePenName');
  const homeType = document.getElementById('homePenType');
  const nameInput = document.getElementById('nameInput');
  const penNameInput = document.getElementById('penNameInput');

  if (homePreview) homePreview.innerHTML = renderPenSVG(config, 124, true);
  if (modalPreview) modalPreview.innerHTML = renderPenSVG(config, 236, true);
  if (homeName) homeName.textContent = config.name || 'Player';
  if (homeType) homeType.textContent = `${designObj.name} · tap to customize ✏️`;
  if (nameInput) nameInput.value = config.name || 'Player';
  if (penNameInput && document.activeElement !== penNameInput) {
    penNameInput.value = config.name || 'Player';
  }
}

function buildModalControls() {
  const designGrid = document.getElementById('penDesignGrid');
  if (designGrid) {
    designGrid.innerHTML = DESIGNS.map(d => `
      <button type="button" class="pc-design-card ${config.design === d.id ? 'active' : ''}" data-design="${d.id}">
        <div>${renderPenSVG({ ...config, design: d.id }, 118, false)}</div>
        <div class="pc-design-card-name">${d.name}</div>
        <div class="pc-design-card-desc">${d.desc}</div>
      </button>
    `).join('');
    designGrid.querySelectorAll('.pc-design-card').forEach(btn => {
      btn.addEventListener('click', () => {
        config.design = btn.dataset.design;
        buildModalControls();
        syncUI();
      });
    });
  }

  const renderSwatches = (containerId, key) => {
    const el = document.getElementById(containerId);
    if (!el) return;
    el.innerHTML = PALETTE.map(c => `
      <button type="button" class="pc-swatch ${config[key].toLowerCase() === c.toLowerCase() ? 'active' : ''}"
        style="background:${c}" data-color="${c}" aria-label="${c}"></button>
    `).join('') + `<label class="pc-color-custom"><input type="color" value="${config[key]}"> custom</label>`;

    el.querySelectorAll('.pc-swatch').forEach(btn => {
      btn.addEventListener('click', () => {
        config[key] = btn.dataset.color;
        buildModalControls();
        syncUI();
      });
    });
    const picker = el.querySelector('input[type="color"]');
    if (picker) {
      picker.addEventListener('input', (e) => {
        config[key] = e.target.value;
        syncUI();
      });
    }
  };

  renderSwatches('bodyColorRow', 'bodyColor');
  renderSwatches('trimColorRow', 'trimColor');

  const patternGrid = document.getElementById('penPatternGrid');
  if (patternGrid) {
    patternGrid.innerHTML = PATTERNS.map(p => `
      <button type="button" class="pc-pattern-btn ${config.pattern === p.id ? 'active' : ''}" data-pattern="${p.id}">
        ${renderPenSVG({ ...config, pattern: p.id }, 56, false)}
        <span>${p.name}</span>
      </button>
    `).join('');
    patternGrid.querySelectorAll('.pc-pattern-btn').forEach(btn => {
      btn.addEventListener('click', () => {
        config.pattern = btn.dataset.pattern;
        buildModalControls();
        syncUI();
      });
    });
  }

  const stickerRow = document.getElementById('penStickerRow');
  if (stickerRow) {
    stickerRow.innerHTML = STICKERS.map(s => `
      <button type="button" class="pc-sticker-btn ${config.sticker === s ? 'active' : ''}" data-sticker="${s}">
        ${s || '✕'}
      </button>
    `).join('');
    stickerRow.querySelectorAll('.pc-sticker-btn').forEach(btn => {
      btn.addEventListener('click', () => {
        config.sticker = btn.dataset.sticker;
        buildModalControls();
        syncUI();
      });
    });
  }
}

document.addEventListener('DOMContentLoaded', () => {
  const modal = document.getElementById('penModal');
  const openBtns = [document.getElementById('openPenModalBtn'), document.getElementById('myPenBtn')];
  const closeBtn = document.getElementById('closePenModalBtn');
  const cancelBtn = document.getElementById('cancelPenBtn');
  const saveBtn = document.getElementById('savePenBtn');
  const surpriseBtn = document.getElementById('surprisePenBtn');
  const penNameInput = document.getElementById('penNameInput');
  const soundBtn = document.getElementById('soundToggleBtn');
  const fsBtn = document.getElementById('fullscreenBtn');
  const passPlayBtn = document.getElementById('passPlayBtn');

  const openModal = () => {
    if (!modal) return;
    snapshot = { ...config };
    buildModalControls();
    syncUI();
    modal.hidden = false;
  };
  const cancelModal = () => {
    config = { ...snapshot };
    syncUI();
    if (modal) modal.hidden = true;
    const aiM = document.getElementById('aiSetupModal');
    if (aiM && !aiM.hidden) renderAiModal();
  };
  const saveModal = () => {
    saveConfig(config);
    syncUI();
    if (modal) modal.hidden = true;
    const aiM = document.getElementById('aiSetupModal');
    if (aiM && !aiM.hidden) renderAiModal();
  };

  openBtns.forEach(b => b && b.addEventListener('click', openModal));
  if (closeBtn) closeBtn.addEventListener('click', cancelModal);
  if (cancelBtn) cancelBtn.addEventListener('click', cancelModal);
  if (saveBtn) saveBtn.addEventListener('click', saveModal);
  if (modal) {
    modal.addEventListener('click', (e) => {
      if (e.target === modal) cancelModal();
    });
  }

  if (surpriseBtn) {
    surpriseBtn.addEventListener('click', () => {
      config.design = DESIGNS[Math.floor(Math.random() * DESIGNS.length)].id;
      config.bodyColor = PALETTE[Math.floor(Math.random() * PALETTE.length)];
      config.trimColor = PALETTE[Math.floor(Math.random() * PALETTE.length)];
      config.pattern = PATTERNS[Math.floor(Math.random() * PATTERNS.length)].id;
      config.sticker = STICKERS[Math.floor(Math.random() * STICKERS.length)];
      buildModalControls();
      syncUI();
    });
  }

  if (penNameInput) {
    penNameInput.addEventListener('input', (e) => {
      config.name = e.target.value.trim() || 'Player';
      syncUI();
    });
  }

  if (soundBtn) {
    let muted = false;
    soundBtn.addEventListener('click', () => {
      muted = !muted;
      soundBtn.textContent = muted ? '🔇 Muted' : '🔊 Sound';
    });
  }

  if (fsBtn) {
    fsBtn.addEventListener('click', () => {
      if (!document.fullscreenElement) {
        document.documentElement.requestFullscreen?.().catch(() => {});
      } else {
        document.exitFullscreen?.().catch(() => {});
      }
    });
  }

  if (passPlayBtn) {
    passPlayBtn.addEventListener('click', () => {
      document.getElementById('createRoomBtn')?.click();
    });
  }

  // ---- Play vs AI Setup Modal (Pic 2 & Pic 3) ----
  const AI_GAMES = [
    { id: 'DESK_DUEL', name: 'Pen Fight', badge: '2–6 👤', icon: '⚔️', max: 6, desc: 'Flick your pen and knock everyone off the desk. Last pen standing wins!' },
    { id: 'BULLSEYE', name: 'Bullseye', badge: '2–6 👤', icon: '🎯', max: 6, desc: 'Slide your pen onto the target. Closest to the centre scores most — knock rivals out!' },
    { id: 'TIC_TAC_TOE', name: 'Tic-Tac-Toe', badge: '2 👤', icon: '❌', max: 2, desc: 'The classic pen-and-paper duel. Three in a row wins.' },
    { id: 'DOTS_AND_BOXES', name: 'Dots & Boxes', badge: '2–4 👤', icon: '⬜', max: 4, desc: 'Draw lines, close boxes, grab points. 2 to 4 players.' },
    { id: 'BINGO', name: 'Bingo', badge: '2–6 👤', icon: '🔢', max: 6, desc: 'Everyone gets a 1–25 card. Call numbers, cross off 5 lines and shout BINGO!' }
  ];

  const AI_MODES = [
    { id: 'classic', icon: '🏆', name: 'Classic', desc: 'Last pen standing on the desk wins the round.' },
    { id: 'bounty', icon: '💰', name: 'Bounty Hunt', desc: '+1 point per knockout, +2 for surviving. Most points wins.' },
    { id: 'shrinking', icon: '📉', name: 'Shrinking Desk', desc: 'The desk shrinks after every lap of turns!' },
    { id: 'ice', icon: '🧊', name: 'Ice Desk', desc: 'Super slippery. Pens slide for miles.' },
    { id: 'messy', icon: '📚', name: 'Messy Desk', desc: 'Mugs, tape & erasers block the way.' },
    { id: 'powerup', icon: '⚡', name: 'Power-Up Chaos', desc: 'Grab Turbo, Heavy & Shield power-ups!' }
  ];

  const AI_DESKS = [
    { id: 'office', label: '🖥️ Office Desk' },
    { id: 'round', label: '⭕ Round Table' },
    { id: 'bench', label: '🏫 School Bench' },
    { id: 'donut', label: '🍩 Donut Table' }
  ];

  const AI_ROUNDS = [
    { id: '1', label: 'Single round' },
    { id: '3', label: 'Best of 3' },
    { id: '5', label: 'Best of 5' }
  ];

  const AI_TIMERS = [
    { id: 'off', label: '∞ Off' },
    { id: '15', label: '⏱️ 15 sec' },
    { id: '8', label: '⚡ 8 sec Blitz' }
  ];

  const AI_TEAMS = [
    { id: 'ffa', label: '👤 Free-for-all' },
    { id: 'rvb', label: '🔴 Red vs Blue 🔵' }
  ];

  const AI_DIFFS = [
    { id: 'EASY', label: '😊 Easy' },
    { id: 'NORMAL', label: '😐 Normal' },
    { id: 'HARD', label: '😈 Hard' }
  ];

  const BOT_POOL = ['Doodle Bot', 'Professor Pen', 'Ballpoint Bob', 'Ink Ninja', 'Sketch Master'];

  const aiState = {
    game: 'DESK_DUEL',
    mode: 'classic',
    desk: 'office',
    rounds: '1',
    timer: '15',
    teams: 'ffa',
    diff: 'NORMAL',
    bots: [
      { name: 'Doodle Bot', design: 'click', bodyColor: '#E53935', trimColor: '#B0BEC5', pattern: 'plain', isAi: true },
      { name: 'Professor Pen', design: 'fountain', bodyColor: '#1E88E5', trimColor: '#D4AF37', pattern: 'galaxy', isAi: true },
      { name: 'Ballpoint Bob', design: 'pencil', bodyColor: '#FB8C00', trimColor: '#ECEFF1', pattern: 'stripes', isAi: true }
    ]
  };

  const aiModal = document.getElementById('aiSetupModal');
  const openAiBtn = document.getElementById('openAiSetupBtn');
  const closeAiBtn = document.getElementById('closeAiModalBtn');
  const aiBackBtn = document.getElementById('aiBackBtn');
  const startAiBtn = document.getElementById('startAiMatchBtn');

  function renderAiModal() {
    const gameMeta = AI_GAMES.find(g => g.id === aiState.game) || AI_GAMES[0];
    while (aiState.bots.length + 1 > gameMeta.max) {
      aiState.bots.pop();
    }

    const gameGrid = document.getElementById('aiGameGrid');
    if (gameGrid) {
      gameGrid.innerHTML = AI_GAMES.map(g => `
        <button type="button" class="pc-ai-game-card ${aiState.game === g.id ? 'active' : ''}" data-game="${g.id}">
          <span class="pc-ai-game-badge">${g.badge}</span>
          <span class="pc-ai-game-icon">${g.icon}</span>
          <span class="pc-ai-game-name">${g.name}</span>
          <span class="pc-ai-game-desc">${g.desc}</span>
        </button>
      `).join('');
      gameGrid.querySelectorAll('.pc-ai-game-card').forEach(btn => {
        btn.addEventListener('click', () => {
          aiState.game = btn.dataset.game;
          renderAiModal();
        });
      });
    }

    const pLabel = document.getElementById('aiPlayersLabel');
    if (pLabel) pLabel.textContent = `PLAYERS (${1 + aiState.bots.length}/${gameMeta.max})`;

    const pList = document.getElementById('aiPlayersList');
    if (pList) {
      const youRow = `
        <div class="pc-player-item">
          <div class="pc-player-left">
            ${renderPenSVG(config, 104, false)}
            <span class="pc-player-name">${config.name || 'Player'}</span>
            <span class="pc-badge-you">You</span>
          </div>
          <div class="pc-player-actions">
            <button type="button" class="pc-icon-btn" id="aiEditYouBtn">✏️ Edit</button>
          </div>
        </div>
      `;
      const botRows = aiState.bots.map((b, idx) => `
        <div class="pc-player-item">
          <div class="pc-player-left">
            ${renderPenSVG(b, 104, false)}
            <span class="pc-player-name">${b.name}</span>
            <span class="pc-badge-ai">${b.isAi ? '🤖 AI' : '👤 Local'}</span>
          </div>
          <div class="pc-player-actions">
            <button type="button" class="pc-icon-btn" data-rand="${idx}" title="Randomize">🎲</button>
            ${aiState.bots.length > 1 ? `<button type="button" class="pc-icon-btn" data-del="${idx}" title="Remove">✕</button>` : ''}
          </div>
        </div>
      `).join('');
      pList.innerHTML = youRow + botRows;

      document.getElementById('aiEditYouBtn')?.addEventListener('click', () => {
        openModal();
      });
      pList.querySelectorAll('[data-rand]').forEach(btn => {
        btn.addEventListener('click', () => {
          const b = aiState.bots[Number(btn.dataset.rand)];
          b.design = DESIGNS[Math.floor(Math.random() * DESIGNS.length)].id;
          b.bodyColor = PALETTE[Math.floor(Math.random() * PALETTE.length)];
          b.pattern = PATTERNS[Math.floor(Math.random() * PATTERNS.length)].id;
          renderAiModal();
        });
      });
      pList.querySelectorAll('[data-del]').forEach(btn => {
        btn.addEventListener('click', () => {
          aiState.bots.splice(Number(btn.dataset.del), 1);
          renderAiModal();
        });
      });
    }

    const modeGrid = document.getElementById('aiModeGrid');
    if (modeGrid) {
      modeGrid.innerHTML = AI_MODES.map(m => `
        <button type="button" class="pc-mode-card ${aiState.mode === m.id ? 'active' : ''}" data-mode="${m.id}">
          <span class="pc-mode-title">${m.icon} ${m.name}</span>
          <span class="pc-mode-desc">${m.desc}</span>
        </button>
      `).join('');
      modeGrid.querySelectorAll('.pc-mode-card').forEach(btn => {
        btn.addEventListener('click', () => {
          aiState.mode = btn.dataset.mode;
          renderAiModal();
        });
      });
    }

    const renderChips = (id, list, key) => {
      const el = document.getElementById(id);
      if (!el) return;
      el.innerHTML = list.map(item => `
        <button type="button" class="pc-chip-btn ${aiState[key] === item.id ? 'active' : ''}" data-val="${item.id}">${item.label}</button>
      `).join('');
      el.querySelectorAll('.pc-chip-btn').forEach(btn => {
        btn.addEventListener('click', () => {
          aiState[key] = btn.dataset.val;
          renderAiModal();
        });
      });
    };

    renderChips('aiDeskRow', AI_DESKS, 'desk');
    renderChips('aiRoundsRow', AI_ROUNDS, 'rounds');
    renderChips('aiTimerRow', AI_TIMERS, 'timer');
    renderChips('aiTeamsRow', AI_TEAMS, 'teams');
    renderChips('aiDiffRow', AI_DIFFS, 'diff');
  }

  document.getElementById('addAiBotBtn')?.addEventListener('click', () => {
    const gameMeta = AI_GAMES.find(g => g.id === aiState.game) || AI_GAMES[0];
    if (1 + aiState.bots.length >= gameMeta.max) return;
    const name = BOT_POOL[aiState.bots.length % BOT_POOL.length];
    aiState.bots.push({
      name,
      design: DESIGNS[Math.floor(Math.random() * DESIGNS.length)].id,
      bodyColor: PALETTE[Math.floor(Math.random() * PALETTE.length)],
      trimColor: '#B0BEC5',
      pattern: 'plain',
      isAi: true
    });
    renderAiModal();
  });

  document.getElementById('addLocalFriendBtn')?.addEventListener('click', () => {
    const gameMeta = AI_GAMES.find(g => g.id === aiState.game) || AI_GAMES[0];
    if (1 + aiState.bots.length >= gameMeta.max) return;
    aiState.bots.push({
      name: `Player ${aiState.bots.length + 2}`,
      design: 'click',
      bodyColor: PALETTE[Math.floor(Math.random() * PALETTE.length)],
      trimColor: '#ECEFF1',
      pattern: 'plain',
      isAi: false
    });
    renderAiModal();
  });

  const freeScenarioBtn = document.getElementById('freePlayRandomScenarioBtn');
  const freeScenarioTag = document.getElementById('freePlayScenarioTag');
  const freeScenarioField = document.getElementById('freePlayScenarioField');
  if (freeScenarioBtn) {
    freeScenarioBtn.addEventListener('click', async () => {
      try {
        const res = await fetch('api/scenarios/generate?policy=FREE_PLAY');
        const sc = await res.json();
        aiState.desk = sc.desk;
        aiState.mode = sc.mode;
        aiState.scenarioSeed = String(sc.seed);
        aiState.scenarioPolicy = 'FREE_PLAY';
        aiState.autoScenario = false;
        aiState.personality = sc.personality;
        if (freeScenarioTag) {
          freeScenarioTag.textContent = `${sc.title} · Seed ${sc.seed} (${sc.personality})`;
        }
        renderAiModal();
      } catch {
        if (freeScenarioTag) freeScenarioTag.textContent = 'Could not generate scenario';
      }
    });
  }

  openAiBtn?.addEventListener('click', () => {
    const checkedGame = document.querySelector('#gamePicker input[name="game"]:checked');
    if (checkedGame) aiState.game = checkedGame.value;
    aiState.championshipRound = 0;
    aiState.championshipRunId = null;
    aiState.opponentName = null;
    aiState.scenarioSeed = null;
    aiState.scenarioPolicy = 'FREE_PLAY';
    if (freeScenarioField) freeScenarioField.hidden = aiState.game !== 'DESK_DUEL';
    if (freeScenarioTag) freeScenarioTag.textContent = 'Manual setup';
    renderAiModal();
    if (aiModal) aiModal.hidden = false;
  });

  const closeAiModal = () => { if (aiModal) aiModal.hidden = true; };
  closeAiBtn?.addEventListener('click', closeAiModal);
  aiBackBtn?.addEventListener('click', closeAiModal);
  aiModal?.addEventListener('click', (e) => { if (e.target === aiModal) closeAiModal(); });

  startAiBtn?.addEventListener('click', () => {
    try {
      localStorage.setItem('playverse_desk', aiState.desk);
      localStorage.setItem('playverse_mode', aiState.mode);
      localStorage.setItem('playverse_teams', aiState.teams);
      localStorage.setItem('playverse_timer', aiState.timer);
    } catch {}
    applyGameEnvironment(aiState.desk);

    // Save persistent roster so pen designs and colors stay identical across all rounds
    const roster = {};
    const youName = config.name || 'Player';
    roster[youName] = {
      name: youName,
      design: config.design || 'mechanical',
      bodyColor: config.bodyColor || '#FFD23F',
      trimColor: config.trimColor || '#D4AF37',
      pattern: config.pattern || 'plain',
      sticker: config.sticker || ''
    };
    aiState.bots.forEach((b) => {
      roster[b.name] = {
        name: b.name,
        design: b.design || 'click',
        bodyColor: b.bodyColor || '#E53935',
        trimColor: b.trimColor || '#B0BEC5',
        pattern: b.pattern || 'plain',
        sticker: ''
      };
    });
    window.__playverseRoster = roster;
    window.__playverseAiState = { ...aiState };

    closeAiModal();
    document.getElementById('quickPlayBtn')?.click();
  });

  // ---- Paused Menu extra buttons (Pic 2) ----
  const aimBtn = document.getElementById('menuAimStyle');
  if (aimBtn) {
    let pullBack = true;
    window.__playversePushAim = false;
    aimBtn.addEventListener('click', () => {
      pullBack = !pullBack;
      window.__playversePushAim = !pullBack;
      aimBtn.textContent = pullBack
        ? 'Aim style: 🏹 Pull back (slingshot)'
        : 'Aim style: 👉 Push forward';
    });
  }

  const htpModal = document.getElementById('howToPlayModal');
  const openHtp = (e) => {
    e?.preventDefault?.();
    document.getElementById('gameMenu')?.hidePopover?.();
    if (htpModal) htpModal.hidden = false;
  };
  const closeHtp = () => { if (htpModal) htpModal.hidden = true; };

  document.getElementById('menuHowToPlay')?.addEventListener('click', openHtp);
  document.getElementById('homeHowToPlayBtn')?.addEventListener('click', openHtp);
  document.getElementById('closeHtpBtn')?.addEventListener('click', closeHtp);
  document.getElementById('htpBackBtn')?.addEventListener('click', closeHtp);
  htpModal?.addEventListener('click', (e) => { if (e.target === htpModal) closeHtp(); });

  try {
    applyGameEnvironment(localStorage.getItem('playverse_desk') || 'office');
  } catch {
    applyGameEnvironment('office');
  }

  document.getElementById('menuRestartBtn')?.addEventListener('click', () => {
    document.getElementById('gameMenu')?.hidePopover?.();
    document.getElementById('leaveGameBtn')?.click();
    setTimeout(() => document.getElementById('quickPlayBtn')?.click(), 250);
  });

  syncUI();
});
