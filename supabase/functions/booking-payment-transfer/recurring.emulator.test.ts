import { handlePlayerCancelBooking } from "../player-cancel-booking/handler.ts";
import { handleOwnerMarkRefunded } from "../owner-mark-refunded/handler.ts";
import { deepStrictEqual as assertEquals, ok as assert } from "node:assert/strict";
import { handleOwnerApproveBooking } from "../owner-approve-booking/handler.ts";
import * as fs from "../_shared/firestore.ts";
import { bearer, emulatorToken } from "../_shared/testing.ts";
import { defaultDeps, handleBookingPaymentTransfer } from "./handler.ts";
import { defaultDeps as simulateDeps, handleBookingPaymentSimulate } from "../booking-payment-simulate/handler.ts";

const enabled = Deno.env.get("FIREBASE_PROJECT_ID")?.startsWith("demo-") &&
  !!Deno.env.get("FIRESTORE_EMULATOR_HOST") && !!Deno.env.get("FIREBASE_AUTH_EMULATOR_HOST");

for (const option of ["TRANSFER_FULL", "TRANSFER_DEPOSIT"]) {
  Deno.test({
    name: "Emulator 041 → 050 → 060 · " + option,
    ignore: !enabled,
    async fn() {
      const [uid, owner, venue, group, court] = Array.from({ length: 5 }, () => crypto.randomUUID());
      const now = new Date();
      const holdExpiresAt = new Date(+now + 240000);
      const token = emulatorToken({ sub: uid, user_id: uid, appRole: "PLAYER" });
      const dates = [1, 2, 3, 4].map((week) =>
        new Date(+now + week * 7 * 86400000).toISOString().slice(0, 10).replaceAll("-", "")
      );
      const writes = [
        fs.createWrite(`users/${uid}`, { role: "PLAYER", accountStatus: "ACTIVE" }),
        fs.createWrite(`users/${owner}`, { role: "OWNER", ownerStatus: "APPROVED", accountStatus: "ACTIVE" }),
        fs.createWrite(`venues/${venue}`, {
          ownerId: owner,
          name: "Demo",
          address: "Test",
          status: "ACTIVE",
          payoutAccount: {
            bankBin: "970422",
            bankShortName: "MBBank",
            accountNumber: "0123456789",
            accountHolderName: "TEST",
          },
        }),
        fs.createWrite(`venues/${venue}/courts/${court}`, { name: "Sân 1" }),
        fs.createWrite(`venues/${venue}/priceRules/base`, {
          daysOfWeek: [],
          startTime: "0600",
          endTime: "2200",
          pricePerHour: 120000,
        }),
        fs.createWrite(`recurringGroups/${group}`, {
          userId: uid,
          venueId: venue,
          status: "HOLD",
          paymentStatus: "PENDING",
          totalSessions: 4,
          subtotal: 480000,
          total: 480000,
          depositAmount: 144000,
          createdAt: now,
          holdExpiresAt,
        }),
      ];
      const slots: string[] = [];
      for (const date of dates) {
        const slotIds = ["1800", "1830"].map((t) => `${court}_${date}_${t}`);
        slots.push(...slotIds);
        writes.push(
          fs.createWrite(`bookings/${group}-${date}-1800`, {
            userId: uid,
            venueId: venue,
            recurringGroupId: group,
            courtId: court,
            courtName: "Sân 1",
            date,
            startTime: "1800",
            endTime: "1900",
            slotIds,
            status: "HOLD",
            price: 120000,
            depositAmount: 36000,
          }),
        );
        for (const slot of slotIds) {
          writes.push(
            fs.createWrite(`slots/${slot}`, {
              status: "HELD",
              bookingId: group,
              holdBy: uid,
              holdExpiresAt,
              venueId: venue,
              courtId: court,
              date,
            }),
          );
        }
      }
      await fs.commit(writes);
      const res = await handleBookingPaymentTransfer(
        bearer(token, {
          body: JSON.stringify({
            requestId: group,
            recurringGroupId: group,
            venueId: venue,
            slotIds: slots,
            option,
            expectedTotal: 480000,
          }),
        }),
        { ...defaultDeps(), now: () => now },
      );
      const intent = await res.json();
      assertEquals(res.status, 200, JSON.stringify(intent));
      const paid = option === "TRANSFER_FULL" ? 120000 : 36000;
      assertEquals(intent.amountDue, paid * 4);
      const simulate = async () => {
        const reply = await handleBookingPaymentSimulate(
          bearer(token, { body: JSON.stringify({ paymentCode: intent.paymentCode }) }),
          {
            ...simulateDeps(),
            now: () => now,
            enabled: () => true,
          },
        );
        assertEquals(reply.status, 200);
        return (await reply.json()).outcome;
      };
      assertEquals(await simulate(), "CONFIRMED");
      assertEquals(await simulate(), "DUPLICATE");
      const rows = await fs.query("bookings", [{ field: "userId", op: "EQUAL", value: uid }, {
        field: "recurringGroupId",
        op: "EQUAL",
        value: group,
      }]);
      assertEquals(rows.length, 4);
      for (const { id, data } of rows) {
        assertEquals([data.status, data.total, data.paidAmount, data.remainingAmount], [
          "PENDING",
          120000,
          paid,
          120000 - paid,
        ]);
        assert(data.createdAt instanceof Date && data.updatedAt instanceof Date && data.startAt instanceof Date);
        assert(Array.isArray(data.items) && data.items.length === 2);
        for (const item of data.items) assertEquals((await fs.get("slots/" + item.slotId))?.bookingId, id);
      }
      // Chủ sân phải có thể duyệt riêng một buổi sau khi slot đổi từ mã nhóm sang mã buổi.
      const ownerToken = emulatorToken({ sub: owner, user_id: owner, appRole: "OWNER" });
      const approved = await handleOwnerApproveBooking(bearer(ownerToken, {
        body: JSON.stringify({ venueId: venue, bookingId: rows[0].id }),
      }));
      assertEquals(approved.status, 200, await approved.text());
      assertEquals((await fs.get("bookings/" + rows[0].id))?.status, "CONFIRMED");
      assertEquals((await fs.get("bookings/" + rows[1].id))?.status, "PENDING");
      // One paid session still carries the pre-migration group ID. The other
      // three use session IDs. Cancellation and replay must refund each just once.
      const oldSlots = rows[1].data.slotIds as string[];
      assertEquals(oldSlots.length, 2);
      await fs.commit(oldSlots.map((slot) => fs.updateWrite("slots/" + slot, { bookingId: group })));
      const requestId = crypto.randomUUID();
      const cancel = () => handlePlayerCancelBooking(bearer(token, {
        body: JSON.stringify({ recurringGroupId: group, reason: "Bận", requestId }),
      }));
      const cancelled = await cancel();
      const summary = await cancelled.json();
      assertEquals(cancelled.status, 200, JSON.stringify(summary));
      assertEquals([summary.count, summary.refundAmount, summary.penaltyAmount], [4, 4 * paid, 0]);
      assertEquals(await (await cancel()).json(), summary);
      for (const { id } of rows) {
        const booking = await fs.get("bookings/" + id);
        const refundId = "refund_" + id;
        const refund = await fs.get("refunds/" + refundId);
        assertEquals([booking?.status, booking?.paymentStatus, refund?.amount, refund?.status],
          ["CANCELLED", "REFUND_PENDING", paid, "PENDING"]);
        const marked = await handleOwnerMarkRefunded(bearer(ownerToken, { body: JSON.stringify({ refundId }) }));
        assertEquals(marked.status, 200, await marked.text());
        assertEquals((await fs.get("bookings/" + id))?.paymentStatus, "REFUNDED");
      }
      for (const id of slots) assertEquals(await fs.get("slots/" + id), null);
    },
  });
}
