package com.mckinneyjaiden.bengalsseahawksapp.ui;

import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;
import com.mckinneyjaiden.bengalsseahawksapp.model.StoryGroups.Group;

import java.util.List;
import java.util.Set;
import java.util.HashSet;

final class FeedPosition {
    private FeedPosition() {}

    // Group boundaries can shift when a newer story arrives. Keep a group open if
    // it contains an old expanded lead or any report that was visible on screen.
    static Set<String> expandedLeads(List<Group> groups, Set<String> keepVisible) {
        Set<String> leads = new HashSet<>();
        for (Group group : groups) {
            if (group.others.isEmpty()) continue;
            if (keepVisible.contains(group.lead.id)) leads.add(group.lead.id);
            for (ArticleEntity report : group.others) {
                if (keepVisible.contains(report.id)) leads.add(group.lead.id);
            }
        }
        return leads;
    }

    static int index(List<Group> visible, String anchor, int previousIndex) {
        int fallback = Math.min(previousIndex, visible.size() - 1);
        for (int i = 0; i < visible.size(); i++) {
            Group group = visible.get(i);
            if (group.lead.id.equals(anchor)) return i;
            // If the report is now collapsed, return to its group.
            for (ArticleEntity report : group.others) {
                if (report.id.equals(anchor)) fallback = i;
            }
        }
        return fallback;
    }
}
