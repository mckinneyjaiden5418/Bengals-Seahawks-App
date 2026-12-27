package com.mckinneyjaiden.bengalsseahawksapp.alerts;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import android.widget.Toast;

import com.google.firebase.messaging.FirebaseMessaging;
import com.mckinneyjaiden.bengalsseahawksapp.R;
import com.mckinneyjaiden.bengalsseahawksapp.model.Team;
import com.mckinneyjaiden.bengalsseahawksapp.model.PushHint;

final class PushRegistration {
    static final boolean AVAILABLE = true;

    static void sync(Context context) {
        SharedPreferences prefs = NewsWorker.prefs(context);
        FirebaseMessaging client = FirebaseMessaging.getInstance();
        client.setAutoInitEnabled(prefs.getBoolean(NewsWorker.PUSH, false));
        for (Team team : Team.values()) {
            String topic = PushHint.topic(team);
            boolean enabled = NewsWorker.pushEnabled(prefs, team);
            (enabled ? client.subscribeToTopic(topic) : client.unsubscribeFromTopic(topic))
                    .addOnFailureListener(error -> {
                        Log.w("NewsPush", "Could not update " + topic);
                        Toast.makeText(context, R.string.push_failed, Toast.LENGTH_LONG).show();
                    });
        }
    }
}
