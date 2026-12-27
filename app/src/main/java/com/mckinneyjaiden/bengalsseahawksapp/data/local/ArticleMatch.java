package com.mckinneyjaiden.bengalsseahawksapp.data.local;

import com.mckinneyjaiden.bengalsseahawksapp.model.Sources;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

final class ArticleMatch {
    private ArticleMatch() {}

    static boolean supported(ArticleEntity row) {
        return "espn.com".equals(row.publisherHost) || "seahawks.com".equals(row.publisherHost);
    }

    static boolean direct(ArticleEntity row) {
        return supported(row) && row.publisherHost.equals(Sources.host(row.url));
    }

    // A Google redirect is opaque. Only pair across transports, within one publisher and team.
    static ArticleEntity find(List<ArticleEntity> cached, ArticleEntity incoming) {
        boolean publisher = direct(incoming);
        ArticleEntity candidate = null;
        int matches = 0;
        for (ArticleEntity old : cached) {
            if (!old.team.equals(incoming.team) || !incoming.publisherHost.equals(old.publisherHost)) continue;
            if (old.id.equals(incoming.id) || old.url.equals(incoming.url) || incoming.url.equals(old.googleUrl)) return old;
            if (Math.abs(old.publishedAt - incoming.publishedAt) > TimeUnit.HOURS.toMillis(12)
                    || publisher == direct(old)) continue;
            if (sameTitle(incoming, old)) {
                candidate = old;
                matches++;
            }
        }
        return matches == 1 ? candidate : null;
    }

    private static String normalize(String headline) {
        return headline.toLowerCase(Locale.US).replaceAll("[^\\p{L}\\p{N}?]+", " ").trim();
    }

    private static boolean sameTitle(ArticleEntity a, ArticleEntity b) {
        String left = normalize(a.headline());
        String right = normalize(b.headline());
        if (left.equals(right)) return !left.isEmpty();
        // ESPN's RSS sometimes drops a first name present in its Google headline.
        if (!"espn.com".equals(a.publisherHost)) return false;
        String[] x = left.split(" ");
        String[] y = right.split(" ");
        String[] longer = x.length > y.length ? x : y;
        String[] shorter = x.length > y.length ? y : x;
        if (shorter.length < 8 || longer.length != shorter.length + 1) return false;
        int i = 0;
        while (i < shorter.length && shorter[i].equals(longer[i])) i++;
        if (i < 2 || i >= shorter.length - 2 || !longer[i - 1].matches("qb|rb|wr|te|de|dt|lb|cb|ol|ot|s")
                || !longer[i].matches("[a-z]{3,}") || longer[i].matches("not|out|off|and")) return false;
        for (; i < shorter.length; i++) if (!shorter[i].equals(longer[i + 1])) return false;
        return true;
    }
}
