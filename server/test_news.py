import unittest
from unittest.mock import Mock, patch
from xml.etree.ElementTree import ParseError

import news


class MonitorTests(unittest.TestCase):
    def setUp(self):
        self.db = news.connect(":memory:")
        self.addCleanup(self.db.close)
        self.sent = []
        self.feeds = {team: {"original"} for team in news.TEAMS}

    def run_poll(self, publish=None):
        return news.poll(self.db, self.feeds.get, publish or self.sent.append, 123)

    def test_silent_baseline_and_replay_after_removal(self):
        self.run_poll()
        self.feeds["BENGALS"] = {"a", "b"}
        self.run_poll()
        self.feeds["BENGALS"] = {"original", "b"}
        self.run_poll()
        self.assertEqual(["BENGALS"], self.sent)

    def test_failure_retries_only_failed_team(self):
        self.run_poll()
        self.feeds = {team: {"new"} for team in news.TEAMS}

        def flaky(team):
            if team == "BENGALS":
                raise OSError()
            self.sent.append(team)

        with self.assertLogs(level="ERROR"):
            self.assertEqual(1, self.run_poll(flaky))
        self.assertEqual(0, self.run_poll())
        self.assertEqual(["SEAHAWKS", "BENGALS"], self.sent)

    def test_unavailable_feed_keeps_previous_state(self):
        self.run_poll()
        self.feeds["SEAHAWKS"] = set()
        with self.assertLogs(level="ERROR"):
            self.run_poll()
        self.feeds["SEAHAWKS"] = {"new"}
        self.run_poll()
        self.assertEqual(["SEAHAWKS"], self.sent)

    @staticmethod
    def rss(title, url):
        return (f"<rss><channel><item><title>{title}</title><link>{url}</link>"
                "<pubDate>Sun, 27 Dec 2026 16:34:11 EST</pubDate></item></channel></rss>")

    def test_existing_google_history_seeds_publishers_then_coalesces_changes(self):
        self.run_poll()
        club = "https://www.seahawks.com/news/game"
        espn = "https://www.espn.com/nfl/story/_/id/123"
        feeds = {news.SEA: self.rss("Game", club), news.ESPN: self.rss("Seahawks win", espn)}

        def check():
            return news.poll(self.db, self.feeds.get, self.sent.append, 1798410600, direct=True)

        with patch.object(news, "download", side_effect=feeds.__getitem__):
            self.assertEqual(0, check())
            self.assertEqual([], self.sent)
            feeds[news.SEA] = self.rss("Practice", club + "-2")
            feeds[news.ESPN] = self.rss("Seahawks injury", espn + "4")
            check()
            check()
            self.assertEqual(["SEAHAWKS"], self.sent)
            feeds[news.SEA] = "<bad>"
            self.feeds["BENGALS"] = {"next"}
            with self.assertLogs(level="ERROR"):
                self.assertEqual(1, check())
            self.assertEqual(["SEAHAWKS", "BENGALS"], self.sent)
            feeds[news.SEA] = self.rss("Roster", club + "-3")
            check()
            self.assertEqual(["SEAHAWKS", "BENGALS", "SEAHAWKS"], self.sent)

    def test_league_excludes_unrelated_unsafe_and_stale_items(self):
        link = "https://www.espn.com/nfl/story/_/id/123"
        xml = self.rss("Bengals injury", link)

        def read(data):
            return news.publisher_links(data, "BENGALS", news.ESPN, 1798410600)

        self.assertEqual({link}, read(xml))
        self.assertFalse(read(xml.replace("Bengals", "Seahawks")))
        for bad in (xml.replace("2026", "2020"),
                    xml.replace("espn.com", "espn.com.invalid"), xml.replace("story", "game")):
            with self.assertRaises(ValueError):
                read(bad)

    def test_empty_team_baseline_allows_first_relevant_league_hint(self):
        url = "https://www.espn.com/nfl/story/_/id/123"
        feeds = {news.SEA: self.rss("Practice", "https://www.seahawks.com/news/practice"),
                 news.ESPN: self.rss("Chiefs win", url)}
        with patch.object(news, "download", side_effect=feeds.__getitem__):
            for title in ("Chiefs win", "Bengals win", "Bengals win"):
                feeds[news.ESPN] = self.rss(title, url)
                news.poll(self.db, self.feeds.get, self.sent.append, 1798410600, direct=True)
        self.assertEqual(["BENGALS"], self.sent)

    def test_fcm_signal_has_matching_topic_and_no_notification_payload(self):
        admin = Mock()
        with patch.dict("sys.modules", {"firebase_admin": admin}):
            news.firebase_sender()("BENGALS")
        payload = admin.messaging.Message.call_args.kwargs
        self.assertEqual("news_bengals", payload["topic"])
        self.assertEqual({"team": "BENGALS", "kind": "feed_changed"}, payload["data"])
        self.assertNotIn("notification", payload)
        admin.messaging.send.assert_called_once_with(admin.messaging.Message.return_value)

    def test_only_valid_unique_story_links(self):
        item = "<item><title>Story</title><link>https://example.org/news</link></item>"
        bad = item.replace("example.org", "[invalid")
        rss = "<rss>" + bad + item * 2 + item.replace("https:", "file:") + "</rss>"
        self.assertEqual({"https://example.org/news"}, news.parse(rss))
        with self.assertRaises(ValueError):
            news.parse("<rss/>")
        with self.assertRaises(ParseError):
            news.parse("<rss>")
