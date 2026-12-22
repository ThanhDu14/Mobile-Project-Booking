import { assert, assertEquals } from "jsr:@std/assert@1";
import { handleAiSearch } from "./handler.ts";
import type { VerifiedToken } from "../_shared/auth.ts";
import type { FirestoreTransaction } from "../_shared/firestore.ts";
import { fixtureDb, message } from "./assistant-test-fixtures.ts";

function setup(appRole: VerifiedToken["appRole"] = "OWNER") {
  const { fake, db } = fixtureDb();
  fake.seed("users/a", {
    role: appRole,
    ownerStatus: "APPROVED",
    accountStatus: "ACTIVE",
  });
  fake.seed("venues/a", { ownerId: "a", name: "Cơ sở A" });
  fake.seed("venues/another", { ownerId: "a", name: "Cơ sở thứ hai" });
  fake.seed("venues/b", { ownerId: "b", name: "Cơ sở B" });
  const booked = {
    date: "20261205",
    startTime: "1400",
    endTime: "1500",
    status: "CONFIRMED",
    userName: "PRIVATE_CUSTOMER",
    qrToken: "PRIVATE_QR",
  };
  fake.seed("bookings/one", { ...booked, venueId: "a" });
  fake.seed("bookings/two", {
    ...booked,
    venueId: "a",
    checkedInAt: "2026-12-05T06:30:00Z",
  });
  fake.seed("bookings/three", { ...booked, venueId: "b" });
  const queries: string[] = [];
  const send = (body: unknown) =>
    handleAiSearch(
      new Request("http://local", {
        method: "POST",
        body: JSON.stringify(body),
      }),
      {
        db: {
          ...db,
          commit: async () => {
            throw Error("Unexpected write");
          },
        },
        now: () => new Date("2026-12-05T03:00:00Z"),
        authenticate: async () => ({ uid: "a" }),
        providers: [],
        assistantOperations: {
          verify: () => Promise.resolve({ uid: "a", appRole } as VerifiedToken),
          now: () => new Date("2026-12-05T03:00:00Z"),
          transact: (operation) =>
            db.runTransaction((tx: FirestoreTransaction) =>
              operation({
                ...tx,
                query: (collection, filters, options) => {
                  queries.push(collection);
                  assert(options?.select?.length);
                  for (
                    const field of [
                      "qrToken",
                      "userId",
                      "userName",
                      "documentPaths",
                      "description",
                    ]
                  ) {
                    assert(!options.select.includes(field));
                  }
                  return tx.query(collection, filters, options);
                },
              })
            ),
        },
      },
    );
  function ask(text: string, mode = "OWNER", venueId?: string) {
    const { requestId, conversationId, contextRevision } = message();
    return send({
      action: "ASSISTANT_OPERATIONS",
      mode,
      text,
      requestId,
      conversationId,
      contextRevision,
      venueId,
    });
  }
  return { fake, queries, send, ask };
}

Deno.test("Owner A cannot query or open Owner B's venue by name or ID", async () => {
  const f = setup();
  const denied = await f.ask("Hôm nay cơ sở B có bao nhiêu đơn chờ check-in?");
  assertEquals(denied.status, 404);
  assertEquals((await denied.json()).error.code, "ASSISTANT_VENUE_UNAVAILABLE");
  f.fake.seed("venues/b", { ownerId: "b", name: "Cơ sở A Plus" });
  assertEquals(
    (await f.ask("Hôm nay cơ sở A Plus có bao nhiêu đơn chờ check-in?")).status,
    404,
  );
  assertEquals(
    (await f.ask("Đơn chờ check-in hôm nay", "OWNER", "b")).status,
    404,
  );
  assertEquals(
    (await f.send({
      action: "ASSISTANT_OPEN",
      mode: "OWNER",
      target: "OPEN_OWNER_BOOKINGS",
      venueId: "b",
    })).status,
    404,
  );
  assert(!f.queries.includes("bookings"));
});

