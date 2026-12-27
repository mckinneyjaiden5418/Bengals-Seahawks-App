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
            + "|odds|scenarios?|wishlist|watch list|trade price|trade plan|trade pitch|trade possibilities"
            + "|trade talks|trade speculation|trade update|trade target"
            + "|trade for .{1,40} (?:looks|still|is paying)|trade punches|trade blows|trade wins"
            + "|trad(?:e|es|ed|ing) (?:early |late )?(?:touchdowns|scores|field goals|tds|punts|turnovers|leads|interceptions|points)");
    private static final Pattern MINOR = words(
            "practice squad|futures? contracts?|reserve futures?|undrafted|udfa|camp invite|tryout"
            + "|draft picks? swap");
    private static final Pattern GAME = words(
            "for (?:this |next )?(?:sunday|monday|tuesday|wednesday|thursday|friday|saturday|today|tonight|one game)"
            + "|one game|temporarily|takes a breather|late in the game|finishes the game|resting|to rest|for a drive|for one series|for the day"
            + "|interim|spot start|this weekend|for now|for a game|for the next game"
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
    private static final Pattern TEAM_CHANGE = words(
            "TEAM (?:officially )?(?:bench|benches|benched|demote|demotes|demoted|replaces?|replaced"
            + "|turn to|turns to|named|names?|promotes?)"
            + "|TEAM (?:starting )?(?:qb|quarterback|qb1) .{0,40}(?:benched|demoted|replaced|takes over)"
            + "|takes over as (?:the )?TEAM (?:starter|starting qb|starting quarterback|qb1)");
    private static final Pattern QB = words("qb|qb1|quarterback");
    private static final Pattern TEMPORARY = words("backup (?:finishes|closes)|for (?:a|one) (?:quarter|series)"
            + "|until .{1,24} returns|for injured|injury replacement|fills in|as a precaution");
    private static final String STARTER = "(?:starting (?:quarterback|qb)|qb1)";
    private static final Pattern PROMOTION = words(
            "TEAM (?:officially )?(?:named|names?|promotes?) (?:.{1,45} )?(?:new )?" + STARTER
            + "|TEAM announces? (?:a )?new " + STARTER
            + "|TEAM announces? .{1,40} as (?:the )?(?:new )?" + STARTER
            + "|named (?:the )?TEAM (?:new )?" + STARTER
            + "|TEAM (?:starting )?(?:qb|quarterback|qb1) .{0,45}(?:loses (?:his |the )?starting job|demoted to backup)");

    /** Names are stable keys for future per-category notification preferences. */
    public enum Category {
        NONE, TRADE, SIGNING, EXTENSION, RELEASE, RETIREMENT, SEASON_ENDING_INJURY,
        COACH_HIRE, COACH_FIRING, QB_CHANGE, DRAFT_PICK
    }

    private static final Pattern CIN = words("cincinnati bengals|bengals|cincinnati");
    private static final Pattern SEA = words("seattle seahawks|seahawks|seattle");
    private static final Pattern CIN_QB = words("joe burrow|burrow|joe flacco");
    private static final Pattern SEA_QB = words("sam darnold|darnold");
    private static final Pattern OTHER = words("seattle (?:mariners|kraken|storm|sounders)"
            + "|cincinnati (?:reds|bearcats)|fc cincinnati");
    private static final Pattern SPECULATION = words(
            "will(?! miss (?:the )?(?:rest|remainder|season))|set to|plans? to|poised to|on verge|close to|in line to"
            + "|consider|weighs?|debating|in talks|in discussion|unconfirmed|rumblings|reportedly considering"
            + "|predicts?|projections?|projects?|suggests?|speculation|speculates?|proposing|pitched|pitches"
            + "|deny|debunked|false|without|wasn t|aren t|hasn t|haven t|don t|wouldn t|weren t|is not"
            + "|avoids?|avoided|escapes?|fears?|feared|concerns?|risk|ruled out for week"
            + "|recaps?|roundup|throwback|flashback|remember when|on this day|redraft|re draft|re grades?"
            + "|history|retrospective|revisits?|months? ago|weeks? ago|days? ago|last (?:spring|winter|fall)"
            + "|candidates?|options?|wish list|big board|simulator|simulated|preview|predictions|rumored"
            + "|review|the case for|looking at|rumoured|trade machine|simulates?|proposes?|predicting"
            + "|trade (?:bait|grades?|ideas?|rumors?|demands?|packages?|requests?|fits?|board|partners?|offers?)");
    private static final String CLUB = "TEAM (?:officially |has |have |just )?";
    private static final String COACH = "(?:head coach|assistant coach|coach|hc|oc|dc|"
            + "(?:offensive|defensive|special teams) coordinator|[a-z]+ coach)";
    private static final String ACTIVE = "(?:announces?|announced|confirms?|confirmed|finalizes?|finalized"
            + "|completes?|completed) (?:a |the )?";
    private static final String WITH = " with (?:the )?TEAM";
    private static final Pattern COACH_HIRE = words(
            CLUB + "(?:hires?|hired|names?|named|appoints?|appointed|promotes?|promoted) (?:.{1,50} )?" + COACH
            + "|" + CLUB + ACTIVE + "(?:hiring|hire) of .{1,50} " + COACH
            + "|(?:hired|named|appointed) as (?:the )?TEAM (?:new )?" + COACH
            + "|" + COACH + " .{1,45} hired by (?:the )?TEAM");
    private static final Pattern COACH_FIRING = words(
            CLUB + "(?:fires?(?! up)|fired(?! up)|dismisses?|dismissed|part ways with|parts ways with|let go of)"
            + " (?:.{1,38} )?" + COACH
            + "|" + CLUB + ACTIVE + "(?:firing|dismissal) of (?:.{1,38} )?" + COACH
            + "|TEAM (?:.{1,30} )?" + COACH + " (?:.{1,40} )?(?:fired(?! up)|dismissed|let go)"
            + "|" + COACH + " .{1,45} (?:fired|dismissed) by (?:the )?TEAM");
    private static final Pattern INJURY = words(
            "TEAM (?:.{1,55} )?(?:suffers?|suffered|sustains?|sustained|has|undergoes?|needs?|with)"
            + " (?:a )?season ending (?:[a-z]+ ){0,3}(?:injury|surgery|tear|fracture)"
            + "|TEAM .{1,55} (?:out|done|ruled out|sidelined|to miss|will miss|misses) (?:for )?(?:the )?"
            + "(?:(?:rest|remainder) of (?:the )?)?season(?! opener| finale| debut| [0-9])"
            + "|" + CLUB + "loses? .{1,48} for (?:the )?season (?:to|after|with)"
            + "|" + CLUB + "places? .{1,48} on season ending (?:ir|injured reserve)"
            + "|season ending (?:[a-z]+ ){0,3}(?:injury|surgery) (?:for|to) (?:the )?TEAM");
    private static final Pattern NON_INJURY = words("suspension|suspended|holdout|opts out|opt out|ban|banned");
    private static final Pattern RETIREMENT = words(
            "TEAM .{1,50} (?:retires(?! (?:his |the )?(?:number|jersey))|announces (?:his )?retirement|calls it a career)"
            + "|(?:retires|retired|announces retirement) (?:as a |from (?:the )?)TEAM"
            + "|" + CLUB + ACTIVE + "retirement of");
    private static final Pattern EXTENSION = words(
            CLUB + "(?:extend|extends|extended) "
            + "(?!(?:their |the |a |an )?(?:lead|winning|losing|win|streak|offer|deadline|tender|record|advantage))\\w+"
            + "|" + CLUB + "(?:signs?|signed|agree to|agrees to|agreed to|finalize|announce) .{1,70} extension"
            + "|TEAM .{1,45} (?:signs|signed|agrees to|gets|inks) (?:.{1,36} )?extension"
            + "|(?:signs?|signed|agrees to|inks) (?:.{1,36} )?extension" + WITH
            + "|TEAM (?:and )?.{1,48} (?:agree|agreed) (?:on|to) (?:.{1,36} )?extension");
    private static final Pattern RELEASE = words(
            CLUB + "(?:releases?|released|cuts?|waives?|waived) "
            + "(?!(?:their |the |new |full |official |updated |first |final |initial |latest |[0-9]+ ){0,4}(?:injury|report|statement|schedule|"
            + "depth|list|video|photos?|footage|roster|uniforms?|tickets?|details|highlights?|week|prices?|lead|deficit|ties|down|to|day)\\b)"
            + "[a-z]+|(?:released|cut|waived) by (?:the )?TEAM"
            + "|" + CLUB + ACTIVE + "release of (?!the schedule|the roster|the report|tickets)[a-z]+");
    private static final Pattern DRAFT = words(
            CLUB + "(?:selects?|selected|drafts?|drafted) (?!picks?|order|class|board|grades?|uniforms?"
            + "|captains?|needs?|results?|history|strategy|tracker|rankings?|recap|day|capital|prospects?"
            + "|targets?|news|room|guide|weekend|analysis|risers?|stock|position|haul|buzz|plans?|profile"
            + "|watch|outlook|value|fits?|party|coverage|decisions?|steals?|process|selections?|success|lessons?)\\b[a-z]+"
            + "|" + CLUB + "(?:take|takes|took|pick|picks|picked) .{1,48} "
            + "(?:with (?:the )?(?:no |pick )?[0-9]+|in (?:the )?.{0,12}round|at (?:no )?[0-9]+|overall)"
            + "|with (?:the )?(?:no )?[0-9]+(?:st|nd|rd|th)? (?:overall )?pick .{0,35}TEAM (?:take|pick) [a-z]+"
            + "|(?:drafted|selected) by (?:the )?TEAM");
    private static final Pattern TRADE = words(
            CLUB + "(?:acquires?|acquired|trades?|traded) "
            + "(?!deadline|news|market|block|value|tracker|partners?|analysis|breakdown|grades?|rumors?|impact|buzz|updates?"
            + "|watch|possibilities|reactions?|fallout|scenarios?|strategy|talks|targets?|moves?|plans?"
            + "|pickups?|candidates?|demands?|wish|rumblings|predictions?|compensation|details|discussions?|report|cost)\\b[a-z0-9]+"
            + "|(?:traded|dealt) by (?:the )?TEAM"
            + "|(?:traded|dealt|trades? .{1,38}) to (?:the )?TEAM"
            + "|" + CLUB + "(?:agree|agrees|agreed) to (?:a )?trade (?:with|for|to|send|acquire)"
            + "|" + CLUB + ACTIVE + "trade");
    private static final Pattern SIGNING = words(
            CLUB + "(?:re )?(?:signs?|signed) (?!off|of|point|indicate|show|deal with|sponsorship)[a-z]+"
            + "|(?:(?:re )?signs?|signed|signing|agrees? to terms|agrees? to (?:a )?.{0,28}deal)" + WITH
            + "|" + CLUB + "(?:agree|agrees|agreed) to (?:terms|a .{0,24}deal) with"
            + "|" + CLUB + ACTIVE + "(?:re )?signing|free agent .{1,40} joins (?:the )?TEAM");

    private BreakingNews() {}

    private static Pattern words(String choices) {
        return Pattern.compile("\\b(?:" + choices + ")\\b");
    }

    public static boolean matches(ArticleEntity row, long now) {
        return row.publishedAt > 0 && row.publishedAt > now - WINDOW && row.publishedAt <= now
                && row.publishedAt != row.fetchedAt && !Sources.social(row)
                && classify(row) != Category.NONE;
    }

    /** Headline only. The badge and notification paths apply their own age and source policies. */
    public static Category classify(ArticleEntity row) {
        String raw = row.headline();
        if (raw.contains("?") || raw.contains("？")) return Category.NONE;
        String text = raw.toLowerCase(Locale.US).replaceAll("[^a-z0-9]+", " ").trim();
        if (OTHER.matcher(text).find() || UNCERTAIN.matcher(text).find()
                || SPECULATION.matcher(text).find() || MINOR.matcher(text).find()) return Category.NONE;
        boolean cin = Team.BENGALS.name().equals(row.team);
        String local = (cin ? CIN : SEA).matcher(text).replaceAll("TEAM");
        boolean named = (cin ? CIN_QB : SEA_QB).matcher(text).find();
        if (local.contains("former TEAM")) return Category.NONE;
        if (!local.contains("TEAM") && !named) return Category.NONE;

        if (COACH_FIRING.matcher(local).find()) return Category.COACH_FIRING;
        if (COACH_HIRE.matcher(local).find()) return Category.COACH_HIRE;
        if (INJURY.matcher(local).find() && !NON_INJURY.matcher(local).find()) return Category.SEASON_ENDING_INJURY;
        if (RETIREMENT.matcher(local).find()) return Category.RETIREMENT;
        if (EXTENSION.matcher(local).find()) return Category.EXTENSION;
        if (RELEASE.matcher(local).find()) return Category.RELEASE;
        if (DRAFT.matcher(local).find()) return Category.DRAFT_PICK;
        if (TRADE.matcher(local).find()) return Category.TRADE;
        if (SIGNING.matcher(local).find()) return Category.SIGNING;
        if (GAME.matcher(text).find() || TEMPORARY.matcher(text).find()) return Category.NONE;
        if (PROMOTION.matcher(local).find()) return Category.QB_CHANGE;
        if (!LASTING.matcher(text).find()) return Category.NONE;
        boolean passerChange = named && CHANGE.matcher(text).find();
        boolean teamChange = TEAM_CHANGE.matcher(local).find() && QB.matcher(text).find();
        return passerChange || teamChange ? Category.QB_CHANGE : Category.NONE;
    }
}
