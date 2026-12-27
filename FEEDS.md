# Publisher feed decisions for build 12

Public HTTP sample taken 2026-12-27 around 22:35 UTC. Counts are feed entries
before the phone's age and path checks. Times are newest observed publication
times in UTC. Photo counts describe feed metadata, not successful image downloads.
A working URL alone doesn't establish permission to automate it.

| Candidate | Sample and photos | Decision |
| --- | --- | --- |
| [ESPN NFL](https://www.espn.com/espn/rss/nfl/news) | 15, Dec 27 22:13, 0 photos | Use for both. [RSS terms](https://www.espn.com/espn/news/story?page=rssinfo) allow attributed, unchanged headlines and links without ads. Respect 30-minute TTL per running client. |
| [Seattle Seahawks](https://www.seahawks.com/rss/news) | 50, Dec 26 21:44, 50 photos | Use club news with credit, original headlines, images and links. [Modular Content](https://www.seahawks.com/about/terms-and-conditions/) covers RSS. No ads or rehosting. |
| [Cincinnati Bengals](https://www.bengals.com/rss/news) | 100, Dec 27 18:24, 100 photos | Skip direct polling. [Club restrictions on automated monitoring](https://www.bengals.com/team/terms-of-use) and no clear feed exception found. |
| [Cincy Jungle](https://www.cincyjungle.com/rss/index.xml) and [Field Gulls](https://www.fieldgulls.com/rss/index.xml) | 10 Atom entries each, Dec 27 14:00 and 17:15 respectively, images in all 20 HTML bodies | Skip both. [PMC terms](https://www.pmc.com/terms-of-use) restrict automated aggregation. Old /rss/current endpoints returned 404. |
| [Seattle Times](https://www.seattletimes.com/sports/seahawks/feed/) | 35, Dec 26 22:53, images in 35 descriptions | [Feed directory](https://www.seattletimes.com/rss-feeds/) exists but [terms](https://www.seattletimes.com/notices/terms.html) restrict automated retrieval. Skip pending clarification. |
| [Cincinnati Enquirer](https://rssfeeds.cincinnati.com/cincinnati/bengals) | HTTP 402, freshness and images unknown | No reliable free team feed verified. |
| [NFL](https://www.nfl.com/rss/news) | HTML homepage, no feed dates or photos verified | [RSS terms](https://www.nfl.com/legal/terms/) exist, but /rss/news and /rss/rsslanding?searchString=news both returned HTML. |

## Comparison with Google alone

The existing Google queries returned 104 Bengals and 105 Seahawks items, newest
Dec 27 22:16 and 21:34 respectively. Neither supplied RSS image enclosures.
Compare against the first 50 per team, matching publisher host and normalized
headline after removing Google's source suffix.

- Seattle had eight matching club headlines. The other 42 club headlines were
  absent from that Google window. Some are older coverage. This is a coverage
  snapshot, not 42 breaking stories or proof of faster delivery.
- ESPN had one Bengals story and zero Seahawks headlines naming the team.
  Google already had the Bengals injury story with the player's first name.
  ESPN's timestamp was 21:34 versus 18:43 on Google. These can reflect edits.
  The unused Cincinnati club feed had one matching timestamp 63 seconds earlier
  than Google. A later Seattle Google request returned HTTP 429.
- No broader feed is searched by city alone. Only ESPN NFL story URLs with a
  whole team nickname in the title qualify. This misses player-only headlines.
  Google still supplies broader coverage. Trusted settings are applied locally.

## Runtime limits and verification

Each foreground or background check has a 10-second batch deadline, four shared
network threads, 4/5-second connect/read timeouts, 2 MB per feed and 50 rows per
source. No immediate per-feed retry. WorkManager can retry total failure once.
Direct articles older than 14 days or over five minutes in the future are skipped.
Undated phone rows use fetch time and cannot alert. The Pi skips undated links.
No new page scraping, paid API, X integration or tracking.

Room pairs a Google link with one unambiguous direct candidate from the same team
and publisher within 12 hours by normalized headline, including a narrow ESPN
first-name variation. Later refreshes recognize both URLs. A major rewrite can
evade pairing and similar titles can collide. Separate direct links remain
separate reports. Existing story grouping and alert history still apply.

On the A35, save a Google club story on build 11. Upgrade in place, check both
tabs during a slow refresh and rotation, compare Trusted only with Show all,
open a matched publisher link, bookmark during refresh, and reopen Saved offline.
Check photos and missing-photo cards. Test disabled alerts and then scheduled
and Firebase checks for the same story. Expect no direct import flood or repeat
alert. Verify update detection and preferences survived. See
[Pi deployment and rollback](server/README.md#upgrading-team-newsservice-for-build-12).
