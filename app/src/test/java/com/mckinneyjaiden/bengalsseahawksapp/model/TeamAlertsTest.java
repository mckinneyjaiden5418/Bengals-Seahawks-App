package com.mckinneyjaiden.bengalsseahawksapp.model;

import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;
import com.mckinneyjaiden.bengalsseahawksapp.model.TeamAlerts.Mode;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.TimeZone;

import static org.junit.Assert.*;

public class TeamAlertsTest {
    private static final long DAY = 1_735_689_600_000L; // Jan 1, 2025, midnight UTC
    private static final TimeZone UTC = TimeZone.getTimeZone("UTC");

    private ArticleEntity row(Team team, String source, String action) {
        return new ArticleEntity(source, "https://" + source, team.name(),
                team.getDisplayName() + " " + action, source, DAY - 1, DAY, false);
    }

    @Test public void upgradePreservesEnabledTeamsAndOldGlobalChoiceBeforeFirstApply() {
        Map<String, Object> prefs = new HashMap<>();
        assertEquals(Mode.OFF, TeamAlerts.read(prefs, Team.BENGALS).mode);
        prefs.put("BENGALS", 17L);
        TeamAlerts original = TeamAlerts.read(prefs, Team.BENGALS);
        assertEquals(Mode.ALL, original.mode);
        assertTrue(original.excluded.isEmpty());
        assertFalse(original.quiet);
        assertFalse(original.allowBreaking);
        prefs.put("only_breaking", true);
        assertEquals(Mode.BREAKING, TeamAlerts.read(prefs, Team.BENGALS).mode);
        assertEquals(Mode.OFF, TeamAlerts.read(prefs, Team.SEAHAWKS).mode);
        prefs.put("SEAHAWKS", 21L);
        assertEquals(Mode.BREAKING, TeamAlerts.read(prefs, Team.SEAHAWKS).mode);
        prefs.put("BENGALS.mode", "ALL");
        assertEquals(Mode.ALL, TeamAlerts.read(prefs, Team.BENGALS).mode);
        assertEquals(Mode.BREAKING, TeamAlerts.read(prefs, Team.SEAHAWKS).mode);
        assertEquals(17L, prefs.get("BENGALS"));
    }

    @Test public void excludedCategoriesNeverFallBackToRoutineAndTeamsAreIndependent() {
        Map<String, Object> prefs = new HashMap<>();
        prefs.put("BENGALS.mode", "ALL");
        prefs.put("SEAHAWKS.mode", "BREAKING");
        prefs.put("BENGALS.excluded", Collections.singleton("TRADE"));
        for (Team team : Team.values()) {
            ArticleEntity trade = row(team, "a", "acquire WR Jay West");
            ArticleEntity normal = row(team, "b", "practice ahead of Sunday");
            ArticleEntity release = row(team, "c", "release CB Max Lee");
            AlertPolicy.Batches batches = new AlertPolicy.Batches(Arrays.asList(trade, normal, release),
                    TeamAlerts.read(prefs, team));
            if (team == Team.BENGALS) {
                assertEquals(Collections.singletonList(normal), batches.routine);
                assertEquals(Collections.singletonList(release), batches.breaking);
            } else {
                assertTrue(batches.routine.isEmpty());
                assertEquals(Arrays.asList(trade, release), batches.breaking);
            }
            AlertPolicy.Batches off = new AlertPolicy.Batches(Arrays.asList(trade, normal),
                    TeamAlerts.read(Collections.emptyMap(), team));
            assertTrue(off.routine.isEmpty() && off.breaking.isEmpty());
        }
    }

    private TeamAlerts quiet(int start, int end, boolean override) {
        return new TeamAlerts(Mode.ALL, Collections.emptySet(), true, start, end, override);
    }

    @Test public void localWindowsIncludeStartExcludeEndAndFollowZoneChanges() {
        TeamAlerts overnight = quiet(22 * 60, 7 * 60, false);
        long hour = 3_600_000L;
        assertFalse(overnight.quietAt(DAY - 2 * hour - 1, UTC));
        assertTrue(overnight.quietAt(DAY - 2 * hour, UTC));
        assertTrue(overnight.quietAt(DAY, UTC));
        assertTrue(overnight.quietAt(DAY + 7 * hour - 1, UTC));
        assertFalse(overnight.quietAt(DAY + 7 * hour, UTC));
        assertTrue(overnight.quietAt(DAY + 7 * hour, TimeZone.getTimeZone("America/Los_Angeles")));
        TeamAlerts lunch = quiet(720, 750, false);
        assertFalse(lunch.quietAt(DAY, UTC));
        assertTrue(lunch.quietAt(DAY + 12 * hour, UTC));
        assertFalse(lunch.quietAt(DAY + 750 * 60_000L, UTC));
        assertFalse(quiet(0, 0, true).quietAt(DAY, UTC));
    }

    @Test public void mutedOverlapIsNotReplayedByAnotherPublisherAfterRestart() {
        TeamAlerts prefs = quiet(1320, 60, false);
        StoryHistory history = new StoryHistory(Collections.emptySet(), DAY);
        for (int i = 0; i < 2; i++) {
            AlertPolicy.Batches batch = new AlertPolicy.Batches(Arrays.asList(
                    row(Team.BENGALS, "publisher" + i, "release CB Max Lee"),
                    row(Team.BENGALS, "paper" + i, "practice report")), prefs);
            history.filter(batch);
            history.applyQuietHours(batch, prefs, UTC);
            assertTrue(batch.routine.isEmpty() && batch.breaking.isEmpty());
            history = new StoryHistory(history.snapshot(), DAY + 3_600_000L);
        }
        ArticleEntity fresh = row(Team.BENGALS, "b", "sign QB Joe Green");
        AlertPolicy.Batches next = new AlertPolicy.Batches(Collections.singletonList(fresh), prefs);
        history.filter(next);
        history.applyQuietHours(next, prefs, UTC);
        assertEquals(Collections.singletonList(fresh), next.breaking);
    }

    @Test public void overrideOnlyAllowsSelectedBreakingReportsAndStillDeduplicates() {
        TeamAlerts prefs = new TeamAlerts(Mode.ALL, Collections.singleton("RELEASE"), true, 1320, 60, true);
        ArticleEntity allowed = row(Team.SEAHAWKS, "a", "sign QB Jay West");
        StoryHistory history = new StoryHistory(Collections.emptySet(), DAY);
        AlertPolicy.Batches batch = new AlertPolicy.Batches(Arrays.asList(allowed,
                row(Team.SEAHAWKS, "b", "release WR Alex Green"),
                row(Team.SEAHAWKS, "c", "practice report")), prefs);
        history.filter(batch);
        history.applyQuietHours(batch, prefs, UTC);
        assertEquals(Collections.singletonList(allowed), batch.breaking);
        assertTrue(batch.routine.isEmpty());
        history.delivered(batch.breaking, true);
        AlertPolicy.Batches overlap = new AlertPolicy.Batches(Collections.singletonList(allowed), prefs);
        new StoryHistory(history.snapshot(), DAY + 1).filter(overlap);
        assertTrue(overlap.breaking.isEmpty());
    }
}
