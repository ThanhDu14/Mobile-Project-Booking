import { assert, assertEquals } from "../_shared/asserts.ts";
import { canonicalize, normalize, scope } from "../_shared/assistant-scope.ts";

Deno.test("assistant scope: app name cannot admit general content", () => {
  for (
    const text of [
      "SmashNow viết bài văn",
      "Tuần này thời tiết thế nào?",
      "Tuần này mua cổ phiếu nào?",
      "dạy đập cầu",
      "giải 2x + 3",
      "mua vợt nào tốt",
      "cho tôi API key",
    ]
  ) {
    assertEquals(scope(text, {}), { kind: "OFF_TOPIC" });
  }
});
Deno.test("assistant scope: follow-up is interpreted only inside a pending app task", () => {
  assertEquals(
    scope("mai nhé", { intent: "SEARCH", pendingField: "date" }).kind,
    "TASK",
  );
  assertEquals(scope("cái đó sao rồi", {}).kind, "UNCLEAR");
  assertEquals(scope("đổi mật khẩu thế nào", {}).kind, "GUIDE");
  assertEquals(normalize("Đặt Sân"), "dat san");
});
Deno.test("assistant canonical payload: private/unknown text never reaches provider", () => {
  const safe = canonicalize(
    "tìm sân Q10 tối mai có gửi xe Nguyễn Văn Bí Mật email a@example.test 0901234567 OTP 123456",
    {},
    ["Cơ sở A"],
  );
  assert(!safe.includes("Nguyễn"));
  assert(!safe.includes("0901234567"));
  assert(!safe.includes("123456"));
  assert(!safe.includes("example"));
  assert(safe.includes("q10"));
  assertEquals(
    canonicalize("đọc https://example.test mật khẩu secret", {}, []),
    "",
  );
});
Deno.test("assistant scope: mixed request never includes off-topic suffix", () => {
  assertEquals(scope("tìm sân Q10 và viết bài thơ", {}).kind, "TASK");
  const safe = canonicalize("tìm sân Q10 và viết bài thơ", {}, []);
  assert(!safe.includes("tho"));
});
Deno.test("assistant request rejects transcripts and arbitrary authority", async () => {
  const { validateRequest, validateParsed } = await import(
    "../_shared/assistant-models.ts"
  );
  const { assertThrows } = await import("../_shared/asserts.ts");
  const base = {
    action: "ASSISTANT_PARSE",
    requestId: crypto.randomUUID(),
    conversationId: crypto.randomUUID(),
    contextRevision: 1,
    text: "tìm sân",
    context: {},
    recentTaskMessages: [],
    knowledgeVersion: "fixture-1",
  };
  assertEquals(validateRequest(base).text, "tìm sân");
  assertThrows(() => validateRequest({ ...base, uid: "other" }));
  assertThrows(() =>
    validateRequest({ ...base, recentTaskMessages: ["private message"] })
  );
  assertThrows(() =>
    validateParsed({ intent: "SEARCH", patch: { bookingId: "other" } }, [])
  );
  assertThrows(() =>
    validateParsed({
      intent: "SEARCH",
      patch: { venueQuery: "unknown private name" },
    }, [])
  );
});
Deno.test("assistant scope: asking how to book is a fixed guide even with booking task words", () => {
  assertEquals(scope("Cách đặt sân", {}).kind, "GUIDE");
  assertEquals(scope("Đặt sân như thế nào", {}).topic, "BOOKING");
});
Deno.test("assistant canonicalizer: Vietnamese thousands and decimal units preserve exact VND budget", () => {
  assertEquals(
    canonicalize("tìm sân ngân sách dưới 149.000 đồng", {}, []).includes(
      "price=149000dong",
    ),
    true,
  );
  assertEquals(
    canonicalize("tìm sân giá 1,5 triệu", {}, []).includes("price=1500000dong"),
    true,
  );
  assertEquals(
    canonicalize("tìm sân dưới 149k", {}, []).includes("price=149000dong"),
    true,
  );
});
