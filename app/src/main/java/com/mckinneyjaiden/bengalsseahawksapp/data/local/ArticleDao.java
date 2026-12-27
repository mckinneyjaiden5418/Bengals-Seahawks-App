package com.mckinneyjaiden.bengalsseahawksapp.data.local;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Transaction;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Dao
public interface ArticleDao {
    @Query("SELECT * FROM articles WHERE team = :team ORDER BY publishedAt DESC, fetchedAt DESC")
    LiveData<List<ArticleEntity>> observeTeam(String team);

    @Query("SELECT * FROM articles WHERE team = :team AND (url IN (:links) OR googleUrl IN (:links))")
    List<ArticleEntity> previewRows(String team, List<String> links);

    @Query("SELECT * FROM articles WHERE bookmarked = 1 ORDER BY publishedAt DESC, fetchedAt DESC")
    LiveData<List<ArticleEntity>> observeBookmarks();

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insertIfNew(ArticleEntity article);

    @Query("SELECT * FROM articles WHERE team = :team AND publisherHost IN ('espn.com','seahawks.com')")
    List<ArticleEntity> publisherRows(String team);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long seed(FeedBaseline feed);

    @Query("UPDATE articles SET googleUrl = :url, imageUrl = COALESCE(imageUrl, :photo), "
            + "publishedAt = CASE WHEN publishedAt = fetchedAt THEN MAX(fetchedAt, :seen) ELSE publishedAt END, "
            + "fetchedAt = MAX(fetchedAt, :seen) WHERE id = :id")
    void rememberGoogle(String id, String url, String photo, long seen);

    @Query("UPDATE articles SET url = :url, googleUrl = :googleUrl, imageUrl = COALESCE(:imageUrl, "
            + "CASE WHEN :googleUrl IS NOT NULL OR (title = :title AND source = :source) THEN imageUrl END), "
            + "title = :title, source = :source, publisherHost = :publisherHost, publishedAt = :publishedAt, "
            + "fetchedAt = :fetchedAt WHERE id = :id AND (fetchedAt <= :fetchedAt OR url != :url)")
    void updateRemoteFields(String id, String url, String googleUrl, String title, String source,
                            long publishedAt, long fetchedAt, String imageUrl, String publisherHost);

    /** Only the transaction that inserts a story can announce it. */
    @Transaction
    default List<ArticleEntity> mergeFeed(List<ArticleEntity> rows, long cutoff) {
        List<ArticleEntity> inserted = new ArrayList<>();
        if (rows.isEmpty()) return inserted;
        List<ArticleEntity> cached = publisherRows(rows.get(0).team);
        Set<String> silent = new HashSet<>();
        Set<String> checked = new HashSet<>();
        for (ArticleEntity row : rows) {
            boolean direct = ArticleMatch.direct(row);
            String key = row.team + "|" + row.publisherHost;
            if (direct && checked.add(key) && seed(new FeedBaseline(key)) != -1L) silent.add(key);

            ArticleEntity old = ArticleMatch.supported(row) ? ArticleMatch.find(cached, row) : null;
            if (old != null && !direct && ArticleMatch.direct(old)) {
                rememberGoogle(old.id, row.url, row.imageUrl, row.fetchedAt);
                old.googleUrl = row.url;
                continue;
            }
            if (old == null && insertIfNew(row) != -1L) {
                if (ArticleMatch.supported(row)) cached.add(row);
                row.silentImport = direct && silent.contains(key);
                inserted.add(row);
                continue;
            }

            String id = old == null ? row.id : old.id;
            if (old != null) {
                if (direct) row.googleUrl = ArticleMatch.direct(old) ? old.googleUrl : old.url;
                cached.remove(old);
                ArticleEntity current = new ArticleEntity(id, row.url, row.team, row.title,
                        row.source, row.publishedAt, row.fetchedAt, old.bookmarked);
                current.publisherHost = row.publisherHost;
                current.googleUrl = row.googleUrl;
                cached.add(current);
            }
            updateRemoteFields(id, row.url, row.googleUrl, row.title, row.source, row.publishedAt,
                    row.fetchedAt, row.imageUrl, row.publisherHost);
        }
        deleteOldUnbookmarked(cutoff);
        return inserted;
    }

    // Only the refresh that observed a missing RSS photo may replace a cached preview.
    @Query("UPDATE articles SET imageUrl = :image WHERE id = :id AND title = :title "
            + "AND source = :source AND fetchedAt = :fetchedAt AND imageUrl IS NOT :image")
    void savePreview(String id, String title, String source, long fetchedAt, String image);

    @Query("UPDATE articles SET bookmarked = :bookmarked WHERE id = :id")
    void setBookmarked(String id, boolean bookmarked);

    @Query("DELETE FROM articles WHERE bookmarked = 0 AND fetchedAt < :cutoff")
    void deleteOldUnbookmarked(long cutoff);
}
