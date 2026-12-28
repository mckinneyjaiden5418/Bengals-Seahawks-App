package com.mckinneyjaiden.bengalsseahawksapp.model;

import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

/** Local clock times are minutes since midnight. Category names survive enum reordering. */
public final class TeamAlerts {
    public enum Mode { OFF, ALL, BREAKING }

    public final Mode mode;
    public final Set<String> excluded;
    public final boolean quiet;
    public final int start;
    public final int end;
    public final boolean allowBreaking;

    public TeamAlerts(Mode mode, Set<String> excluded, boolean quiet, int start, int end,
                      boolean allowBreaking) {
        this.mode = mode;
        this.excluded = Collections.unmodifiableSet(new HashSet<>(excluded));
        this.quiet = quiet;
        this.start = start;
        this.end = end;
        this.allowBreaking = allowBreaking;
    }

    // Read build 13 without writing anything. The original activation time stays
    // under the team name for WorkManager, Firebase subscriptions and diagnostics.
    public static TeamAlerts read(Map<String, ?> prefs, Team team) {
        String prefix = team.name() + ".";
        Mode mode = Mode.OFF;
        if (prefs.get(prefix + "mode") instanceof String) {
            mode = Mode.valueOf((String) prefs.get(prefix + "mode"));
        } else if (prefs.containsKey(team.name())) {
            mode = Boolean.TRUE.equals(prefs.get("only_breaking")) ? Mode.BREAKING : Mode.ALL;
        }
        Set<String> excluded = new HashSet<>();
        Object saved = prefs.get(prefix + "excluded");
        if (saved instanceof Set<?>) {
            for (Object key : (Set<?>) saved) if (key instanceof String) excluded.add((String) key);
        }
        return new TeamAlerts(mode, excluded, Boolean.TRUE.equals(prefs.get(prefix + "quiet")),
                minute(prefs.get(prefix + "start"), 22 * 60), minute(prefs.get(prefix + "end"), 7 * 60),
                Boolean.TRUE.equals(prefs.get(prefix + "allowBreaking")));
    }

    private static int minute(Object value, int fallback) {
        return value instanceof Integer && (int) value >= 0 && (int) value < 1440 ? (int) value : fallback;
    }

    public boolean quietAt(long now, TimeZone zone) {
        if (!quiet || start == end) return false;
        Calendar clock = Calendar.getInstance(zone);
        clock.setTimeInMillis(now);
        int local = clock.get(Calendar.HOUR_OF_DAY) * 60 + clock.get(Calendar.MINUTE);
        return start < end ? local >= start && local < end : local >= start || local < end;
    }
}
