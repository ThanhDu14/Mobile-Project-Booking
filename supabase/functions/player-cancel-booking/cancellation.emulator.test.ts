import { deepStrictEqual as eq, ok } from "node:assert/strict";
import * as fs from "../_shared/firestore.ts";
import { bearer, emulatorToken } from "../_shared/testing.ts";
import { handleOwnerApproveBooking } from "../owner-approve-booking/handler.ts";
import { handleCheckinBooking } from "../checkin-booking/handler.ts";
import { handlePlayerCancelBooking } from "./handler.ts";

const local = Deno.env.get("FIREBASE_PROJECT_ID")?.startsWith("demo-") &&
  ["FIRESTORE_EMULATOR_HOST", "FIREBASE_AUTH_EMULATOR_HOST"].every((k) =>
    /^(localhost|127\.0\.0\.1):\d+$/.test(Deno.env.get(k) ?? "")
  );
function test(name: string, fn: () => Promise<void>) {
  Deno.test({ name: "060 Emulator · " + name, ignore: !local, fn });
}

const HOUR = 3600000;
async function seed(offsets: number[], status = "CONFIRMED", deposit = false) {
  const [uid, owner, venueId, key] = Array.from({ length: 4 }, () => crypto.randomUUID());
  const now = new Date();
  const ids = offsets.map((_, i) => offsets.length === 1 ? key : key + "-" + i);
  const token = (user: string, appRole: string) => emulatorToken({ sub: user, user_id: user, appRole });
  const voucher = "systemVouchers/" + key;
  const usage = voucher + "/userUsage/" + uid;
  const redemption = voucher + "/redemptions/" + key;
  const amount = deposit ? 31500 : 105000;
  const common = {
    venueId,
    userId: uid,
    voucherCode: key,
    voucherScope: "SYSTEM",
    paymentMethod: deposit ? "TRANSFER_DEPOSIT" : "TRANSFER_FULL",
    paymentStatus: deposit ? "DEPOSITED" : "PAID",
  };
  const writes = [
    fs.createWrite("users/" + uid, { role: "PLAYER", accountStatus: "ACTIVE" }),
    fs.createWrite("users/" + owner, { role: "OWNER", ownerStatus: "APPROVED", accountStatus: "ACTIVE" }),
    fs.createWrite("venues/" + venueId, { ownerId: owner, status: "ACTIVE" }),
    fs.createWrite(voucher, { usedCount: 1 }),
    fs.createWrite(usage, { userId: uid, count: 1 }),
    fs.createWrite(redemption, { userId: uid, status: "USED" }),
  ];
  if (ids.length > 1) {
    writes.push(fs.createWrite("recurringGroups/" + key, {
      ...common,
      status: "DONE",
      totalSessions: ids.length,
      paymentSessionIds: ids,
      paidAmount: ids.length * amount,
      total: ids.length * 105000,
    }));
  }
  ids.forEach((id, i) => {
    writes.push(
      fs.createWrite("bookings/" + id, {
        ...common,
        status,
        recurringGroupId: ids.length > 1 ? key : null,
        startAt: new Date(+now + offsets[i]),
        endAt: new Date(+now + offsets[i] + HOUR),
        paidAmount: amount,
        total: 105000,
        amountDue: amount,
        depositAmount: deposit ? amount : 0,
        remainingAmount: 105000 - amount,
        slotIds: [id],
        approvalDeadline: new Date(+now + HOUR),
      }),
      fs.createWrite("slots/" + id, { bookingId: id, status: "BOOKED", venueId }),
    );
  });
  await fs.commit(writes);
  const cancel = (bookingId?: string, requestId = crypto.randomUUID(), user = uid) =>
    handlePlayerCancelBooking(
      bearer(token(user, "PLAYER"), {
        body: JSON.stringify({ ...(bookingId ? { bookingId } : { recurringGroupId: key }), reason: "Bận", requestId }),
      }),
      { now: () => now },
    );
  const ownerReq = () =>
    bearer(token(owner, "OWNER"), { body: JSON.stringify({ venueId, bookingId: ids[0], confirmPayment: true }) });
  const counters =
    async () => [(await fs.get(voucher))?.usedCount, (await fs.get(usage))?.count, (await fs.get(redemption))?.status];
  return { ids, cancel, counters, ownerReq, owner };
}

test("simultaneous retry, exact 240 minutes, one refund and one voucher return", async () => {
  const { ids: [id], cancel, counters } = await seed([4 * HOUR]);
  const request = crypto.randomUUID();
  const responses = await Promise.all([cancel(id, request), cancel(id, request)]);
  const bodies = await Promise.all(responses.map((r) => r.json()));
  eq(responses.map((r) => r.status), [200, 200]);
  eq(bodies[0], bodies[1]);
  eq(bodies[0].refundAmount, 105000);
  eq(await counters(), [0, 0, undefined]);
  eq(await fs.get("slots/" + id), null);
  eq((await fs.get("refunds/refund_" + id))?.amount, 105000);
});

