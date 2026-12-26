import unittest
from pathlib import Path
from tempfile import TemporaryDirectory

from dubai_field import TURNS, read, score_people, score_turns


class FieldTests(unittest.TestCase):
    def test_nearest_rank_and_deadline(self):
        fast = ("1", "4G", "10000", "answer")
        slow = ("2", "4G", "15000", "unavailable")
        self.assertEqual(score_turns([fast]*48 + [slow]*2), (10000, 15000, 0, True))
        self.assertFalse(score_turns([fast]*47 + [slow]*3)[-1])
        self.assertFalse(score_turns([fast]*49 + [("50", "4G", "15001", "answer")])[-1])
        self.assertFalse(score_turns([fast]*49 + [("50", "4G", "9000", "no_response")])[-1])

    def test_incomplete_or_wrong_network(self):
        with self.assertRaises(ValueError):
            score_turns([])
        with self.assertRaises(ValueError):
            score_turns([("1", "wifi", "500", "answer")]*50)

    def test_group(self):
        done = ("1", "1", "1", "1", "1", "300")
        late = (*done[:-1], "301")
        missed = ("2", "1", "1", "0", "1", "100")
        self.assertEqual(score_people([done]*4 + [late]), (4, True))
        self.assertEqual(score_people([done]*3 + [late, missed]), (3, False))
        with self.assertRaises(ValueError):
            score_people([done]*4)
        with self.assertRaises(ValueError):
            score_people([done]*4 + [("5", "0", *done[2:])])

    def test_duplicate_and_private_columns(self):
        with TemporaryDirectory() as folder:
            path = Path(folder) / "sample.csv"
            for text in (TURNS + ",email", TURNS + "\n1,4G,1,answer\n1,4G,2,answer"):
                path.write_text(text, encoding="utf-8")
                with self.assertRaises(ValueError):
                    read(path, TURNS)
