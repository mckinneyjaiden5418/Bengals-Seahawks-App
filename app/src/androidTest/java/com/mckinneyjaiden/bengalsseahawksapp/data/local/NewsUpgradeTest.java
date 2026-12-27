package com.mckinneyjaiden.bengalsseahawksapp.data.local;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import androidx.room.Room;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class NewsUpgradeTest {
    @Test public void upgradesStandardFeed() {
        upgrade(3);
    }

    @Test public void removesOpenedFlagAndPreservesSavedArticles() {
        upgrade(4);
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
                    .addMigrations(NewsDatabase.FROM_STANDARD, NewsDatabase.FROM_OPENED).build();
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
