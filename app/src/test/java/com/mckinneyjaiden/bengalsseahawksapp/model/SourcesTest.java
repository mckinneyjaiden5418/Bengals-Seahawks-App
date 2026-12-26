package com.mckinneyjaiden.bengalsseahawksapp.model;

import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;
import org.junit.Test;
import java.util.Collections;
import java.util.Set;
import static org.junit.Assert.*;

public class SourcesTest {
    private final ArticleEntity story = new ArticleEntity("1", "https://news.google.com/story",
            "BENGALS", "Update", "NFL.com", 1, 2, true);

    @Test public void trustedModeRequiresExactDomainButSavedKeepsAllStories() {
        Set<String> allowed = Sources.defaults(Team.BENGALS);
        assertFalse(Sources.visible(story, false, true, allowed));
        story.publisherHost = Sources.host("https://www.NFL.com.evil.example/");
        assertFalse(Sources.visible(story, false, true, allowed));
        assertTrue(Sources.visible(story, true, true, allowed));
        assertTrue(Sources.visible(story, false, false, allowed));
        story.publisherHost = Sources.host("https://WWW.BENGALS.com/news");
        assertTrue(Sources.visible(story, false, true, allowed));
        assertFalse(Sources.visible(story, false, true, Sources.defaults(Team.SEAHAWKS)));
        assertNull(Sources.host("https://nfl.com@other.example/"));
    }

    @Test public void discoveredAndPreviouslyChosenSourcesStaySelectableButXIsSeparate() {
        story.publisherHost = "paper.example";
        Set<String> options = Sources.choices(Team.BENGALS, Collections.singleton("former.example"),
                Collections.singletonList(story));
        assertTrue(options.contains("former.example"));
        assertTrue(options.contains("paper.example"));
        story.publisherHost = Sources.host("https://www.x.com./");
        assertTrue(Sources.social(story));
        story.publisherHost = Sources.host("https://mobile.twitter.com./");
        assertEquals("mobile.twitter.com", story.publisherHost);
        assertFalse(Sources.visible(story, false, false, options));
        assertTrue(Sources.visible(story, true, true, options));
        assertFalse(Sources.choices(Team.BENGALS, options, Collections.singletonList(story))
                .contains("mobile.twitter.com"));
    }

    @Test public void xSearchUsesOnlyChosenTeamReporters() {
        Set<String> chosen = new java.util.HashSet<>();
        chosen.add("Ben_Baby");
        chosen.add("RapSheet");
        chosen.add("unlisted");
        assertEquals("(from:Ben_Baby OR from:RapSheet) Bengals", Sources.query(Team.BENGALS, chosen));
        assertEquals("(from:RapSheet) Seahawks", Sources.query(Team.SEAHAWKS, chosen));
        assertEquals("", Sources.query(Team.SEAHAWKS, Collections.emptySet()));
    }
}
