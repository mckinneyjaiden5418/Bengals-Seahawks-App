package com.mckinneyjaiden.bengalsseahawksapp.alerts;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;

import com.mckinneyjaiden.bengalsseahawksapp.MainActivity;
import com.mckinneyjaiden.bengalsseahawksapp.R;
import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;
import com.mckinneyjaiden.bengalsseahawksapp.model.ArticleLinks;
import com.mckinneyjaiden.bengalsseahawksapp.model.Team;

import java.util.List;

public final class NewsAlerts {
    public static final String EXTRA_TEAM = "news.team";

    static final String EXTRA_ARTICLE = "news.article";

    static Intent teamIntent(Context context, Team team) {
        return new Intent(context, MainActivity.class).putExtra(EXTRA_TEAM, team.name())
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
    }

    static Intent destination(Context context, Team team, List<ArticleEntity> rows) {
        if (rows.size() != 1 || !ArticleLinks.safeDestination(rows.get(0).url)) {
            return teamIntent(context, team);
        }
        return new Intent(context, ArticleNotificationActivity.class)
                .putExtra(EXTRA_TEAM, team.name()).putExtra(EXTRA_ARTICLE, rows.get(0).url);
    }

    private NewsAlerts() {}

    static void cancel(Context context, Team team) {
        cancelRoutine(context, team);
        context.getSystemService(NotificationManager.class).cancel(team.ordinal() + 11);
    }

    static void cancelRoutine(Context context, Team team) {
        context.getSystemService(NotificationManager.class).cancel(team.ordinal() + 1);
    }

    static boolean available(Context context, Team team) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        String channel = "news." + team.name();
        String name = team.getDisplayName();
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(new NotificationChannel(channel, name,
                    NotificationManager.IMPORTANCE_DEFAULT));
            if (manager.getNotificationChannel(channel).getImportance() == NotificationManager.IMPORTANCE_NONE) {
                return false;
            }
        }
        if (!manager.areNotificationsEnabled()) return false;
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) return false;
        return true;
    }

    // An empty batch is used only for the explicit Test button.
    static boolean post(Context context, Team team, List<ArticleEntity> rows, boolean breaking) {
        if (!available(context, team)) return false;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        String channel = "news." + team.name();
        String name = team.getDisplayName();
        boolean test = rows.isEmpty();
        int id = team.ordinal() + (test ? 101 : breaking ? 11 : 1);
        Intent target = destination(context, team, rows);
        PendingIntent tap = PendingIntent.getActivity(context, id, target,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        String title = test ? context.getString(R.string.test_title, name)
                : rows.size() == 1 ? context.getString(R.string.story_title, name, rows.get(0).source)
                : context.getString(R.string.digest_title, name, rows.size());
        if (breaking) title = context.getString(R.string.breaking_title, title);
        String text = test ? context.getString(R.string.test_text) : rows.get(0).headline();
        NotificationCompat.Builder alert = new NotificationCompat.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_team_notification).setContentTitle(title).setContentText(text)
                .setColor(breaking ? 0xffbd1426 : team == Team.BENGALS ? 0xfffb4f14 : 0xff002244)
                .setContentIntent(tap).setAutoCancel(true)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text));
        if (rows.size() > 1) {
            NotificationCompat.InboxStyle digest = new NotificationCompat.InboxStyle();
            for (int i = 0; i < Math.min(5, rows.size()); i++) {
                digest.addLine(rows.get(i).headline());
            }
            alert.setStyle(digest);
        }
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) return false;
        try {
            manager.notify(id, alert.build());
            return true;
        } catch (SecurityException revoked) {
            return false;
        }
    }
}
