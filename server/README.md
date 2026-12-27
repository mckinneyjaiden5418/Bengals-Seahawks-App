# Earlier news checks on your Galaxy A35

The phone still works on its own. To get earlier updates, run one copy of
`news.py` on an always-on machine and build the Android app with your own
Firebase configuration. The public CI APK has no Firebase integration compiled
in. The test configuration in CI only checks compilation.

## 1. Check the feeds without an account

From the repository root on Linux or a Raspberry Pi with Python 3.11+ and
internet access, run the following commands. Use the same working directory
on subsequent runs so the service finds its SQLite database.

```sh
cd server
python3 -m unittest -v
python3 news.py --once
python3 news.py --once
```

The first valid read per source and team records a silent baseline. Later runs show
new link counts. Without `--send` the service never contacts Firebase and uses
`preview.sqlite3`. No Python packages are needed for these checks.

## 2. Connect the app to Firebase

1. Create a project at [Firebase Console](https://console.firebase.google.com/).
   Analytics is optional. Register an Android app with package
   `com.mckinneyjaiden.bengalsseahawksapp`. A SHA certificate is unnecessary for messaging.
2. Download the Android client file to `app/google-services.json`. Keep the
   filename exact. This file is different from the private server credential.
3. In Android Studio sync Gradle and run on your phone with Google Play services.
   On Windows you can instead run `.\gradlew.bat installDebug` at the project root
   with the phone authorized over USB. Use one local debug key across updates.
   Changing from CI signing may require an uninstall, which clears local data.
4. On either tab open **Alerts**, choose an interval (keep 15 minutes as a
   fallback), select teams and enable **Use Firebase for earlier checks**.
   Tap **Apply** and grant notifications. For initial testing leave **Breaking
   news only** off. The **Test** button checks local notifications only.
5. If the push option is missing, check the client filename and rebuild.
   With alerts disabled the device ignores messages, even during unsubscribe.

## 3. Run the sender

Use the same project in Google Cloud. Enable the Firebase Cloud Messaging
API (HTTP v1). Give a dedicated server identity permission to send messages
(Firebase Cloud Messaging API Admin, `roles/firebasecloudmessaging.admin`).
Prefer an attached service account on Google Cloud. For a personal Pi using
a service account JSON key, store it outside the checkout in a private directory
readable only by the service user. Never put that key in the APK, chat or Git.
[Firebase Admin setup](https://firebase.google.com/docs/admin/setup)

From the same server directory, set up an isolated environment. Omit the
credential export when using an attached service account.

```sh
python3 -m venv .venv
.venv/bin/python -m pip install -r requirements.txt
export GOOGLE_APPLICATION_CREDENTIALS="$HOME/.config/team-news/sender.json"
.venv/bin/python news.py --send --once
.venv/bin/python news.py --send --interval 120
```

The first live run initializes `feeds.sqlite3` separately from dry runs.
Keep the last command running. Stop with Ctrl+C. Each feed is checked after
the previous cycle finishes. Errors on one team do not stop the other. Check
the log for failed checks and confirm network access and credentials.

## 4. Verify delivery

After subscriptions settle, run this from the configured sender environment
to send a **real refresh request** to all subscribed Bengals devices.

```sh
.venv/bin/python -c "from news import firebase_sender; firebase_sender()('BENGALS')"
```

Look for `hint-BENGALS` in Android Studio's WorkManager inspector on a connected
debug device. No visible notification is expected without a new eligible story.
A send accepted by FCM is not proof of delivery. Check a real news update with
the screen locked, then disable push and confirm scheduled checks continue.

## Behavior and limits

- Public topics `news_bengals` and `news_seahawks` carry only a team name and
  `feed_changed`. No token list, article URL or personal filter is sent to the Python service.
- A successful check compares up to 50 valid links per feed and team with a 14-day history.
  A failed send is retried on the next cycle while the new item remains present.
  Use one process and a persistent working directory. Deleting the live database
  resets the baseline.
- Normal-priority messages expire after 15 minutes. Google News indexing, FCM,
  Android power management and WorkManager can all delay delivery. Changing
  a headline on the same URL does not trigger a new signal.

## Upgrading team-news.service for build 12

Wait for the phone upgrade and publication of the verified build-12 tag.
The existing service only notices Google changes. Without this update, direct
stories still arrive on manual, scheduled or unrelated push refreshes.
The new service adds one sequential Seahawks request per cycle and shares
one ESPN request across teams every 30 minutes. No package, unit, credentials,
topic or interval changes. A new publisher's first valid result is silent, including zero team matches in a valid ESPN feed.
Google keeps its existing SQLite keys. Only one hint per team per cycle is sent.
The phone may still have a cached ESPN response until its own TTL expires.

On the Pi, run in Bash as the service owner with sudo access. These commands
assume news.py is in the unit's WorkingDirectory. Check ExecStart locally first.
The dry runs use a temporary database. Restarting resumes **live** delivery.

```bash
systemctl show team-news.service -p WorkingDirectory -p ExecStart
(
  set -eu
  live=$(systemctl show team-news.service -p WorkingDirectory --value)
  test -n "$live" && test -f "$live/news.py" || exit 1
  test ! -e "$live/news.py.pre12"
  stage=$(mktemp -d)
  git clone --depth 1 --branch build-12 https://github.com/mckinneyjaiden5418/Bengals-Seahawks-App.git "$stage/repo"
  cd "$stage/repo/server"
  python3 -m unittest -v
  python3 news.py --once
  python3 news.py --once
  sudo cp -p "$live/news.py" "$live/news.py.pre12"
  sudo install -m 0644 news.py "$live/news.py.next"
  sudo mv "$live/news.py.next" "$live/news.py"
  sudo systemctl restart team-news.service
  systemctl is-active team-news.service
  sudo journalctl -u team-news.service -n 25 --no-pager
)
```

Check for silent new source baselines and normal checks after two cycles.
If the service fails, roll back the script. Keep feeds.sqlite3 in place.
The previous code ignores the extra source keys.

```bash
(
  set -eu
  live=$(systemctl show team-news.service -p WorkingDirectory --value)
  test -n "$live" && test -f "$live/news.py.pre12" || exit 1
  sudo mv "$live/news.py.pre12" "$live/news.py"
  sudo systemctl restart team-news.service
  systemctl is-active team-news.service
  sudo journalctl -u team-news.service -n 25 --no-pager
)
```
