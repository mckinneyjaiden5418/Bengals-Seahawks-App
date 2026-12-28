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
            if (row.silentImport || !team.name().equals(row.team) || row.publishedAt <= cutoff || row.publishedAt > now
                    || row.publishedAt == row.fetchedAt || !Sources.visible(row, false, trusted, allowed)) {
                continue;
            }
            result.add(row);
        }
        result.sort((a, b) -> Long.compare(b.publishedAt, a.publishedAt));
        return result;
    }

    /** Route each eligible story to one notification at most. */
    public static final class Batches {
        public final List<ArticleEntity> breaking = new ArrayList<>();
        public final List<ArticleEntity> routine = new ArrayList<>();

        public Batches(List<ArticleEntity> eligible, TeamAlerts preferences) {
            if (preferences.mode == TeamAlerts.Mode.OFF) return;
            for (ArticleEntity row : eligible) {
                BreakingNews.Category category = BreakingNews.classify(row);
                if (category == BreakingNews.Category.NONE) {
                    if (preferences.mode == TeamAlerts.Mode.ALL) routine.add(row);
                } else if (!preferences.excluded.contains(category.name())) {
                    breaking.add(row);
                }
            }
        }
    }
}
