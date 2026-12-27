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
