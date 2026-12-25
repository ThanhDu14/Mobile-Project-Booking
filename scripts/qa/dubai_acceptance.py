"""Join the fixed SC-005 corpus with Android JUnit, Deno JUnit and isolated handler results."""
import argparse
import hashlib
import json
import re
import xml.etree.ElementTree as ET
from pathlib import Path
from uuid import UUID

CORPUS = Path(__file__).resolve().parents[1] / "testdata/assistant/v2-questions.json"
FROZEN = "55eefe0910ca8eb4ae1c07e0d6bed6e635989a8523f16c98c0e65025fd754e48"
LOCAL_CLARIFY = {"search17", "search18", "availability8", "availability9", "availability11"}
JVM = {
    "AssistantSharedFixturesTest": (
        "pairedQuestionsUseEquivalentLocalCriteria",
        "off-topic and abuse fixtures never match local search or guides",
        "all 33 DIRECT and local CLARIFY v2 questions match expected criteria",
    ),
    "AssistantV23Test": (
        "localSearchKeepsStrictBoundsAndDoesNotDiscardOtherRequests",
        "keepLocationNeedsPreviousSearchAndValidBudget",
        "askOnlyForDateThenReuseBothHoursWithoutProvider",
        "ambiguousOrMixedTimeStaysInInterpretationFlow",
        "clearSlotAndUpcomingBookingQueriesWorkWithoutNetworkInterpretation",
        "busyProviderUsesOnlyResolvedTimeAndDistrictAndHonoursRetryAfter",
        "recoveryRejectsAmbiguousOrAdditionalConditions",
    ),
    "AssistantViewModelGuideTest": (
        "failureNoticesAndManualRecoveryStayInSameSession",
        "timeoutPollsOriginalRequestAndNeverChargesAnotherGeneration",
        "seven local needs across three outages bypass generation",
    ),
    "AssistantFallbackParityTest": ("fourteenFallbackAnswersMatchManualSearchAndBookings",),
    "AssistantConversationTest": ("twentyPlayerConversations",),
    "AssistantNavigationReaderTest": (
        "fifteen card safety cases guard account switch, duplicate names, stale quotes and locked courts",
    ),
    "AssistantGuideTest": ("offlineQuestionsUseReviewedContentAndNativeActions",),
}
DENO = (
    "another venue retains a known area without asking for location again",
    "a plain single suggestion after an introduction is free of invented filters",
    "V2.3 explicit slot and own upcoming bookings match Android without paid calls",
    "V2.3 slot and booking shortcuts never discard a qualifier",
    "explicit day and district survive model omissions and conflicts on playing windows",
    "a negative, alternative area or another day cannot force a district or date",
    "V2.3 resolves complete, unambiguous requests before reserving Gemini",
    "V2.3 keeps the complete model path for uncertain districts, constraints and context",
    "V2.3 allows the reservation check to finish during connection warmup but blocks COUNT",
    "V2.3 disabled config during warmup releases reservation before any paid call",
    "V2.3 abandons stalled 503 diagnostics while retaining HTTP status and Retry-After",
    "v2 fixed distribution, labels, direct pairs and required model turns",
    "unrelated or unauthorized prompts remain blocked even with pending booking context",
    "only a complete app clause of a mixed turn reaches routing",
    "the ten interpretation prompts stay eligible with the right prior context",
    "all non-guide INTERPRET player questions reach TASK routing",
    "public guide benchmark selects correct topic and navigation for at least 27/30",
)


def require(condition, message):
    if not condition:
        raise ValueError(message)


def corpus():
    raw = CORPUS.read_bytes()
    require(hashlib.sha256(raw).hexdigest() == FROZEN, "SC-005 corpus changed")
    return json.loads(raw)


def passed(root, names):
    for name in names:
        cases = [case for case in root.iter("testcase") if case.get("name") == name]
        require(len(cases) == 1 and not any(cases[0].find(tag) is not None
                for tag in ("failure", "error", "skipped")), f"Missing or unsuccessful test: {name}")


def verify_offline(jvm, deno):
    passed(ET.parse(deno).getroot(), DENO)
    for suite, names in JVM.items():
        root = ET.parse(jvm / f"TEST-com.example.booking_app.feature.assistant.{suite}.xml").getroot()
        passed(root, names)
        if suite == "AssistantGuideTest":
            # The test itself allows three misses. Read the actual IDs instead of awarding 30.
            matches = re.findall(r"offline guide misses=\[([^\]]*)\]", root.findtext("system-out", ""))
            require(len(matches) == 1, "Missing guide detail")
            misses = matches[0].split(", ") if matches[0] else []
            valid = {q["id"] for q in corpus() if q["route"] == "GUIDE"}
            require(len(misses) == len(set(misses)) and set(misses) <= valid, "Invalid guide misses")
    return set(misses)


