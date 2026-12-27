package com.mckinneyjaiden.bengalsseahawksapp.ui;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.MediatorLiveData;

import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;
import com.mckinneyjaiden.bengalsseahawksapp.data.local.NewsDatabase;
import com.mckinneyjaiden.bengalsseahawksapp.data.remote.FeedClient;
import com.mckinneyjaiden.bengalsseahawksapp.data.repository.NewsRepository;
import com.mckinneyjaiden.bengalsseahawksapp.model.Team;

import java.util.List;

public class NewsViewModel extends AndroidViewModel {
    public enum Filter { BENGALS, SEAHAWKS, SAVED }

    private final NewsRepository repository;
    private final MutableLiveData<Filter> filter = new MutableLiveData<>(Filter.BENGALS);
    private final MutableLiveData<Boolean> refreshing = new MutableLiveData<>(false);
    private final MutableLiveData<String> message = new MutableLiveData<>();
    private final MediatorLiveData<List<ArticleEntity>> articles = new MediatorLiveData<>();
    private LiveData<List<ArticleEntity>> source;
    private final FeedRefresh requests = new FeedRefresh();
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean initialRefreshStarted;

    public NewsViewModel(@NonNull Application application) {
        super(application);
        repository = new NewsRepository(
                NewsDatabase.getInstance(application).articleDao(), new FeedClient());
        observeFilter(Filter.BENGALS);
    }

    private void observeFilter(Filter selected) {
        if (source != null) {
            articles.removeSource(source);
        }
        // Clear the replayed value too, so rotation cannot restore the previous feed.
        articles.setValue(null);
        source = selected == Filter.SAVED
                ? repository.observeBookmarks() : repository.observeTeam(toTeam(selected));
        articles.addSource(source, articles::setValue);
    }

    public LiveData<List<ArticleEntity>> getArticles() {
        return articles;
    }

    public LiveData<Filter> getFilter() {
        return filter;
    }

    public LiveData<Boolean> getRefreshing() {
        return refreshing;
    }

    public LiveData<String> getMessage() {
        return message;
    }

    public void selectFilter(Filter selected) {
        if (selected == filter.getValue()) {
            return;
        }
        clearMessage();
        filter.setValue(selected);
        observeFilter(selected);
        if (selected == Filter.SAVED) {
            refreshing.setValue(false);
        } else {
            refresh();
        }
    }

    public void refreshOnce() {
        if (!initialRefreshStarted) {
            initialRefreshStarted = true;
            refresh();
        }
    }

    public void refresh() {
        Filter selected = filter.getValue();
        if (selected == Filter.SAVED) {
            message.setValue("Saved stories are available offline.");
            return;
        }
        Team team = toTeam(selected);
        refreshing.setValue(true);
        if (!requests.begin(team)) {
            return;
        }
        repository.refresh(team, error -> main.post(() -> {
            Filter current = filter.getValue();
            if (requests.finish(team, current == Filter.SAVED ? null : toTeam(current))) {
                refreshing.setValue(false);
                message.setValue(error == null ? "Feed updated." : error);
            }
        }));
    }

    public void markOpened(ArticleEntity article) {
        if (!article.opened) repository.markOpened(article.id);
    }

    public void toggleBookmark(ArticleEntity article) {
        repository.setBookmarked(article, !article.bookmarked);
    }

    public void clearMessage() {
        message.setValue(null);
    }

    private Team toTeam(Filter selected) {
        return selected == Filter.SEAHAWKS ? Team.SEAHAWKS : Team.BENGALS;
    }
}
