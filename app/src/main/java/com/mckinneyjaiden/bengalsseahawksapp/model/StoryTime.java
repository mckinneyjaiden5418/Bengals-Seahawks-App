package com.mckinneyjaiden.bengalsseahawksapp.model;

import java.util.concurrent.TimeUnit;

/** Relative labels only make sense for actual past publication times. */
public enum StoryTime {
    FETCHED, EXACT, JUST_NOW, RELATIVE;

    public static StoryTime label(long published, long fetched, long now) {
        if (published == fetched) return FETCHED;
        if (published > now || published <= now - TimeUnit.DAYS.toMillis(7)) return EXACT;
        return now - published < TimeUnit.MINUTES.toMillis(1) ? JUST_NOW : RELATIVE;
    }
}
