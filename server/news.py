"""Poll public team feeds. Only --send connects to Firebase."""
import argparse
import logging
import re
import sqlite3
import time
import xml.etree.ElementTree as ET
from datetime import timedelta
from email.utils import parsedate_to_datetime
from urllib.parse import urlencode, urlsplit
from urllib.request import Request, urlopen

TEAMS = {"BENGALS": "Cincinnati Bengals", "SEAHAWKS": "Seattle Seahawks"}


SEA = "https://www.seahawks.com/rss/news"
ESPN = "https://www.espn.com/espn/rss/nfl/news"


def download(url):
    request = Request(url, headers={"User-Agent": "BengalsSeahawksNews/1.9"})
    with urlopen(request, timeout=15) as response:
        body = response.read(2_000_001)
    if len(body) > 2_000_000:
        raise ValueError("Oversized feed")
    return body


def fetch(team):
    params = urlencode({"q": TEAMS[team], "hl": "en-US", "gl": "US", "ceid": "US:en"})
    return parse(download("https://news.google.com/rss/search?" + params))


def publisher_links(body, team, url, now):
    links = set()
    valid_article = False
    items = ET.fromstring(body).findall("./channel/item")
    if not items:
        raise ValueError("Empty publisher feed")
    for item in items:
        title = (item.findtext("title") or "").strip()
        link = (item.findtext("link") or "").strip()
        try:
            parsed = urlsplit(link)
            stamp = parsedate_to_datetime(item.findtext("pubDate") or "").timestamp()
        except (ValueError, TypeError, OverflowError):
            continue
        if not title or not now - 14 * 86400 <= stamp <= now + 300 or parsed.scheme != "https":
            continue
        if parsed.netloc.lower().removeprefix("www.") != urlsplit(url).hostname.removeprefix("www."):
            continue
        if url == ESPN:
            if not re.fullmatch(r"/nfl/story/_/id/[0-9]+(/.*)?", parsed.path):
                continue
            valid_article = True
            if not re.search(rf"\b{team}\b", title, re.I):
                continue
        elif team != "SEAHAWKS" or not re.fullmatch(r"/news/[^/]+/?", parsed.path):
            continue
        links.add(link)
        if len(links) == 50:
            break
    if url == ESPN and not valid_article:
        raise ValueError("No current ESPN articles")
    return links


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


def poll(db, fetcher, publish, now, *, direct=False, league=True):
    failures = 0
    # Collect independently so a publisher outage cannot roll back Google or another team.
    feeds = {team: {} for team in TEAMS}

    def collect(key, teams, read, url=None):
        nonlocal failures
        try:
            body = read()
            for team in teams:
                links = publisher_links(body, team, url, now) if url else body
                if links or url == ESPN:
                    feeds[team][team + key] = links
                else:
                    raise ValueError("Empty feed")
        except Exception as exc:
            logging.error("%s check failed (%s)", key or teams[0], type(exc).__name__)
            failures += 1

    for team in TEAMS:
        collect("", [team], lambda: fetcher(team))
    if direct:
        collect(":club", ["SEAHAWKS"], lambda: download(SEA), SEA)
        if league:
            collect(":espn", TEAMS, lambda: download(ESPN), ESPN)

    for team, sources in feeds.items():
        try:
            with db:
                changes = 0
                for key, links in sources.items():
                    known = {r[0] for r in db.execute("SELECT url FROM seen WHERE team=?", (key,))}
                    if known:
                        changes += len(links - known)
                    else:
                        logging.info("%s baseline saved", key)
                    # An empty URL marks a valid league check even with zero team matches.
                    if key.endswith(":espn"):
                        db.execute("INSERT OR REPLACE INTO seen VALUES (?, '', ?)", (key, now))
                    db.executemany("INSERT OR REPLACE INTO seen VALUES (?,?,?)",
                                   ((key, url, now) for url in links))
                    db.execute("DELETE FROM seen WHERE team=? AND last_seen < ?", (key, now - 14 * 86400))
                if changes:
                    publish(team)
                logging.info("%s %d new", team, changes)
        except Exception as exc:
            logging.error("%s delivery failed (%s)", team, type(exc).__name__)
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
        next_league = 0
        while True:
            league = time.monotonic() >= next_league
            errors = poll(db, fetch, publish, int(time.time()), direct=True, league=league)
            if league:
                next_league = time.monotonic() + 30 * 60
            if args.once:
                return int(bool(errors))
            time.sleep(args.interval)
    finally:
        db.close()


if __name__ == "__main__":
    raise SystemExit(main())
