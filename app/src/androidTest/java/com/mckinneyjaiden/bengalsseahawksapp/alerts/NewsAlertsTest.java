package com.mckinneyjaiden.bengalsseahawksapp.alerts;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import androidx.test.platform.app.InstrumentationRegistry;

import com.mckinneyjaiden.bengalsseahawksapp.MainActivity;
import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;
import com.mckinneyjaiden.bengalsseahawksapp.model.Team;
import com.mckinneyjaiden.bengalsseahawksapp.model.TeamAlerts;

import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

public class NewsAlertsTest {
    private final Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();

    private ArticleEntity article(Team team, String url) {
        return new ArticleEntity(url, url, team.name(), "Article", "ESPN", 1, 2, false);
    }

    @Test public void savingBothTeamsPreservesActivationAndIndependentPreferences() {
        String name = "alert-migration-" + System.nanoTime();
        SharedPreferences prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE);
        try {
            prefs.edit().putLong("SEAHAWKS", 42L).putBoolean("only_breaking", true).apply();
            TeamAlerts sea = TeamAlerts.read(prefs.getAll(), Team.SEAHAWKS);
            TeamAlerts cin = new TeamAlerts(TeamAlerts.Mode.ALL, Collections.singleton("TRADE"),
                    true, 1335, 435, true);
            SharedPreferences.Editor edit = prefs.edit();
            NewsWorker.saveTeam(prefs, edit, Team.SEAHAWKS, sea, true, 100L);
            NewsWorker.saveTeam(prefs, edit, Team.BENGALS, cin, true, 100L);
            assertTrue(edit.commit());
            assertEquals(42L, prefs.getLong("SEAHAWKS", 0));
            assertEquals(100L, prefs.getLong("BENGALS", 0));
            TeamAlerts saved = TeamAlerts.read(prefs.getAll(), Team.BENGALS);
            assertEquals(TeamAlerts.Mode.ALL, saved.mode);
            assertEquals(cin.excluded, saved.excluded);
            assertEquals(1335, saved.start);
            assertEquals(435, saved.end);
            assertTrue(saved.quiet && saved.allowBreaking);
            assertEquals(TeamAlerts.Mode.BREAKING, TeamAlerts.read(prefs.getAll(), Team.SEAHAWKS).mode);
            edit = prefs.edit();
            NewsWorker.saveTeam(prefs, edit, Team.BENGALS, cin, false, 200L);
            edit.apply();
            assertFalse(prefs.contains("BENGALS"));
            assertTrue(prefs.contains("SEAHAWKS"));
        } finally {
            context.deleteSharedPreferences(name);
        }
    }

    @Test public void singleTapTargetsPrivateReaderAndPreservesExactLink() throws Exception {
        String link = "https://www.espn.com/nfl/story/_/id/123?x=1&y=2";
        for (Team team : Team.values()) {
            Intent tap = NewsAlerts.destination(context, team, Collections.singletonList(article(team, link)));
            assertEquals(ArticleNotificationActivity.class.getName(), tap.getComponent().getClassName());
            assertFalse(context.getPackageManager().getActivityInfo(tap.getComponent(), 0).exported);
            assertEquals(link, tap.getStringExtra(NewsAlerts.EXTRA_ARTICLE));
            assertEquals(team.name(), tap.getStringExtra(NewsAlerts.EXTRA_TEAM));
        }
    }

    @Test public void digestsTestAlertsAndBrokenLinksTargetTheRightTeam() {
        for (Team team : Team.values()) {
            ArticleEntity valid = article(team, "https://example.org/1");
            for (List<ArticleEntity> rows : Arrays.asList(Collections.<ArticleEntity>emptyList(),
                    Collections.singletonList(article(team, "javascript:bad")),
                    Arrays.asList(valid, article(team, "https://example.org/2")))) {
                Intent tap = NewsAlerts.destination(context, team, rows);
                assertEquals(MainActivity.class.getName(), tap.getComponent().getClassName());
                assertEquals(team.name(), tap.getStringExtra(NewsAlerts.EXTRA_TEAM));
                assertFalse(tap.hasExtra(NewsAlerts.EXTRA_ARTICLE));
            }
        }
    }
}
