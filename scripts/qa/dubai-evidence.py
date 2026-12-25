"""Join only the instrumented run's public correlation IDs, never dump the device log."""
import argparse
import json
import re
import statistics
import subprocess
from collections import Counter
from pathlib import Path
from uuid import UUID


def require(condition, description):
    if not condition:
        raise SystemExit("FAIL: " + description)


def verify(mode, server, device, completed, report=None):
    full_sample = mode in ("wifi", "loopback50")
    if full_sample:
        link = "wifi" if mode == "wifi" else "loopback"
        require(all(row.get("link") == link for row in server), "missing or mismatched transport")
    expected = ["G1", "S1", "G2", "S2"] * (5 if full_sample else 1)
    usage = [row for row in server if row.get("probe") == "USAGE"]
    require(all(row["count"] == row["generate"] == 0 for row in usage), "generation during usage check")
    events = [row for row in server if row.get("probe") != "USAGE"]
    require([row["probe"] for row in events] == expected, "incomplete or reordered probes")
    ids = {row["supportId"] for row in events}
    require(len(ids) == len(expected), "duplicate supportId")
    pids = {pid for pid, data in device if data.get("support") in ids}
    require(len(pids) == 1, "missing or ambiguous instrumentation PID")
    rows = [data for pid, data in device if pid in pids]
    turns = [item for item in rows if "local" in item]
    frames = [item for item in rows if "group" in item]
    failures = [item["failed"] for item in rows if "failed" in item]
    if failures:
        print("Failed provider probes (zero-based):", ", ".join(failures))
        # The QA host sends one turn at a time. A failed frame may omit the
        # support ID, so only use its immediately preceding correlated turn.
        adjacent = {
            turn["support"]: frame for turn, frame in zip(rows, rows[1:])
            if "local" in turn and "group" in frame and frame.get("frame") == "true"
            and frame.get("support", turn["support"]) == turn["support"]
        }
        for i, event in enumerate(events):
            if str(i) in failures:
                support = event["supportId"]
                turn = next((t for t in turns if t.get("support") == support), {})
                frame = adjacent.get(support, {})
                print(event["probe"], event.get("stage"), event.get("diagnostic"),
                      "handler_ms", event.get("ms"), "display", turn.get("display"),
                      "frame_ms", frame.get("ms"), "recovered", frame.get("recovered"),
                      "generate_budget_ms", event.get("generateBudgetMs"),
                      "headers_ms", event.get("generateHeadersMs"))
        print("observed displays", dict(Counter(t["display"] for t in turns)))
        raise SystemExit("FAIL: failed device probe")
    require(completed, "missing instrumentation result")
    groups = (["direct"] * 3 + ["follow", "fallback", "fallback"]) * 5 if full_sample else []
    groups.extend("GUIDE" if probe.startswith("G") else "SEARCH" for probe in expected)
    require([item["group"] for item in frames] == groups, "unexpected frame sequence")
    require(len(turns) == len(frames) == len({item["local"] for item in turns}), "turn mismatch")
    results = []
    sequence = iter(events)
    table = [
        "| STT | Nhóm | Nguồn / hiển thị | Kết nối | COUNT | GENERATE | Handler | Khung hình | supportId |",
        "|---:|---|---|---:|---:|---:|---:|---:|---|",
    ]
    for index, (turn, frame) in enumerate(zip(turns, frames), 1):
        event = {}
        group = frame["group"]
        elapsed = int(frame["ms"])
        require(UUID(turn["local"]).version == 4, "bad localId")
        require(frame["correct"] == "true" and 0 < elapsed <= 10000, "wrong result or deadline")
        require(frame.get("frame") == "true", "no committed frame")
        if group in ("SEARCH", "GUIDE"):
            event = next(sequence)
            support = event["supportId"]
            require(UUID(support).version == 4 and frame["support"] == turn["support"] == support, "correlation")
            require(event["live"] == (mode != "fake") and event["stage"] == "VALIDATE", "stage")
            require(event["count"] == event["generate"] == 1 and event["outcome"] == group, "provider")
            require(event["source"] == turn["source"] == "GENERATED" and turn["display"] == "MODEL", "source")
            results.append((event["probe"], turn["local"], support, event["ms"], elapsed))
        else:
            display = "FALLBACK" if group == "fallback" else "DIRECT"
            require(turn["support"] == "null" and turn["source"] == "DIRECT" and
                    turn["display"] == display, "unexpected local routing")
        if report:
            timing = [event.get(k) for k in ("connectMs", "countMs", "generateMs", "ms")]
            require(all(t is None or (type(t) is int and t >= 0) for t in timing), "bad timing")
            cells = " | ".join("—" if t is None else str(t) for t in timing)
            table.append(f"| {index} | {group} | {turn['source']} / {turn['display']} | "
                         f"{cells} | {elapsed} | {event.get('supportId', '—')} |")
    if report:
        with report.open("x", encoding="utf-8") as output:
            output.write("# DuBai V2.3 · " + mode + " (ms)\n\n")
            if mode == "loopback50":
                output.write("Đo qua ADB reverse. Không dùng để nghiệm thu Wi-Fi SC-004.\n\n")
            output.write("\n".join(table) + "\n")
    print("mode", mode, "verified", len(turns), dict(Counter(groups)))
    for group in dict.fromkeys(groups):
        times = [int(row["ms"]) for row in frames if row["group"] == group]
        print(group, "min/median/max ms", min(times), statistics.median(times), max(times))
    for row in results:
        print(*row)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("mode", choices=["fake", "live", "wifi", "loopback50"])
    parser.add_argument("log", type=Path)
    parser.add_argument("--report", type=Path, help="New Markdown file for a fully verified run")
    args = parser.parse_args()
    lines = args.log.read_text().splitlines()
    server = [json.loads(line) for line in lines if line.startswith('{"live":')]
    raw = subprocess.check_output(["adb", "logcat", "-d", "-v", "threadtime", "-s", "DuBai:D", "DuBaiQA:I"],
                                  text=True, errors="replace")
    device = []
    for line in raw.splitlines():
        match = re.search(r"\s(\d+)\s+\d+\s+[DI]\s+DuBai(?:QA)?\s*:\s+(.*)", line)
        if match:
            device.append((match[1], dict(re.findall(r"(\w+)=([^ ]+)", match[2]))))
    verify(args.mode, server, device, any(line.strip() == "OK (1 test)" for line in lines), args.report)
