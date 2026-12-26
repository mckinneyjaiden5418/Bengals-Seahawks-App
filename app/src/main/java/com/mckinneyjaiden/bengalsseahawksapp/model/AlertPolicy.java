package com.mckinneyjaiden.bengalsseahawksapp.model;

import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/** Only consider newly inserted stories. Do not replay a backlog after a long offline period. */
public final class AlertPolicy {
    private AlertPolicy() {}

    public static List<ArticleEntity> select(List<ArticleEntity> inserted, Team team, long enabledAt,
                                             long now, boolean trusted, Set<String> allowed) {
        List<ArticleEntity> result = new ArrayList<>();
        if (enabledAt <= 0) return result;
        long cutoff = Math.max(enabledAt, now - TimeUnit.HOURS.toMillis(2));
        for (ArticleEntity row : inserted) {
            if (!team.name().equals(row.team) || row.publishedAt <= cutoff || row.publishedAt > now
                    || row.publishedAt == row.fetchedAt || !Sources.visible(row, false, trusted, allowed)) {
                continue;
            }
            result.add(row);
        }
        result.sort((a, b) -> Long.compare(b.publishedAt, a.publishedAt));
        return result;
    }
}
