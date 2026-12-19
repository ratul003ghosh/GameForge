// Small wrappers around the PlayVerse REST API.

async function getJson(path) {
  const response = await fetch(path, { headers: { Accept: 'application/json' } });
  if (!response.ok) throw new Error(`${path} answered ${response.status}`);
  return response.json();
}

async function postJson(path, body) {
  const response = await fetch(path, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
    body: JSON.stringify(body || {})
  });
  if (!response.ok) throw new Error(`${path} answered ${response.status}`);
  return response.json();
}

export const api = {
  games: () => getJson('api/games'),
  rooms: () => getJson('api/rooms'),
  leaderboard: () => getJson('api/leaderboard'),
  recentMatches: () => getJson('api/matches/recent'),
  serverStatus: () => getJson('api/server/status'),
  championship: (player = 'Kai') => getJson(`api/championship?player=${encodeURIComponent(player)}`),
  startChampionship: (player, difficulty) => postJson('api/championship/start', { player, difficulty }),
  beginChampionshipRound: (player, round) => postJson('api/championship/round/begin', { player, round }),
  recordChampionshipResult: (payload) => postJson('api/championship/result', payload),
  generateScenario: (policy = 'FREE_PLAY', seed = null, opponent = '') => {
    const params = new URLSearchParams({ policy });
    if (seed !== null && seed !== undefined && seed !== '') params.set('seed', String(seed));
    if (opponent) params.set('opponent', opponent);
    return getJson(`api/scenarios/generate?${params.toString()}`);
  }
};
