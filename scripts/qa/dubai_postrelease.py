"""Read-only T052 check. Compare hosted function events in memory, never print raw logs."""
import argparse
from collections import Counter
from datetime import datetime, timedelta
import json
import subprocess
import sys


def summary(events, requests, function_id, version):
    def selected(row):
        attrs = row["log_attributes"]
        return (attrs.get("function_id") == function_id
                and str(attrs.get("version")) == str(version))

    # On a warm worker, function logs can repeat the first request_id even for
    # later requests. Only count singleton pairs in this window, never join by time.
    def identity(row):
        attrs = row["log_attributes"]
        return attrs.get("execution_id"), attrs.get("request_id")

    workers = Counter()
    edges = {}
    for row in filter(selected, requests):
        attrs = row["log_attributes"]
        key = attrs.get("request_id")
        if not key or key in edges:
            raise ValueError("Missing or duplicate gateway request_id")
        worker, _ = identity(row)
        workers[worker] += 1
        edges[key] = (worker, int(attrs["response.status_code"]))

    statuses = Counter(status for _, status in edges.values())
    event_workers = Counter()
    candidates = []
    event_ids = Counter()
    supported = set()
    results = Counter()
    outcomes = Counter()
    for row in filter(selected, events):
        try:
            event = json.loads(row["event_message"])
        except json.JSONDecodeError:
            continue  # Platform startup and shutdown lines.
        if not isinstance(event, dict) or event.get("feature") != "023":
            continue
        sid = event.get("supportId")
        if sid:
            supported.add(sid)
        worker, key = identity(row)
        event_workers[worker] += 1
        event_ids[key] += 1
        # Only emit predefined categories and numeric counts, even for malformed payloads.
        values = (event.get("outcome"), event.get("source"), event.get("stage"))
        if values == ("SEARCH", "GENERATED", "VALIDATE"):
            category = "generated_search"
        elif values == ("USAGE", "FIXED", "CONFIG"):
            category = "usage"
        elif values == ("UNCLEAR", "FIXED", "BUDGET"):
            category = "unclear"
        else:
            category = "other_023"
        calls = (event.get("countRequests"), event.get("generations"))
        if all(type(x) is int and x >= 0 for x in calls):
            category += f" count={calls[0]} generate={calls[1]}"
        else:
            category += " calls=unknown"
        outcomes[category] += 1
        candidates.append((worker, key, category))

    for worker, key, category in candidates:
        if (not worker or workers[worker] != 1 or event_workers[worker] != 1
                or event_ids[key] != 1 or key not in edges):
            continue
        edge_worker, status = edges[key]
        if worker == edge_worker:
            results[f"HTTP {status} {category}"] += 1
    pairs = sum(results.values())
    return {"http": dict(statuses), "events_023": dict(outcomes),
            "singleton_pairs_in_window": dict(results),
            "unique_support_ids": len(supported), "unmatched_023": len(candidates) - pairs,
            "unattributed_http": len(edges) - pairs}


def read(*args):
    data = subprocess.check_output(["supabase", *args], stderr=subprocess.DEVNULL)
    rows = json.loads(data)
    if not isinstance(rows, list):
        raise ValueError("Unexpected CLI output")
    return rows


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--version", required=True, type=int)
    parser.add_argument("--start", required=True, help="UTC YYYY-MM-DDTHH:MM:SSZ")
    parser.add_argument("--end", required=True, help="UTC YYYY-MM-DDTHH:MM:SSZ")
    args = parser.parse_args()
    try:
        start, end = (datetime.strptime(t, "%Y-%m-%dT%H:%M:%SZ")
                      for t in (args.start, args.end))
        if not timedelta(0) < end - start <= timedelta(days=1):
            parser.error("Select a positive interval of at most 24 hours")
        function, = [row for row in read("functions", "list", "-o", "json")
                     if row["slug"] == "ai-search-parse"]
        sources = []
        for name in ("functions", "function-edge"):
            rows = read("logs", "--remote", "--service", name, "--resource", function["id"],
                        "--from", args.start, "--to", args.end, "--limit", "1000",
                        "--output-format", "json")
            if len(rows) >= 1000:
                parser.error("Possible truncation. Select a shorter interval")
            sources.append(rows)
        print(json.dumps(summary(*sources, function["id"], args.version), indent=2))
    except (OSError, ValueError, TypeError, KeyError, subprocess.CalledProcessError):
        print("Cannot verify logs. Check the linked project, access and log schema.", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
