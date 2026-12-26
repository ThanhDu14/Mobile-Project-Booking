"""Read a complete MapPerformanceTest log from stdin and print the SC-001 table."""
import statistics
import sys

results = {}
active = None
for line in sys.stdin:
    parts = line.strip().split()
    if not parts:
        continue
    if parts[0] == "start" and len(parts) == 3:
        if active is not None:
            sys.exit("Overlapping scenarios")
        active = tuple(map(int, parts[1:]))
        reads = 0
    elif active and parts[0].startswith("sharedSearchReads="):
        reads = max(reads, int(parts[0].split("=")[1]))
    elif parts[0] == "end" and len(parts) == 5:
        key = tuple(map(int, parts[1:3]))
        first, last = map(int, parts[3:])
        if key != active or key in results or not reads or not 0 <= first <= last:
            sys.exit(f"Invalid sample {key}")
        results[key] = first, last, reads
        active = None

if active or set(results) != {(i, j) for i in range(20) for j in range(6)}:
    sys.exit(f"Expected 120 samples, got {len(results)}")
print("| Kịch bản | Đầu p50/p95 (ms) | Cuối p50/p95 (ms) | Đọc min–max |")
print("|---|---:|---:|---:|")
for j, name in enumerate(["Q10", "Q10 có giờ", "Q10 có cache", "Q3", "Q12", "Gần P1"]):
    a, b, c = zip(*(results[i, j] for i in range(20)))
    print(f"| {j+1}. {name} | {statistics.median(a):g}/{sorted(a)[18]} "
          f"| {statistics.median(b):g}/{sorted(b)[18]} | {min(c)}–{max(c)} |")
