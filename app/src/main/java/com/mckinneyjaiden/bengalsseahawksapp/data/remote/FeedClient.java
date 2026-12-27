package com.mckinneyjaiden.bengalsseahawksapp.data.remote;

import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;
import com.mckinneyjaiden.bengalsseahawksapp.model.ArticleLinks;
import com.mckinneyjaiden.bengalsseahawksapp.model.Team;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserFactory;

import com.mckinneyjaiden.bengalsseahawksapp.model.Sources;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class FeedClient {
    private static final String SEARCH_URL =
            "https://news.google.com/rss/search?q=%s&hl=en-US&gl=US&ceid=US:en";
    private static final int MAX_ARTICLES = 50;

    private static final ThreadPoolExecutor POOL = new ThreadPoolExecutor(4, 4, 30,
            TimeUnit.SECONDS, new ArrayBlockingQueue<>(16));
    private static byte[] espn;
    private static long cachedAt;

    public FeedBatch fetch(Team team) throws Exception {
        // A Google replay must not appear newer than its direct partner just because
        // the requests completed out of order. Room compares these timestamps.
        long fetchedAt = System.currentTimeMillis();
        String query = team == Team.BENGALS ? "Cincinnati Bengals" : "Seattle Seahawks";
        String search = String.format(Locale.US, SEARCH_URL,
                URLEncoder.encode(query, StandardCharsets.UTF_8.name()));
        List<Callable<List<ArticleEntity>>> jobs = new ArrayList<>();
        jobs.add(() -> read(download(search), team, null, fetchedAt));
        jobs.add(() -> read(leagueFeed(), team, PublisherFeed.ESPN, fetchedAt));
        if (team == Team.SEAHAWKS) {
            jobs.add(() -> read(download(PublisherFeed.SEATTLE.url), team, PublisherFeed.SEATTLE, fetchedAt));
        }
        return FeedBatch.collect(POOL, jobs);
    }

    // Both teams use one league-wide response. Respect ESPN's 30-minute RSS TTL.
    private static synchronized byte[] leagueFeed() throws IOException {
        if (espn == null || System.nanoTime() - cachedAt >= TimeUnit.MINUTES.toNanos(30)) {
            espn = download(PublisherFeed.ESPN.url);
            cachedAt = System.nanoTime();
        }
        return espn;
    }

    private List<ArticleEntity> read(byte[] bytes, Team team, PublisherFeed feed, long fetchedAt)
            throws Exception {
        List<ArticleEntity> rows = parse(new ByteArrayInputStream(bytes), team,
                fetchedAt, feed);
        if (rows.isEmpty() && feed != PublisherFeed.ESPN) throw new IOException("Empty feed");
        return rows;
    }

    private static byte[] download(String address) throws IOException {
        URL url = new URL(address);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(4_000);
        connection.setReadTimeout(5_000);
        connection.setRequestProperty("User-Agent", "BengalsSeahawksNews/1.0");
        connection.setRequestProperty("Accept", "application/rss+xml, application/xml");

        try {
            int responseCode = connection.getResponseCode();
            if (responseCode < 200 || responseCode >= 300) {
                throw new IOException("News service returned HTTP " + responseCode);
            }
            try (InputStream input = connection.getInputStream()) {
                ByteArrayOutputStream body = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    if (Thread.currentThread().isInterrupted() || body.size() + count > 2_000_000) {
                        throw new IOException("Interrupted or oversized feed");
                    }
                    body.write(buffer, 0, count);
                }
                return body.toByteArray();
            }
        } finally {
            connection.disconnect();
        }
    }

    List<ArticleEntity> parse(InputStream input, Team team, long fetchedAt) throws Exception {
        return parse(input, team, fetchedAt, null);
    }

    List<ArticleEntity> parse(InputStream input, Team team, long fetchedAt, PublisherFeed feed)
            throws Exception {
        XmlPullParser parser = XmlPullParserFactory.newInstance().newPullParser();
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false);
        parser.setInput(input, "UTF-8");

        List<ArticleEntity> articles = new ArrayList<>();
        String title = "";
        String link = "";
        String source = "";
        String published = "";
        String image = null;
        String publisherHost = null;
        boolean inItem = false;
        boolean validLeagueArticle = false;
        int event = parser.getEventType();

        while (event != XmlPullParser.END_DOCUMENT && articles.size() < MAX_ARTICLES) {
            if (event == XmlPullParser.START_TAG) {
                String name = parser.getName();
                if ("item".equalsIgnoreCase(name)) {
                    inItem = true;
                    image = null;
                    publisherHost = null;
                    title = link = source = published = "";
                } else if (inItem && "title".equalsIgnoreCase(name)) {
                    title = safeNextText(parser);
                } else if (inItem && "link".equalsIgnoreCase(name)) {
                    link = safeNextText(parser);
                } else if (inItem && "source".equalsIgnoreCase(name)) {
                    publisherHost = Sources.host(parser.getAttributeValue(null, "url"));
                    source = safeNextText(parser);
                } else if (inItem && image == null && ("media:thumbnail".equals(name)
                        || "media:content".equals(name) || "enclosure".equals(name))) {
                    String type = parser.getAttributeValue(null, "type");
                    String medium = parser.getAttributeValue(null, "medium");
                    String candidate = parser.getAttributeValue(null, "url");
                    if ((type == null || type.startsWith("image/"))
                            && (medium == null || "image".equals(medium))
                            && (!"enclosure".equals(name) || type != null)
                            && StoryImages.isPhoto(candidate)) {
                        image = candidate;
                    }
                } else if (inItem && "pubDate".equalsIgnoreCase(name)) {
                    published = safeNextText(parser);
                }
            } else if (event == XmlPullParser.END_TAG && "item".equalsIgnoreCase(parser.getName())) {
                inItem = false;
                title = title.trim();
                link = link.trim();
                if (!title.isEmpty() && ArticleLinks.isWebUrl(link)) {
                    long date = parseDate(published, fetchedAt);
                    if (feed != null) {
                        if (!feed.validLink(link)
                                || date < fetchedAt - TimeUnit.DAYS.toMillis(14)
                                || date > fetchedAt + TimeUnit.MINUTES.toMillis(5)) {
                            event = parser.next();
                            continue;
                        }
                        if (feed == PublisherFeed.ESPN && date != fetchedAt) validLeagueArticle = true;
                        if (!feed.relevant(team, title)) {
                            event = parser.next();
                            continue;
                        }
                        publisherHost = feed.host;
                        source = feed.label;
                    }
                    ArticleEntity row = new ArticleEntity(
                            team.name() + "|" + link.trim(), link.trim(), team.name(), title.trim(),
                            source.trim().isEmpty() ? "Unknown source" : source.trim(),
                            date, fetchedAt, false);
                    row.imageUrl = image;
                    row.publisherHost = publisherHost;
                    articles.add(row);
                }
            }
            event = parser.next();
        }
        if (feed == PublisherFeed.ESPN && !validLeagueArticle) {
            throw new IOException("No current ESPN articles");
        }
        return articles;
    }

    private String safeNextText(XmlPullParser parser) throws Exception {
        int depth = parser.getDepth();
        StringBuilder value = new StringBuilder();
        boolean invalid = false;
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.getEventType() == XmlPullParser.END_TAG && parser.getDepth() == depth) break;
            if (parser.getEventType() == XmlPullParser.START_TAG) invalid = true;
            if (!invalid && parser.getEventType() == XmlPullParser.TEXT) {
                value.append(parser.getText());
                if (value.length() > 2_000) invalid = true;
            }
        }
        return invalid ? "" : value.toString();
    }

    private long parseDate(String value, long fallback) {
        String[] formats = {"EEE, dd MMM yyyy HH:mm:ss z", "EEE, dd MMM yyyy HH:mm:ss Z"};
        for (String format : formats) {
            SimpleDateFormat parser = new SimpleDateFormat(format, Locale.US);
            parser.setLenient(false);
            parser.setTimeZone(TimeZone.getTimeZone("UTC"));
            try {
                return parser.parse(value).getTime();
            } catch (ParseException | NullPointerException ignored) {
                // Try the next common RSS date format.
            }
        }
        return fallback;
    }
}
