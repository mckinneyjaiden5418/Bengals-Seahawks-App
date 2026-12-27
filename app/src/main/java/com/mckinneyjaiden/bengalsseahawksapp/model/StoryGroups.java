package com.mckinneyjaiden.bengalsseahawksapp.model;

import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Group already-filtered, newest-first results. Never merge the underlying Room rows. */
public final class StoryGroups {
    static final long WINDOW = TimeUnit.HOURS.toMillis(12);
    private static final Pattern SEPARATORS = Pattern.compile("[^\\p{L}\\p{N}]+");
    private static final Pattern INTERNAL = Pattern.compile("(?<=[a-z])['’\\-.‐‑](?=[a-z])");
    private static final Pattern PREFIX = Pattern.compile("^(?:breaking(?: news)?|report|official)[: ]+");
    private static final String PLAYER = "(?:free agent )?(?:(?:qb|wr|rb|te|cb|lb|dt|de|ot|s|ol|dl|"
            + "quarterback|receiver|wide receiver|running back|cornerback|linebacker) )?"
            + "([a-z]{2,} [a-z]{2,}(?: jr| sr| iii| ii)?)";
    private static final String TERMS = "(?: (?:to|on) (?:a )?(?:one|two|three|four|five|[1-9]) ?year (?:deal|contract))?";
    private static final Pattern SIGN = Pattern.compile("club (?:officially )?(?:sign|signs|signed) " + PLAYER + TERMS);
    private static final Pattern JOIN = Pattern.compile(PLAYER + " (?:signs?|signed|agrees to terms) with (?:the )?club" + TERMS);
    private static final Pattern GET = Pattern.compile("club (?:trades? for|acquires?|acquired) " + PLAYER
            + "(?: (?:in (?:a )?trade )?from (?:the )?[a-z]+)?");
    private static final Pattern TRADED = Pattern.compile(PLAYER + " (?:traded|dealt) to (?:the )?club");
    // Alert history may join a tentative report to its confirmation, but the UI
    // should still show the two headlines separately.
    private static final Pattern TENTATIVE = Pattern.compile(
            "^club (?:could|might|may|expected to|set to|will) ");
    private static final Pattern RELEASE = Pattern.compile("club (?:release|releases|cut|cuts|waive|waives) " + PLAYER);
    private static final Pattern RELEASED = Pattern.compile(PLAYER + " (?:released|cut|waived) by (?:the )?club");
    private static final Pattern EXTEND = Pattern.compile("club extends? " + PLAYER);
    private static final String EXTENSION = "(?:a )?(?:[a-z0-9]+ ?year )?(?:contract )?extension";
    private static final Pattern EXTENDED = Pattern.compile(PLAYER + " signs " + EXTENSION + " with (?:the )?club");
    private static final Pattern SIGN_EXTENSION = Pattern.compile("club signs? " + PLAYER + " to " + EXTENSION);
    private static final Pattern SELECT = Pattern.compile("club (?:drafts?|selects?) " + PLAYER
            + "(?: with (?:the )?no [0-9]+ pick)?");
    private static final Pattern SELECTED = Pattern.compile(PLAYER + " (?:drafted|selected) by (?:the )?club");
    private static final Pattern RETIRE = Pattern.compile("club " + PLAYER + " (?:retires|announces retirement)");
    private static final Pattern CIN = Pattern.compile("\\b(?:cincinnati bengals|bengals|cincinnati)\\b");
    private static final Pattern SEA = Pattern.compile("\\b(?:seattle seahawks|seahawks|seattle)\\b");
    private static final Pattern GENERIC = Pattern.compile("\\b(?:new|veteran|former|another|starting|backup|star|"
            + "rookie|agent|defensive|offensive|draft|round|pick|deal|contract|player|trade|free|first|second|"
            + "quarterback|receiver|lineman|tackle|end|back|guard|safety|kicker|punter|corner|rusher)\\b");

    private StoryGroups() {}

    static String key(ArticleEntity row) {
        return key(row, false);
    }

    static String alertKey(ArticleEntity row) {
        return key(row, true);
    }

    private static String key(ArticleEntity row, boolean alert) {
        String raw = row.headline().toLowerCase(Locale.US).trim();
        String joined = INTERNAL.matcher(PREFIX.matcher(raw).replaceFirst("")).replaceAll("");
        String text = SEPARATORS.matcher(joined).replaceAll(" ").trim();
        text = text.replace("freeagent ", "free agent ");
        String club = (Team.BENGALS.name().equals(row.team) ? CIN : SEA).matcher(text).replaceAll("club");
        String prefix = row.team + (raw.contains("?") ? "? " : " ");
        if (text.isEmpty() || row.publishedAt == row.fetchedAt) return prefix + "id:" + row.id;
        if (alert) {
            club = TENTATIVE.matcher(club).replaceFirst("club ");
            for (Pattern pattern : new Pattern[]{RELEASE, RELEASED, EXTEND, EXTENDED,
                    SIGN_EXTENSION, SELECT, SELECTED, RETIRE}) {
                Matcher match = pattern.matcher(club);
                if (!match.matches() || GENERIC.matcher(match.group(1)).find()) continue;
                String action;
                if (pattern == RELEASE || pattern == RELEASED) action = "release:";
                else if (pattern == EXTEND || pattern == EXTENDED || pattern == SIGN_EXTENSION) action = "extend:";
                else if (pattern == SELECT || pattern == SELECTED) action = "draft:";
                else action = "retire:";
                return prefix + action + match.group(1);
            }
        }
        for (Pattern pattern : new Pattern[]{SIGN, JOIN, GET, TRADED}) {
            Matcher match = pattern.matcher(club);
            if (match.matches() && !GENERIC.matcher(match.group(1)).find()) {
                String action = pattern == SIGN || pattern == JOIN ? "sign:" : "acquire:";
                return prefix + action + match.group(1);
            }
        }
        return prefix + "headline:" + text;
    }

    public static final class Group {
        public final ArticleEntity lead;
        public final List<ArticleEntity> others = new ArrayList<>();

        public Group(ArticleEntity lead) {
            this.lead = lead;
        }
    }

    public static List<Group> group(List<ArticleEntity> rows, boolean saved) {
        List<Group> result = new ArrayList<>();
        Map<String, Group> latest = new HashMap<>();
        for (ArticleEntity row : rows) {
            String key = saved ? null : key(row);
            Group group = saved ? null : latest.get(key);
            if (group == null || group.lead.publishedAt - row.publishedAt >= WINDOW) {
                group = new Group(row);
                result.add(group);
                if (!saved) latest.put(key, group);
            } else {
                group.others.add(row);
            }
        }
        return result;
    }
}
