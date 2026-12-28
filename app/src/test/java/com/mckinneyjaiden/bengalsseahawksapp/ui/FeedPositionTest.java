package com.mckinneyjaiden.bengalsseahawksapp.ui;

import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;
import com.mckinneyjaiden.bengalsseahawksapp.model.StoryGroups.Group;
import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import com.mckinneyjaiden.bengalsseahawksapp.model.StoryGroups;

import static org.junit.Assert.assertEquals;

public class FeedPositionTest {
    private Group group(String id) {
        return new Group(new ArticleEntity(id, "https://example.org/" + id, "BENGALS",
                "Report", "Source", 1, 2, true));
    }

    private ArticleEntity report(int hour) {
        return new ArticleEntity("hour" + hour, "https://example.org/" + hour, "BENGALS",
                "Roster report", "Source", hour * 3_600_000L, 70_000_000L, false);
    }

    @Test public void previouslyVisibleSecondaryStaysExpandedWhenTheWindowSplits() {
        List<Group> before = StoryGroups.group(Arrays.asList(report(12), report(3), report(2)), false);
        assertEquals(1, before.size());
        List<Group> after = StoryGroups.group(Arrays.asList(report(16), report(12), report(3), report(2)), false);
        assertEquals(2, after.size());
        HashSet<String> keep = new HashSet<>(Arrays.asList("hour12", "hour2"));
        assertEquals(new HashSet<>(Arrays.asList("hour16", "hour3")),
                FeedPosition.expandedLeads(after, keep));
    }

    @Test public void restoreFollowsReportAfterInsertRegroupAndRemoval() {
        Group first = group("new");
        Group second = group("second");
        Group report = group("report");
        assertEquals(2, FeedPosition.index(Arrays.asList(first, second, report), "report", 1));
        second.others.add(report.lead);
        assertEquals(1, FeedPosition.index(Arrays.asList(first, second), "report", 0));
        assertEquals(2, FeedPosition.index(Arrays.asList(first, second, report), "report", 0));
        assertEquals(1, FeedPosition.index(Arrays.asList(first, second), "removed", 8));
    }
}
