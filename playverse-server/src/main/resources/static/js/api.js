// Small wrappers around the read-only REST API.

async function getJson(path) {
  const response = await fetch(path, { headers: { Accept: 'application/json' } });
  if (!response.ok) throw new Error(`${path} answered ${response.status}`);
  return response.json();
}

export const api = {
  games: () => getJson('api/games'),
  rooms: () => getJson('api/rooms'),
  leaderboard: () => getJson('api/leaderboard'),
  recentMatches: () => getJson('api/matches/recent'),
  serverStatus: () => getJson('api/server/status'),
};
