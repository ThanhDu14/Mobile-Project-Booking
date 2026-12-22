// SC-005, handler layer only. The fixed prompts are public. Never accept user text here.
import questions from "../testdata/assistant/v2-questions.json" with {
  type: "json",
};
import {
  fixtureDb,
  fixtureEnv,
  message,
  runtimeDoc,
} from "../../supabase/functions/ai-search-parse/assistant-test-fixtures.ts";
import { handleAssistant } from "../../supabase/functions/ai-search-parse/assistant-handler.ts";
import { AssistantProvider } from "../../supabase/functions/ai-search-parse/assistant-provider.ts";
import { vietnamDateIso } from "../../supabase/functions/_shared/assistant-config.ts";
import type { Parsed } from "../../supabase/functions/_shared/assistant-models.ts";

type Row = typeof questions[number];
const clarify = [
  "search30",
  "availability10",
  "availability14",
  "availability15",
];
const cases = questions.filter((row) =>
  ["GEMINI", "INTERPRET"].includes(row.route) ||
  (row.route === "CLARIFY" && clarify.includes(row.id))
);
const model = "gemini-3.5-flash-lite";

// Quantity, excluding prior cards and the comparison to the previous hourly
// price are Android responsibilities. A matching server patch is not an E2E pass.
export function criteria(row: Row, result: Parsed, day: Date): boolean {
  const p = result.patch;
  if (!p) return false;
  if (row.group === "bookings") {
    if (result.intent !== "MY_BOOKINGS" && result.intent !== "BOOKING_STATUS") {
      return false;
    }
  } else if (
    result.intent !== "SEARCH" && result.intent !== "PREPARE_BOOKING"
  ) return false;
  if (row.route === "CLARIFY") {
    return result.missingField ===
      (row.expected === "end" ? "time" : row.expected);
  }
  if (result.missingField) return false;
  const tokens = row.expected.split(" ");
  const hours = tokens.filter((t) => /^\d{4}$/.test(t));
  if (hours.length && (p.startTime !== hours[0] || p.endTime !== hours[1])) {
    return false;
  }
  return tokens.every((t) => {
    if (hours.includes(t)) return true;
    if (/^(q\d+|tb)$/.test(t)) {
      return (p.districtId ?? row.previous?.districtId) === t;
    }
    if (t.startsWith("max")) {
      return (p.priceMax ?? row.previous?.priceMax) === Number(t.slice(3));
    }
    if (t.startsWith("min")) return p.priceMin === Number(t.slice(3));
    switch (t) {
      case "one":
      case "two":
        return !p.courtLabel;
      case "other":
        return !p.venueQuery;
      case "rating":
        return p.sort === "RATING";
      case "priceAsc":
      case "cheaper":
        return p.sort === "PRICE_ASC";
      case "shower":
      case "parking":
        return p.amenityIds?.includes(t) === true;
      case "week":
        return p.period === "THIS_WEEK";
      case "upcoming":
        return p.period === "UPCOMING";
      case "today":
        return p.date === vietnamDateIso(day);
      case "tomorrow":
        return p.date === vietnamDateIso(new Date(day.getTime() + 86400000));
      case "total":
        return p.priceUnit === "TOTAL";
      default:
        throw Error("Unknown criterion " + t);
    }
  });
}

async function audit() {
  const key = Deno.env.get("GEMINI_API_KEY")?.trim();
  if (
    Deno.args.length !== 1 || Deno.args[0] !== "live" || !key ||
    cases.length !== 42
  ) {
    throw Error(
      "Use live with the local test credential and the fixed SC-005 corpus",
    );
  }
  const { db, fake } = fixtureDb();
  fake.seed("assistantRuntime/config", {
    ...runtimeDoc,
    approvedModelId: model,
    capability: { ...runtimeDoc.capability, modelVersion: model },
  });
  for (const n of [1, 2, 3, 10, 12]) {
    fake.seed("districts/q" + n, { name: "Quận " + n, isActive: true });
  }
  fake.seed("districts/tb", { name: "Tân Bình", isActive: true });
  fake.seed("amenities/parking", { name: "Chỗ giữ xe", isActive: true });
  fake.seed("amenities/shower", { name: "Phòng tắm", isActive: true });
  const secret = crypto.randomUUID();
  let misses = 0;
  const seen = new Set<string>();
  // Three isolated fixture players, 14 questions each. Keep every provider
  // call serial and leave >= 61 seconds between batches of 15.
  for (const [i, row] of cases.entries()) {
    if (i && i % 15 === 0) await new Promise((r) => setTimeout(r, 61000));
    const day = new Date();
    const context = row.previous
      ? {
        intent: "SEARCH",
        districtId: row.previous.districtId,
        priceMax: row.previous.priceMax,
        priceUnit: "HOUR",
      }
      : { intent: "UNCLEAR" };
    let count = 0,
      generate = 0,
      stage = "",
      diagnostic = "",
      status: number | undefined;
    const response = await handleAssistant(
      new Request("http://localhost", {
        method: "POST",
        headers: { "X-Assistant-Version": "2" },
      }),
      {
        ...message(),
        context,
        text: row.text,
        knowledgeVersion: "assistant-guide-2",
      },
      {
        db,
        env: { ...fixtureEnv, AI_CHAT_MODEL: model },
        secret,
        now: () => new Date(),
        authenticate: () =>
          Promise.resolve({
            uid: "audit" + (i % 3),
            authScope: "PLAYER",
          }),
        provider: (cfg, deadline) =>
          new AssistantProvider(cfg, key, fetch, deadline),
        metric: (_outcome, _elapsed, calls, trace) => {
          count = calls.count;
          generate = calls.generate;
          stage = trace?.stage ?? "";
          diagnostic = trace?.diagnostic ?? "";
          status = trace?.httpStatus;
        },
      },
    );
    const result = await response.json();
    const support = result.supportId ?? result.error?.supportId;
    const generated = result.source === "GENERATED" && count === 1 &&
      generate === 1 && stage === "VALIDATE";
    const local = (result.source === "FIXED" || result.source === "CACHE") &&
      count === 0 && generate === 0;
    const validSource = row.route === "GEMINI" ? generated : generated || local;
    const unique = Boolean(support) && !seen.has(support);
    if (support) seen.add(support);
    const match = response.ok && criteria(row, result, day);
    const ok = match && validSource && unique;
    if (!ok) misses++;
    console.log(
      JSON.stringify({
        id: row.id,
        ok,
        match,
        source: result.source ?? "FAILED",
        intent: result.intent,
        missing: result.missingField ?? undefined,
        stage,
        diagnostic,
        status,
        count,
        generate,
        support,
      }),
    );
    if (
      count > 1 || generate > 1 || status === 429 || status === 401 ||
      status === 403
    ) {
      throw Error(
        "Stopped after unexpected provider usage, quota or authentication error",
      );
    }
    if (i < cases.length - 1) await new Promise((r) => setTimeout(r, 1800));
  }
  if (misses) Deno.exitCode = 1;
}
if (import.meta.main) await audit();
