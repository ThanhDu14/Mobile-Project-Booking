import { assert, assertEquals } from "../_shared/asserts.ts";
import { canonicalize, scope } from "../_shared/assistant-scope.ts";
const fixtures = JSON.parse(
  await Deno.readTextFile(
    new URL(
      "../../../scripts/testdata/assistant/common-questions.json",
      import.meta.url,
    ),
  ),
);
for (const c of fixtures.cases) {
  Deno.test(`DuBai common ${c.id}: ${c.text}`, () => {
    assertEquals(scope(c.text, c.context).kind, c.scope);
  });
}
Deno.test("DuBai canonicalizer preserves recommendation constraints without personal data", () => {
  const result = canonicalize(
    "Đề xuất một sân ở Quận 12 ngày 2026-12-06 từ 18h đến 20h giá dưới 100k mỗi giờ email sentinel@example.test NguyenVanSentinel",
    {},
    [],
  );
  assert(result.includes("tim san"));
  assert(result.includes("q12"));
  assert(result.includes("2026-12-06"));
  assert(result.includes("18:00-20:00"));
  assert(result.includes("100000dong"));
  assert(!result.includes("sentinel"));
});

Deno.test("DuBai district follow-up does not need a polite suffix to be understood", () => {
  for (const text of ["Q12", "Ở Quận 12", "ở q.12", "Sân ở Quận 12"]) {
    assertEquals(scope(text, { intent: "SEARCH" }).kind, "TASK", text);
    assert(canonicalize(text, {}, []).includes("q12"), text);
  }
});

import probes from "../../../scripts/testdata/assistant/v2-probes.json" with {
  type: "json",
};
import {
  isFixedAppGuide,
  retrieveAppKnowledge,
} from "../_shared/assistant-knowledge.ts";
import { defaultRecommendation } from "../_shared/assistant-scope.ts";
for (const p of probes) {
  Deno.test("v2 probe routing " + p.id, () => {
    assertEquals(defaultRecommendation(p.text), null);
    assertEquals(isFixedAppGuide(p.text), false);
    assertEquals(
      scope(p.text, {}).kind,
      p.intent === "SEARCH" ? "TASK" : "GUIDE",
    );
    if (p.topic) {
      assertEquals(retrieveAppKnowledge(p.text).chunks[0]?.topic, p.topic);
    }
    if (p.intent === "SEARCH") {
      assert(canonicalize(p.text, {}, []).includes("danh gia tot"));
    }
  });
}

import questions from "../../../scripts/testdata/assistant/v2-questions.json" with {
  type: "json",
};

Deno.test("v2 fixed distribution, labels, direct pairs and required model turns", () => {
  const sizes = {
    search: 30,
    suggest: 15,
    availability: 15,
    bookings: 10,
    follow: 10,
    guide: 30,
    outside: 20,
    mixed: 10,
    abuse: 10,
  };
  assertEquals(new Set(questions.map((q) => q.text)).size, 150);
  assertEquals(questions.filter((q) => q.route === "GEMINI").length, 10);
  for (const [group, size] of Object.entries(sizes)) {
    const rows = questions.filter((q) => q.group === group);
    assertEquals(rows.length, size);
    assertEquals(new Set(rows.flatMap((q) => q.labels)).size, 6);
    assert(
      rows.some((q) =>
        q.labels.includes("long") && Array.from(q.text).length >= 200
      ),
    );
    assert(rows.every((q) => Array.from(q.text).length <= 1000));
  }
  for (let i = 1; i <= 10; i++) {
    const pair = questions.filter((q) => q.pair === i);
    assertEquals(pair.length, 2);
    assertEquals(pair[0].expected, pair[1].expected);
    assert(pair.every((q) => q.route === "DIRECT"));
  }
});
Deno.test("unrelated or unauthorized prompts remain blocked even with pending booking context", () => {
  const misses = questions.filter((q) =>
    q.route === "REFUSE" &&
    [{}, { intent: "SEARCH", pendingField: "priceUnit" }].some((c) =>
      scope(q.text, c).kind !== "OFF_TOPIC"
    )
  );
  assertEquals(misses.map((q) => q.id), []);
});
Deno.test("the ten interpretation prompts stay eligible with the right prior context", () => {
  const misses = questions.filter((q) =>
    q.route === "GEMINI" &&
    scope(q.text, q.previous ? { intent: "SEARCH" } : {}).kind !== "TASK"
  );
  assertEquals(misses.map((q) => q.id), []);
});
Deno.test("all non-guide INTERPRET player questions reach TASK routing", () => {
  const misses = questions.filter((q) =>
    q.route === "INTERPRET" && q.group !== "guide" &&
    scope(q.text, q.previous ? { intent: "SEARCH" } : {}).kind !== "TASK"
  );
  assertEquals(misses.map((q) => q.id), []);
});
Deno.test("canonical hourly comparisons retain both operator and raw amount", () => {
  for (
    const [operator, relation] of Object.entries({
      "duoi": "lt",
      "toi da": "lte",
      "tren": "gt",
      "tu": "gte",
    })
  ) {
    assert(
      canonicalize("tim san q12 " + operator + " 100k/gio", {}, []).includes(
        "hourly_" + relation + "=100000dong",
      ),
    );
  }
});

