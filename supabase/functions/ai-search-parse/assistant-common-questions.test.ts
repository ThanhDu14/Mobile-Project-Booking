import { assert, assertEquals } from "jsr:@std/assert@1";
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

import { appPart } from "../_shared/assistant-scope.ts";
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
