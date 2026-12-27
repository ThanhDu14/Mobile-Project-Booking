import { deepStrictEqual as eq } from "node:assert/strict";
import { FakeFirestore } from "../_shared/fake-firestore.ts";
import { handlePlayerCancelBooking } from "./handler.ts";

Deno.env.set("FIREBASE_PROJECT_ID", "demo-smashnow");
const now = new Date("2026-12-01T00:00:00Z");
const dates = ["20261207", "20261214"];
const slotIds = dates.map((date) => `court_A_${date}_1800`);

function fixture(legacy = true) {
  const db = new FakeFirestore(() => now);
  const common = {
    userId: "player",
    venueId: "venue",
    paymentMethod: "AT_VENUE",
    paidAmount: 0,
  };
  db.seed("recurringGroups/group", {
    ...common,
    status: "DONE",
    totalSessions: 2,
    total: 120000,
  });
  for (const [index, date] of dates.entries()) {
    const id = "session" + index;
    const startAt = new Date(Date.UTC(2026, 11, Number(date.slice(-2)), 11));
    db.seed("bookings/" + id, {
      ...common,
      recurringGroupId: "group",
      status: "PENDING",
      paymentStatus: "UNPAID",
      total: 60000,
      remainingAmount: 60000,
      courtId: "court_A",
      date,
      startAt,
      endAt: new Date(+startAt + 1800000),
      slotIds: [slotIds[index]],
      items: [{ slotId: slotIds[index] }],
    });
    db.seed("slots/" + slotIds[index], {
      venueId: common.venueId,
      status: "BOOKED",
      holdBy: common.userId,
      bookingId: legacy ? "group" : id,
      courtId: "court_A",
      date,
      startTime: "1800",
    });
  }
  return db;
}

async function cancel(db: FakeFirestore, all = false) {
  const target = all
    ? { recurringGroupId: "group" }
    : { bookingId: "session0" };
  const response = await handlePlayerCancelBooking(
    new Request("http://localhost/cancel", {
      method: "POST",
      body: JSON.stringify({
        ...target,
        reason: "Bận",
        requestId: all ? "all" : "one",
      }),
    }),
    {
      firestore: db,
      now: () => now,
      verifyToken: () =>
        Promise.resolve({
          uid: "player",
          appRole: "PLAYER",
          email: "p@example.org",
          emailVerified: true,
          phone: null,
          name: "P",
          signInProvider: "password",
        }),
    },
  );
  return { status: response.status, body: await response.json() };
}

for (const legacy of [false, true]) {
  Deno.test(
    "060 cancel one session, replay, then remainder, legacy=" + legacy,
    async () => {
      const db = fixture(legacy);
      const first = await cancel(db);
      eq(first.status, 200);
      eq(first.body.refundAmount, 0);
      eq(db.read("slots/" + slotIds[0]), null);
      eq(db.read("slots/" + slotIds[1])?.status, "BOOKED");
      eq(db.read("bookings/session1")?.status, "PENDING");
      eq(await cancel(db), first);
      eq(db.commits, 1);
      eq((await cancel(db, true)).body.count, 1);
      eq(db.read("slots/" + slotIds[1]), null);
      eq(db.children("refunds").length, 0);
    },
  );
}

for (
  const [label, path, patch] of [
    ["foreign group", "slots/" + slotIds[1], { bookingId: "other" }],
    ["wrong holder", "slots/" + slotIds[1], { holdBy: "other" }],
    ["wrong venue", "slots/" + slotIds[1], { venueId: "other" }],
    ["wrong court", "slots/" + slotIds[1], { courtId: "other" }],
    ["wrong date", "slots/" + slotIds[1], { date: dates[0] }],
    ["wrong time", "slots/" + slotIds[1], { startTime: "1830" }],
    ["not booked", "slots/" + slotIds[1], { status: "HELD" }],
    ["conflicting items", "bookings/session1", {
      items: [{ slotId: slotIds[0] }],
    }],
    ["outside session", "bookings/session1", {
      startAt: new Date("2026-12-14T12:00:00Z"),
    }],
  ] as const
) {
  Deno.test("060 legacy rollback: " + label, async () => {
    const db = fixture();
    db.seed(path, { ...db.read(path), ...patch });
    const result = await cancel(db, true);
    eq([result.status, result.body.error?.code], [409, "SLOT_MISMATCH"]);
    eq(db.commits, 0);
  });
}

Deno.test("060 legacy slot also claimed by an unselected sibling cannot be released", async () => {
  const db = fixture();
  db.seed("bookings/session1", {
    ...db.read("bookings/session1"),
    slotIds: [slotIds[0]],
  });
  const result = await cancel(db);
  eq([result.status, result.body.error?.code], [409, "SLOT_MISMATCH"]);
  eq(db.commits, 0);
});