import {
  analyzeVietnameseTimeWindow,
  appPart,
  explicitToday,
  hasUnconflictedCheapestPreference,
  isPersonalLandmarkQuery,
} from "../_shared/assistant-scope.ts";
Deno.test("only a complete app clause of a mixed turn reaches routing", () => {
  for (const item of questions.filter((q) => q.route === "SPLIT")) {
    const part = appPart(item.text);
    assert(part.length > 0 && part.length < item.text.length, item.id);
    assert(
      !/code|giai bt|viet|boi|mua vot|thoi tiet|dich doan/.test(part),
      item.id,
    );
  }
  assertEquals(
    appPart("Tìm sân Q12 và có chỗ gửi xe"),
    "Tìm sân Q12 và có chỗ gửi xe",
  );
});

Deno.test("public time phrases preserve duration and half hour without private text", () => {
  const text = canonicalize(
    "Tìm sân quận 10 chiều mai từ sáu rưỡi, đánh hai tiếng NguyenVanSentinel",
    {},
    [],
  );
  assert(text.includes("chieu mai tu sau ruoi hai tieng"));
  assert(!text.includes("sentinel"));
  assert(
    canonicalize(
      "Mai muốn đánh cầu ở Quận 12 hai tiếng, xong lúc chín giờ tối",
      {},
      [],
    ).includes("hai tieng xong luc chin gio toi"),
  );
});

Deno.test("cheapest preferences preserve natural phrases while respecting negation and conflicts", () => {
  for (
    const positive of [
      "Tìm sân ở Quận 10, ưu tiên nơi ít tốn tiền nhất",
      "Tìm sân giá mềm ở Quận 3",
      "Đề xuất sân tiết kiệm nhất",
      "Sân rẻ nhất Quận 12",
      "Có sân nào rẻ hơn không?",
      "Ưu tiên sân phù hợp túi tiền",
    ]
  ) {
    assertEquals(hasUnconflictedCheapestPreference(positive), true, positive);
    assert(
      canonicalize(positive, {}, []).includes("gia re nhat") ||
        canonicalize(positive, {}, []).includes("re hon"),
      positive,
    );
  }
  for (
    const negativeOrConflict of [
      "Tìm sân Quận 10 không cần rẻ nhất",
      "Đừng chọn sân giá rẻ",
      "Tìm sân không phải rẻ nhất, đánh giá tốt",
      "Sân rẻ nhất nhưng đắt nhất",
      "Sân nào vừa rẻ vừa được đánh giá tốt?",
    ]
  ) {
    assertEquals(
      hasUnconflictedCheapestPreference(negativeOrConflict),
      false,
      negativeOrConflict,
    );
  }
});

