package com.mckinneyjaiden.bengalsseahawksapp.data.local;

import org.junit.Test;
import java.util.Collections;
import static org.junit.Assert.*;

public class ArticleMatchTest {
    private ArticleEntity row(String team, String title, String url, long time) {
        ArticleEntity row = new ArticleEntity(team + "|" + url, url, team, title, "ESPN", time, time, false);
        row.publisherHost = "espn.com";
        return row;
    }

    @Test public void espnShortTitleAndGoogleFullNameMatchInEitherOrder() {
        String title = "Source: Bengals DE Stewart week-to-week with knee injury";
        ArticleEntity direct = row("BENGALS", title, "https://www.espn.com/nfl/story/1", 0);
        ArticleEntity google = row("BENGALS", title.replace("Stewart", "Shemar Stewart") + " - ESPN",
                "https://news.google.com/rss/articles/a", 10_000_000);
        assertSame(google, ArticleMatch.find(Collections.singletonList(google), direct));
        assertSame(direct, ArticleMatch.find(Collections.singletonList(direct), google));
        assertNull(ArticleMatch.find(Collections.singletonList(direct),
                row("BENGALS", title, "https://espn.com/another", 0)));
        assertNull(ArticleMatch.find(Collections.singletonList(direct),
                row("SEAHAWKS", title, google.url, 0)));
        assertNull(ArticleMatch.find(Collections.singletonList(direct),
                row("BENGALS", title, google.url, 86_400_000)));
        assertNull(ArticleMatch.find(Collections.singletonList(direct),
                row("BENGALS", title + "?", google.url, 0)));
        direct.googleUrl = google.url;
        assertSame(direct, ArticleMatch.find(Collections.singletonList(direct),
                row("BENGALS", "Updated details", google.url, 86_400_000)));
    }
}
