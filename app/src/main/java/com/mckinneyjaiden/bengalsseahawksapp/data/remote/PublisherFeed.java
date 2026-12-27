package com.mckinneyjaiden.bengalsseahawksapp.data.remote;

import com.mckinneyjaiden.bengalsseahawksapp.model.Sources;
import com.mckinneyjaiden.bengalsseahawksapp.model.Team;

import java.net.URI;
import java.util.regex.Pattern;

enum PublisherFeed {
    ESPN("https://www.espn.com/espn/rss/nfl/news", "ESPN"),
    SEATTLE("https://www.seahawks.com/rss/news", "Seattle Seahawks");

    final String url;
    final String label;
    final String host;

    PublisherFeed(String url, String label) {
        this.url = url;
        this.label = label;
        this.host = Sources.host(url);
    }

    boolean validLink(String link) {
        if (!host.equals(Sources.host(link)) || !link.startsWith("https://")) return false;
        URI uri = URI.create(link);
        if (uri.getPort() != -1) return false;
        String path = uri.getRawPath();
        if (this == SEATTLE) return path.matches("/news/[^/]+/?");
        return path.matches("/nfl/story/_/id/[0-9]+(/.*)?");
    }

    boolean relevant(Team team, String title) {
        if (this == SEATTLE) return team == Team.SEAHAWKS;
        return Pattern.compile("(?i)\\b" + team.getDisplayName() + "\\b").matcher(title).find();
    }
}
