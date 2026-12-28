package com.mckinneyjaiden.bengalsseahawksapp.model;

import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

public class StoryGroupsTest {
    private static final long NOW = 100_000_000L;
    private static final String DEAL = "Bengals sign free agent QB Joe Flacco";
    private static final String SECOND = "Joe Flacco signs with the Cincinnati Bengals on a one-year deal";

    private ArticleEntity row(String source, String title, long time) {
        return new ArticleEntity(source + time, "https://" + source, "BENGALS",
                title + " - " + source, source, time, NOW, false);
    }

    @Test public void groupingPreservesOriginalLinksOrderAndIndividualSavedRows() {
        ArticleEntity first = row("nfl.com", DEAL, NOW - 1);
        ArticleEntity other = row("espn.com", "Bengals sign QB Joe Burrow", NOW - 2);
        ArticleEntity second = row("local.com", SECOND, NOW - 3);
        List<ArticleEntity> rows = Arrays.asList(first, other, second);
        List<StoryGroups.Group> groups = StoryGroups.group(rows, false);
        assertEquals(2, groups.size());
        assertSame(first, groups.get(0).lead);
        assertEquals(Collections.singletonList(second), groups.get(0).others);
        assertSame(other, groups.get(1).lead);
        assertEquals(3, StoryGroups.group(rows, true).size());
    }

    @Test public void playerPunctuationMatchesAcrossOutlets() {
        for (String name : Arrays.asList("Ja’Marr Chase", "Jaxon Smith-Njigba", "A.J. Green")) {
            ArticleEntity first = row("a", "Bengals sign WR " + name, NOW - 1);
            ArticleEntity second = row("b", name.replace("’", "'") + " signs with Cincinnati", NOW - 2);
            assertEquals(1, StoryGroups.group(Arrays.asList(first, second), false).size());
        }
    }

    @Test public void separateScoresQuestionsTeamsAndOldCoverage() {
        ArticleEntity seattle = new ArticleEntity("sea", "https://example.com", "SEAHAWKS",
                DEAL, "local", NOW - 2, NOW, false);
        List<ArticleEntity> rows = Arrays.asList(row("a", DEAL, NOW - 1), seattle,
                row("b", DEAL + "?", NOW - 3), row("c", "Bengals lead 10-7", NOW - 4),
                row("d", "Bengals lead 17-7", NOW - 5), row("e", "Bengals trade for Joe Flacco", NOW - 6),
                row("f", DEAL, NOW - 1 - StoryGroups.WINDOW));
        assertEquals(rows.size(), StoryGroups.group(rows, false).size());
    }

    @Test public void matchesTradeDirectionAndRoutinePunctuation() {
        List<ArticleEntity> rows = Arrays.asList(row("a", "Bengals acquire WR John Smith from Ravens", NOW - 1),
                row("b", "John Smith traded to Cincinnati", NOW - 2),
                row("c", "Bengals trade John Smith to Ravens", NOW - 3),
                row("d", "Week 5: Bengals injury report", NOW - 4),
                row("e", "Week 5 — Bengals injury report!", NOW - 5));
        List<StoryGroups.Group> groups = StoryGroups.group(rows, false);
        assertEquals(3, groups.size());
        assertSame(rows.get(1), groups.get(0).others.get(0));
        assertSame(rows.get(4), groups.get(2).others.get(0));
    }

    private AlertPolicy.Batches filter(StoryHistory history, ArticleEntity... rows) {
        AlertPolicy.Batches batches = new AlertPolicy.Batches(Arrays.asList(rows),
                TeamAlerts.read(Collections.singletonMap("BENGALS", 1L), Team.BENGALS));
        history.filter(batches);
        return batches;
    }

