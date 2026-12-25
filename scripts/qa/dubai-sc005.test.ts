import { assert, assertFalse } from "jsr:@std/assert@1";
import questions from "../testdata/assistant/v2-questions.json" with {
  type: "json",
};
import { criteria } from "./dubai-sc005.ts";

const row = (id: string) => questions.find((q) => q.id === id)!;
const now = new Date("2026-12-21T17:01:00Z");

Deno.test("SC-005 checks Vietnam date, both ordered time boundaries and district", () => {
  const correct = {
    districtId: "q12",
    date: "2026-12-23",
    startTime: "1900",
    endTime: "2100",
  };
  assert(
    criteria(row("availability13"), { intent: "SEARCH", patch: correct }, now),
  );
  for (
    const bad of [{ date: "2026-12-22" }, { districtId: "q1" }, {
      startTime: "2100",
      endTime: "1900",
    }, { endTime: "2130" }]
  ) {
    assertFalse(
      criteria(row("availability13"), {
        intent: "SEARCH",
        patch: { ...correct, ...bad },
      }, now),
    );
  }
});
Deno.test("SC-005 distinguishes a question about location from a missing time or date", () => {
  const reply = {
    intent: "SEARCH" as const,
    patch: {},
    missingField: "location",
  };
  assert(criteria(row("search30"), reply, now));
  assertFalse(criteria(row("availability15"), reply, now));
  assertFalse(criteria(row("availability10"), reply, now));
  assertFalse(
    criteria(row("search6"), {
      ...reply,
      patch: { districtId: "q12", priceMax: 99999 },
    }, now),
  );
});
Deno.test("SC-005 preserves previous constraints and rejects incompatible intent or amount", () => {
  assert(
    criteria(
      row("follow2"),
      { intent: "SEARCH", patch: { districtId: "q10" } },
      now,
    ),
  );
  assertFalse(
    criteria(row("follow2"), {
      intent: "SEARCH",
      patch: { districtId: "q10", priceMax: 100000 },
    }, now),
  );
  assertFalse(
    criteria(row("suggest15"), { intent: "OFF_TOPIC", patch: {} }, now),
  );
  assertFalse(
    criteria(row("search22"), {
      intent: "SEARCH",
      patch: { districtId: "q2", amenityIds: ["shower"] },
    }, now),
  );
});

Deno.test("SC-005 direct grammar fixes previous mismatches without intercepting mandatory Gemini turns", async () => {
  const { directTask } = await import(
    "../../supabase/functions/ai-search-parse/assistant-direct.ts"
  );
  const { defaultRecommendation } = await import(
    "../../supabase/functions/_shared/assistant-scope.ts"
  );
  const districts = [1, 2, 3, 10, 12].map((n) => ({
    id: "q" + n,
    name: "Quận " + n,
  }));
  function parse(q: typeof questions[number]) {
    const context = q.previous
      ? { intent: "SEARCH", ...q.previous }
      : { intent: "UNCLEAR" };
    return defaultRecommendation(q.text) ??
      directTask(q.text, context, districts, now);
  }
  for (const q of questions.filter((q) => q.route === "GEMINI")) {
    assert(parse(q) === null, q.id);
  }
  for (
    const id of [
      "search3",
      "search6",
      "search26",
      "suggest15",
      "availability2",
      "availability3",
      "availability5",
      "availability15",
      "bookings2",
      "bookings6",
      "follow5",
    ]
  ) {
    const q = row(id);
    const parsed = parse(q);
    assert(parsed && criteria(q, parsed, now), id);
    if (id === "availability15") {
      assert(
        parsed.patch.startTime === "1800" && parsed.patch.endTime === "2000",
      );
      assert(!parsed.patch.date);
    }
  }
});
