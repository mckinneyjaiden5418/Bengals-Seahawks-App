const divisions = {
  CIN: ["afc-north", "CIN", "BAL", "CLE", "PIT"],
  SEA: ["nfc-west", "SEA", "SF", "ARI", "LAR"]
};
const live = ["inprogress", "halftime", "delayed"];
const finished = ["complete", "closed"];
const upcoming = ["scheduled", "time_tbd", "created"];
const off = ["postponed", "suspended", "cancelled"];
const day = 86400000;
export const hour = 3600000;

function requireValue(ok) {
  if (!ok) throw Error("Incomplete section");
}
function page(body) {
  requireValue(!body.next_cursor && Array.isArray(body.data));
  return body.data;
}
function count(n) {
  return Number.isInteger(n) && n >= 0;
}
function label(value) {
  requireValue(typeof value === "string" && value.trim());
  return value.replaceAll("_", " ");
}
function involves(game, team) {
  return game.home_team_alias === team || game.away_team_alias === team;
}

export function games(body, team, now, week) {
  const rows = page(body);
  requireValue(rows.every(g => g.league === "nfl" && g.home_team_alias && g.away_team_alias));
  const selected = rows.filter(g => involves(g, team));
  const lines = [];
  let ttl = 6 * hour;
  const current = week?.value;
  if (current && current.end >= now - day && current.start < now + 7 * day
      && current.regular && !current.teams.includes(team)
      && !selected.some(g => g.week_id === current.id)) {
    lines.push({text: "Bye week · no game listed"});
  }
  for (const g of selected) {
    const home = team === g.home_team_alias;
    const opponent = label(home ? g.away_team_alias : g.home_team_alias);
    const time = Date.parse(g.scheduled_at);
    const future = upcoming.includes(g.status);
    const active = live.includes(g.status);
    const final = finished.includes(g.status);
    requireValue(future || active || final || off.includes(g.status));
    // A stale scheduled game or an undated placeholder must not trigger live polling.
    const near = time && time >= now - 7 * hour && time <= now + 180000;
    if (active && (!time || time >= now - 7 * hour)) ttl = Math.min(ttl, 180000);
    else if (future && g.status !== "time_tbd" && near) ttl = Math.min(ttl, 180000);
    else if (future && time > now && g.status !== "time_tbd") ttl = Math.min(ttl, time - now);
    else if (future || active) ttl = Math.min(ttl, hour);
    const state = body.live_states?.find(s => s.game_id === g.id);
    const score = active && count(state?.home_score) && count(state?.away_score) ? state : g;
    const venue = g.neutral_site ? "Neutral vs " : home ? "Home vs " : "Away at ";
    let text = venue + opponent + " · " + label(g.game_type);
    let status = final ? "Final" : g.status === "inprogress" ? "Live"
      : future ? "Scheduled" : label(g.status);
    if ((active && g.status !== "delayed") || final || g.started) {
      if (count(score.home_score) && count(score.away_score)) {
        status += " · " + (home ? score.home_score + "–" + score.away_score
          : score.away_score + "–" + score.home_score);
      } else status += " · score unavailable";
      if (state?.period > 4) status += " · " + (state.period === 5 ? "OT" : (state.period - 4) + "OT");
      else if (active && state?.period) status += " · Q" + state.period;
      if (g.status === "inprogress" && count(state?.clock_seconds)) {
        status += " " + Math.floor(state.clock_seconds / 60) + ":" + String(state.clock_seconds % 60).padStart(2,"0");
      }
    }
    lines.push({text: text + "\n" + status, time: time || 0, tbd: g.status === "time_tbd"});
  }
  if (!lines.length) lines.push({text: "No game listed in this window · offseason or schedule pending"});
  return {lines, ttl};
}

export function currentWeek(body) {
  const rows = page(body);
  if (!rows.length) return null;
  const times = rows.map(g => Date.parse(g.scheduled_at));
  requireValue(times.every(Number.isFinite) && rows.every(g => g.week_id && g.week_id === rows[0].week_id));
  return {id: rows[0].week_id, start: Math.min(...times), end: Math.max(...times),
    teams: rows.flatMap(g => [g.home_team_alias, g.away_team_alias]),
    regular: rows.every(g => g.game_type === "regular"),
    games: rows.filter(g => involves(g,"CIN") || involves(g,"SEA"))};
}

export function standings(body, team) {
  const [division, ...aliases] = divisions[team];
  const rows = body.conferences.flatMap(c => c.entries).filter(r => r.division_key === division);
  requireValue(body.league === "nfl" && count(body.year) && rows.length === 4
    && aliases.every(a => rows.some(r => r.alias === a)));
  const lines = rows.map(r => {
    requireValue([r.wins,r.losses,r.ties].every(count));
    return {text: label(r.name) + "    " + [r.wins,r.losses,r.ties].join("–")};
  });
  lines.unshift({text: body.year + " regular season · W–L–T"});
  return {lines, ttl: 3 * hour};
}

export function ids(body) {
  const rows = page(body);
  const result = {};
  for (const team of Object.keys(divisions)) {
    const matches = rows.filter(t => t.league === "nfl" && t.alias === team && t.active !== false);
    requireValue(matches.length === 1 && matches[0].id);
    result[team] = matches[0].id;
  }
  requireValue(result.CIN !== result.SEA);
  return result;
}

export function injuries(body, teamId) {
  const players = new Map(body.players.map(p => [p.id,p.full_name]));
  const lines = page(body).map(i => {
    const time = Date.parse(i.reported_at);
    requireValue(teamId && i.team_id === teamId && Number.isFinite(time));
    return {text: label(players.get(i.player_id)) + " · " + label(i.status)
      + (i.body_part ? " · " + i.body_part : ""), time};
  }).sort((a,b) => b.time - a.time);
  if (!lines.length) lines.push({text: "No open designations listed"});
  return {lines, ttl: 6 * hour};
}
