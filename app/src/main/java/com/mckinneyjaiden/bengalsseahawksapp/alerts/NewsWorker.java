package com.mckinneyjaiden.bengalsseahawksapp.alerts;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleDao;
import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;
import com.mckinneyjaiden.bengalsseahawksapp.data.local.NewsDatabase;
import com.mckinneyjaiden.bengalsseahawksapp.data.repository.NewsRepository;
import com.mckinneyjaiden.bengalsseahawksapp.model.AlertPolicy;
import com.mckinneyjaiden.bengalsseahawksapp.model.Sources;
import com.mckinneyjaiden.bengalsseahawksapp.model.Team;
import com.mckinneyjaiden.bengalsseahawksapp.model.StoryHistory;
import com.mckinneyjaiden.bengalsseahawksapp.model.TeamAlerts;

import java.util.Collections;
import java.util.List;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;

public final class NewsWorker extends Worker {
    private static final String WORK = "team-news";
    static final String PUSH = "push";
    static final String TARGET = "refresh_team";
    static final String MINUTES = "interval";

    public NewsWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("alerts", Context.MODE_PRIVATE);
    }

    static synchronized void configure(Context context, int minutes, TeamAlerts bengals,
                                       TeamAlerts seahawks, boolean push) {
        SharedPreferences settings = prefs(context);
        boolean wasPush = settings.getBoolean(PUSH, false);
        boolean usePush = push && minutes > 0 && (bengals.mode != TeamAlerts.Mode.OFF
                || seahawks.mode != TeamAlerts.Mode.OFF);
        SharedPreferences.Editor edit = settings.edit().putInt(MINUTES, minutes).putBoolean(PUSH, usePush);
        for (Team team : Team.values()) {
            TeamAlerts options = team == Team.BENGALS ? bengals : seahawks;
            boolean enabled = minutes > 0 && options.mode != TeamAlerts.Mode.OFF;
            saveTeam(settings, edit, team, options, enabled, System.currentTimeMillis());
            if (!enabled) NewsAlerts.cancel(context, team);
            else if (options.mode == TeamAlerts.Mode.BREAKING) NewsAlerts.cancelRoutine(context, team);
        }
        edit.apply();
        if (wasPush || usePush) PushRegistration.sync(context.getApplicationContext());
        WorkManager manager = WorkManager.getInstance(context);
        if (minutes == 0) {
            manager.cancelUniqueWork(WORK);
            return;
        }
        PeriodicWorkRequest request = new PeriodicWorkRequest.Builder(NewsWorker.class, minutes, TimeUnit.MINUTES)
                .setConstraints(new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build();
        manager.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, request);
    }

    static void saveTeam(SharedPreferences settings, SharedPreferences.Editor edit, Team team,
                         TeamAlerts options, boolean enabled, long now) {
        String prefix = team.name() + ".";
        edit.putString(prefix + "mode", options.mode.name())
                .putStringSet(prefix + "excluded", options.excluded)
                .putBoolean(prefix + "quiet", options.quiet)
                .putInt(prefix + "start", options.start).putInt(prefix + "end", options.end)
                .putBoolean(prefix + "allowBreaking", options.allowBreaking);
        if (!enabled) edit.remove(team.name());
        else if (!settings.contains(team.name())) edit.putLong(team.name(), now);
    }

    static boolean pushEnabled(SharedPreferences settings, Team team) {
        return PushRegistration.AVAILABLE && settings.getBoolean(PUSH, false)
                && settings.getInt(MINUTES, 0) > 0 && settings.contains(team.name());
    }

    @NonNull @Override
    public Result doWork() {
        Context context = getApplicationContext();
        SharedPreferences settings = prefs(context);
        String target = getInputData().getString(TARGET);
        ArticleDao dao = NewsDatabase.getInstance(context).articleDao();
        boolean failed = false;
        for (Team team : Team.values()) {
            if (isStopped() || settings.getInt(MINUTES, 0) == 0) return Result.success();
            if (target != null && (!team.name().equals(target) || !pushEnabled(settings, team))) continue;
            List<ArticleEntity> inserted;
            try {
                inserted = NewsRepository.refreshHeadlines(dao, team);
            } catch (Exception unavailable) {
                AlertStatus.failed(context, team);
                failed = true;
                continue;
            }
            synchronized (NewsWorker.class) {
                if (isStopped() || settings.getInt(MINUTES, 0) == 0) return Result.success();
                // Room has already claimed these rows. Even if push was switched off
                // mid-fetch, finish using the current team opt-in and source settings.
                SharedPreferences sources = context.getSharedPreferences("sources", Context.MODE_PRIVATE);
                long now = System.currentTimeMillis();
                List<ArticleEntity> eligible = AlertPolicy.select(inserted, team,
                        settings.getLong(team.name(), 0), now,
                        sources.getBoolean("only_" + team, false),
                        sources.getStringSet("domains_" + team, Sources.defaults(team)));
                TeamAlerts options = TeamAlerts.read(settings.getAll(), team);
                AlertPolicy.Batches batches = new AlertPolicy.Batches(eligible, options);
                String key = "story_history_" + team.name();
                StoryHistory history = new StoryHistory(settings.getStringSet(key, Collections.emptySet()), now);
                history.filter(batches);
                history.applyQuietHours(batches, options, TimeZone.getDefault());
                int posted = 0;
                if (!batches.breaking.isEmpty() && NewsAlerts.post(context, team, batches.breaking, true)) {
                    posted++;
                    history.delivered(batches.breaking, true);
                }
                if (!batches.routine.isEmpty() && NewsAlerts.post(context, team, batches.routine, false)) {
                    posted++;
                    history.delivered(batches.routine, false);
                }
                AlertStatus.checked(context, team, inserted.size(), posted,
                        !batches.breaking.isEmpty() || !batches.routine.isEmpty());
                settings.edit().putStringSet(key, history.snapshot()).apply();
            }
        }
        return failed && getRunAttemptCount() == 0 ? Result.retry() : Result.success();
    }
}
