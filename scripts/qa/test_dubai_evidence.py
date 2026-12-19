"""Offline contract tests for dubai-evidence.py. No adb, credentials or network."""
import contextlib
import io
import runpy
import unittest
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
            verify("wifi", server, device, True)
            device[0][1]["display"] = "FALLBACK"
            with self.assertRaises(SystemExit):
                verify("wifi", server, device, True)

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
