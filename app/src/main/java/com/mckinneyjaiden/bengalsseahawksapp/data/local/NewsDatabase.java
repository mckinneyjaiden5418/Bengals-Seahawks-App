package com.mckinneyjaiden.bengalsseahawksapp.data.local;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

@Database(entities = {ArticleEntity.class, FeedBaseline.class}, version = 6, exportSchema = false)
public abstract class NewsDatabase extends RoomDatabase {
    private static volatile NewsDatabase instance;

    // Both build-10 APKs exist. Schema 3 already matches the desired table.
    static final Migration FROM_STANDARD = new Migration(3, 5) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            // Only the schema version changes.
        }
    };

    // Older Android SQLite versions cannot drop one column in place.
    static final Migration FROM_OPENED = new Migration(4, 5) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("CREATE TABLE articles_v5 (id TEXT NOT NULL PRIMARY KEY, url TEXT NOT NULL, "
                    + "team TEXT NOT NULL, title TEXT NOT NULL, source TEXT NOT NULL, "
                    + "publishedAt INTEGER NOT NULL, fetchedAt INTEGER NOT NULL, "
                    + "bookmarked INTEGER NOT NULL, imageUrl TEXT, publisherHost TEXT)");
            db.execSQL("INSERT INTO articles_v5 (id, url, team, title, source, publishedAt, fetchedAt, "
                    + "bookmarked, imageUrl, publisherHost) SELECT id, url, team, title, source, "
                    + "publishedAt, fetchedAt, bookmarked, imageUrl, publisherHost FROM articles");
            db.execSQL("DROP TABLE articles");
            db.execSQL("ALTER TABLE articles_v5 RENAME TO articles");
        }
    };

    static final Migration DIRECT_FEEDS = new Migration(5, 6) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE articles ADD COLUMN googleUrl TEXT");
            db.execSQL("CREATE TABLE feed_baselines (source TEXT NOT NULL PRIMARY KEY)");
        }
    };

    public abstract ArticleDao articleDao();

    public static NewsDatabase getInstance(Context context) {
        if (instance == null) {
            synchronized (NewsDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(
                            context.getApplicationContext(),
                            NewsDatabase.class,
                            "news.db"
                    ).addMigrations(new Migration(1, 2) {
                        @Override
                        public void migrate(@NonNull SupportSQLiteDatabase db) {
                            db.execSQL("ALTER TABLE articles ADD COLUMN imageUrl TEXT");
                        }
                    }, new Migration(2, 3) {
                        @Override
                        public void migrate(@NonNull SupportSQLiteDatabase db) {
                            db.execSQL("ALTER TABLE articles ADD COLUMN publisherHost TEXT");
                        }
                    }, FROM_STANDARD, FROM_OPENED, DIRECT_FEEDS).build();
                }
            }
        }
        return instance;
    }
}
