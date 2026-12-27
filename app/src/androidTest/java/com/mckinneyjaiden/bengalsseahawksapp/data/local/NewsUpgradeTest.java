package com.mckinneyjaiden.bengalsseahawksapp.data.local;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import androidx.room.Room;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class NewsUpgradeTest {
    @Test public void upgradesBuildEleven() {
        upgrade(5);
    }

    @Test public void upgradesStandardFeed() {
        upgrade(3);
    }

    @Test public void removesOpenedFlagAndPreservesSavedArticles() {
        upgrade(4);
    }

    @Test public void googleAndDirectShareBookmarkAndOnlyOneInsertInEitherOrder() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        for (boolean googleFirst : new boolean[]{true, false}) {
            NewsDatabase db = Room.inMemoryDatabaseBuilder(context, NewsDatabase.class).build();
            try {
                ArticleDao dao = db.articleDao();
                ArticleEntity google = story("https://news.google.com/rss/articles/a", "Game notes - Seattle");
                ArticleEntity direct = story("https://www.seahawks.com/news/game", "Game notes");
                direct.imageUrl = "https://static.clubs.nfl.com/game.jpg";
                ArticleEntity first = googleFirst ? google : direct;
                ArticleEntity second = googleFirst ? direct : google;
                List<ArticleEntity> inserted = dao.mergeFeed(Collections.singletonList(first), 0);
                assertEquals(1, inserted.size());
                assertEquals(!googleFirst, inserted.get(0).silentImport);
                dao.setBookmarked(first.id, true);
                assertTrue(dao.mergeFeed(Collections.singletonList(second), 0).isEmpty());
                assertTrue(dao.mergeFeed(Collections.singletonList(google), 0).isEmpty());
                List<ArticleEntity> rows = dao.publisherRows("SEAHAWKS");
                assertEquals(1, rows.size());
                assertTrue(rows.get(0).bookmarked);
                assertEquals(first.id, rows.get(0).id);
                assertEquals(direct.url, rows.get(0).url);
                assertEquals(google.url, rows.get(0).googleUrl);
                assertEquals(direct.imageUrl, rows.get(0).imageUrl);
                ArticleEntity next = story(direct.url + "-2", "Different report");
                assertTrue(!dao.mergeFeed(Collections.singletonList(next), 0).get(0).silentImport);
                dao.deleteOldUnbookmarked(100);
                assertEquals(first.id, dao.publisherRows("SEAHAWKS").get(0).id);
            } finally {
                db.close();
            }
        }
    }

    @Test public void googleReplayKeepsMergedStoryThroughCleanupAndFindsOnePreviewTarget() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        NewsDatabase db = Room.inMemoryDatabaseBuilder(context, NewsDatabase.class).build();
        try {
            ArticleDao dao = db.articleDao();
            ArticleEntity direct = story("https://www.seahawks.com/news/game", "Game");
            ArticleEntity google = story("https://news.google.com/rss/articles/a", "Game - Seattle");
            dao.mergeFeed(java.util.Arrays.asList(google, direct), 0);
            ArticleEntity replay = new ArticleEntity(google.id, google.url, google.team, google.title,
                    google.source, 1, 100, false);
            replay.publisherHost = google.publisherHost;
            assertTrue(dao.mergeFeed(Collections.singletonList(replay), 99).isEmpty());
            List<ArticleEntity> rows = dao.previewRows("SEAHAWKS", java.util.Arrays.asList(google.url, direct.url));
            assertEquals(1, rows.size());
            assertEquals(google.id, rows.get(0).id);
            assertEquals(direct.url, rows.get(0).url);
            assertEquals(100, rows.get(0).fetchedAt);
            assertEquals(1, rows.get(0).publishedAt);

            // Google and direct both use the batch start, even if the direct feed finishes first.
            ArticleEntity edit = new ArticleEntity(direct.id, direct.url, direct.team, "Edited game",
                    direct.source, 1, replay.fetchedAt, false);
            edit.publisherHost = direct.publisherHost;
            edit.imageUrl = "https://static.clubs.nfl.com/update.jpg";
            assertTrue(dao.mergeFeed(java.util.Arrays.asList(replay, edit), 99).isEmpty());
            ArticleEntity updated = dao.publisherRows("SEAHAWKS").get(0);
            assertEquals(edit.title, updated.title);
            assertEquals(edit.imageUrl, updated.imageUrl);
        } finally {
            db.close();
        }
    }

    private ArticleEntity story(String url, String title) {
        ArticleEntity row = new ArticleEntity("SEAHAWKS|" + url, url, "SEAHAWKS", title,
                "Seattle", 1, 2, false);
        row.publisherHost = "seahawks.com";
        return row;
    }

    private void upgrade(int version) {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String name = "upgrade-" + version + "-" + System.nanoTime() + ".db";
        try {
            try (SQLiteDatabase old = context.openOrCreateDatabase(name, 0, null)) {
                old.execSQL("CREATE TABLE articles (id TEXT NOT NULL PRIMARY KEY, url TEXT NOT NULL, "
                        + "team TEXT NOT NULL, title TEXT NOT NULL, source TEXT NOT NULL, "
                        + "publishedAt INTEGER NOT NULL, fetchedAt INTEGER NOT NULL, "
                        + "bookmarked INTEGER NOT NULL, imageUrl TEXT, publisherHost TEXT)");
                old.execSQL("INSERT INTO articles VALUES ('a','https://nfl.com','BENGALS','A','NFL',"
                        + "1,2,1,'photo','nfl.com'), ('b','https://nfl.com','SEAHAWKS','B','NFL',"
                        + "3,4,0,NULL,NULL)");
                if (version == 4) {
                    old.execSQL("ALTER TABLE articles ADD COLUMN opened INTEGER NOT NULL DEFAULT 0");
                    old.execSQL("UPDATE articles SET opened = 1 WHERE id = 'a'");
                }
                old.setVersion(version);
            }
            NewsDatabase db = Room.databaseBuilder(context, NewsDatabase.class, name)
                    .addMigrations(NewsDatabase.FROM_STANDARD, NewsDatabase.FROM_OPENED,
                            NewsDatabase.DIRECT_FEEDS).build();
            try (Cursor c = db.getOpenHelper().getReadableDatabase().query("SELECT * FROM articles ORDER BY id")) {
                assertEquals(-1, c.getColumnIndex("opened"));
                assertEquals(2, c.getCount());
                assertTrue(c.moveToFirst());
                assertEquals("photo", c.getString(c.getColumnIndexOrThrow("imageUrl")));
                assertEquals("nfl.com", c.getString(c.getColumnIndexOrThrow("publisherHost")));
                assertEquals(1, c.getInt(c.getColumnIndexOrThrow("bookmarked")));
                assertTrue(c.moveToNext());
                assertEquals("SEAHAWKS", c.getString(c.getColumnIndexOrThrow("team")));
                assertEquals(0, c.getInt(c.getColumnIndexOrThrow("bookmarked")));
            } finally {
                db.close();
            }
        } finally {
            context.deleteDatabase(name);
        }
    }
}
