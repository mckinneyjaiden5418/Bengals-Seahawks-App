package com.mckinneyjaiden.bengalsseahawksapp.model;

import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;
import com.mckinneyjaiden.bengalsseahawksapp.model.ArticleSearch.Topic;
import com.mckinneyjaiden.bengalsseahawksapp.model.StoryGroups.Group;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

public class ArticleSearchTest {
    private ArticleEntity story(String title, String source, Team team, boolean saved) {
        ArticleEntity row = new ArticleEntity(team + source, "https://example.org/report",
                team.name(), title + " - " + source, source, 100, 101, saved);
        row.publisherHost = source.equals("ESPN") ? "espn.com" : "example.org";
        return row;
    }

    private List<Group> find(String query, Topic topic, ArticleEntity... rows) {
        return new ArticleSearch(query, topic).results(Arrays.asList(rows), Team.BENGALS,
                false, false, Collections.emptySet());
    }

    @Test public void matchesAcrossHeadlineAndPublisherWithPunctuationAndExtraSpace() {
        ArticleEntity row = story("Ja’Marr Chase: Week-4 preview", "Cincy Jungle", Team.BENGALS, false);
        assertSame(row, find("  jA'Marr\t CHASE  jungle  ", Topic.GAME, row).get(0).lead);
        assertEquals(1, find("JAMARR week 4 example.org", Topic.ALL, row).size());
        assertTrue(find("Chase espn", Topic.GAME, row).isEmpty());
        assertTrue(find("Chase", Topic.INJURIES, row).isEmpty());
    }

    @Test public void blankSearchIncludesUnclassifiedStoriesAndIgnoresPublisherForTopics() {
        ArticleEntity row = story("Inside the new stadium", "Draft News", Team.BENGALS, false);
        assertFalse(new ArticleSearch(" \t\u00a0 ", Topic.ALL).active());
        assertEquals(1, find("   ", Topic.ALL, row).size());
        assertTrue(find("", Topic.DRAFT, row).isEmpty());
        assertTrue(find("stadium", Topic.GAME, row).isEmpty());
    }

    @Test public void aSecondaryPublisherCanLeadButCannotBypassTrust() {
        ArticleEntity first = story("Bengals injury update", "ESPN", Team.BENGALS, false);
        ArticleEntity second = story("Bengals injury update", "Local", Team.BENGALS, false);
        assertSame(second, find("", Topic.ALL, first, second).get(0).others.get(0));
        ArticleSearch search = new ArticleSearch("local", Topic.INJURIES);
        List<ArticleEntity> rows = Arrays.asList(first, second);
        assertTrue(search.results(rows, Team.BENGALS, false, true,
                Collections.singleton("espn.com")).isEmpty());
        Group result = search.results(rows, Team.BENGALS, false, true,
                Collections.singleton("example.org")).get(0);
        assertSame(second, result.lead);
        assertTrue(result.others.isEmpty());
    }

    @Test public void teamSearchIsIsolatedAndSavedIncludesBothTeamsWithoutTrustOrGrouping() {
        ArticleEntity cin = story("Draft grades", "Local", Team.BENGALS, true);
        ArticleEntity sea = story("Draft grades", "ESPN", Team.SEAHAWKS, true);
        ArticleEntity unsaved = story("Draft grades", "Other", Team.BENGALS, false);
        ArticleEntity extra = story("Draft grades", "Radio", Team.BENGALS, true);
        ArticleSearch search = new ArticleSearch("grades", Topic.DRAFT);
        List<ArticleEntity> rows = Arrays.asList(cin, sea, unsaved, extra);
        List<Group> team = search.results(rows, Team.SEAHAWKS, false, false, Collections.emptySet());
        assertEquals(1, team.size());
        assertSame(sea, team.get(0).lead);
        List<Group> saved = search.results(rows, Team.BENGALS, true, true, Collections.emptySet());
        assertEquals(3, saved.size());
        assertSame(cin, saved.get(0).lead);
        assertSame(sea, saved.get(1).lead);
        assertSame(extra, saved.get(2).lead);
    }

    @Test public void topicsOverlapWithoutPromotingSpeculationToBreaking() {
        ArticleEntity row = story("Could Bengals trade a draft pick after Week 5 injury?",
                "Local", Team.BENGALS, false);
        for (Topic topic : Topic.values()) assertEquals(topic.name(), 1, find("", topic, row).size());
        assertEquals(BreakingNews.Category.NONE, BreakingNews.classify(row));
        ArticleEntity release = story("Bengals release John Smith", "ESPN", Team.BENGALS, false);
        assertEquals(1, find("", Topic.TRANSACTIONS, release).size());
    }
}
