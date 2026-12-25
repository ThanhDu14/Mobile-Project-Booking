"""Offline contract tests for dubai-evidence.py. No adb, credentials or network."""
import contextlib
import io
import runpy
import unittest
import tempfile
from pathlib import Path
from unittest.mock import patch
from uuid import uuid4

verify = runpy.run_path(str(Path(__file__).with_name("dubai-evidence.py")))["verify"]


class EvidenceTest(unittest.TestCase):
    def setUp(self):
        self.server, self.device = self.batch()

    @staticmethod
    def batch():
        server, device = [], []
        for probe in ["G1", "S1", "G2", "S2"]:
            group = "GUIDE" if probe.startswith("G") else "SEARCH"
            support = str(uuid4())
            server.append(dict(probe=probe, supportId=support, live=True, stage="VALIDATE",
                               count=1, generate=1, source="GENERATED", outcome=group, ms=500))
            device.extend([
                ("17", dict(local=str(uuid4()), support=support, source="GENERATED", display="MODEL")),
                ("17", dict(group=group, ms="10000", correct="true", frame="true", support=support)),
            ])

        return server, device

    def check(self, completed=True):
        with contextlib.redirect_stdout(io.StringIO()):
            verify("live", self.server, self.device, completed)

    def test_complete_at_deadline_and_ignore_unrelated_process(self):
        self.device.append(("18", dict(failed="0")))
        self.check()

    def test_report_is_redacted_and_only_written_after_all_checks(self):
        self.server[0].update(connectMs=240, countMs=75, generateMs=123, extra="private")
        with tempfile.TemporaryDirectory() as tmp, contextlib.redirect_stdout(io.StringIO()):
            report = Path(tmp) / "evidence.md"
            with self.assertRaises(SystemExit):
                verify("live", self.server, self.device, False, report)
            self.assertFalse(report.exists())
            verify("live", self.server, self.device, True, report)
            content = report.read_text()
            self.assertIn("| 240 | 75 | 123 | 500 | 10000 |", content)
            self.assertNotIn("private", content)
            with self.assertRaises(FileExistsError):
                verify("live", self.server, self.device, True, report)

    def test_wrong_source_or_incomplete_frame(self):
        for field, value in [("frame", "false"), ("correct", "false"), ("ms", "10001"),
                             ("support", str(uuid4()))]:
            with self.subTest(field=field), patch.dict(self.device[-1][1], {field: value}):
                with self.assertRaises(SystemExit):
                    self.check()
        self.device[-2][1]["display"] = "FALLBACK"
        with self.assertRaises(SystemExit):
            self.check()

    def test_no_partial_instrumentation_or_replayed_generation(self):
        with self.assertRaises(SystemExit):
            self.check(completed=False)
        self.server[-1]["generate"] = 0
        with self.assertRaises(SystemExit):
            self.check()

    def test_wifi_split_and_unexpected_local_fallback(self):
        server, device = [], []
        for group in (["direct"] * 3 + ["follow", "fallback", "fallback"]) * 5:
            display = "FALLBACK" if group == "fallback" else "DIRECT"
            device.extend([
                ("17", dict(local=str(uuid4()), support="null", source="DIRECT", display=display)),
                ("17", dict(group=group, ms="80", correct="true", frame="true")),
            ])
        for _ in range(5):
            events, turns = self.batch()
            server.extend(events)
            device.extend(turns)
        with contextlib.redirect_stdout(io.StringIO()):
            with self.assertRaises(SystemExit):
                verify("wifi", server, device, True)
            for event in server:
                event["link"] = "loopback"
            with tempfile.TemporaryDirectory() as tmp:
                report = Path(tmp) / "loopback50.md"
                verify("loopback50", server, device, True, report)
                self.assertIn("Không dùng để nghiệm thu Wi-Fi", report.read_text())
            with self.assertRaises(SystemExit):
                verify("wifi", server, device, True)
            for event in server:
                event["link"] = "wifi"
            verify("wifi", server, device, True)
            with self.assertRaises(SystemExit):
                verify("loopback50", server, device, True)
            device[0][1]["display"] = "FALLBACK"
            with self.assertRaises(SystemExit):
                verify("wifi", server, device, True)

    def test_failure_reports_actual_fallback_without_borrowing_a_later_frame(self):
        self.device[0][1].update(display="FALLBACK", source="FAILED")
        self.device[1][1].update(correct="false", ms="2557")
        del self.device[1][1]["support"]
        self.device.insert(2, ("17", dict(failed="0")))
        with contextlib.redirect_stdout(io.StringIO()) as log, self.assertRaises(SystemExit):
            verify("live", self.server, self.device, False)
        self.assertIn("display FALLBACK frame_ms 2557", log.getvalue())
        del self.device[1]
        with contextlib.redirect_stdout(io.StringIO()) as log, self.assertRaises(SystemExit):
            verify("live", self.server, self.device, False)
        self.assertIn("display FALLBACK frame_ms None", log.getvalue())

    def test_recovered_timeout_is_not_counted_as_model_success(self):
        self.server[1].update(stage="GENERATE", diagnostic="TIMEOUT", generateBudgetMs=6500,
                              source="FAILED", outcome="MODEL_TIMEOUT")
        self.device[2][1].update(display="FALLBACK", source="FAILED")
        self.device[3][1].update(correct="false", recovered="true", ms="7450")
        self.device.insert(4, ("17", dict(failed="1")))
        with contextlib.redirect_stdout(io.StringIO()) as log, self.assertRaises(SystemExit):
            verify("live", self.server, self.device, False)
        self.assertIn("frame_ms 7450 recovered true", log.getvalue())
        self.assertIn("generate_budget_ms 6500 headers_ms None", log.getvalue())

    def test_mixed_processes_and_duplicate_turns(self):
        self.device[-1] = ("18", self.device[-1][1])
        with self.assertRaises(SystemExit):
            self.check()
        self.device[-1] = ("17", self.device[-1][1])
        self.device[-2][1]["local"] = self.device[0][1]["local"]
        with self.assertRaises(SystemExit):
            self.check()


if __name__ == "__main__":
    unittest.main()
