package com.mckinneyjaiden.bengalsseahawksapp.data.remote;

import static org.junit.Assert.assertEquals;

import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;
import com.mckinneyjaiden.bengalsseahawksapp.model.Team;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

public class FeedClientTest {
    @Test public void skipsUnsafeLinksAndKeepsTeamAndPublisherOnValidItems() throws Exception {
        String rss = "<rss><channel>"
                + "<item><title>Invalid</title><link>javascript:bad</link></item>"
                + "<item><title>Seattle &amp; Cincinnati</title><link>https://example.org/a</link>"
                + "<source>Local paper</source><pubDate>Fri, 02 Jan 1970 00:00:00 GMT</pubDate></item>"
                + "<item><title>Update</title><link>https://example.org/b</link></item>"
                + "</channel></rss>";
        List<ArticleEntity> rows = new FeedClient().parse(
                new ByteArrayInputStream(rss.getBytes(StandardCharsets.UTF_8)), Team.SEAHAWKS, 42L);
        assertEquals(2, rows.size());
        assertEquals("Seattle & Cincinnati", rows.get(0).title);
        assertEquals("SEAHAWKS|https://example.org/a", rows.get(0).id);
        assertEquals("Local paper", rows.get(0).source);
        assertEquals(86_400_000L, rows.get(0).publishedAt);
        assertEquals("Unknown source", rows.get(1).source);
        assertEquals(42L, rows.get(1).publishedAt);
    }
}
