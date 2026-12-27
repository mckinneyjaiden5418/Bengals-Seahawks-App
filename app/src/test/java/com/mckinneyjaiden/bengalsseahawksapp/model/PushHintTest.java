package com.mckinneyjaiden.bengalsseahawksapp.model;

import org.junit.Test;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class PushHintTest {
    @Test public void topicAndPayloadMustAgree() {
        Map<String, String> data = new HashMap<>();
        data.put("kind", "feed_changed");
        data.put("team", "BENGALS");
        assertEquals(Team.BENGALS, PushHint.team("/topics/news_bengals", data));
        assertNull(PushHint.team("/topics/news_seahawks", data));
        assertNull(PushHint.team(null, data));
        data.put("team", "SEAHAWKS");
        assertEquals(Team.SEAHAWKS, PushHint.team("/topics/news_seahawks", data));
        data.remove("kind");
        assertNull(PushHint.team("/topics/news_seahawks", data));
    }
}
