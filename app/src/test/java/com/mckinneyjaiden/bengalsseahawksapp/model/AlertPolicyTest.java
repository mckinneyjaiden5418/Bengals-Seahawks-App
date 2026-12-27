package com.mckinneyjaiden.bengalsseahawksapp.model;

import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class AlertPolicyTest {
    private static final long NOW = 20_000_000L;

    private ArticleEntity story(String host, long time) {
        ArticleEntity row = new ArticleEntity(host + time, "https://" + host, "BENGALS", "Story",
                host, time, NOW, false);
        row.publisherHost = host;
        return row;
    }

    private List<ArticleEntity> select(long since, boolean trusted, ArticleEntity... rows) {
        return AlertPolicy.select(Arrays.asList(rows), Team.BENGALS, since, NOW, trusted,
                Collections.singleton("nfl.com"));
    }

    @Test public void firstPublisherImportIsSilentEvenWhenFresh() {
        ArticleEntity seed = story("espn.com", NOW - 30);
        seed.silentImport = true;
        ArticleEntity next = story("espn.com", NOW - 10);
        assertEquals(Collections.singletonList(next), select(1, false, seed, next));
    }

    @Test public void skipsDisabledPreActivationFutureAndFallbackDates() {
        ArticleEntity current = story("nfl.com", NOW - 10);
        assertTrue(select(0, false, current).isEmpty());
        assertEquals(Collections.singletonList(current), select(NOW - 100, false,
                story("nfl.com", NOW - 100), story("nfl.com", NOW + 1),
                story("nfl.com", NOW), current));
        assertTrue(select(1, false, story("nfl.com", NOW - 8_000_000)).isEmpty());
    }

    @Test public void respectsTeamAndPublisherAndOrdersDigestNewestFirst() {
        ArticleEntity older = story("nfl.com", NOW - 60);
        ArticleEntity latest = story("nfl.com", NOW - 20);
        ArticleEntity other = story("example.org", NOW - 10);
        ArticleEntity seattle = new ArticleEntity("s", "https://nfl.com", "SEAHAWKS",
                "News", "NFL", NOW - 30, NOW, false);
        seattle.publisherHost = "nfl.com";
        assertEquals(Arrays.asList(latest, older), select(1, true, older, other, seattle, latest));
        assertEquals(Arrays.asList(other, latest, older), select(1, false,
                older, story("x.com", NOW - 1), other, seattle, latest));
    }
}
