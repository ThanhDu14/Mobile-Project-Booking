import json
import unittest
from unittest.mock import patch

from dubai_postrelease import main, summary


def row(key, status=200, version=50, function="test", worker=None, **fields):
    return {
        "log_attributes": {"request_id": key, "execution_id": worker or key,
                           "response.status_code": str(status), "version": version,
                           "function_id": function},
        "event_message": json.dumps({
            "feature": "023", "supportId": "private", "source": "GENERATED",
            "stage": "VALIDATE", "outcome": "SEARCH", "countRequests": 1,
            "generations": 1, **fields,
        }),
    }


class PostreleaseTest(unittest.TestCase):
    def test_reverse_order_and_unattributed_http(self):
        events = [row("b"), row("a", outcome="USAGE", source="FIXED", stage="CONFIG",
                                countRequests=0, generations=0, supportId="second")]
        result = summary(events, [row("a"), row("b", 503), row("c")], "test", 50)
        self.assertEqual(result["singleton_pairs_in_window"], {"HTTP 503 generated_search count=1 generate=1": 1,
                                            "HTTP 200 usage count=0 generate=0": 1})
        self.assertEqual(result["unattributed_http"], 1)
        self.assertEqual(result["unique_support_ids"], 2)
        self.assertNotIn("private", str(result))

    def test_no_matching_by_time_version_or_worker(self):
        result = summary([row("a"), row("b", feature="022"), row("c", version=49)],
                         [row("a", version=49), row("a", function="other"), row("b")],
                         "test", 50)
        self.assertEqual(result["unmatched_023"], 1)
        self.assertEqual(result["unattributed_http"], 1)
        self.assertFalse(result["singleton_pairs_in_window"])

    def test_unknown_values_do_not_leak_or_count_as_zero(self):
        event = row("a", outcome="private", generations="private")
        result = summary([event], [row("a")], "test", 50)
        self.assertEqual(result["singleton_pairs_in_window"], {"HTTP 200 other_023 calls=unknown": 1})
        self.assertNotIn("private", str(result))

    def test_warm_worker_reuses_first_request_id(self):
        events = [row("a", worker="warm"), row("a", worker="warm", supportId="second")]
        edges = [row("a", worker="warm"), row("b", worker="warm", status=503)]
        for subset in [events, events[:1]]:
            result = summary(subset, edges, "test", 50)
            self.assertFalse(result["singleton_pairs_in_window"])
            self.assertEqual(result["unmatched_023"], len(subset))
            self.assertEqual(result["unattributed_http"], 2)
            self.assertEqual(result["events_023"]["generated_search count=1 generate=1"], len(subset))

    def test_mismatched_worker_or_reused_key_never_pairs(self):
        for events in [[row("a", worker="other")], [row("a"), row("a", worker="other")]]:
            result = summary(events, [row("a")], "test", 50)
            self.assertFalse(result["singleton_pairs_in_window"])

    def test_duplicate_or_missing_key_is_ambiguous(self):
        for edges in ([row("a"), row("a")], [row(None)]):
            with self.assertRaises(ValueError):
                summary([], edges, "test", 50)

    @patch("dubai_postrelease.read")
    def test_truncated_window_is_rejected(self, read):
        read.side_effect = [[{"slug": "ai-search-parse", "id": "test"}], [row("a")] * 1000]
        with patch("sys.argv", ["audit", "--version", "50", "--start", "2026-12-27T10:00:00Z",
                                "--end", "2026-12-27T11:00:00Z"]), patch("sys.stderr"):
            with self.assertRaises(SystemExit) as error:
                main()
            self.assertEqual(error.exception.code, 2)
