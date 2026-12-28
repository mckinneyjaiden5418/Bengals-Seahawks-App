# Bengals & Seahawks News

A small, open-source Android news reader for fans of the Cincinnati Bengals and
Seattle Seahawks. It collects recent stories for both teams in a single app and
keeps previously loaded articles available when the device is offline.

## Features

- Separate Bengals and Seahawks feeds
- Google News plus direct ESPN NFL and Seattle Seahawks RSS
- Local article cache powered by Room
- Saved articles that persist across app launches
- Offline access to previously downloaded headlines
- Browser-backed article reading with an external browser option
- Manual refresh with clear loading and error feedback

## Game day (v1.14, build 17)

Open the calendar on a team tab for recent and upcoming games, local kickoffs,
scores, division records and dated injury designations. Each section shows
its last successful check or an unavailable state. The board caches results
offline separately from articles. Scores are snapshots and can lag.

[Connect the free Statpad and Cloudflare Worker accounts](gameday/README.md)
once from Setup. Game day needs that connection for its first load. It adds
no Pi tasks and does not change alerts, filters, Saved or the updater.

## Search and topics (v1.13, build 16)

Tap the magnifying glass in a team feed or **Search Saved**. Enter a name,
headline or publisher, choose a topic, or combine both. Tap **Apply** or the
keyboard search key. Every search term must occur in the cached headline,
publisher name or domain. Case and extra spaces are ignored. Search works
offline and does not download or search full article text.

Team searches respect trusted publishers. Matching reports are grouped after
filtering so a secondary report can surface on its own. Saved searches include
bookmarks from both teams regardless of trust settings. Topic hints can overlap
and may miss stories. **All** includes unclassified headlines. Search never
changes breaking alerts, saves a history or marks stories as read.

Clear the text field to keep just the topic. **Reset** clears both filters and
keeps publisher preferences. Rotation preserves the search and an open draft.
Changing tabs starts a fresh search.

On the A35, try airplane mode, large fonts, a secondary publisher, bookmarking
from results, switching tabs, rotating with an open search and clearing a miss.

## Reading articles (v1.12, build 15)

Tap a card in either team feed, an expanded group or Saved to open the original
link in an Android Custom Tab. Single-story notifications use the same reader.
The arrow beside the bookmark opens the full browser directly. The tab also
requests an Open in browser button where supported. Long-press the card for
the exact timestamp as before.

Custom Tabs use the default browser's session. The publisher and browser handle
sign-in, consent, subscriptions, Google News redirects, network errors and retry.
The app does not download article bodies, bypass access controls or record reads.
Only cached headlines and previously loaded previews are available offline in the
app. If a page fails to load, retry in the browser or press Back to return.

If the default browser cannot provide a Custom Tab, the app tries the full
browser. Invalid links and unavailable browsers show a message on the feed.
Notification failures fall back to the team tab. Digests still open the team.

On the A35, try a direct article and a Google redirect from a filtered list.
Expand a group, open a secondary report, rotate, press Back and check the same
report and scroll position. Try the external arrow, a subscription page, an
offline link, Saved and a single-story notification with the app open and closed.
Check that bookmarks and publisher selections remain unchanged.

## Direct feeds (v1.9, build 12)

ESPN NFL adds articles whose headline names the selected team. Seattle also
gets the club's news feed with publisher photos. Google News remains enabled
on both tabs. A partial refresh can update one source while another is down.
The first batch of direct-only articles from each publisher per team is silent.
Room upgrades from v5 to v6 in place. A matched Google bookmark keeps its ID
and original redirect on file and opens the publisher URL. Saved still ignores filters.

