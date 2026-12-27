"""Poll public team feeds. Only --send connects to Firebase."""
import argparse
import logging
import sqlite3
import time
import xml.etree.ElementTree as ET
from datetime import timedelta
from urllib.parse import urlencode, urlsplit
from urllib.request import Request, urlopen

TEAMS = {"BENGALS": "Cincinnati Bengals", "SEAHAWKS": "Seattle Seahawks"}


def fetch(team):
    params = urlencode({"q": TEAMS[team], "hl": "en-US", "gl": "US", "ceid": "US:en"})
    request = Request("https://news.google.com/rss/search?" + params,
                      headers={"User-Agent": "BengalsSeahawksNews/1.5"})
    with urlopen(request, timeout=15) as response:
        body = response.read(2_000_001)
    if len(body) > 2_000_000:
        raise ValueError("Oversized feed")
    return parse(body)


def parse(body):
    links = set()
    for item in ET.fromstring(body).iter("item"):
        url = (item.findtext("link") or "").strip()
        try:
            parsed = urlsplit(url)
        except ValueError:
            continue
        if parsed.scheme in ("http", "https") and parsed.hostname and (item.findtext("title") or "").strip():
            links.add(url)
        if len(links) == 50:
            break
    if not links:
        raise ValueError("No usable headlines")
    return links


def poll(db, fetcher, publish, now):
    failures = 0
    for team in TEAMS:
        try:
            links = fetcher(team)
            if not links:
                raise ValueError("Empty feed")
            with db:
                # Commit only after successful delivery to FCM. Retries are safe on Android.
                known = {r[0] for r in db.execute("SELECT url FROM seen WHERE team=?", (team,))}
                fresh = links - known
                if known and fresh:
                    publish(team)
                db.executemany("INSERT OR REPLACE INTO seen VALUES (?,?,?)",
                               ((team, url, now) for url in links))
                db.execute("DELETE FROM seen WHERE team=? AND last_seen < ?", (team, now - 14 * 86400))
            logging.info("%s %s", team, f"{len(fresh)} new" if known else "baseline saved")
        except Exception as exc:
            # Keep the other feed running. Do not log auth errors or credentials verbatim.
            logging.error("%s check failed (%s)", team, type(exc).__name__)
            failures += 1
    return failures


def connect(path):
    db = sqlite3.connect(path)
    db.execute("CREATE TABLE IF NOT EXISTS seen "
               "(team TEXT, url TEXT, last_seen INTEGER, PRIMARY KEY(team,url))")
    return db


def firebase_sender():
    import firebase_admin
    from firebase_admin import messaging

    firebase_admin.initialize_app()

    def send(team):
        message = messaging.Message(
            topic="news_" + team.lower(),
            data={"kind": "feed_changed", "team": team},
            android=messaging.AndroidConfig(priority="normal", ttl=timedelta(minutes=15),
                                            collapse_key="news_" + team.lower()))
        messaging.send(message)
    return send


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--send", action="store_true", help="Publish changes to FCM using ADC")
    parser.add_argument("--once", action="store_true")
    parser.add_argument("--interval", type=int, default=120, help="Seconds between checks (minimum 60)")
    args = parser.parse_args()
    if args.interval < 60:
        parser.error("Use an interval of at least 60 seconds")
    logging.basicConfig(level=logging.INFO, format="%(asctime)s %(message)s")
    publish = firebase_sender() if args.send else lambda team: logging.info("Dry run: would notify %s", team)
    db = connect("feeds.sqlite3" if args.send else "preview.sqlite3")
    try:
        while True:
            errors = poll(db, fetch, publish, int(time.time()))
            if args.once:
                return int(bool(errors))
            time.sleep(args.interval)
    finally:
        db.close()


if __name__ == "__main__":
    raise SystemExit(main())
