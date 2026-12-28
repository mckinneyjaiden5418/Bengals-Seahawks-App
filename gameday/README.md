# Game day for build 17

## Provider decision

Use [Statpad Free](https://statpad.dev/free-nfl-api/) for the two teams.
The [terms, sections 5 and 14–15](https://statpad.dev/terms/) allow storage
and display in the app while the plan is active. Keep the secret on a server.
Do not redistribute a feed, include the secret in a build or run this as a public
sports API. Stop requests and remove the Worker when ending the plan.
No league logos or provider commentary are copied.

| Data | Source and expected delay | Gaps |
| --- | --- | --- |
| Schedule | [NFL games](https://statpad.dev/docs/api-reference/games/list-games), on demand, up to six hours between checks outside games | Both opponents must be known. Show a rolling 10 days back and 21 ahead plus the current NFL week, which can include the next season. Empty weeks are not evidence of a cancelled game. |
| Live and final | [Scoreboard](https://statpad.dev/docs/scoreboard), same games response, live feed sampled every three minutes while open | No guaranteed latency or uptime. A clock is a snapshot. Scores can be missing or corrected. |
| Records | [Standings](https://statpad.dev/docs/api-reference/leagues/get-standings), every three hours on demand | Latest regular season in provider order. Conference seeds are not division ranks. |
| Injuries | [Current injuries](https://statpad.dev/docs/api-reference/league-news/list-injuries), every six hours on demand | Open designations and their report dates, not a full practice log. No guaranteed publication time. Empty does not mean healthy. |

The free allowance is 2,500 successful requests per month, one per second.
Use one dedicated key and one [SQLite Durable Object on Workers Free](https://developers.cloudflare.com/durable-objects/platform/pricing/).
No card, paid plan, Pro trial, cron job, Pi service or Firebase change required.
A shared cache serializes requests. Three-minute sampling during eight four-hour
games costs about 640 reads in a month, plus on-demand schedule, records and
injury checks. Quota or service failures can leave old or unavailable sections.
An unauthenticated probe reached the API and returned 401 as expected. Verify
actual CIN and SEA coverage after connecting your own free account.

A public URL alone does not establish permission to reuse a sports feed.
[nflverse](https://nflreadr.nflverse.com/articles/nflverse_data_schedule.html)
offers schedules but does not document the same live clock and status feed.
Using one documented provider also avoids reconciling player IDs across services.

## One-time setup after merging

Use a dedicated [Statpad Free](https://app.statpad.dev/) account/key and
[Cloudflare Workers Free](https://dash.cloudflare.com/). Review their terms
before signing up. Choose Free, skip trials, and create a workers.dev subdomain.
Use PowerShell from the merged repository root. Node 24 with npm includes npx.
On the development PC the local npm copy under build/npm17 also works.
Do not paste either secret into chat, a command argument or a tracked file.

```powershell
Set-Location gameday
function Invoke-GameWorker {
    if (Get-Command npx.cmd -ErrorAction SilentlyContinue) {
        npx.cmd --yes wrangler@4.177.0 @args
    } else {
        node ../build/npm17/package/bin/npx-cli.js --yes wrangler@4.177.0 @args
    }
    if ($LASTEXITCODE) { throw "Wrangler failed" }
}
node --test test.mjs
Invoke-GameWorker login
Invoke-GameWorker deploy
Invoke-GameWorker secret put STATPAD_KEY
```

Enter the Statpad key only at that hidden prompt. Until both secrets are set
the Worker denies requests. Generate a separate phone code, keep a copy in a
password manager, and paste the code at the next hidden prompt.

```powershell
[guid]::NewGuid().ToString('N') | Set-Clipboard
Invoke-GameWorker secret put APP_CODE
```

After updating the phone, open a team → calendar → Setup. Enter just the
deployed hostname (like `team-news-gameday.yourname.workers.dev`) and the
32-character app code, then Connect. A single setup covers both teams.
The code is stored in app-private preferences excluded from Android backup.
Disconnect removes those settings. Rotate APP_CODE if exposed. Keep the
Statpad key on Cloudflare. To revoke access, delete the Worker and revoke the
Statpad key at the provider.

The Worker serves only two authenticated display summaries. No event streams.
It fetches the current week, rolling games, standings, team IDs (weekly)
and one injury report per selected team. Manual Refresh respects the same
shared cache. A failed check backs off for five minutes and a quota rejection
pauses upstream access for at least an hour and honors longer Retry-After.
The phone checks game expiry every three minutes while the screen is visible.
Opening the board or tapping Refresh also checks the Worker. There is no
background game job. Without setup, news and Saved still work normally.

On the A35, verify both divisions and home/away score order against a known
game. Check the report dates, live refresh while visible, and no game requests
after leaving the screen. Test airplane mode after a good load, then reconnect
and tap Refresh. Test rotation, large fonts, both themes and returning to a
filtered news tab. Check Workers and Statpad usage in their dashboards.
