package com.mckinneyjaiden.bengalsseahawksapp.ui;

import com.mckinneyjaiden.bengalsseahawksapp.model.Team;

import java.util.EnumSet;

/** Main-thread state for both running and queued refreshes. */
final class FeedRefresh {
    private final EnumSet<Team> pending = EnumSet.noneOf(Team.class);

    boolean begin(Team team) {
        return pending.add(team);
    }

    /** A hidden team's completion must not change the visible status. Null means Saved. */
    boolean finish(Team completed, Team visible) {
        return pending.remove(completed) && completed == visible;
    }
}
