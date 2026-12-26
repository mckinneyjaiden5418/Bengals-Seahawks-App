package com.mckinneyjaiden.bengalsseahawksapp.model;

import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;

import java.net.URI;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

public final class Sources {
    private Sources() {}

    // Use the publisher URL supplied by RSS, never the Google redirect or display name.
    public static String host(String url) {
        if (!ArticleLinks.isWebUrl(url)) return null;
        URI uri = URI.create(url.trim());
        if (uri.getUserInfo() != null) return null;
        String domain = uri.getHost().toLowerCase(Locale.US);
        if (domain.endsWith(".")) domain = domain.substring(0, domain.length() - 1);
        return domain.startsWith("www.") ? domain.substring(4) : domain;
    }

    public static boolean social(ArticleEntity row) {
        String domain = row.publisherHost;
        if (domain != null) {
            return domain.equals("x.com") || domain.endsWith(".x.com")
                    || domain.equals("twitter.com") || domain.endsWith(".twitter.com");
        }
        return row.source.matches("(?i)(X|Twitter|X\\.com|Twitter\\.com)");
    }

    public static boolean visible(ArticleEntity row, boolean saved, boolean trusted, Set<String> allowed) {
        if (saved) return true;
        if (social(row)) return false;
        return !trusted || (row.publisherHost != null && allowed.contains(row.publisherHost));
    }

    public static Set<String> defaults(Team team) {
        return new LinkedHashSet<>(Arrays.asList(team == Team.BENGALS ? "bengals.com" : "seahawks.com",
                "nfl.com", "espn.com", team == Team.BENGALS ? "cincinnati.com" : "seattletimes.com"));
    }

    public static Set<String> choices(Team team, Set<String> chosen, List<ArticleEntity> rows) {
        Set<String> result = defaults(team);
        result.add(team == Team.BENGALS ? "cincyjungle.com" : "fieldgulls.com");
        result.add("sports.yahoo.com");
        result.add("nytimes.com");
        result.add("cbssports.com");
        Set<String> extra = new TreeSet<>(chosen);
        if (rows != null) {
            for (ArticleEntity row : rows) {
                if (row.publisherHost != null && !social(row)) extra.add(row.publisherHost);
            }
        }
        result.addAll(extra);
        return result;
    }

    public static String[] reporters(Team team) {
        return new String[]{team == Team.BENGALS ? "Ben_Baby" : "BradyHenderson",
                team == Team.BENGALS ? "JamesRapien" : "bcondotta", "AdamSchefter", "RapSheet"};
    }

    public static String query(Team team, Set<String> selected) {
        StringBuilder accounts = new StringBuilder();
        for (String handle : reporters(team)) {
            if (!selected.contains(handle)) continue;
            if (accounts.length() > 0) accounts.append(" OR ");
            accounts.append("from:").append(handle);
        }
        return accounts.length() == 0 ? "" : "(" + accounts + ") " + team.getDisplayName();
    }
}
