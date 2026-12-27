package com.mckinneyjaiden.bengalsseahawksapp.alerts;

import android.content.Context;
import android.content.SharedPreferences;

import com.mckinneyjaiden.bengalsseahawksapp.R;
import com.mckinneyjaiden.bengalsseahawksapp.model.Team;

import java.text.DateFormat;
import java.util.Date;

/** Local snapshots only. Never persist message content, tokens or exception details. */
final class AlertStatus {
    private AlertStatus() {}

    private static SharedPreferences status(Context context, Team team) {
        return context.getSharedPreferences("status_" + team.name(), Context.MODE_PRIVATE);
    }

    static void received(Context context, Team team) {
        status(context, team).edit().putLong("signal", System.currentTimeMillis()).apply();
    }

    static void failed(Context context, Team team) {
        status(context, team).edit().putLong("failure", System.currentTimeMillis()).apply();
    }

    static void checked(Context context, Team team, int inserted, int posted, boolean eligible) {
        status(context, team).edit().putLong("success", System.currentTimeMillis())
                .putInt("new", inserted).putInt("posted", posted)
                .putBoolean("eligible", eligible).remove("failure").apply();
    }

    private static String time(Context context, long millis) {
        return millis == 0 ? context.getString(R.string.no_activity)
                : DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(millis));
    }

    static String summary(Context context) {
        SharedPreferences settings = NewsWorker.prefs(context);
        StringBuilder result = new StringBuilder(context.getString(R.string.recent_activity));
        for (Team team : Team.values()) {
            SharedPreferences s = status(context, team);
            boolean enabled = settings.contains(team.name()) && settings.getInt(NewsWorker.MINUTES, 0) > 0;
            int channel = !enabled ? R.string.status_off
                    : NewsAlerts.available(context, team) ? R.string.status_on : R.string.status_blocked;
            result.append("\n\n").append(team.getDisplayName()).append(" · ").append(context.getString(channel));
            if (PushRegistration.AVAILABLE) {
                String push = NewsWorker.pushEnabled(settings, team)
                        ? time(context, s.getLong("signal", 0)) : context.getString(R.string.status_off);
                result.append("\n").append(context.getString(R.string.last_signal, push));
            }
            long success = s.getLong("success", 0);
            result.append("\n").append(context.getString(R.string.last_check, time(context, success)));
            if (success != 0) {
                int posted = s.getInt("posted", 0);
                result.append("\n").append(context.getString(R.string.check_counts, s.getInt("new", 0), posted));
                if (posted == 0 && s.getBoolean("eligible", false)) {
                    result.append("\n").append(context.getString(R.string.post_failed));
                }
            }
            long failure = s.getLong("failure", 0);
            if (failure != 0) result.append("\n").append(context.getString(R.string.check_failed, time(context, failure)));
        }
        return result.toString();
    }
}
