package com.mckinneyjaiden.bengalsseahawksapp.model;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;
import java.util.TimeZone;
import static org.junit.Assert.*;

public class GameDayTest {
    private static final long NOW = 1736121600000L;
    private static final TimeZone PACIFIC = TimeZone.getTimeZone("America/Los_Angeles");

    private JSONObject response(String team, String text, boolean tbd) throws Exception {
        JSONObject line = new JSONObject().put("time", NOW).put("text", text).put("tbd", tbd);
        JSONObject section = new JSONObject().put("checked", NOW)
                .put("expires", NOW + GameDay.INTERVAL).put("lines", new org.json.JSONArray().put(line));
        return new JSONObject().put("team", team).put("games", section);
    }

    @Test public void localKickoffAndTbdUseDifferentCalendarRules() throws Exception {
        GameDay team = new GameDay(Team.SEAHAWKS);
        GameDay game = team.merge(response("SEA", "Away at LA", false).toString(), NOW);
        assertTrue(game.display("games", NOW, false, PACIFIC).contains("Jan 5, 2025 · 4:00 PM"));
        assertTrue(game.display("games", NOW, false, TimeZone.getTimeZone("UTC")).contains("Jan 6, 2025 · 12:00 AM"));
        JSONObject tbd = response("SEA", "Away at LA", true);
        tbd.getJSONObject("games").getJSONArray("lines").getJSONObject(0).put("time", NOW + 5 * 3600000);
        assertTrue(game.merge(tbd.toString(), NOW).display("games", NOW, false, PACIFIC)
                .contains("Jan 6, 2025 ET · time TBD"));
    }

    @Test public void offlineAndBrokenSectionsRetainResultsUntilRecovery() throws Exception {
        GameDay original = new GameDay(Team.BENGALS).merge(response("CIN", "Live 7–0", false).toString(), NOW);
        assertTrue(original.due(NOW)); // The other two sections are missing.
        JSONObject full = response("CIN", "Live", false);
        full.put("injuries", full.get("games")).put("standings", full.get("games"));
        assertFalse(original.merge(full.toString(), NOW).due(NOW));
        full.put("standings", new JSONObject(full.getJSONObject("games").toString()).put("expires", NOW + 1));
        assertTrue(original.merge(full.toString(), NOW).due(NOW + 2));
        assertTrue(original.due(NOW + GameDay.INTERVAL));
        assertTrue(original.display("games", NOW + GameDay.INTERVAL, false, PACIFIC).startsWith("Stale"));
        assertTrue(original.display("games", NOW, true, PACIFIC).startsWith("Stale"));
        JSONObject partial = response("CIN", "Bengals 1–0–0", false);
        partial.put("standings", partial.remove("games")).put("games", new JSONObject());
        GameDay cached = original.merge(partial.toString(), NOW);
        String stale = cached.display("games", NOW, false, PACIFIC);
        assertTrue(stale.startsWith("Stale") && stale.contains("Live 7–0"));
        assertTrue(cached.display("standings", NOW, false, PACIFIC).startsWith("Refreshed"));
        assertEquals("Unavailable", cached.display("injuries", NOW, false, PACIFIC));
        GameDay restored = new GameDay(Team.BENGALS).merge(cached.encode(), NOW);
        assertEquals(stale, restored.display("games", NOW, false, PACIFIC));
        String fresh = restored.merge(response("CIN", "Final 14–7", false).toString(), NOW)
                .display("games", NOW, false, PACIFIC);
        assertTrue(fresh.startsWith("Refreshed") && fresh.contains("Final 14–7"));
    }

    @Test(expected = JSONException.class)
    public void wrongTeamRejected() throws Exception {
        new GameDay(Team.BENGALS).merge(response("SEA", "Live", false).toString(), NOW);
    }

    @Test public void setupRejectsPathsCredentialsAndLookalikeHosts() {
        assertTrue(GameDay.validHost("team-news-gameday.account.workers.dev"));
        assertFalse(GameDay.validHost("team.account.workers.dev.example.org"));
        assertFalse(GameDay.validHost("other@team.account.workers.dev"));
        assertFalse(GameDay.validHost("team.account.workers.dev/path"));
    }
}
