package com.mckinneyjaiden.bengalsseahawksapp.alerts;

import androidx.annotation.NonNull;
import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import com.mckinneyjaiden.bengalsseahawksapp.model.Team;
import com.mckinneyjaiden.bengalsseahawksapp.model.PushHint;

public final class FeedMessagingService extends FirebaseMessagingService {
    @Override public void onNewToken(@NonNull String token) {
        if (NewsWorker.prefs(this).getBoolean(NewsWorker.PUSH, false)) {
            PushRegistration.sync(getApplicationContext());
        }
    }

    @Override public void onMessageReceived(@NonNull RemoteMessage message) {
        Team team = PushHint.team(message.getFrom(), message.getData());
        if (team == null || !NewsWorker.pushEnabled(NewsWorker.prefs(this), team)) return;

        AlertStatus.received(this, team);
        // Only request a refresh. The RSS client owns URLs and the app decides what to show.
        OneTimeWorkRequest work = new OneTimeWorkRequest.Builder(NewsWorker.class)
                .setInputData(new Data.Builder().putString(NewsWorker.TARGET, team.name()).build())
                .setConstraints(new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build();
        WorkManager.getInstance(this).enqueueUniqueWork("hint-" + team.name(),
                ExistingWorkPolicy.KEEP, work);
    }
}
