package com.mckinneyjaiden.bengalsseahawksapp.updates;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.mckinneyjaiden.bengalsseahawksapp.MainActivity;
import com.mckinneyjaiden.bengalsseahawksapp.R;

import java.util.concurrent.TimeUnit;

public final class UpdateWorker extends Worker {
    public static final String ACTION = "com.mckinneyjaiden.bengalsseahawksapp.UPDATES";
    private static final String CHANNEL = "app-updates";
    private static final int ID = 900;

    public UpdateWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    public static void schedule(Context context) {
        PeriodicWorkRequest request = new PeriodicWorkRequest.Builder(UpdateWorker.class, 24, TimeUnit.HOURS)
                .setConstraints(new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build();
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(CHANNEL, ExistingPeriodicWorkPolicy.KEEP, request);
    }

    @NonNull @Override
    public Result doWork() {
        Context context = getApplicationContext();
        UpdateClient.cleanCache(context);
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (!manager.areNotificationsEnabled()) return Result.success();
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(new NotificationChannel(CHANNEL,
                    context.getString(R.string.update_channel), NotificationManager.IMPORTANCE_DEFAULT));
            if (manager.getNotificationChannel(CHANNEL).getImportance() == NotificationManager.IMPORTANCE_NONE) {
                return Result.success();
            }
        }
        Release release;
        try {
            release = UpdateClient.latest();
        } catch (Exception unavailable) {
            return getRunAttemptCount() == 0 ? Result.retry() : Result.success();
        }
        if (release == null) {
            manager.cancel(ID);
            return Result.success();
        }
        SharedPreferences prefs = context.getSharedPreferences(CHANNEL, Context.MODE_PRIVATE);
        if (prefs.getInt("notified", 0) >= release.code) return Result.success();
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) return Result.success();
        Intent intent = new Intent(context, MainActivity.class).setAction(ACTION);
        PendingIntent tap = PendingIntent.getActivity(context, ID, intent, PendingIntent.FLAG_IMMUTABLE);
        manager.notify(ID, new NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle(context.getString(R.string.update_found, release.code))
                .setContentText(context.getString(R.string.update_prompt))
                .setAutoCancel(true).setContentIntent(tap).build());
        prefs.edit().putInt("notified", release.code).apply();
        return Result.success();
    }
}
