import { assert, assertEquals, assertNotEquals } from "../_shared/asserts.ts";
import { cacheKey, validateQuery } from "./handler.ts";
import {
  containsPii,
  maskQuery,
  parseResult,
  partOfDayFromQuery,
  vnTime,
} from "./criteria.ts";
import { digest } from "./evidence.ts";
import cases from "../../../scripts/testdata/ai/pii-vectors.json" with {
  type: "json",
};

Deno.test("022 shared PII vectors and idempotence", () => {
  assert(cases.length >= 24);
  for (const { input, masked } of cases) {
    assertEquals(maskQuery(input), masked);
    assertEquals(maskQuery(masked), masked);
    assertEquals(containsPii(input), input !== masked);
  }
});
Deno.test("022 query bounds, NFC cache and midnight", async () => {
  for (const bad of [null, 42, {}, undefined, "", "   ", "😀".repeat(201)]) {
    assertEquals(validateQuery(bad), null);
  }
  assertEquals(validateQuery("😀".repeat(200))?.length, 400);
  assertEquals(
    await digest("abc"),
    "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
  );
  const key = await cacheKey("tối mai", "20261005");
  assertEquals(await cacheKey("  TỐI  MAI ".normalize("NFD"), "20261005"), key);
  assertNotEquals(await cacheKey("toi mai", "20261005"), key);
  assertNotEquals(await cacheKey("tối mai", "20261006"), key);
  assertEquals(vnTime(new Date("2026-10-05T16:59:59Z")).day, "20261005");
  assertEquals(vnTime(new Date("2026-10-05T17:00:00Z")).day, "20261006");
});
const parse = (r: unknown, q = "tìm sân") =>
  parseResult(
    r,
    q,
    { districts: { q10: "Quận 10" }, amenities: {} },
    new Date("2026-10-05T03:00:00Z"),
  );
Deno.test("022 invalid intent cannot apply criteria, unknown keys never echoed", () => {
  for (const value of [null, "{", { intent: "foreign", districtId: "q10" }]) {
    const result = parse(value, "tối mai Q10");
    assertEquals(result.intent, "unclear");
    assertEquals(result.filter, null);
    assert(result.dropped.includes("SCHEMA_INVALID"));
  }
  const result = parse({ intent: "search", sql: "secret", priceMin: "oops" });
  assert(result.dropped.includes("SCHEMA_INVALID"));
  assert(result.dropped.includes("UNKNOWN_FIELD"));
  assert(!JSON.stringify(result).includes("secret"));
  assertEquals(Object.keys(result).sort(), [
    "dropped",
    "faqTopic",
    "filter",
    "intent",
    "preference",
  ]);
  assertEquals(result.intent, "unclear");
  for (const intent of ["faq", "off_topic"]) {
    const answer = parse({ intent, faqTopic: "bad", districtId: "q10" });
    assertEquals(answer.faqTopic, null);
    assertEquals(answer.filter, null);
  }
  assertEquals(
    parse({ intent: "faq", faqTopic: "DEPOSIT" }).faqTopic,
    "DEPOSIT",
  );
});
Deno.test("022 invalid ranges, past days, missing dates, keyword and drop-in", () => {
  for (
    const [priceMin, priceMax] of [[0, 100], [-1, 5], [1, 2000001], [500, 1]]
  ) {
    const result = parse({ intent: "search", priceMin, priceMax });
    assert(result.dropped.includes("INVALID_PRICE"));
    assertEquals([result.filter?.priceMin, result.filter?.priceMax], [
      null,
      null,
    ]);
  }
  assertEquals(
    parse({ intent: "search", priceMax: 2000000 }).filter?.priceMax,
    2000000,
  );
  for (const day of ["hôm qua", "12/12/2026"]) {
    assert(parse({ intent: "search" }, day).dropped.includes("INVALID_DATE"));
  }
  assertEquals(
    parse({ intent: "search", venueName: "PAM" }, "sân PAM").intent,
    "search",
  );
  assertEquals(
    parse({ intent: "search", districtId: "q10" }).intent,
    "unclear",
  );
  assertEquals(partOfDayFromQuery("bt sang cn"), "MORNING");
  assertEquals(partOfDayFromQuery("đèn sáng"), null);
  const drop = parse({
    intent: "search",
    type: "DROP_IN",
    sort: "RATING",
    priceMin: 1000,
    priceMax: 80000,
    level: "BEGINNER",
  });
  assert(drop.dropped.includes("DROP_IN_UNSUPPORTED"));
});