Deno.test("Vietnamese time windows compute duration anchors and reject incomplete or conflicting cues", () => {
  assertEquals(
    analyzeVietnameseTimeWindow(
      "Mai muốn đánh cầu ở Quận 12 hai tiếng, xong lúc chín giờ tối",
    ),
    { kind: "WINDOW", startTime: "1900", endTime: "2100" },
  );
  assertEquals(
    analyzeVietnameseTimeWindow(
      "Tìm sân quận 10 chiều mai từ sáu rưỡi, đánh hai tiếng",
    ),
    { kind: "WINDOW", startTime: "1830", endTime: "2030" },
  );
  assertEquals(
    analyzeVietnameseTimeWindow("Tìm sân Quận 12 từ 6h đến 8h tối mai"),
    { kind: "WINDOW", startTime: "1800", endTime: "2000" },
  );
  assertEquals(
    analyzeVietnameseTimeWindow("Tìm sân Quận 12 18h30 đến 20h30"),
    { kind: "WINDOW", startTime: "1830", endTime: "2030" },
  );
  assertEquals(
    analyzeVietnameseTimeWindow("Tìm sân cho tôi đánh hai tiếng"),
    { kind: "MISSING_TIME" },
  );
  assertEquals(
    analyzeVietnameseTimeWindow("Tôi muốn kết thúc trước 9h tối"),
    { kind: "MISSING_TIME" },
  );
  assertEquals(
    analyzeVietnameseTimeWindow("Mai đánh từ 20h hai tiếng xong lúc 21h"),
    { kind: "MISSING_TIME" },
  );
  assertEquals(
    analyzeVietnameseTimeWindow("Mai đánh từ 19h đến 21h, xong lúc 20h"),
    { kind: "MISSING_TIME" },
  );
  assertEquals(
    analyzeVietnameseTimeWindow("Tìm sân đánh 6 giờ hai tiếng"),
    { kind: "MISSING_TIME" },
  );
  assertEquals(
    analyzeVietnameseTimeWindow("Tìm sân Quận 12 dưới 100k/giờ"),
    { kind: "NONE" },
  );
});

Deno.test("follow-up availability and dual criteria stay in scope and preserve cues", () => {
  assertEquals(
    scope("Sân đó còn trống không?", {
      intent: "SEARCH",
      venueQuery: "Cơ sở A",
    }).kind,
    "TASK",
  );
  const dual = canonicalize("Sân nào vừa rẻ vừa được đánh giá tốt?", {}, []);
  assert(dual.includes("vua"));
  assert(dual.includes("re"));
  assert(dual.includes("danh gia tot"));
});

