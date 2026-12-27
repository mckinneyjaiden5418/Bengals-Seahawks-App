package com.mckinneyjaiden.bengalsseahawksapp.model;

import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;

import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** Local headline signals shared by feed badges and notification routing. */
public final class BreakingNews {
    public static final long WINDOW = TimeUnit.HOURS.toMillis(24);
    private static final Pattern UNCERTAIN = words(
            "could|should|might|may|would|if|rumors?|rumours?|potential|possible|predicted|prediction"
            + "|projected|proposal|proposed|hypothetical|mock|targets?|linked|urged|expected|considering"
            + "|talks|exploring|interest|unlikely|likely|wants?|requests?|denies|denied|not|never|no(?! [0-9])"
            + "|won t|isn t|didn t|doesn t|can t|failed|falls through|what if|why|how|reactions?"
            + "|grades?|grading|ranking|revisiting|revisit|looking back|years? ago|last year|last season|last offseason|last summer"
            + "|trade ideas?|trade candidates?|trade proposals?|trade rumors?|trade buzz|trade demands?|trade fallout|trade analysis|trade breakdown"
            + "|pays off|regrets?|report card|proposes?|shouldn t|couldn t|eyeing|trade deadline preview"
            + "|odds|scenario|wishlist|watch list|trade price|trade plan|trade pitch|trade possibilities"
            + "|trade talks|trade speculation|trade update|trade target"
            + "|trade for .{1,40} (?:looks|still|is paying)|trade punches|trade blows|trade wins"
            + "|trad(?:e|es|ed|ing) (?:early |late )?(?:touchdowns|scores|field goals|tds|punts|turnovers|leads|interceptions|points)");
    private static final Pattern MINOR = words(
            "practice squad|futures? contracts?|reserve futures?|undrafted|udfa|camp invite|tryout"
            + "|re signs?|re signed|extension|draft picks? swap|trade up|trade down|trade back");
    private static final Pattern GAME = words(
            "for (?:this |next )?(?:sunday|monday|tuesday|wednesday|thursday|friday|saturday|today|tonight|one game)"
            + "|one game|temporarily|interim|spot start|this weekend|for now|for a game|for the next game"
            + "|blowout|garbage time|fourth quarter|4th quarter|final minutes|second half|halftime"
            + "|mid game|midgame|rest of (the )?game|for the game|in game|late in|in relief|mop up|kneel down"
            + "|big lead|comfortable lead|lopsided|season opener|season finale|season debut|for week [0-9]+|this week|preseason|during (the )?game|on (the )?final drive");
    private static final Pattern LASTING = words(
            "(rest|remainder|balance) of (the |this )?(season|year)|for (the |this )?(season|year)"
            + "|season long|going forward|moving forward|indefinitely|permanently|from now on|for good"
            + "|takes over as (the )?(starter|starting quarterback|starting qb|qb1)");
    private static final Pattern CHANGE = words(
            "bench|benches|benched|benching|demote|demotes|demoted|replaces?|replaced"
            + "|takes over|turn to|turns to|loses (his |the )?starting job|named|names?|promotes?");
    private static final Pattern QB = words("qb|qb1|quarterback");
    private static final Pattern PROMOTION = words(
            "(named|names?|announces?|promotes?) .{0,55}(new starting (qb|quarterback)|new qb1)"
            + "|(qb|quarterback|qb1) .{0,45}(loses (his |the )?starting job|demoted to backup)");

    private static final Rules CIN = new Rules("bengals|cincinnati", "joe burrow|burrow|joe flacco");
    private static final Rules SEA = new Rules("seahawks|seattle", "sam darnold|darnold");

    private BreakingNews() {}

    private static Pattern words(String choices) {
        return Pattern.compile("\\b(?:" + choices + ")\\b");
    }

    public static boolean matches(ArticleEntity row, long now) {
        if (row.publishedAt <= now - WINDOW || row.publishedAt > now
                || row.publishedAt == row.fetchedAt || Sources.social(row)) return false;
        String raw = row.headline();
        if (raw.contains("?")) return false;
        String text = raw.toLowerCase(Locale.US).replaceAll("[^a-z0-9]+", " ").trim();
        if (text.contains("seattle mariners") || text.contains("seattle kraken")
                || text.contains("cincinnati reds") || text.contains("fc cincinnati")) return false;
        if (UNCERTAIN.matcher(text).find() || MINOR.matcher(text).find()) return false;
        Rules rules = Team.BENGALS.name().equals(row.team) ? CIN : SEA;
        if (rules.deal.matcher(text).find()) return true;
        if (GAME.matcher(text).find() || !CHANGE.matcher(text).find()) return false;
        boolean named = rules.passers.matcher(text).find();
        if (!named && !rules.team.matcher(text).find()) return false;
        return PROMOTION.matcher(text).find()
                || (LASTING.matcher(text).find() && (named || QB.matcher(text).find()));
    }

    private static final class Rules {
        final Pattern team;
        final Pattern passers;
        final Pattern deal;

        Rules(String names, String quarterbacks) {
            team = words(names);
            passers = words(quarterbacks);
            String club = "(?:" + names + ")";
            deal = words(club + " (?:officially |have |has |will |to )?"
                    + "(?:signs?|signed|acquires?|acquired|trades?|traded|trading) "
                    + "(?!deadline\\b|news\\b|market\\b|history\\b|block\\b|value\\b|tracker\\b|partners?\\b|rumors?\\b)[a-z0-9]+"
                    + "|(?:signs?|signed|signing|agrees? to terms|agrees? to (?:a )?.{0,28}deal) with (?:the )?" + club
                    + "|(?:traded|dealt|trades? .{1,38}) to (?:the )?" + club
                    + "|" + club + " (?:agree|agrees|agreed) to (?:terms|a trade|trade|a .{0,24}deal) with"
                    + "|" + club + " (?:announce|announces|complete|completes|finalize|finalizes) (?:a |the )?(?:trade|signing)"
                    + "|free agent .{1,40} (?:joins|headed to) (?:the )?" + club);
        }
    }
}
