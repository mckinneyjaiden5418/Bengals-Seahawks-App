package com.mckinneyjaiden.bengalsseahawksapp.data.remote;

import static org.junit.Assert.assertEquals;

import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;
import com.mckinneyjaiden.bengalsseahawksapp.model.Team;

import org.junit.Test;
import org.jsoup.Jsoup;
import static org.junit.Assert.assertNull;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

public class FeedClientTest {
    @Test public void skipsUnsafeLinksAndKeepsTeamAndPublisherOnValidItems() throws Exception {
        String rss = "<rss><channel>"
                + "<item><title>Invalid</title><link>javascript:bad</link></item>"
                + "<item><title>Seattle &amp; Cincinnati</title><link>https://example.org/a</link>"
                + "<source url='https://www.Example.org'>Local paper</source><pubDate>Fri, 02 Jan 1970 00:00:00 GMT</pubDate></item>"
                + "<item><title>Update</title><link>https://example.org/b</link></item>"
                + "</channel></rss>";
        List<ArticleEntity> rows = new FeedClient().parse(
                new ByteArrayInputStream(rss.getBytes(StandardCharsets.UTF_8)), Team.SEAHAWKS, 42L);
        assertEquals(2, rows.size());
        assertEquals("Seattle & Cincinnati", rows.get(0).title);
        assertEquals("SEAHAWKS|https://example.org/a", rows.get(0).id);
        assertEquals("Local paper", rows.get(0).source);
        assertEquals("example.org", rows.get(0).publisherHost);
        assertNull(rows.get(1).publisherHost);
        assertEquals(86_400_000L, rows.get(0).publishedAt);
        assertEquals("Unknown source", rows.get(1).source);
        assertEquals(42L, rows.get(1).publishedAt);
    }

    @Test public void photosStayWithTheirOwnStoryAndRejectVideoAndCleartext() throws Exception {
        String rss = "<rss xmlns:media='http://search.yahoo.com/mrss/'><channel>"
                + "<item><title>One</title><link>https://example.org/1</link>"
                + "<media:content medium='video' url='https://example.org/movie'/>"
                + "<media:thumbnail url='https://example.org/1.jpg'/></item>"
                + "<item><title>Two - Paper</title><source>Paper</source><link>https://example.org/2</link>"
                + "<enclosure type='image/jpeg' url='http://example.org/2.jpg'/></item>"
                + "<item><title>Three</title><link>https://example.org/3</link>"
                + "<enclosure type='image/jpeg' url='https://example.org/3.jpg'/></item></channel></rss>";
        List<ArticleEntity> rows = new FeedClient().parse(
                new ByteArrayInputStream(rss.getBytes(StandardCharsets.UTF_8)), Team.BENGALS, 1L);
        assertEquals("https://example.org/1.jpg", rows.get(0).imageUrl);
        assertNull(rows.get(1).imageUrl);
        assertEquals("https://example.org/3.jpg", rows.get(2).imageUrl);

        String card = "<article><a href='/story'>Two</a><figure><img src='/photo.jpg'/></figure></article>";
        StoryImages.match(rows, Jsoup.parse(card + card.replace("photo", "other"), "https://example.org"));
        assertNull(rows.get(1).imageUrl);
        StoryImages.match(rows, Jsoup.parse(card + card.replace("Two", "One"), "https://example.org"));
        assertEquals("https://example.org/photo.jpg", rows.get(1).imageUrl);
        assertEquals("https://example.org/1.jpg", rows.get(0).imageUrl);
    }

    @Test public void sharedHeadlinesRequireMatchingGoogleStoryId() {
        ArticleEntity first = new ArticleEntity("1", "https://news.google.com/rss/articles/one?x=1",
                "BENGALS", "Final score - Paper", "Paper", 1, 2, false);
        ArticleEntity second = new ArticleEntity("2", "https://news.google.com/rss/articles/two",
                "BENGALS", "Final score - TV", "TV", 1, 2, false);
        List<ArticleEntity> rows = java.util.Arrays.asList(first, second);
        String card = "<article><a href='/read/one'>Final score</a>"
                + "<figure><img src='/lead.jpg'></figure></article>";
        StoryImages.match(rows, Jsoup.parse(card, "https://news.google.com"));
        assertEquals("https://news.google.com/lead.jpg", first.imageUrl);
        assertNull(second.imageUrl);
        StoryImages.match(java.util.Collections.singletonList(second),
                Jsoup.parse(card, "https://news.google.com"));
        assertNull(second.imageUrl);
    }

    @Test public void publisherIndexResolvesLazyPhotosAndSeparateLinksWithoutGuessing() {
        String cards = "<a href='/video/a' data-link_name='Burrow’s TD!'>"
                + "<picture><source data-srcset='https://static.clubs.nfl.com/t_lazy/a.jpg 1x, "
                + "https://static.clubs.nfl.com/t_lazy/a2.jpg 2x'><img src='data:blank'></picture></a>"
                + "<a href='/news/1'><img src='https://example.org/1.jpg'></a>"
                + "<h2><a href='/news/1'>Team news</a></h2>"
                + "<a href='/news/1'>Recap</a>"
                + "<a href='/news/2'><img src='https://example.org/2.jpg'>Recap</a>"
                + "<a href='/wide'><img srcset='https://example.org/photo?w=64 64w, "
                + "https://example.org/photo?w=640 640w'>Wide</a>"
                + "<a href='/profile'><img width='32' src='https://example.org/avatar.jpg'>Avatar</a>"
                + "<a href='/news/3'><img src='http://example.org/3.jpg'>Unsafe</a>";
        java.util.Map<String, String> photos = PublisherPhotos.index(
                Jsoup.parse(cards, "https://example.org"));
        assertEquals("https://static.clubs.nfl.com/a.jpg",
                photos.get(PublisherPhotos.normalize("Burrow's TD")));
        assertEquals("https://example.org/1.jpg", photos.get("team news"));
        assertEquals("", photos.get("recap"));
        assertNull(photos.get("unsafe"));
        assertNull(photos.get("avatar"));
        assertEquals("https://example.org/photo?w=640", photos.get("wide"));
    }
}