    @Test public void deduplicatesWithinDigestAndAfterRestartOnlyOnSuccessfulPost() {
        ArticleEntity first = row("nfl.com", DEAL, NOW - 1);
        ArticleEntity second = row("local.com", SECOND, NOW - 2);
        StoryHistory history = new StoryHistory(Collections.emptySet(), NOW);
        assertEquals(Collections.singletonList(first), filter(history, first, second).breaking);
        assertEquals(Collections.singletonList(second), filter(history, second).breaking);
        history.delivered(Collections.singletonList(first), true);
        StoryHistory restarted = new StoryHistory(history.snapshot(), NOW + 1000);
        assertTrue(filter(restarted, second).breaking.isEmpty());
        StoryHistory expired = new StoryHistory(history.snapshot(), NOW + StoryGroups.WINDOW);
        assertEquals(1, filter(expired, second).breaking.size());
    }

    @Test public void speculativeReportUpgradesOnceAcrossPublishersAndRestarts() {
        ArticleEntity rumor = row("a", "Bengals could sign QB Joe Flacco", NOW - 3);
        ArticleEntity confirmation = row("b", SECOND, NOW - 2);
        ArticleEntity followUp = row("c", DEAL, NOW - 1);
        StoryHistory history = new StoryHistory(Collections.emptySet(), NOW);
        AlertPolicy.Batches initial = filter(history, rumor);
        assertEquals(Collections.singletonList(rumor), initial.routine);
        history.delivered(initial.routine, false);

        StoryHistory next = new StoryHistory(history.snapshot(), NOW + 1);
        AlertPolicy.Batches upgrade = filter(next, confirmation, followUp);
        assertEquals(Collections.singletonList(confirmation), upgrade.breaking);
        next.delivered(upgrade.breaking, true);
        StoryHistory restored = new StoryHistory(next.snapshot(), NOW + 2);
        assertTrue(filter(restored, followUp).breaking.isEmpty());
        assertTrue(filter(restored, rumor).routine.isEmpty());
        AlertPolicy.Batches concurrent = filter(new StoryHistory(Collections.emptySet(), NOW), rumor, confirmation);
        assertTrue(concurrent.routine.isEmpty());
        assertEquals(Collections.singletonList(confirmation), concurrent.breaking);
    }

    @Test public void newCategoriesSuppressEquivalentReportsButNotDistinctMoves() {
        for (String[] pair : new String[][]{
                {"Bengals release WR Jay West", "Jay West released by Cincinnati"},
                {"Bengals extend WR Jay West", "Jay West signs extension with Bengals"},
                {"Bengals sign Jay West to three-year extension", "Bengals extend Jay West"},
                {"Bengals select WR Jay West", "Jay West drafted by Cincinnati"},
                {"Bengals WR Jay West retires", "Bengals WR Jay West announces retirement"}
        }) {
            StoryHistory history = new StoryHistory(Collections.emptySet(), NOW);
            ArticleEntity first = row("a", pair[0], NOW - 2);
            ArticleEntity second = row("b", pair[1], NOW - 1);
            assertTrue(pair[1], BreakingNews.matches(second, NOW));
            assertEquals(Collections.singletonList(first), filter(history, first, second).breaking);
            history.delivered(Collections.singletonList(first), true);
            assertTrue(filter(new StoryHistory(history.snapshot(), NOW + 1), second).breaking.isEmpty());
            assertEquals(1, filter(history, row("c", "Bengals sign WR Jay West", NOW - 1)).breaking.size());
        }
    }

    @Test public void breakingCanUpgradeRoutineButCannotRepeat() {
        StoryHistory history = new StoryHistory(Collections.emptySet(), NOW);
        ArticleEntity routine = row("nfl.com", "Bengals sign a veteran corner", NOW - 1);
        history.delivered(Collections.singletonList(routine), false);
        StoryHistory restored = new StoryHistory(history.snapshot(), NOW + 1);
        assertEquals(1, filter(restored, routine).breaking.size());
        restored.delivered(Collections.singletonList(routine), true);
        assertTrue(filter(restored, routine).breaking.isEmpty());
    }
}
