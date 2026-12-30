"""Score an observed DuBai 023 field session. Never infer real-world evidence from fixtures."""
import argparse
import csv
from pathlib import Path

TURNS = "turn,network,elapsed_ms,outcome"
PEOPLE = "participant,uncoached,guide,choose_time,week,elapsed_s"


def read(path, header):
    with path.open(encoding="utf-8-sig", newline="") as stream:
        reader = csv.reader(stream, strict=True)
        fields = header.split(",")
        if next(reader, None) != fields:
            raise ValueError("Unexpected columns")
        rows = list(reader)
    for i, row in enumerate(rows, 1):
        if len(row) != len(fields) or row[0] != str(i):
            raise ValueError("Use consecutive anonymous row numbers starting at 1")
    return rows


def duration(value):
    if not value.isascii() or not value.isdecimal() or int(value) <= 0:
        raise ValueError("Duration must be a positive integer")
    return int(value)


def score_turns(rows):
    if len(rows) < 50:
        raise ValueError("SC-006 requires at least 50 turns")
    times = []
    for _, link, elapsed, result in rows:
        if link != "4G" or result not in {"answer", "unavailable", "no_response"}:
            raise ValueError("Expected 4G and a valid outcome")
        times.append(duration(elapsed))
    p95 = sorted(times)[(95 * len(times) - 1) // 100]
    missing = sum(row[3] == "no_response" for row in rows)
    return p95, max(times), missing, p95 <= 10000 and max(times) <= 15000 and not missing


def score_people(rows):
    if len(rows) < 5:
        raise ValueError("SC-007 requires at least five uncoached participants")
    successes = 0
    for _, uncoached, guide, choose, week, elapsed in rows:
        if uncoached != "1" or not {guide, choose, week} <= {"0", "1"}:
            raise ValueError("Expected uncoached participants and binary task results")
        successes += duration(elapsed) <= 300 and guide == choose == week == "1"
    return successes, successes >= 4


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("turns", type=Path)
    parser.add_argument("participants", type=Path)
    args = parser.parse_args()
    try:
        turns = read(args.turns, TURNS)
        people = read(args.participants, PEOPLE)
        p95, longest, missing, latency = score_turns(turns)
        count, completion = score_people(people)
    except (ValueError, OSError, csv.Error) as exc:
        parser.error(str(exc))
    print(f"SC-006 n={len(turns)} p95={p95}ms max={longest}ms missing={missing} pass={latency}")
    print(f"SC-007 completed={count}/{len(people)} pass={completion}")
    raise SystemExit(0 if latency and completion else 1)
