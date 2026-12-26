package com.mckinneyjaiden.bengalsseahawksapp.ui;

import static com.mckinneyjaiden.bengalsseahawksapp.model.Team.BENGALS;
import static com.mckinneyjaiden.bengalsseahawksapp.model.Team.SEAHAWKS;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FeedRefreshTest {
    private final FeedRefresh refresh = new FeedRefresh();

    @Test public void switchingTeamsQueuesBothAndOnlyVisibleCompletionUpdatesStatus() {
        assertTrue(refresh.begin(BENGALS));
        assertTrue(refresh.begin(SEAHAWKS));
        assertFalse(refresh.finish(BENGALS, SEAHAWKS));
        assertFalse(refresh.begin(SEAHAWKS));
        assertTrue(refresh.finish(SEAHAWKS, SEAHAWKS));
        assertTrue(refresh.begin(BENGALS));
    }

    @Test public void switchingBackReusesPendingWorkAndAllowsRetry() {
        refresh.begin(BENGALS);
        refresh.begin(SEAHAWKS);
        assertFalse(refresh.begin(BENGALS));
        assertTrue(refresh.finish(BENGALS, BENGALS));
        assertTrue(refresh.begin(BENGALS));
        assertFalse(refresh.finish(SEAHAWKS, BENGALS));
    }

    @Test public void savedHidesCompletionWithoutBlockingNextVisit() {
        refresh.begin(SEAHAWKS);
        assertFalse(refresh.finish(SEAHAWKS, null));
        assertTrue(refresh.begin(SEAHAWKS));
    }
}
