package com.mckinneyjaiden.bengalsseahawksapp.alerts;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

import com.mckinneyjaiden.bengalsseahawksapp.model.ArticleLinks;
import com.mckinneyjaiden.bengalsseahawksapp.model.Team;

/** Private notification target. The exported launcher never accepts a URL to forward. */
public final class ArticleNotificationActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Intent tap = getIntent();
        Team team = Team.SEAHAWKS.name().equals(tap.getStringExtra(NewsAlerts.EXTRA_TEAM))
                ? Team.SEAHAWKS : Team.BENGALS;
        String link = tap.getStringExtra(NewsAlerts.EXTRA_ARTICLE);
        try {
            if (ArticleLinks.safeDestination(link)) {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(link).normalizeScheme()));
            } else {
                startActivity(NewsAlerts.teamIntent(this, team));
            }
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            startActivity(NewsAlerts.teamIntent(this, team));
        } finally {
            finish();
        }
    }
}
