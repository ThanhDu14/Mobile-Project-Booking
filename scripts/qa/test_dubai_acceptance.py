import unittest
import xml.etree.ElementTree as ET
from uuid import uuid4

from dubai_acceptance import LOCAL_CLARIFY, corpus, passed, report


class AcceptanceTest(unittest.TestCase):
    def setUp(self):
        self.events = [
            dict(id=row["id"], support=str(uuid4()), source="GENERATED", count=1, generate=1,
                 ok=True, match=True, stage="VALIDATE")
            for row in corpus()
            if row["route"] in ("GEMINI", "INTERPRET") or
            (row["route"] == "CLARIFY" and row["id"] not in LOCAL_CLARIFY)
        ]

    def test_boundary_and_guide_misses(self):
        for key in ("search3", "search4", "search5", "search6"):
            next(e for e in self.events if e["id"] == key).update(match=False, ok=False)
        guides = {"guide1", "guide2", "guide3"}
        text, ok = report(self.events, guides)
        self.assertTrue(ok)
        self.assertIn("76/80", text)
        self.assertIn("27/30", text)
        self.assertFalse(report(self.events, guides | {"guide4"})[1])
        next(e for e in self.events if e["id"] == "search22").update(match=False, ok=False)
        self.assertFalse(report(self.events, guides)[1])

    def test_cache_does_not_replace_required_generation(self):
        item = next(e for e in self.events if e["id"] == "suggest12")
        item.update(count=0, generate=0, source="CACHE", ok=False)
        self.assertFalse(report(self.events, set())[1])
        item["ok"] = True
        with self.assertRaises(ValueError):
            report(self.events, set())

    def test_fixed_clarification_and_timeout_keep_their_own_verdicts(self):
        next(e for e in self.events if e["id"] == "search30").update(
            source="FIXED", count=0, generate=0, stage="FIXED")
        self.events[0].update(ok=False, match=False, diagnostic="TIMEOUT", source="FAILED")
        text, _ = report(self.events, set())
        self.assertIn("79/80", text)
        self.assertIn("9/9", text)
        self.assertIn("Trượt (TIMEOUT)", text)

    def test_provider_errors_are_visible_even_when_overall_player_threshold_is_met(self):
        for event in self.events:
            if event["id"] in {"availability5", "availability13", "bookings6", "follow10"}:
                event.update(ok=False, match=False, source="FAILED", status=503, stage="GENERATE")
            if event["id"] == "suggest15":
                event.update(count=0, generate=0, source="FIXED", stage="BUDGET")
        text, ok = report(self.events, set())
        self.assertFalse(ok)
        self.assertIn("76/80", text)
        self.assertIn("8/10", text)
        self.assertIn("1 FIXED, 37 GENERATED, 4 FAILED", text)
        self.assertIn("41 COUNT và 41 GENERATE", text)
        self.assertEqual(4, text.count("Trượt (HTTP 503)"))

    def test_partial_repeat_and_duplicate_calls_fail_closed(self):
        with self.assertRaises(ValueError):
            report(self.events[:-1], set())
        for override in (dict(generate=2), dict(support=self.events[1]["support"]),
                         dict(id=self.events[1]["id"]), dict(match="false")):
            with self.subTest(override=override), self.assertRaises(ValueError):
                report([dict(self.events[0], **override), *self.events[1:]], set())

    def test_no_missing_skipped_or_failing_xml_evidence(self):
        for inner in ("<failure/>", "<error/>", "<skipped/>"):
            with self.assertRaises(ValueError):
                passed(ET.fromstring(f'<testsuite><testcase name="A">{inner}</testcase></testsuite>'), ["A"])
        with self.assertRaises(ValueError):
            passed(ET.fromstring("<testsuite/>"), ["A"])


if __name__ == "__main__":
    unittest.main()
