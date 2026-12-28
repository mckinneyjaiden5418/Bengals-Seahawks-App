package com.mckinneyjaiden.bengalsseahawksapp.alerts;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

import com.mckinneyjaiden.bengalsseahawksapp.model.ArticleLinks;
import com.mckinneyjaiden.bengalsseahawksapp.model.Team;
import com.mckinneyjaiden.bengalsseahawksapp.ui.ArticleReader;

/** Private notification target. The exported launcher never accepts a URL to forward. */
public final class ArticleNotificationActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Intent tap = getIntent();
        Team team = Team.SEAHAWKS.name().equals(tap.getStringExtra(NewsAlerts.EXTRA_TEAM))
                ? Team.SEAHAWKS : Team.BENGALS;
        String link = tap.getStringExtra(NewsAlerts.EXTRA_ARTICLE);
        if (ArticleReader.open(this, link, false) != ArticleLinks.Result.OPENED) {
            startActivity(NewsAlerts.teamIntent(this, team));
        }
        finish();
    }
}