Deno.test("Owner picks only owned venues and gets deduplicated counts without customer or QR data", async () => {
  const f = setup();
  const prompt = "Hôm nay có bao nhiêu đơn chờ check-in?";
  const picker = await (await f.ask(prompt)).json();
  assertEquals(
    picker.operations.choices.map((it: { id: string }) => it.id).sort(),
    ["a", "another"],
  );
  assert(!f.queries.includes("bookings"));
  for (
    const res of [
      await f.ask(prompt, "OWNER", "a"),
      await f.ask("Hôm nay cơ sở A có bao nhiêu đơn chờ check-in?"),
    ]
  ) {
    const wire = await res.text();
    const data = JSON.parse(wire).operations;
    assertEquals(res.status, 200);
    assertEquals(data.counts, { waitingCheckIn: 1, checkedIn: 1 });
    assert(!wire.includes("PRIVATE_"));
    assert(!wire.includes("Cơ sở B"));
  }
});

Deno.test("Admin sees counts only and Player cannot access Admin queues", async () => {
  const f = setup("ADMIN");
  f.fake.seed("ownerApplications/pending", {
    status: "PENDING",
    documentPaths: ["SECRET_DOCUMENT"],
  });
  f.fake.seed("ownerApplications/done", { status: "APPROVED" });
  f.fake.seed("reports/open", { status: "OPEN", description: "SECRET_REPORT" });
  f.fake.seed("reports/done", { status: "RESOLVED" });
  const response = await f.ask(
    "Có bao nhiêu hồ sơ chờ duyệt và bao nhiêu báo cáo đang mở?",
    "ADMIN",
  );
  assertEquals(response.status, 200);
  const wire = await response.text();
  assertEquals(JSON.parse(wire).operations.counts, {
    pendingApplications: 1,
    openReports: 1,
  });
  assert(!wire.includes("SECRET_"));
  assertEquals(
    (await f.send({
      action: "ASSISTANT_OPEN",
      mode: "ADMIN",
      target: "OPEN_ADMIN_REPORTS",
    })).status,
    200,
  );
  const player = setup("PLAYER");
  assertEquals(
    (await player.ask("Đơn chờ check-in", "OWNER", "a")).status,
    403,
  );
  assertEquals((await player.ask("Báo cáo đang mở", "ADMIN")).status, 403);
  assertEquals(
    (await player.send({
      action: "ASSISTANT_OPEN",
      mode: "ADMIN",
      target: "OPEN_ADMIN_REPORTS",
    })).status,
    403,
  );
  assertEquals(player.queries, []);
});

Deno.test("Removing approval or transferring a venue invalidates the very next request", async () => {
  const f = setup();
  const open = {
    action: "ASSISTANT_OPEN",
    mode: "OWNER",
    target: "OPEN_OWNER_CALENDAR",
    venueId: "a",
  };
  assertEquals((await f.send(open)).status, 200);
  f.fake.seed("venues/a", { ownerId: "b", name: "Cơ sở A" });
  assertEquals((await f.send(open)).status, 404);
  f.fake.seed("users/a", {
    role: "OWNER",
    ownerStatus: "REVOKED",
    accountStatus: "ACTIVE",
  });
  assertEquals((await f.send({ ...open, venueId: undefined })).status, 403);
  assertEquals(f.queries, []);
});

Deno.test("Denied venue lookups still use the shared authenticated message rate", async () => {
  const f = setup();
  for (let i = 0; i < 10; i++) {
    const denied = await f.ask(
      "Cơ sở B hôm nay có bao nhiêu đơn chờ check-in?",
    );
    assertEquals(denied.status, 404);
    await denied.body?.cancel();
  }
  const result = await f.ask("Cơ sở A hôm nay có bao nhiêu đơn chờ check-in?");
  assertEquals(result.status, 429);
  assertEquals((await result.json()).error.code, "RATE_LIMITED");
  assert(!f.queries.includes("bookings"));
});

Deno.test("Bad time fields are incomplete and a request to make a decision returns guidance", async () => {
  const f = setup();
  f.fake.seed("bookings/bad", {
    venueId: "a",
    date: "20261205",
    status: "CONFIRMED",
  });
  const incomplete = await f.ask(
    "Hôm nay cơ sở A có bao nhiêu đơn chờ check-in?",
  );
  assertEquals((await incomplete.json()).operations.status, "INCOMPLETE");
  f.queries.length = 0;
  const guide = await f.ask("Hủy đơn đặt giúp tôi");
  assertEquals((await guide.json()).operations.status, "GUIDE");
  assertEquals(f.queries, []);
});
