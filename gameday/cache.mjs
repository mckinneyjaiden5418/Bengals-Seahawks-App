import {currentWeek, games, hour, ids, injuries, standings} from "./sections.mjs";

const minute = 60000;
const teams = ["CIN","SEA"];

// Retain the previous successful section, including its original timestamp, on failure.
export async function refresh(cache, team, now, get) {
  async function update(name, ttl, load) {
    const old = cache[name];
    if (old?.retry > now) return;
    if (name === "games" && old && !old.failed && old.checked + old.value[team].ttl > now) return;
    try {
      const value = await load();
      const expires = now + (value.ttl || ttl);
      cache[name] = {value, checked: now, expires, retry: expires};
    } catch {
      cache[name] = {...old, failed: true, retry: now + 5 * minute};
    }
  }

  await update("week", 6 * hour, async () => currentWeek(await get("games?week=current")) || {});
  const from = now - 240 * hour, to = now + 504 * hour;
  const week = cache.week.failed ? null : cache.week;
  await update("games", 6 * hour, async () => {
    const range = new URLSearchParams({from: new Date(from).toISOString(), to: new Date(to).toISOString(), limit: 150});
    const body = await get("games?" + range);
    // During the offseason the current NFL week can be the next published opener.
    for (const game of week?.value.games || []) {
      if (Date.parse(game.scheduled_at) >= to && !body.data.some(g => g.id === game.id)) body.data.push(game);
    }
    const CIN = games(body, "CIN", now, week);
    const SEA = games(body, "SEA", now, week);
    return {CIN, SEA, ttl: Math.min(CIN.ttl, SEA.ttl)};
  });
  await update("standings", 3 * hour, async () => {
    const data = await get("standings");
    return Object.fromEntries(teams.map(t => [t, standings(data, t)]));
  });
  await update("ids", 7 * 24 * hour, async () => ids(await get("teams")));
  await update(team, 6 * hour, async () => {
    const id = cache.ids.value[team];
    return injuries(await get("injuries?team_id=" + encodeURIComponent(id)), id);
  });

  function section(entry, value) {
    return value ? {checked: entry.checked, expires: entry.checked + value.ttl,
      stale: !!entry.failed, lines: value.lines} : null;
  }
  return {team, games: section(cache.games, cache.games.value?.[team]),
    standings: section(cache.standings, cache.standings.value?.[team]),
    injuries: section(cache[team], cache[team].value)};
}
