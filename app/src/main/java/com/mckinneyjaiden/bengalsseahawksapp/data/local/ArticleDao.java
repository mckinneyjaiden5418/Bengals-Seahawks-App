package com.mckinneyjaiden.bengalsseahawksapp.data.local;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Transaction;
import java.util.ArrayList;

import java.util.List;

@Dao
public interface ArticleDao {
    @Query("SELECT * FROM articles WHERE team = :team ORDER BY publishedAt DESC, fetchedAt DESC")
    LiveData<List<ArticleEntity>> observeTeam(String team);

    @Query("SELECT * FROM articles WHERE bookmarked = 1 ORDER BY publishedAt DESC, fetchedAt DESC")
    LiveData<List<ArticleEntity>> observeBookmarks();

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insertIfNew(ArticleEntity article);

    @Query("UPDATE articles SET imageUrl = COALESCE(:imageUrl, "
            + "CASE WHEN title = :title AND source = :source THEN imageUrl END), "
            + "title = :title, source = :source, publisherHost = :publisherHost, publishedAt = :publishedAt, "
            + "fetchedAt = :fetchedAt WHERE id = :id AND fetchedAt <= :fetchedAt")
    void updateRemoteFields(String id, String title, String source, long publishedAt, long fetchedAt,
                            String imageUrl, String publisherHost);

    /** Only the transaction that inserts a story can announce it. */
    @Transaction
    default List<ArticleEntity> mergeFeed(List<ArticleEntity> rows, long cutoff) {
        List<ArticleEntity> inserted = new ArrayList<>();
        for (ArticleEntity row : rows) {
            if (insertIfNew(row) != -1L) {
                inserted.add(row);
            } else {
                updateRemoteFields(row.id, row.title, row.source, row.publishedAt,
                        row.fetchedAt, row.imageUrl, row.publisherHost);
            }
        }
        deleteOldUnbookmarked(cutoff);
        return inserted;
    }

    // Only the refresh that observed a missing RSS photo may replace a cached preview.
    @Query("UPDATE articles SET imageUrl = :image WHERE id = :id AND title = :title "
            + "AND source = :source AND fetchedAt = :fetchedAt AND imageUrl IS NOT :image")
    void savePreview(String id, String title, String source, long fetchedAt, String image);

    @Query("UPDATE articles SET opened = 1 WHERE id = :id AND opened = 0")
    void markOpened(String id);

    @Query("UPDATE articles SET bookmarked = :bookmarked WHERE id = :id")
    void setBookmarked(String id, boolean bookmarked);

    @Query("DELETE FROM articles WHERE bookmarked = 0 AND fetchedAt < :cutoff")
    void deleteOldUnbookmarked(long cutoff);
}
