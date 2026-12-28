package com.mckinneyjaiden.bengalsseahawksapp.model;

import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

/** One entry per delivered or intentionally muted story. A confirmed breaking report may upgrade a routine alert. */
public final class StoryHistory {
    private final Map<String, Long> sent = new HashMap<>();
    private final long now;

    public StoryHistory(Set<String> stored, long now) {
        this.now = now;
        for (String record : stored) {
            int split = record.indexOf(' ');
            if (split <= 0) continue;
            try {
                long timestamp = Long.parseLong(record.substring(0, split));
                long time = Math.abs(timestamp);
                if (time > now - StoryGroups.WINDOW && time <= now) {
                    sent.put(record.substring(split + 1), timestamp);
                }
            } catch (NumberFormatException ignored) {
                // An unreadable entry must not block new alerts.
            }
        }
    }

    public void filter(AlertPolicy.Batches batches) {
        Set<String> selected = new HashSet<>();
        batches.breaking.removeIf(row -> duplicate(row, true, selected));
        batches.routine.removeIf(row -> duplicate(row, false, selected));
    }

    /** Muted stories follow the same expiry and routine-to-breaking upgrade rules.
     * A duplicate from another publisher must not wake up after quiet hours. */
    public void applyQuietHours(AlertPolicy.Batches batches, TeamAlerts prefs, TimeZone zone) {
        if (!prefs.quietAt(now, zone)) return;
        delivered(batches.routine, false);
        batches.routine.clear();
        if (!prefs.allowBreaking) {
            delivered(batches.breaking, true);
            batches.breaking.clear();
        }
    }

    private boolean duplicate(ArticleEntity row, boolean breaking, Set<String> selected) {
        String key = StoryGroups.alertKey(row);
        Long previous = sent.get(key);
        // Also honor unexpired headline keys written by earlier builds.
        if (previous == null) previous = sent.get(StoryGroups.key(row));
        return (previous != null && (previous > 0 || !breaking)) || !selected.add(key);
    }

    public void delivered(List<ArticleEntity> rows, boolean breaking) {
        for (ArticleEntity row : rows) sent.put(StoryGroups.alertKey(row), breaking ? now : -now);
    }

    public Set<String> snapshot() {
        Set<String> records = new HashSet<>();
        for (Map.Entry<String, Long> entry : sent.entrySet()) {
            records.add(entry.getValue() + " " + entry.getKey());
        }
        return records;
    }
}