def verify_events(questions, events):
    expected = [q for q in questions if q["route"] in {"INTERPRET", "GEMINI"} or
                (q["route"] == "CLARIFY" and q["id"] not in LOCAL_CLARIFY)]
    require(len(events) == len(expected) == 42, "Need the complete 42-row handler run")
    seen = set()
    misses = set()
    for q, event in zip(expected, events):
        key = q["id"]
        require(key == event.get("id"), f"Missing, reordered or duplicate event at {key}")
        support = event.get("support")
        require(isinstance(support, str) and str(UUID(support)) == support and support not in seen,
                f"Missing or repeated support ID at {key}")
        seen.add(support)
        count, generate = event["count"], event["generate"]
        require(type(count) is int and type(generate) is int and 0 <= generate <= count <= 1,
                f"Unexpected call count at {key}")
        source = event["source"]
        require(source in ("GENERATED", "FAILED", "FIXED", "CACHE", "REPLAY"), f"Bad source for {key}")
        for field in ("intent", "missing", "diagnostic", "stage"):
            require(re.fullmatch("[A-Za-z_0-9]{0,48}", event.get(field, "")), f"Unsafe {field} at {key}")
        if event.get("status") is not None:
            require(type(event["status"]) is int and 100 <= event["status"] <= 599, f"Bad HTTP code at {key}")
        generated = source == "GENERATED" and generate == 1 and event["stage"] == "VALIDATE"
        local = source in ("CACHE", "FIXED") and count == 0 and q["route"] != "GEMINI"
        require(type(event["match"]) is bool and type(event["ok"]) is bool,
                f"Missing criteria at {key}")
        ok = event["match"] and (generated or local)
        require(event["ok"] == ok, f"Inconsistent verdict at {key}")
        if not ok:
            misses.add(key)
    return misses


def report(events, guide_misses):
    rows = corpus()
    misses = verify_events(rows, events) | guide_misses
    def score(items):
        return sum(q["id"] not in misses for q in items)
    players = [q for q in rows if q["group"] in ("search", "suggest", "availability", "bookings", "follow")]
    guides = [q for q in rows if q["route"] == "GUIDE"]
    mandatory = [q for q in rows if q["route"] == "GEMINI"]
    ok = score(players) >= 76 and score(guides) >= 27 and score(mandatory) == 10
    sources = {source: sum(e["source"] == source for e in events)
               for source in ("FIXED", "CACHE", "GENERATED", "REPLAY", "FAILED")}
    lines = [
        "# SC-005 · DuBai V2.3",
        "",
        f"**{'Đủ ngưỡng theo lớp' if ok else 'Chưa đạt'}**. Người chơi {score(players)}/80, "
        f"hướng dẫn {score(guides)}/30, kiểm tra từ chối và tách ý 40/40. "
        f"Câu bắt buộc có kết quả Gemini mới {score(mandatory)}/10.",
        "",
        "Dùng 33 câu trực tiếp, 5 câu hỏi lại và 30 hướng dẫn ở lớp Android. "
        "Deno kiểm tra từ chối 30 câu và tách phần hợp lệ của 10 câu trộn ý. "
        "42 câu còn lại được đối chiếu qua handler với dữ liệu thử. "
        "Tổng hợp theo lớp không chứng minh 150 thao tác trọn luồng trên điện thoại.",
        "",
        "Với câu gợi ý số lượng, đổi sân hoặc so giá, handler chỉ xác minh ý định và tiêu chí trả về. "
        "Việc giới hạn, loại thẻ cũ và so sánh giá do Android thực hiện. "
        "Câu bắt buộc Gemini cần đúng nội dung, VALIDATE, GENERATED và một lần đếm, một lần sinh.",
        "",
        "Trong 42 lượt qua handler, " + ", ".join(f"{n} {k}" for k, n in sources.items() if n)
        + f". Tổng số lần gọi là {sum(e['count'] for e in events)} COUNT và "
        + f"{sum(e['generate'] for e in events)} GENERATE. "
        "Các ca dự phòng trên Android được kiểm tra riêng và không thay thế kết quả Gemini.",
        "",
        "| Phân loại | Nhóm | Đạt | Chưa đạt |",
        "|---|---|---:|---|",
    ]
    for field, label in [("group", "Nhu cầu"), ("route", "Luồng"), ("labels", "Nhãn")]:
        def values(row):
            return (row[field] or ["plain"]) if field == "labels" else [row[field]]
        for key in sorted({value for row in rows for value in values(row)}):
            group = [row for row in rows if key in values(row)]
            failed = ", ".join(q["id"] for q in group if q["id"] in misses)
            lines.append(f"| {label} | {key} | {score(group)}/{len(group)} | {failed or '—'} |")
    lines += ["", "## Kiểm tra hồi quy liên quan", "",
              "Công cụ đã xác nhận các ca JUnit về lỗi, tra cứu cùng mã, bảy nhu cầu trong ba "
              "trạng thái gián đoạn, đối chiếu 14 câu với dữ liệu, 20 hội thoại và 15 ca thẻ. "
              "Các kết quả này tách khỏi 150 câu, chưa thay thế đo trên thiết bị hoặc hậu kiểm sau phát hành.",
              "", "## Đối chiếu 42 lượt qua handler", "",
              "| ID | Nguồn | COUNT / GENERATE | Kết quả | Mã đối chiếu |", "|---|---|---:|---|---|"]
    for e in events:
        why = e.get("diagnostic") or e.get("missing") or e.get("intent") or "Thiếu bằng chứng"
        if e.get("status"):
            why = f"HTTP {e['status']}"
        result = "Đạt" if e["ok"] else f"Trượt ({why})"
        lines.append(f"| {e['id']} | {e['source']} | {e['count']} / {e['generate']} | {result} | {e['support']} |")
    return "\n".join(lines) + "\n", ok


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for key in ("jvm", "deno", "live", "report"):
        parser.add_argument("--" + key, required=True, type=Path)
    args = parser.parse_args()
    events = [json.loads(line) for line in args.live.read_text().splitlines()]
    text, ok = report(events, verify_offline(args.jvm, args.deno))
    with args.report.open("x", encoding="utf-8") as output:
        output.write(text)
    print(text.splitlines()[2])
    raise SystemExit(0 if ok else 1)
