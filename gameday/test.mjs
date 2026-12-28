import { test } from "node:test";
import assert from "node:assert/strict";
import {games, currentWeek, standings, injuries, ids, hour} from "./sections.mjs";
import {refresh} from "./cache.mjs";

const now = Date.parse("2026-11-22T18:00:00Z");
const game = {id:"game", league:"nfl", week_id:"12", home_team_alias:"CIN", away_team_alias:"SEA",
  game_type:"regular", scheduled_at:"2026-11-22T18:00:00Z", status:"scheduled"};
const schedule = {data:[game]};
const teams = {data:["CIN","SEA"].map(alias => ({alias, id:alias+"-id", league:"nfl", active:true}))};
const ranks = {league:"nfl", year:2026, conferences:[
  {entries:["BAL","CLE","PIT","CIN"].map(alias => ({alias, name:alias, division_key:"afc-north", wins:6, losses:3, ties:1}))},
  {entries:["SEA","ARI","SF","LAR"].map(alias => ({alias, name:alias, division_key:"nfc-west", wins:7, losses:3, ties:0}))}
]};
function report(team) {
  return {players:[{id:"p",full_name:"Example Player"}],data:[{team_id:team+"-id",player_id:"p",
    status:"questionable",body_part:"Ankle",reported_at:"2026-11-21T15:00:00Z"}]};
}

test("schedule, home/away, postseason, time TBD and postponed", () => {
  assert.match(games(schedule,"CIN",now).lines[0].text,/Home vs SEA/);
  assert.match(games(schedule,"SEA",now).lines[0].text,/Away at CIN/);
  const tbd = games({data:[{...game,status:"time_tbd",game_type:"postseason"}]},"SEA",now);
  assert.ok(tbd.lines[0].tbd);
  assert.match(tbd.lines[0].text,/postseason/);
  const off = games({data:[{...game,status:"postponed",scheduled_at:null}]},"SEA",now);
  assert.match(off.lines[0].text,/postponed/);
  assert.equal(off.lines[0].time,0);
});

test("live clock, overtime, delay, final and missing score", () => {
  const board = {data:[{...game,status:"inprogress"}],live_states:[
    {game_id:"other",home_score:99},{game_id:"game",home_score:0,away_score:3,period:5,clock_seconds:62}]};
  const live = games(board,"SEA",now);
  assert.match(live.lines[0].text,/Live · 3–0 · OT 1:02/);
  assert.equal(live.ttl,180000);
  board.data[0].status = "delayed";
  assert.match(games(board,"CIN",now).lines[0].text,/delayed/);
  board.data[0].status = "complete";
  assert.match(games(board,"CIN",now).lines[0].text,/score unavailable/);
  Object.assign(board.data[0], {home_score:6, away_score:3});
  assert.match(games(board,"CIN",now).lines[0].text,/Final · 6–3 · OT/);
});

test("bye during an active regular week, no invented bye in the offseason", () => {
  const week = {value:currentWeek({data:[{...game, home_team_alias:"BAL"}]})};
  assert.match(games({data:[]},"CIN",now,week).lines[0].text,/Bye/);
  assert.match(games({data:[]},"CIN",now+100*hour,week).lines[0].text,/offseason/);
});

test("division and injury data cannot leak between teams or accept truncated pages", () => {
  assert.equal(standings(ranks,"CIN").lines[4].text,"CIN    6–3–1");
  assert.equal(standings(ranks,"SEA").lines[1].text,"SEA    7–3–0");
  assert.throws(() => standings({...ranks,conferences:[]},"SEA"));
  assert.throws(() => ids({data:teams.data.slice(1)}));
  assert.throws(() => injuries(report("SEA"),"CIN-id"));
  assert.throws(() => injuries({...report("SEA"),next_cursor:"more"},"SEA-id"));
  assert.throws(() => injuries({...report("SEA"),players:[]},"SEA-id"));
  assert.equal(injuries(report("CIN"),"CIN-id").lines[0].time,Date.parse("2026-11-21T15:00:00Z"));
});

test("shared reads, independent stale sections, backoff and recovery", async () => {
  const cache = {};
  let reads = 0, outage = false;
  const get = async path => {
    reads++;
    if (path === "teams") return teams;
    if (path === "standings") return ranks;
    if (path.startsWith("injuries")) return report(path.includes("SEA") ? "SEA" : "CIN");
    if (outage) throw Error("timeout");
    return schedule;
  };
  const first = await refresh(cache,"CIN",now,get);
  assert.equal(first.games.checked,now);
  assert.equal(reads,5);
  await refresh(cache,"CIN",now+1000,get);
  assert.equal(reads,5);
  const sea = await refresh(cache,"SEA",now+2000,get);
  assert.match(sea.games.lines[0].text,/Away at CIN/);
  assert.equal(reads,6);
  outage = true;
  const stale = await refresh(cache,"CIN",now+180000,get);
  assert.ok(stale.games.stale);
  assert.equal(stale.games.checked,now);
  assert.equal(stale.standings.stale,false);
  await refresh(cache,"CIN",now+190000,get);
  assert.equal(reads,7);
  outage = false;
  const fresh = await refresh(cache,"CIN",now+490000,get);
  assert.equal(fresh.games.stale,false);
  assert.equal(fresh.games.checked,now+490000);
});

test("ignore partial score pairs and avoid scoring a delay before kickoff", () => {
  const body = {data:[{...game,status:"inprogress",home_score:14,away_score:10}],
    live_states:[{game_id:"game",home_score:17}]};
  assert.match(games(body,"CIN",now).lines[0].text,/14–10/);
  Object.assign(body.data[0],{status:"delayed",started:false});
  assert.doesNotMatch(games(body,"CIN",now).lines[0].text,/14–10|score unavailable/);
});

test("only the active team needs frequent checks", async () => {
  for (const scheduled_at of [null, new Date(now - 12 * hour).toISOString()]) {
    assert.ok(games({data:[{...game,scheduled_at}]},"CIN",now).ttl >= hour);
  }
  const cache = {};
  let calls = 0;
  const get = async path => {
    if (path === "teams") return teams;
    if (path === "standings") return ranks;
    if (path.startsWith("injuries")) return report(path.includes("SEA") ? "SEA" : "CIN");
    calls++;
    return {data:[{...game,away_team_alias:"BAL",status:"inprogress"}]};
  };
  const first = await refresh(cache,"CIN",now,get);
  const other = await refresh(cache,"SEA",now+180000,get);
  assert.equal(first.games.expires,now+180000);
  assert.equal(other.games.expires,now+6*hour);
  assert.equal(calls,2);
  await refresh(cache,"CIN",now+190000,get);
  assert.equal(calls,3);
});