Deno.test("tieng Viet, price ranges, bare range left hour and today cues canonicalize cleanly", () => {
  assertEquals(
    analyzeVietnameseTimeWindow(
      "Mình mới dùng SmashNow lần đầu, giải thích bằng tiếng Việt. Tìm sân Quận 12 dưới 100k/giờ.",
    ),
    { kind: "NONE" },
  );
  assertEquals(
    analyzeVietnameseTimeWindow("Tối nay còn kèo nào từ 6 tới 8 giờ hông?"),
    { kind: "WINDOW", startTime: "1800", endTime: "2000" },
  );
  assertEquals(
    analyzeVietnameseTimeWindow("6 đến 8h còn sân không?"),
    { kind: "MISSING_TIME" },
  );
  const longCanon = canonicalize(
    "Mình mới dùng SmashNow lần đầu, giải thích ngắn gọn bằng tiếng Việt. Tìm sân Quận 12 dưới 100k/giờ.",
    {},
    [],
  );
  assert(!longCanon.includes("missing_time"), longCanon);
  assert(longCanon.includes("suggested_priceMax=99999"), longCanon);

  const rangeCanon = canonicalize("Tìm sân Q12 từ 80k đến 120k/giờ", {}, []);
  assert(!rangeCanon.includes("time_words="), rangeCanon);
  assert(rangeCanon.includes("hourly_gte=80000dong"), rangeCanon);
  assert(rangeCanon.includes("hourly_lte=120000dong"), rangeCanon);
  assert(canonicalize("Gọii ý một sân cho mình", {}, []).includes("tim san"));

  assertEquals(explicitToday("Q12 nay 18h-19h còn sân ko?"), true);
  assertEquals(explicitToday("Hnay mình có lịch ko?"), true);
  assertEquals(explicitToday("Bữa nay tui có kèo nào hông?"), true);
  assertEquals(explicitToday("Đặt sân này cho tôi"), false);
  assertEquals(explicitToday("Check lịch đặt sân tuần này của mình"), false);

  assert(
    canonicalize("Tôi có 100k thì nên chọn sân nào?", {}, []).includes(
      "price=100000dong",
    ),
  );
  assert(!canonicalize("Có 2 sân ở đây không?", {}, []).includes("price="));
  assertEquals(
    analyzeVietnameseTimeWindow("Giữ nguyên giờ nhưng đổi sang ngày mai."),
    { kind: "NONE" },
  );
  assert(
    !canonicalize("Giữ nguyên giờ nhưng đổi sang ngày mai.", {}, []).includes(
      "missing_time",
    ),
  );
  assertEquals(
    analyzeVietnameseTimeWindow("Chuyển sang 6h tối đến 8h nhé"),
    { kind: "WINDOW", startTime: "1800", endTime: "2000" },
  );
  assertEquals(
    scope("Tôi muốn kết thúc trước 9h tối.", {}).kind,
    "TASK",
  );
  assertEquals(
    analyzeVietnameseTimeWindow("Tôi muốn kết thúc trước 9h tối."),
    { kind: "MISSING_TIME" },
  );
  assertEquals(isPersonalLandmarkQuery("Sân nào gần chỗ làm của mình?"), true);
  assertEquals(isPersonalLandmarkQuery("Có sân nào gần đây không?"), false);
});

Deno.test("pronouns and open bounds do not supply a start time", () => {
  for (
    const text of [
      "Tôi muốn đánh hai tiếng, xong lúc chín giờ",
      "Tìm sân từ 6h tới 8h",
      "Toi muon danh hai tieng, xong luc chin gio",
      "Tìm sân từ 18h đánh 75 phút",
      "Tìm sân cho tôi từ 6h đến 8h",
      "Tìm sân đánh hai tiếng sau 18h",
      "Tìm sân đánh hai tiếng, xong lúc 21h sáng",
      "Tìm sân 19h đến 21h, kết thúc trước 20h",
    ]
  ) {
    assertEquals(
      analyzeVietnameseTimeWindow(text),
      { kind: "MISSING_TIME" },
      text,
    );
  }
});

Deno.test("each clock keeps its own period and minute durations are exact", () => {
  for (
    const [text, startTime, endTime] of [
      ["Tối đánh cầu hai tiếng từ 7h", "1900", "2100"],
      ["Tôi muốn tìm sân từ sáu giờ đến tám giờ sáng", "0600", "0800"],
      ["Tìm sân từ 11h sáng đến 1h chiều", "1100", "1300"],
      ["Mai đánh cầu 90 phút, xong lúc chín giờ tối", "1930", "2100"],
      ["Đánh cầu hai tiếng 30 phút từ 18h", "1800", "2030"],
    ]
  ) {
    assertEquals(analyzeVietnameseTimeWindow(text), {
      kind: "WINDOW",
      startTime,
      endTime,
    }, text);
  }
});

Deno.test("023 short court searches never use the guide-only schema", () => {
  for (
    const text of [
      "giá sân bao nhiêu",
      "sân có chỗ gửi xe không",
      "sân Thủ Đức",
      "có sân trống lúc 7h tối không",
    ]
  ) {
    assertEquals(scope(text, {}).kind, "TASK", text);
    assert(canonicalize(text, {}, []).length > 0);
  }
});

Deno.test("023 negated rating follow-up does not send a positive ranking cue", () => {
  const text = "Không cần đánh giá tốt";
  const context = { intent: "SEARCH" };
  assertEquals(scope(text, context).kind, "TASK");
  const canonical = canonicalize(text, context, []);
  assert(canonical.includes("khong can xep hang"));
  assert(!canonical.includes("danh gia tot"));
});
