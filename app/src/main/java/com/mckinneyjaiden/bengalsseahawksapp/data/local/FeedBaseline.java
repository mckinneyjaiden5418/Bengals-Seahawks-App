package com.mckinneyjaiden.bengalsseahawksapp.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "feed_baselines")
public class FeedBaseline {
    @PrimaryKey @NonNull public final String source;

    public FeedBaseline(@NonNull String source) {
        this.source = source;
    }
}
