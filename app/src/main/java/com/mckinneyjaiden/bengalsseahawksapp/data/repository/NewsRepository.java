package com.mckinneyjaiden.bengalsseahawksapp.data.repository;

import androidx.lifecycle.LiveData;

import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleDao;
import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;
import com.mckinneyjaiden.bengalsseahawksapp.data.remote.FeedClient;
import com.mckinneyjaiden.bengalsseahawksapp.model.Team;
import com.mckinneyjaiden.bengalsseahawksapp.data.remote.PublisherPhotos;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class NewsRepository {
    private static final long CACHE_RETENTION_MS = 14L * 24 * 60 * 60 * 1000;

    public interface RefreshCallback {
        void onComplete(String errorMessage);
    }

    private static final ExecutorService previews = Executors.newSingleThreadExecutor();
    private static final PublisherPhotos photos = new PublisherPhotos();

    private final ArticleDao articleDao;
    private final FeedClient feedClient;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public NewsRepository(ArticleDao articleDao, FeedClient feedClient) {
        this.articleDao = articleDao;
        this.feedClient = feedClient;
    }

    public LiveData<List<ArticleEntity>> observeTeam(Team team) {
        return articleDao.observeTeam(team.name());
    }

    public LiveData<List<ArticleEntity>> observeBookmarks() {
        return articleDao.observeBookmarks();
    }

    /** Called on a worker thread. Background checks only download RSS. */
    public static List<ArticleEntity> refreshHeadlines(ArticleDao dao, Team team) throws Exception {
        List<ArticleEntity> rows = new FeedClient().fetch(team);
        return dao.mergeFeed(rows, System.currentTimeMillis() - CACHE_RETENTION_MS);
    }

    public void refresh(Team team, RefreshCallback callback) {
        executor.execute(() -> {
            String error = null;
            try {
                long fetchedAt = System.currentTimeMillis();
                List<ArticleEntity> rows = feedClient.fetch(team);
                articleDao.mergeFeed(rows, fetchedAt - CACHE_RETENTION_MS);
                previews.execute(() -> photos.find(team, rows, (row, image) ->
                        articleDao.savePreview(row.id, row.title, row.source, row.fetchedAt, image)));
            } catch (Exception exception) {
                error = exception.getMessage() == null
                        ? "Unable to refresh the feed." : exception.getMessage();
            }
            callback.onComplete(error);
        });
    }

    public void markOpened(String id) {
        executor.execute(() -> articleDao.markOpened(id));
    }

    public void setBookmarked(ArticleEntity article, boolean bookmarked) {
        executor.execute(() -> articleDao.setBookmarked(article.id, bookmarked));
    }
}
