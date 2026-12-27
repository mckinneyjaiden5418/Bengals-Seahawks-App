package com.mckinneyjaiden.bengalsseahawksapp.data.local;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.room.Room;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;

public class ReadStateTest {
    @Test public void upgradeAndRefreshKeepBookmarksAndOpenedArticles() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String name = "read-state-" + System.nanoTime() + ".db";
        try {
            try (SQLiteDatabase old = context.openOrCreateDatabase(name, 0, null)) {
                old.execSQL("CREATE TABLE articles (id TEXT NOT NULL PRIMARY KEY, url TEXT NOT NULL, "
                        + "team TEXT NOT NULL, title TEXT NOT NULL, source TEXT NOT NULL, "
                        + "publishedAt INTEGER NOT NULL, fetchedAt INTEGER NOT NULL, "
                        + "bookmarked INTEGER NOT NULL, imageUrl TEXT, publisherHost TEXT)");
                old.execSQL("INSERT INTO articles VALUES ('a','https://nfl.com','BENGALS','Report','NFL',"
                        + "1,2,1,NULL,'nfl.com')");
                old.setVersion(3);
            }
            NewsDatabase db = Room.databaseBuilder(context, NewsDatabase.class, name)
                    .addMigrations(NewsDatabase.READ_STATE).build();
            try {
                check(db, 0);
                db.articleDao().markOpened("a");
                db.articleDao().updateRemoteFields("a", "Updated", "NFL", 1, 3, null, "nfl.com");
                check(db, 1);
            } finally {
                db.close();
            }
        } finally {
            context.deleteDatabase(name);
        }
    }

    private void check(NewsDatabase db, int opened) {
        try (Cursor c = db.getOpenHelper().getReadableDatabase()
                .query("SELECT bookmarked, opened FROM articles WHERE id='a'")) {
            assertTrue(c.moveToFirst());
            assertEquals(1, c.getInt(0));
            assertEquals(opened, c.getInt(1));
        }
    }
}
