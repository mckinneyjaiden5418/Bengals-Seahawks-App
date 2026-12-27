package com.mckinneyjaiden.bengalsseahawksapp.data.remote;

import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;
import com.mckinneyjaiden.bengalsseahawksapp.model.Team;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.junit.Assert.*;

public class DirectFeedTest {
    private static final long NOW = 1798410600000L;
    private static final String DATE = "Sun, 27 Dec 2026 16:34:11 EST";
    private static final String ESPN = "https://www.espn.com/nfl/story/_/id/50892704/update";

    private String item(String title, String url) {
        return "<item><title>" + title + "</title><link>" + url + "</link>"
                + "<pubDate>" + DATE + "</pubDate></item>";
    }

    private List<ArticleEntity> read(String items, Team team, PublisherFeed feed) throws Exception {
        String xml = "<rss><channel>" + items + "</channel></rss>";
        return new FeedClient().parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)),
                team, NOW, feed);
    }

    @Test public void leagueStoriesRequireTeamNameOriginalHostAndCurrentArticlePath() throws Exception {
        String xml = item("<b>Bengals</b>", ESPN) + item("Bengals injury", ESPN)
                + item("Bengals win", ESPN.replace(".com", ".com.invalid"))
                + item("Seahawks win", ESPN + "-2")
                + item("Bengals score", ESPN.replace("story", "game"))
                + item("Bengals recap", ESPN).replace("2026", "2020")
                + item("Bengals", "javascript:bad") + item("BengalsFan", ESPN);
        List<ArticleEntity> rows = read(xml, Team.BENGALS, PublisherFeed.ESPN);
        assertEquals(1, rows.size());
        assertEquals(ESPN, rows.get(0).url);
        assertEquals("espn.com", rows.get(0).publisherHost);
        assertEquals("ESPN", rows.get(0).source);
        assertEquals(1798407251000L, rows.get(0).publishedAt);
        assertNull(rows.get(0).imageUrl);
        assertEquals(ESPN + "-2", read(xml, Team.SEAHAWKS, PublisherFeed.ESPN).get(0).url);
    }

    @Test public void clubUsesFeedAttributionAndKeepsPhotoWithItsOwnItem() throws Exception {
        String url = "https://www.seahawks.com/news/week-16";
        String xml = item("Game notes", url).replace("</item>", "<source>News</source>"
                + "<enclosure type='image/jpeg' url='https://static.clubs.nfl.com/game.jpg'/></item>")
                + item("Mailbag", url + "-mail").replace(DATE, "bad");
        assertTrue(read(xml, Team.BENGALS, PublisherFeed.SEATTLE).isEmpty());
        List<ArticleEntity> rows = read(xml, Team.SEAHAWKS, PublisherFeed.SEATTLE);
        assertEquals("Seattle Seahawks", rows.get(0).source);
        assertEquals("seahawks.com", rows.get(0).publisherHost);
        assertEquals("https://static.clubs.nfl.com/game.jpg", rows.get(0).imageUrl);
        assertNull(rows.get(1).imageUrl);
        assertEquals(NOW, rows.get(1).publishedAt);
    }

    @Test public void onlyValidLeagueResponsesSeedAnEmptyTeam() throws Exception {
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            FeedBatch result = FeedBatch.collect(pool, Collections.singletonList(
                    () -> read(item("Jets win", ESPN), Team.BENGALS, PublisherFeed.ESPN)));
            assertTrue(result.emptyLeague);
            assertTrue(result.rows.isEmpty());
            assertThrows(IOException.class, () -> read(item("Jets win", "https://example.com/"),
                    Team.BENGALS, PublisherFeed.ESPN));
        } finally {
            pool.shutdownNow();
        }
    }

    @Test public void mergedStoryUsesGoogleAliasForPreviewEvenAfterTitleEdit() throws Exception {
        List<ArticleEntity> rows = read(item("Bengals injury", ESPN), Team.BENGALS, PublisherFeed.ESPN);
        rows.get(0).googleUrl = "https://news.google.com/rss/articles/a";
        StoryImages.match(rows, org.jsoup.Jsoup.parse("<article><a href='/read/a'>Full name</a>"
                + "<img src='/attachments/game.jpg'></article>", "https://news.google.com"));
        assertEquals("https://news.google.com/attachments/game.jpg", rows.get(0).imageUrl);
    }

    @Test public void brokenSourceDoesNotHideHealthyRowsOrReportTotalFailureAsSuccess() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            FeedBatch result = FeedBatch.collect(pool, Arrays.asList(
                    () -> read("<item>", Team.BENGALS, null),
                    () -> read(item("Bengals win", ESPN), Team.BENGALS, PublisherFeed.ESPN)));
            assertTrue(result.partial);
            assertEquals(ESPN, result.rows.get(0).url);
            assertThrows(IOException.class, () -> FeedBatch.collect(pool,
                    Collections.singletonList(() -> { throw new IOException(); })));
        } finally {
            pool.shutdownNow();
        }
    }
}
