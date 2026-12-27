package com.mckinneyjaiden.bengalsseahawksapp.data.remote;

import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

public final class FeedBatch {
    public final List<ArticleEntity> rows = new ArrayList<>();
    public boolean partial;
    public boolean emptyLeague;

    static FeedBatch collect(ExecutorService pool, List<Callable<List<ArticleEntity>>> jobs)
            throws InterruptedException, IOException {
        FeedBatch batch = new FeedBatch();
        // Google first, regardless of completion order. Preserve its normal alert eligibility.
        for (Future<List<ArticleEntity>> result : pool.invokeAll(jobs, 10, TimeUnit.SECONDS)) {
            if (result.isCancelled()) {
                batch.partial = true;
                continue;
            }
            try {
                List<ArticleEntity> rows = result.get();
                // Only a validated league feed can succeed with no team matches.
                if (rows.isEmpty()) batch.emptyLeague = true;
                batch.rows.addAll(rows);
            } catch (ExecutionException unavailable) {
                batch.partial = true;
            }
        }
        if (batch.rows.isEmpty() && !batch.emptyLeague) throw new IOException("No current headlines available.");
        return batch;
    }
}
