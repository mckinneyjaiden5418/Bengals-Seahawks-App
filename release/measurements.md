# Android and Pi measurement log

No A35 or Pi runtime samples were available during the build-18 review.
The published build-17 download was 7,603,389 bytes. That is the installer
size only. No runtime savings are claimed. Do not change retention,
alert history or polling until measurements demonstrate a problem.

Use comparable 24-hour windows before and after the upgrade. Record build,
Android version, start/end timestamps, network, number of manual refreshes,
alert interval, Firebase setting and Game Day viewing minutes. Use the same
routine, for example one refresh per team, five minutes in Game Day and one
Saved bookmark check. Compare deltas within each window. Exclude the APK
download or record it separately. Avoid resetting counters or clearing data.

| Measure | v1.14 baseline | v1.15 follow-up |
| --- | --- | --- |
| App network bytes by Wi-Fi and mobile | pending | pending |
| Battery use and foreground/background time | pending | pending |
| Android app data and cache bytes | pending | pending |
| news.db and game-day.db including sidecars | pending | pending |
| Pi CPU seconds, memory, observed cycle spacing and disk bytes | pending | pending |

## Galaxy A35

Use Samsung Settings → Connections → Data usage for each transport, Battery
for app usage and Apps → Team News → Storage for data and cache. Use matching
accounting windows. Note if the OS only exposes a daily percentage. For a
USB-authorized phone, these optional read-only checks add package counters.

~~~powershell
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
$package = 'com.mckinneyjaiden.bengalsseahawksapp'
& $adb devices
& $adb shell dumpsys batterystats $package | Select-String 'Network|Wi-Fi|Mobile|Estimated power|Uid '
& $adb shell dumpsys meminfo $package | Select-String 'TOTAL|news.db|game-day.db'
~~~

A running process may report open SQLite sizes in meminfo. Missing values
are unknown, never zero. For exact database growth use an **isolated debug
emulator** with comparable fixtures. Never install debug over the A35 app.
On the emulator only, with no other devices selected, run

~~~powershell
& $adb -e shell run-as $package du -ak databases cache
~~~

Include database WAL and SHM files. Record only aggregate sizes. Never copy
personal article rows, app preferences or credentials into logs.

## Raspberry Pi

Run twice on the Pi, as the service owner, from Bash. These commands do not
restart the unit, change the database or inspect the Discord bot.

~~~bash
unit=team-news.service
date -Is
systemctl show "$unit" -p ActiveState -p MainPID -p CPUUsageNSec -p MemoryCurrent -p MemoryPeak -p ActiveEnterTimestamp
work=$(systemctl show "$unit" -p WorkingDirectory --value)
if [ -n "$work" ] && [ -f "$work/feeds.sqlite3" ]; then
  du -B1 "$work"/feeds.sqlite3*
  df -B1 "$work"
fi
sudo journalctl -u "$unit" --since '1 hour ago' -o short-unix --no-pager |
  awk '/BENGALS [0-9]+ new/ {if (last) print "seconds between successful checks", $1-last; last=$1}'
~~~

Divide the change in CPUUsageNSec by 1e9 for service CPU seconds. Discard
counter deltas across restarts. Record unsupported systemd metrics as
unavailable. The configured sleep is 120 seconds plus processing time.
Failed checks can lengthen gaps between successful log entries. Compare
daily SQLite allocation after warm-up and again after the 14-day retention
window. Investigate substantial changes separately with bookmark, baseline
and duplicate-notification regression tests.
