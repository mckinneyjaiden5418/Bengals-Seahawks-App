# Bengals & Seahawks News

A small, open-source Android news reader for fans of the Cincinnati Bengals and
Seattle Seahawks. It collects recent stories for both teams in a single app and
keeps previously loaded articles available when the device is offline.

## Features

- Separate Bengals and Seahawks feeds
- News aggregation through Google News RSS
- Local article cache powered by Room
- Saved articles that persist across app launches
- Offline access to previously downloaded headlines
- Links open in the device's default browser
- Manual refresh with clear loading and error feedback

## Trusted publishers

On each team tab, tap **All sources** to choose publishers, then **Trusted only**.
The default suggestions are the club, NFL, ESPN and a local newspaper. Other
domains appear as stories arrive. **Show all** restores the broad feed without
forgetting the last trusted list. Saved ignores both teams' filters.

Filtering happens locally on the same Google News results. It uses the exact RSS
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
   Reconnect and open the link in your browser.

## Breaking news

Recent headlines that describe a trade, signing or lasting quarterback change
get a red BREAKING NEWS badge for 24 hours after publication. This is a local
headline heuristic. It can miss indirect wording or misread a headline. Rumors,
hypothetical moves and temporary game substitutions are intentionally excluded.

Eligible breaking stories get a separate notification in the team's existing
Android channel. Under Alerts, check **Breaking news only** to mute routine
digests. With the box checked, **Test** previews a breaking notification.
The same team choices, publisher filters, permission and polling interval apply.

## Background refresh and alerts

Tap **Alerts** on either team tab. Choose 15, 30 or 60 minutes, check the teams
that may notify you and tap **Apply**. Off is the initial setting. Leave both
teams unchecked for silent refresh. **Test** sends a sample notification for the
current tab without saving your edits. Android may ask for notification permission.
A denial leaves the feed usable. Check notification permissions and each team's
channel in Android settings if notifications are blocked.

WorkManager checks both feeds when connected. Timing is approximate and can be
delayed by battery restrictions. A background check loads RSS only. Opening a
team still updates its photos. New stories are grouped by team and respect the
current trusted publishers. Tap a notice to open that team's feed.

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

## Architecture

The app is written in Java and uses a small repository-based architecture:

- **UI:** `MainActivity`, `ArticleAdapter`, and `NewsViewModel`
- **Remote data:** an `HttpURLConnection` RSS client and pull parser
- **Local data:** Room database and DAO
- **Repository:** coordinates refreshes, cached articles, and bookmarks

Room is the source of truth: network refreshes update the database and the UI
observes database changes through LiveData.

## Data sources

Headlines are discovered through Google News RSS searches for each team. Articles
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
