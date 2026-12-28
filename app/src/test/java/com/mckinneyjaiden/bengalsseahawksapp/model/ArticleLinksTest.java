package com.mckinneyjaiden.bengalsseahawksapp.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class ArticleLinksTest {
    @Test
    public void acceptsHttpAndHttpsLinksWithHosts() {
        assertTrue(ArticleLinks.isWebUrl("https://example.com/story"));
        assertTrue(ArticleLinks.isWebUrl("HTTP://example.com/story"));
    }

    @Test public void notificationDestinationsRequireSafeWebLinks() {
        assertTrue(ArticleLinks.safeDestination("https://news.google.com/rss/articles/a?x=1"));
        assertTrue(ArticleLinks.safeDestination("http://www.espn.com/nfl/story/123"));
        for (String link : new String[]{null, "", "  https://example.com", "intent://open",
                "content://private/file", "https://example.com:99999", "https://a:b@example.com",
                "https://broken link", "file:///storage/test", "javascript:alert(1)"}) {
            assertFalse(link, ArticleLinks.safeDestination(link));
        }
    }

    @Test public void invalidLinksNeverReachEitherLauncher() {
        for (String link : new String[]{null, "", "intent://example.org", "file:///etc/test",
                "https://example.org:/a", "https://example.com@attacker.example/news",
                "https://example.org/%ZZ", "https://example.org/abc\nxyz"}) {
            for (boolean external : new boolean[]{true, false}) {
                assertEquals(link, ArticleLinks.Result.INVALID,
                        ArticleLinks.open(link, external, inApp -> {
                            throw new AssertionError("Unexpected navigation");
                        }));
            }
        }
    }

    @Test public void successfulTabStopsAndExternalChoiceSkipsTab() {
        List<Boolean> attempts = new ArrayList<>();
        String link = "https://www.seahawks.com/news/week-16";
        assertEquals(ArticleLinks.Result.OPENED, ArticleLinks.open(link, false, attempts::add));
        assertEquals(Collections.singletonList(true), attempts);
        attempts.clear();
        assertEquals(ArticleLinks.Result.OPENED, ArticleLinks.open(link, true, attempts::add));
        assertEquals(Collections.singletonList(false), attempts);
    }

    @Test public void unavailableTabFallsBackOnceAndReportsMissingBrowser() {
        String link = "https://news.google.com/rss/articles/abc?x=a%2Fb&y=2#section";
        for (boolean installed : new boolean[]{true, false}) {
            List<Boolean> attempts = new ArrayList<>();
            ArticleLinks.Result result = ArticleLinks.open(link, false, inApp -> {
                attempts.add(inApp);
                return !inApp && installed;
            });
            assertEquals(installed ? ArticleLinks.Result.OPENED : ArticleLinks.Result.UNAVAILABLE, result);
            assertEquals(Arrays.asList(true, false), attempts);
        }
    }

    @Test
    public void rejectsMissingUnsafeAndMalformedLinks() {
        assertFalse(ArticleLinks.isWebUrl(null));
        assertFalse(ArticleLinks.isWebUrl("javascript:alert(1)"));
        assertFalse(ArticleLinks.isWebUrl("https:///missing-host"));
        assertFalse(ArticleLinks.isWebUrl("not a url"));
    }
}