See the [feed sample and selection notes](FEEDS.md) and
[optional Pi rollout](server/README.md#upgrading-team-newsservice-for-build-12).

## Reading and alerts (v1.8.1)

Upgrade in place with build 11 from either v1.8 installer or v1.7. Build 11
removes unread indicators and the local opened flag, retaining saved reports.
Avoid installing an older build 10 over another build 10.

Pull down at the top of either team feed and release to refresh. The toolbar
button remains available. Saved is local. Recent articles show relative times.
Long-press a headline for the exact timestamp. If a publisher omits the date
the app labels the fetch time instead.

Open Alerts and scroll to Background activity for each team's last successful
background check, newly inserted articles, posted notification count, and
outstanding fetch errors. Firebase builds also show the last accepted signal
when enabled. Reopen to refresh the snapshot. A signal can result in zero alerts
when a report was already cached, filtered or duplicated. Counts exclude manual
refreshes and test notifications.

## Multiple reports (v1.7)

Team feeds group matching headlines within 12 hours of the newest report after
publisher filters apply. Tap **Show more reports** (with the count) to open or
bookmark another publisher's version. Each report keeps its own link, photo
and bookmark. Saved always lists articles individually.

Matching runs on the phone. It normalizes punctuation and recognizes common
ways of reporting a signing or trade for a named player. It can miss paraphrases
or combine similar headlines. A new score, a question and a confirmed move
are kept distinct. The phone remembers successful alerts per team for 12 hours
across scheduled and Firebase checks. A breaking alert can upgrade a routine
report once. No Raspberry Pi changes are required.

## Trusted publishers

On each team tab, tap **All sources** to choose publishers, then **Trusted only**.
The default suggestions are the club, NFL, ESPN and a local newspaper. Other
domains appear as stories arrive. **Show all** restores the broad feed without
forgetting the last trusted list. Saved ignores both teams' filters.

Filtering happens locally on the combined results. It uses the exact RSS
publisher host, ignoring a leading www. It does not verify claims or fetch every
story on a publisher's site. Older cached rows without host data are visible in
All sources and Saved. Refresh to populate domains for current stories.

## Appearance and photos

Tap the half-filled circle beside Refresh. Choose Follow device, Light or Dark,
toggle team colors independently and tap Apply. Saved always uses neutral colors.
Team logos load from ESPN's CDN. The first load needs a network connection.

RSS images take priority. After headlines load, a separate worker checks the
relevant club homepage and news index, NFL team page, and Cincy Jungle or
Field Gulls for matching publisher headlines. It also tries Google News for
remaining previews. Each page is checked at most once every five minutes
per app process. Publisher markup, rate limits and missing photos affect coverage. Cards remain readable without photos. Glide caches loaded images
and Room preserves image URLs alongside bookmarks through the v1 to v2 upgrade.

## Screenshots

Screenshots will be added after the first device-tested release.

## Getting started

### Requirements

- Android Studio with SDK platform 36.1 installed
- JDK 21 for Gradle (Java 11 source compatibility)
- An Android device or emulator running Android 7.0 (API 24) or newer

### Run the app

1. Clone the repository and open it in Android Studio.
2. Allow the Gradle project to sync.
3. Select an emulator or connected Android device.
4. Run the `app` configuration.

Or build from the command line:

```bash
./gradlew assembleDebug
```

On Windows use `.\gradlew.bat assembleDebug`. With USB debugging enabled and
one authorized device connected, use `.\gradlew.bat installDebug` to install.
The local APK is in `app/build/outputs/apk/debug/app-debug.apk`.

### Test on a Galaxy A35

1. For regular updates, use the same Android Studio installation and debug key.
   For a quick trial, open **Actions → Android checks** on GitHub, select a
   successful run from a trusted branch and download **bengals-seahawks-debug**.
   Extract the ZIP and open the APK on the phone. Allow installation from your
   file manager only for this install if prompted.
2. CI runners generate temporary debug keys. Changing signing keys can require
   uninstalling first, which deletes local bookmarks. These are test builds.
3. Switch from Bengals to Seahawks during loading, rotate, then check the selected
   team and headlines. Save a story, refresh, reopen offline and check Saved.
   Reconnect and open the article, then try the external browser button.

## Breaking news

In v1.10 the red **BREAKING NEWS** badge and alerts use the same local headline
rules. They recognize reported trades, signings, extensions, releases,
retirements, season-ending injuries, coaching hires and firings, lasting
starting quarterback changes and actual draft selections. For example, benching
a starting quarterback for the season qualifies. A backup finishing a blowout
doesn't. The badge expires exactly 24 hours after publication. Missing or
future timestamps don't qualify. Background alerts still use the shorter
two-hour window and your publisher and team settings.

The app relies on headline wording alone. It cannot verify a publisher's claim.
It skips common rumors, proposals, mock drafts, recaps and negations. Ambiguous
phrasing, city names, player-only headlines or changed quarterback names can
cause mistakes. Practice-squad and futures deals stay routine. Matching named
moves can share an alert across publishers even if their articles stay separate.
A new report can upgrade a routine alert once within the 12-hour history.
An edit to an already cached article alone does not trigger an alert.
No server change or additional service is needed for v1.10.

## Background refresh and alerts (v1.11)

Open **Alerts** on either team tab. Under **Check both feeds** pick a shared
15, 30 or 60 minute interval. Choose **Off**, **Routine and breaking**, or
**Breaking only** separately for each team. Tap **Apply** to save. On a new
install everything starts off. Set both teams to Off with an interval for silent
refresh. Setting the interval to Off pauses both teams and Firebase checks.

Upgrading from v1.10 keeps enabled teams, original activation times, trusted
sources, interval and Firebase choice. The old breaking-only switch applies to
each enabled team until you customize it. Existing disabled teams stay off.

For each enabled team, expand **Categories and quiet hours**.

- All ten breaking categories start selected. Uncheck a category to silence it
  completely. Its articles and badges remain visible in the feed.
- Quiet hours start disabled. The suggested window is 10 PM to 7 AM. Choose
  different start and end times. The start minute is quiet and the end minute
  is active again. The phone uses its current local time when processing the
  check, including across midnight and changes of time zone.
- Muted stories stay in the feed. There is no catch-up digest. Matching reports
  use the same 12-hour suppression history, including across restarts. A later
  confirmed report can still upgrade a routine story once.
- **Allow selected breaking alerts during quiet hours** starts off. It only
  bypasses that team's in-app quiet window. Android notification permissions,
  channel settings and Do Not Disturb always apply. The settings cover both
  scheduled and Firebase-triggered checks. No Raspberry Pi update is needed.

**Test** sends an immediate sample for the current tab without saving edits.
It bypasses in-app filters and quiet hours to test the Android channel. In
Breaking only mode it previews a breaking alert. Android may ask for permission.
A denial leaves the feed usable. Check the team's channel in Android settings
if notifications are blocked.

WorkManager checks both feeds when connected. Timing is approximate and can be
delayed by battery restrictions. A background check loads RSS only. Opening a
team still updates its photos. New stories are grouped by team and respect the
current trusted publishers. Tap a single-story notification to open the exact
link in the article reader. A digest, test alert, invalid link or missing
browser opens the corresponding team feed instead.

Only stories first inserted by background refresh qualify. Stories already
loaded in the foreground, undated items, items published before enabling the
team and items over two hours old are skipped. A newer digest replaces the
previous notification of the same kind for that team. The default APK uses periodic polling.

## Optional earlier checks with Firebase

See [the server and phone setup guide](server/README.md). A Python process
monitors the same team feeds every two minutes by default. Firebase Cloud
Messaging (FCM) can prompt a fresh download when new links appear. The app
keeps its own publisher, breaking-news and notification settings. No Firebase
project is required for the default APK.

## Phone updates (v1.6 and later)

Install the first compatible APK manually over the existing app. Keep your
installed copy if Android reports a signing conflict. Once installed, tap the
half-filled circle → **Check for updates** → **Download**. If prompted, allow
installs from this app, return and tap **Install**. Confirm Android's update
prompt. Downloaded installers in Downloads can be deleted after installation.
The updater uses private cache storage. It checks the latest stable GitHub
Release about once a day when notifications are enabled and posts once per
newer build. The App updates channel is independent of news preferences.
Manual checks work with notifications disabled. No automatic installs.

### Publishing a personal update from Windows

This is for the original personal Android Studio installation only. Keep a
private backup of the original signing keystore. The default debug key has
weak password protection. Never upload it. Use a dedicated release key for
a new public distribution. A different key cannot upgrade the existing app.
The installer checks the release asset size and SHA-256 digest, package ID,
build number and signing certificate before opening Android's installer.

1. Increase versionCode and versionName for each release. Merge and check
   out the tested master commit on the original PC with JDK 21 and SDK 36.1.
2. Keep the same Android client config in app/google-services.json. Never
   include the Pi service account. The public APK embeds client identifiers
   and its client API key, so review Firebase restrictions before publishing.
3. Run `.\publish-update.ps1` in PowerShell to build a non-debuggable APK
   with the existing local signing identity. Verify the certificate against
   the installed build with apksigner and test the upgrade on the A35.
4. With GitHub CLI authenticated, run `.\publish-update.ps1 -Publish -TestedSha256 <hash-from-step-3>` from
   a clean checkout to publish the exact tested APK as a **public** GitHub Release tagged
   `build-<versionCode>` with asset `team-news.apk`. Merging alone does
   not publish an update. Do not install temporary CI debug artifacts.

## Architecture

The app is written in Java and uses a small repository-based architecture:

- **UI:** `MainActivity`, `ArticleAdapter`, and `NewsViewModel`
- **Remote data:** an `HttpURLConnection` RSS client and pull parser
- **Local data:** Room database and DAO
- **Repository:** coordinates refreshes, cached articles, and bookmarks

Room is the source of truth: network refreshes update the database and the UI
observes database changes through LiveData.

## Data sources

Headlines come from team searches on Google News and selected publisher RSS feeds. Articles
remain the property of their respective publishers and open on the publisher's
website. This project is not affiliated with the Cincinnati Bengals, Seattle
Seahawks, NFL, or Google.

## Contributing

Bug reports and focused pull requests are welcome. Please run the checks below
before submitting a change:

```bash
./gradlew test
./gradlew lint
./gradlew assembleDebug
```

## License

No license has been selected yet. Until one is added, all rights are reserved by
the repository owner.
