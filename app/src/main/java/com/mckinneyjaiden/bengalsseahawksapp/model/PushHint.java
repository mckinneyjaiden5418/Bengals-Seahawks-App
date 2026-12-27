package com.mckinneyjaiden.bengalsseahawksapp.model;

import java.util.Locale;
import java.util.Map;

/** Accept only the data-only team signals sent by server/news.py. */
public final class PushHint {
    private PushHint() {}

    public static String topic(Team team) {
        return "news_" + team.name().toLowerCase(Locale.ROOT);
    }

    public static Team team(String from, Map<String, String> data) {
        if (!"feed_changed".equals(data.get("kind"))) return null;
        for (Team team : Team.values()) {
            if (team.name().equals(data.get("team")) && ("/topics/" + topic(team)).equals(from)) {
                return team;
            }
        }
        return null;
    }
}
