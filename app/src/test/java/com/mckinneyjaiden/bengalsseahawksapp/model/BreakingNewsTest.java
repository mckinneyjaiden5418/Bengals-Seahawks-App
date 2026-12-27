package com.mckinneyjaiden.bengalsseahawksapp.model;

import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

public class BreakingNewsTest {
    private static final long NOW = 200_000_000L;

    private ArticleEntity row(Team team, String title) {
        ArticleEntity row = new ArticleEntity(title, "https://example.org/news", team.name(),
                title + " - NFL.com", "NFL.com", NOW - 60000, NOW, false);
        row.publisherHost = "nfl.com";
        return row;
    }

    @Test public void recognizesDealsAndLastingQuarterbackChanges() {
        for (String headline : Arrays.asList("Bengals trade for veteran tackle",
                "Bengals trade WR to Seattle for a pick", "Bengals sign free agent safety",
                "Free agent guard agrees to terms with the Bengals",
                "Joe Burrow benched for Joe Flacco for the rest of the season",
                "Bengals turn to Joe Flacco at QB for the remainder of the year")) {
            assertTrue(headline, BreakingNews.matches(row(Team.BENGALS, headline), NOW));
        }
        for (String headline : Arrays.asList("Seahawks acquire WR in trade",
                "Veteran QB traded to Seattle", "Free agent corner signs with Seahawks",
                "Seahawks name new starting quarterback for the season",
                "Seahawks bench starting QB indefinitely")) {
            assertTrue(headline, BreakingNews.matches(row(Team.SEAHAWKS, headline), NOW));
        }
    }

    @Test public void ignoresSpeculationRetrospectivesAndTemporarySubstitutions() {
        for (String headline : Arrays.asList("Bengals trade rumors intensify",
                "Bengals trade deadline tracker", "Bengals trade punches with Steelers",
                "Bengals trade touchdowns with Ravens", "Bengals name new starting QB for Sunday",
                "Bengals name new starting quarterback for one game", "Should Bengals sign free agent guard?",
                "Bengals sign CB to practice squad", "Bengals trade up in mock draft",
                "Joe Burrow benched for Joe Flacco in a blowout",
                "Bengals bench Joe Burrow for the season opener",
                "Bengals bench Joe Burrow with a big lead in fourth quarter",
                "Bengals bench Joe Burrow for Joe Flacco", "Bengals bench their kicker for the season", "Bengals name new starter at left tackle for the season",
                "Bengals will not sign free agent WR", "Seahawks sign veteran safety",
                "Bengals trade for guard pays off", "Bengals could bench Burrow for the season")) {
            assertFalse(headline, BreakingNews.matches(row(Team.BENGALS, headline), NOW));
        }
    }

    @Test public void scoringExchangesAreNotRosterMoves() {
        assertFalse(BreakingNews.matches(row(Team.SEAHAWKS, "Seahawks trade field goals with Rams"), NOW));
    }

    @Test public void flagsExpireAndDoNotBypassSourceOrAlertRules() {
        ArticleEntity deal = row(Team.BENGALS, "Bengals sign a veteran corner");
        ArticleEntity routine = row(Team.BENGALS, "Bengals announce kickoff time");
        assertFalse(BreakingNews.matches(deal, deal.publishedAt + BreakingNews.WINDOW));
        List<ArticleEntity> input = Arrays.asList(deal, routine);
        assertTrue(AlertPolicy.select(input, Team.BENGALS, 1, NOW, true,
                Collections.singleton("espn.com")).isEmpty());
        List<ArticleEntity> allowed = AlertPolicy.select(input, Team.BENGALS, 1, NOW, true,
                Collections.singleton("nfl.com"));
        AlertPolicy.Batches all = new AlertPolicy.Batches(allowed, false, NOW);
        assertEquals(Collections.singletonList(deal), all.breaking);
        assertEquals(Collections.singletonList(routine), all.routine);
        AlertPolicy.Batches only = new AlertPolicy.Batches(allowed, true, NOW);
        assertEquals(all.breaking, only.breaking);
        assertTrue(only.routine.isEmpty());
    }
}
