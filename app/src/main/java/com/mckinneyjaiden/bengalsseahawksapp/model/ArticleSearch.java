package com.mckinneyjaiden.bengalsseahawksapp.model;

import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Temporary filters over the current Room snapshot. Never used for alerts. */
public final class ArticleSearch {
    public enum Topic { ALL, INJURIES, TRANSACTIONS, GAME, DRAFT }

    private static final Pattern SPACE = Pattern.compile("[\\s\\p{Z}]+");
    private static final Pattern APOSTROPHE = Pattern.compile("['’]");
    private static final Pattern SEPARATOR = Pattern.compile("[^\\p{L}\\p{N}]+");
    private static final Pattern INJURY = words("injur(?:y|ies|ed)|ir|concussions?|surgery|torn|sprain(?:ed)?"
            + "|acl|mcl|hamstring|questionable|doubtful|ruled out|sidelined|hurt|fracture");
    private static final Pattern MOVE = words("transactions?|roster moves?|trades?|traded|trading|acquires?|acquired"
            + "|sign(?:s|ed|ings?)?|free agen(?:cy|ts?)|contracts?|waiv(?:e|es|ed|ers)|roster cuts?|cut by"
            + "|released by|practice squad|agrees? to terms|retire(?:s|ment)|placed on ir");
    private static final Pattern GAME = words("games?|gameday|matchups?|vs|versus|kickoff|previews?|recaps?"
            + "|highlights?|final score|live updates|touchdowns?|overtime|playoffs?|postgame|pregame"
            + "|week [0-9]+|wins?|loss(?:es)?|beats?|defeats?|how to watch");
    private static final Pattern DRAFT = words("draft(?:s|ed|ing)?|undrafted|combine|prospects?|big board"
            + "|pro day|first round pick|round [1-7]");

    public static final ArticleSearch ALL = new ArticleSearch("", Topic.ALL);
    public final String query;
    public final Topic topic;
    private final String[] terms;

    public ArticleSearch(String query, Topic topic) {
        this.query = SPACE.matcher(query).replaceAll(" ").trim();
        this.topic = topic;
        String normalized = normalize(this.query);
        terms = normalized.isEmpty() ? new String[0] : normalized.split(" ");
    }

    private static Pattern words(String alternatives) {
        return Pattern.compile("\\b(?:" + alternatives + ")\\b");
    }

    private static String normalize(String text) {
        String joined = APOSTROPHE.matcher(text.toLowerCase(Locale.ROOT)).replaceAll("");
        return SEPARATOR.matcher(joined).replaceAll(" ").trim();
    }

    public boolean active() {
        return topic != Topic.ALL || terms.length > 0;
    }

    // Filter reports before grouping so even a match on a secondary publisher can lead.
    public List<StoryGroups.Group> results(List<ArticleEntity> rows, Team team, boolean saved,
                                            boolean trusted, Set<String> allowed) {
        List<ArticleEntity> matches = new ArrayList<>();
        for (ArticleEntity row : rows) {
            if (saved ? !row.bookmarked : !team.name().equals(row.team)) continue;
            if (!Sources.visible(row, saved, trusted, allowed)) continue;
            if (!active() || matches(row)) matches.add(row);
        }
        return StoryGroups.group(matches, saved);
    }

    private boolean matches(ArticleEntity row) {
        String headline = normalize(row.headline());
        if (terms.length > 0) {
            String text = headline + " " + normalize(row.source)
                    + (row.publisherHost == null ? "" : " " + normalize(row.publisherHost));
            for (String term : terms) if (!text.contains(term)) return false;
        }
        // Topic signals are broader than confirmed breaking events and may overlap.
        switch (topic) {
            case INJURIES:
                return INJURY.matcher(headline).find()
                        || BreakingNews.classify(row) == BreakingNews.Category.SEASON_ENDING_INJURY;
            case TRANSACTIONS:
                if (MOVE.matcher(headline).find()) return true;
                switch (BreakingNews.classify(row)) {
                    case TRADE: case SIGNING: case EXTENSION: case RELEASE: case RETIREMENT:
                    case COACH_HIRE: case COACH_FIRING: return true;
                    default: return false;
                }
            case GAME: return GAME.matcher(headline).find();
            case DRAFT:
                return DRAFT.matcher(headline).find()
                        || BreakingNews.classify(row) == BreakingNews.Category.DRAFT_PICK;
            default: return true;
        }
    }
}
