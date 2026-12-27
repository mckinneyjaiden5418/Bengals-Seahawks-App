package com.mckinneyjaiden.bengalsseahawksapp.model;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class StoryTimeTest {
    private static final long NOW = 1_800_000_000_000L;

    @Test public void unknownDatesNeverLookLikeFreshNews() {
        assertEquals(StoryTime.FETCHED, StoryTime.label(NOW, NOW, NOW));
        assertEquals(StoryTime.EXACT, StoryTime.label(NOW + 1, NOW, NOW));
    }

    @Test public void changesAtMinuteAndWeekBoundaries() {
        assertEquals(StoryTime.JUST_NOW, StoryTime.label(NOW - 59999, NOW, NOW));
        assertEquals(StoryTime.RELATIVE, StoryTime.label(NOW - 60000, NOW, NOW));
        assertEquals(StoryTime.RELATIVE, StoryTime.label(NOW - 604799999, NOW, NOW));
        assertEquals(StoryTime.EXACT, StoryTime.label(NOW - 604800000, NOW, NOW));
    }
}
