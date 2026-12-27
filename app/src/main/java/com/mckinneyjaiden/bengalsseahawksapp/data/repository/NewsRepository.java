package com.mckinneyjaiden.bengalsseahawksapp.data.repository;

import androidx.lifecycle.LiveData;

import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleDao;
import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;
import com.mckinneyjaiden.bengalsseahawksapp.data.local.FeedBaseline;
import com.mckinneyjaiden.bengalsseahawksapp.data.remote.FeedBatch;
import com.mckinneyjaiden.bengalsseahawksapp.data.remote.FeedClient;
import com.mckinneyjaiden.bengalsseahawksapp.data.remote.PublisherPhotos;
import com.mckinneyjaiden.bengalsseahawksapp.model.Team;

import java.io.IOException;
import java.util.ArrayList;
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
    private static final ExecutorService executor = Executors.newFixedThreadPool(2);
    private static final ExecutorService bookmarks = Executors.newSingleThreadExecutor();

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

    private static List<ArticleEntity> store(ArticleDao dao, Team team, FeedBatch batch) throws IOException {
        if (batch.emptyLeague) dao.seed(new FeedBaseline(team.name() + "|espn.com"));
        if (batch.rows.isEmpty()) throw new IOException("No current headlines available.");
        return dao.mergeFeed(batch.rows, System.currentTimeMillis() - CACHE_RETENTION_MS);
    }

    /** Called on a worker thread. Background checks only download RSS. */
    public static List<ArticleEntity> refreshHeadlines(ArticleDao dao, Team team) throws Exception {
        return store(dao, team, new FeedClient().fetch(team));
    }

    public void refresh(Team team, RefreshCallback callback) {
        executor.execute(() -> {
            String error = null;
            try {
                FeedBatch batch = feedClient.fetch(team);
                if (batch.partial) error = "Some sources unavailable. Showing available stories.";
                store(articleDao, team, batch);
                List<String> links = new ArrayList<>();
                for (ArticleEntity row : batch.rows) links.add(row.url);
                previews.execute(() -> photos.find(team, articleDao.previewRows(team.name(), links),
                        (row, image) ->
                        articleDao.savePreview(row.id, row.title, row.source, row.fetchedAt, image)));
            } catch (Exception exception) {
                error = exception.getMessage() == null
                        ? "Unable to refresh the feed." : exception.getMessage();
            }
            callback.onComplete(error);
        });
    }

    public void setBookmarked(ArticleEntity article, boolean bookmarked) {
        bookmarks.execute(() -> articleDao.setBookmarked(article.id, bookmarked));
    }
}
