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

    @Test public void bothTeamsRequireAnActualDecision() {
        String[][] examples = {
                {"TRADE", "%s acquire WR Alex Green from Denver", "%s trade proposal sends WR to Denver"},
                {"SIGNING", "%s sign CB Jay West", "%s expected to sign CB Jay West"},
                {"EXTENSION", "%s sign Alex Green to three-year extension", "%s extension talks stall"},
                {"RELEASE", "%s release veteran RB Jay West", "%s release Week 1 depth chart"},
                {"RETIREMENT", "%s guard Alex Green announces retirement", "%s guard Alex Green weighs retirement"},
                {"SEASON_ENDING_INJURY", "%s WR Jay West suffers season-ending knee injury", "%s WR Jay West avoids season-ending injury"},
                {"COACH_HIRE", "%s hire Alex Green as head coach", "%s interview Alex Green for head coach"},
                {"COACH_FIRING", "%s fire defensive coordinator Jay West", "%s deny firing defensive coordinator Jay West"},
                {"QB_CHANGE", "%s bench starting QB for the season", "%s bench starting QB in blowout"},
                {"DRAFT_PICK", "%s select CB Alex Green with No. 12 pick", "%s select CB Alex Green in mock draft"}
        };
        for (Team team : Team.values()) {
            for (String[] example : examples) {
                String yes = String.format(example[1], team.getDisplayName());
                String no = String.format(example[2], team.getDisplayName());
                assertEquals(yes, BreakingNews.Category.valueOf(example[0]), BreakingNews.classify(row(team, yes)));
                assertTrue(yes, BreakingNews.matches(row(team, yes), NOW));
                assertFalse(no, BreakingNews.matches(row(team, no), NOW));
            }
        }
    }

    @Test public void ageAndAlertEligibilityAreIndependentOfTheEvent() {
        ArticleEntity pick = row(Team.SEAHAWKS, "Seahawks draft QB Max Lee");
        long published = pick.publishedAt;
        assertTrue(BreakingNews.matches(pick, published + BreakingNews.WINDOW - 1));
        assertFalse(BreakingNews.matches(pick, published + BreakingNews.WINDOW));
        assertFalse(BreakingNews.matches(pick, published - 1));
        assertTrue(AlertPolicy.select(Collections.singletonList(pick), Team.SEAHAWKS, 1,
                published + 7_200_000L, false, Collections.emptySet()).isEmpty());
        for (long missing : new long[]{0, NOW}) {
            ArticleEntity unknown = new ArticleEntity("a", pick.url, pick.team, pick.title,
                    pick.source, missing, NOW, false);
            assertEquals(BreakingNews.Category.DRAFT_PICK, BreakingNews.classify(unknown));
            assertFalse(BreakingNews.matches(unknown, NOW));
        }
    }

    @Test public void alternateWordingKeepsTheEventAndTeam() {
        String[][] cases = {
                {"SIGNING", "Bengals re-sign free agent guard"},
                {"TRADE", "Alex Green traded by the Bengals"},
                {"EXTENSION", "Bengals and Jay West agree on a contract extension"},
                {"RELEASE", "Jay West waived by Cincinnati"},
                {"RETIREMENT", "Jay West retires from the Bengals"},
                {"COACH_HIRE", "Alex Green hired as Bengals head coach"},
                {"COACH_FIRING", "Bengals announce firing of head coach Jay West"},
                {"SEASON_ENDING_INJURY", "Bengals WR Alex Green will miss the rest of the season with torn ACL"},
                {"QB_CHANGE", "Bengals name Max Lee new starting quarterback"},
                {"DRAFT_PICK", "With the 15th overall pick, the Bengals take Alex Green"}
        };
        for (String[] example : cases) {
            assertEquals(example[1], BreakingNews.Category.valueOf(example[0]),
                    BreakingNews.classify(row(Team.BENGALS, example[1])));
            assertEquals(example[1], BreakingNews.Category.NONE,
                    BreakingNews.classify(row(Team.SEAHAWKS, example[1])));
        }
    }

    @Test public void rejectsOldNegatedAndNonRosterHeadlines() {
        for (Team team : Team.values()) {
            for (String text : Arrays.asList("Flashback: TEAM sign RB Alex Green",
                    "TEAM did not fire head coach", "TEAM won't release WR Max Lee",
                    "TEAM coach denies QB change for the season", "TEAM draft picks ranked",
                    "TEAM are projected to select Jay West", "TEAM trade for Jay West falls through",
                    "Should TEAM sign Jay West?", "TEAM extend their lead in the fourth quarter",
                    "TEAM release 2026 schedule", "TEAM cut deficit to seven",
                    "TEAM backup takes over as starting QB for Week 8", "TEAM trade down scenarios",
                    "TEAM QB out for season opener", "TEAM fire up fans before kickoff",
                    "TEAM star avoids season-ending surgery", "TEAM WR suspended for the season",
                    "TEAM head coach fired up after win", "TEAM release first injury report",
                    "TEAM announce injury update on starting QB", "Ravens name new starting QB ahead of TEAM game",
                    "Ravens bench starting QB for the season before TEAM game",
                    "TEAM fans want head coach fired", "TEAM plan to trade up in April",
                    "TEAM QB loses starting job for one game", "TEAM WR ruled out for Sunday's game",
                    "TEAM name a new starting QB for tonight", "TEAM trade deadline live updates")) {
                String headline = text.replace("TEAM", team.getDisplayName());
                assertEquals(headline, BreakingNews.Category.NONE, BreakingNews.classify(row(team, headline)));
            }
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
        java.util.Map<String, Object> prefs = new java.util.HashMap<>();
        prefs.put("BENGALS", 1L);
        AlertPolicy.Batches all = new AlertPolicy.Batches(allowed, TeamAlerts.read(prefs, Team.BENGALS));
        assertEquals(Collections.singletonList(deal), all.breaking);
        assertEquals(Collections.singletonList(routine), all.routine);
        prefs.put("only_breaking", true);
        AlertPolicy.Batches only = new AlertPolicy.Batches(allowed, TeamAlerts.read(prefs, Team.BENGALS));
        assertEquals(all.breaking, only.breaking);
        assertTrue(only.routine.isEmpty());
    }
}
