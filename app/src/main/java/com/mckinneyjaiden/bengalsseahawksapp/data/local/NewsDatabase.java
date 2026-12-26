package com.mckinneyjaiden.bengalsseahawksapp.data.local;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

@Database(entities = {ArticleEntity.class}, version = 3, exportSchema = false)
public abstract class NewsDatabase extends RoomDatabase {
    private static volatile NewsDatabase instance;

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
                    }).build();
                }
            }
        }
        return instance;
    }
}
