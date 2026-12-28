package com.mckinneyjaiden.bengalsseahawksapp.data.local;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.room.Dao;
import androidx.room.Database;
import androidx.room.Entity;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.PrimaryKey;
import androidx.room.Query;
import androidx.room.Room;
import androidx.room.RoomDatabase;

/** Separate disposable cache so game-day failures never block the news database. */
@Database(entities = GameDatabase.Snapshot.class, version = 1, exportSchema = false)
public abstract class GameDatabase extends RoomDatabase {
    @Entity
    public static class Snapshot {
        @NonNull @PrimaryKey public String team = "";
        @NonNull public String body = "";
    }

    @Dao
    public interface Cache {
        @Query("SELECT * FROM Snapshot WHERE team = :team")
        Snapshot load(String team);

        @Insert(onConflict = OnConflictStrategy.REPLACE)
        void save(Snapshot row);
    }

    public abstract Cache cache();

    private static GameDatabase instance;

    public static synchronized Cache open(Context context) {
        if (instance == null) {
            instance = Room.databaseBuilder(context.getApplicationContext(),
                    GameDatabase.class, "game-day.db").build();
        }
        return instance.cache();
    }
}
