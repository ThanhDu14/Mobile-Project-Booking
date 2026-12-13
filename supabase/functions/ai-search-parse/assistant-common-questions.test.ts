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