test("partial then remaining, retry and request ID reuse on a different target", async () => {
  const { ids, cancel, counters } = await seed([HOUR, 7 * HOUR, 12 * HOUR], "PENDING", true);
  const request = crypto.randomUUID();
  eq((await (await cancel(ids[0], request)).json()).refundAmount, 31500);
  eq(await counters(), [1, 1, "USED"]);
  const wrongTarget = await cancel(undefined, request);
  eq(wrongTarget.status, 409);
  await wrongTarget.body?.cancel();
  const result = await (await cancel()).json();
  eq([result.count, result.refundAmount, result.penaltyAmount], [2, 63000, 0]);
  eq(await counters(), [0, 0, undefined]);
});

for (const deposit of [false, true]) {
  test("skip started and checked-in sessions, 240 min minus 1ms, deposit=" + deposit, async () => {
    const { ids, cancel, counters } = await seed([-HOUR, HOUR, 4 * HOUR - 1, 4 * HOUR], "CONFIRMED", deposit);
    await fs.commit([
      fs.updateWrite("bookings/" + ids[1], { checkedInAt: new Date(), paidAmount: 105000, remainingAmount: 0 }),
    ]);
    const result = await (await cancel()).json();
    eq([result.count, result.refundAmount, result.penaltyAmount], deposit ? [2, 31500, 31500] : [2, 179000, 31000]);
    eq(await counters(), [1, 1, "USED"]);
    for (const id of ids.slice(0, 2)) {
      ok(await fs.get("slots/" + id));
    }
  });
}

test("foreign user and changed final slot roll back all writes", async () => {
  const { ids, cancel, owner, counters } = await seed([5 * HOUR, 6 * HOUR]);
  const foreign = await cancel(undefined, crypto.randomUUID(), owner);
  eq(foreign.status, 404);
  await foreign.body?.cancel();
  await fs.commit([fs.updateWrite("slots/" + ids[1], { bookingId: "new-booking" })]);
  const failure = await cancel();
  eq(failure.status, 409);
  await failure.body?.cancel();
  for (const id of ids) {
    eq((await fs.get("bookings/" + id))?.status, "CONFIRMED");
    eq(await fs.get("refunds/refund_" + id), null);
    ok(await fs.get("slots/" + id));
  }
  eq(await counters(), [1, 1, "USED"]);
});

for (const approve of [false, true]) {
  test("race with " + (approve ? "approval" : "check-in"), async () => {
    const { ids: [id], cancel, ownerReq, counters } = await seed([HOUR / 4], approve ? "PENDING" : "CONFIRMED");
    const [player, owner] = await Promise.all([
      cancel(id),
      approve ? handleOwnerApproveBooking(ownerReq()) : handleCheckinBooking(ownerReq()),
    ]);
    const final = await fs.get("bookings/" + id);
    const refund = await fs.get("refunds/refund_" + id);
    ok([200, 409].includes(player.status) && [200, 409].includes(owner.status));
    if (final?.checkedInAt) {
      eq([player.status, owner.status, final.status, refund], [409, 200, "CONFIRMED", null]);
      ok(await fs.get("slots/" + id));
      eq(await counters(), [1, 1, "USED"]);
    } else {
      eq(player.status, 200);
      eq(final?.status, "CANCELLED");
      const early = approve && owner.status !== 200;
      eq(refund?.amount, early ? 105000 : 74000);
      eq(await counters(), early ? [0, 0, undefined] : [1, 1, "USED"]);
      eq(await fs.get("slots/" + id), null);
    }
    await player.body?.cancel();
    await owner.body?.cancel();
  });
}

test("a late single cancellation prevents voucher return when the rest are refunded", async () => {
  const { ids, cancel, counters } = await seed([HOUR, 6 * HOUR]);
  eq((await (await cancel(ids[0])).json()).penaltyAmount, 31000);
  eq((await (await cancel()).json()).refundAmount, 105000);
  eq(await counters(), [1, 1, "USED"]);
});

test("corrupt allocation or redemption must not leave partial cancellation writes", async () => {
  const { ids, cancel } = await seed([5 * HOUR, 6 * HOUR]);
  const firstPath = "bookings/" + ids[0];
  const key = (await fs.get(firstPath))?.recurringGroupId;
  for (const change of [
    [fs.updateWrite(firstPath, { paidAmount: 1234 })],
    [
      fs.updateWrite(firstPath, { paidAmount: 105000 }),
      fs.updateWrite(`systemVouchers/${key}/redemptions/${key}`, { userId: "foreign" }),
    ],
  ]) {
    await fs.commit(change);
    const response = await cancel();
    eq(response.status, 409);
    await response.body?.cancel();
    for (const id of ids) {
      eq((await fs.get("bookings/" + id))?.status, "CONFIRMED");
      ok(await fs.get("slots/" + id));
      eq(await fs.get("refunds/refund_" + id), null);
    }
  }
});
