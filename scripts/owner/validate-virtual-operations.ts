import { assert, assertEquals } from "jsr:@std/assert@1.0.19";
import * as fs from "../../supabase/functions/_shared/firestore.ts";
import {
  bearer,
  emulatorToken,
} from "../../supabase/functions/_shared/testing.ts";
import { handleOwnerApproveBooking } from "../../supabase/functions/owner-approve-booking/handler.ts";
import { handleOwnerRejectBooking } from "../../supabase/functions/owner-reject-booking/handler.ts";
import { handleOwnerCreateSession } from "../../supabase/functions/owner-create-session/handler.ts";
import { handleCheckinBooking } from "../../supabase/functions/checkin-booking/handler.ts";
import { handleOwnerCreateVoucher } from "../../supabase/functions/owner-create-voucher/handler.ts";

assertEquals(fs.projectId(), "demo-handoff-virtual-owner");
for (
  const variable of ["FIRESTORE_EMULATOR_HOST", "FIREBASE_AUTH_EMULATOR_HOST"]
) {
  assert(
    /^127\.0\.0\.1:\d+$/.test(Deno.env.get(variable) ?? ""),
    `Expected a local emulator in ${variable}`,
  );
}
const now = Date.now();
const run = crypto.randomUUID().slice(0, 7);
const date = "20991201";
let successful = 0;
for (let i = 1; i <= 10; i++) {
  const uid = `virtual-owner-${run}-${i}`;
  const userId = `virtual-player-${run}-${i}`;
  const venueId = `virtual-venue-${run}-${i}`;
  const courtId = `virtual-court-${run}-${i}`;
  const pendingId = `virtual-pending-${run}-${i}`;
  const checkinId = `virtual-checkin-${run}-${i}`;
  const qr = crypto.randomUUID();
  const code = `QA${run}${i}`.toUpperCase();
  const slotId = courtId + "_20991202_0600";
  await fs.commit([
    fs.createWrite(`users/${uid}`, {
      role: "OWNER",
      ownerStatus: "APPROVED",
      accountStatus: "ACTIVE",
    }),
    fs.createWrite(`users/${userId}`, {
      role: "PLAYER",
      accountStatus: "ACTIVE",
      walletBalance: 0,
    }),
    fs.createWrite(`venues/${venueId}`, {
      ownerId: uid,
      status: "ACTIVE",
      openTime: "0600",
      closeTime: "2200",
      name: "TEST Venue",
    }),
    fs.createWrite(`venues/${venueId}/courts/${courtId}`, {
      name: "TEST Court",
      isActive: true,
    }),
    fs.createWrite(`venues/${venueId}/priceRules/default`, {
      daysOfWeek: [1, 2, 3, 4, 5, 6, 7],
      startTime: "0600",
      endTime: "2200",
      pricePerHour: 50000,
      label: "NORMAL",
    }),
    fs.createWrite(`slots/${slotId}`, {
      venueId,
      courtId,
      bookingId: pendingId,
      status: "BOOKED",
    }),
    fs.createWrite(`bookings/${pendingId}`, {
      venueId,
      userId,
      status: "PENDING",
      paymentStatus: "UNPAID",
      paymentMethod: "AT_VENUE",
      total: 50000,
      depositAmount: 0,
      slotIds: [slotId],
      approvalDeadline: new Date(now + 3600000),
      startAt: new Date("2099-12-02T00:00:00Z"),
      endAt: new Date("2099-12-02T01:00:00Z"),
    }),
    fs.createWrite(`bookings/${checkinId}`, {
      venueId,
      userId,
      status: "CONFIRMED",
      paymentStatus: "PAID",
      paymentMethod: "MOCK_WALLET",
      total: 50000,
      qrToken: qr,
      startAt: new Date(now + 600000),
      endAt: new Date(now + 3600000),
    }),
  ]);
  const request = (body: unknown) =>
    bearer(emulatorToken({ sub: uid, appRole: "OWNER" }), {
      body: JSON.stringify({ venueId, ...(body as object) }),
    });
  const started = performance.now();
  const accept = i % 2 === 1;
  const decision = accept
    ? await handleOwnerApproveBooking(request({ bookingId: pendingId }))
    : await handleOwnerRejectBooking(
      request({ bookingId: pendingId, reason: "TEST" }),
    );
  const dropin = await handleOwnerCreateSession(request({
    courtIds: [courtId],
    date,
    startTime: "0800",
    endTime: "0900",
    capacity: 8,
    pricePerPerson: 0,
    level: "BEGINNER",
  }));
  const checkin = await handleCheckinBooking(request({ bookingId: qr }));
  const voucher = await handleOwnerCreateVoucher(request({
    code,
    type: "PERCENT",
    value: 10,
    maxDiscount: 50000,
    minOrderTotal: 0,
    usageLimit: 10,
    perUserLimit: 1,
    validFrom: new Date(now).toISOString(),
    validTo: new Date(now + 86400000).toISOString(),
  }));
  const elapsed = Math.round(performance.now() - started);
  const result = {
    trial: i,
    elapsedMs: elapsed,
    decision: decision.status,
    dropIn: dropin.status,
    decodedQr: checkin.status,
    voucher: voucher.status,
  };
  const payloads = await Promise.all(
    [decision, dropin, checkin, voucher].map((response) => response.json()),
  );
  const complete = [decision, dropin, checkin, voucher].every((response) =>
    response.ok
  );
  if (complete) {
    assertEquals(
      (await fs.get(`bookings/${pendingId}`))?.status,
      accept ? "CONFIRMED" : "REJECTED",
    );
    assertEquals(
      (await fs.get(`dropInSessions/${payloads[1].sessionId}`))?.status,
      "OPEN",
    );
    assert(
      (await fs.get(`bookings/${checkinId}`))?.checkedInAt instanceof Date,
    );
    assertEquals(
      (await fs.get(`venues/${venueId}/vouchers/${code}`))?.usedCount,
      0,
    );
    successful++;
  }
  console.log(
    JSON.stringify({
      ...result,
      complete,
      ...(!complete && { errors: payloads.map((p) => p.error?.code ?? null) }),
    }),
  );
}
console.log(
  JSON.stringify({
    sample: 10,
    complete: successful,
    percent: successful * 10,
    kind: "simulated API workflow with decoded QR payload",
  }),
);
assertEquals(successful, 10);
