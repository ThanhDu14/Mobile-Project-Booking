import { deepStrictEqual as assertEquals, ok as assert } from "node:assert/strict";
import { handleBookingPaymentConfirm } from "../booking-payment-confirm/handler.ts";
import { FakeFirestore } from "../_shared/fake-firestore.ts";
import { handleBookingPaymentTransfer } from "./handler.ts";
import { handleSepayWebhook } from "../sepay-webhook/handler.ts";
import { hmacSha256Hex } from "../_shared/sepay.ts";
import { allocateAmount } from "../_shared/recurring-payment.ts";
import { computeDeposit } from "../_shared/payment-calc.ts";
import samples from "../../../specs/050-payment-voucher/contracts/recurring-payment-sessions.json" with {
  type: "json",
};

Deno.env.set("FIREBASE_PROJECT_ID", Deno.env.get("FIREBASE_PROJECT_ID") ?? "demo-smashnow");

const now = new Date("2026-11-20T03:00:00Z"),
  until = new Date(+now + 240000),
  uid = "p1",
  id = "9a8b7c6d-0000-4111-8222-333344445555",
  code = "SNPAAAA2222";
const groupPath = "recurringGroups/" + id;
const dates = ["20261127", "20261204", "20261211", "20261218"];
const mixedDates = ["20261127", "20261128", "20261204", "20261205"];
const options = ["TRANSFER_FULL", "TRANSFER_DEPOSIT"] as const;
type Option = typeof options[number];

function setup(mixed = false) {
  const fs = new FakeFirestore(() => now);
  fs.seed("users/owner1", { role: "OWNER", ownerStatus: "APPROVED", accountStatus: "ACTIVE" });
  fs.seed("venues/v1", {
    ownerId: "owner1",
    name: "Sân giả",
    address: "Mẫu",
    status: "ACTIVE",
    payoutAccount: {
      bankBin: "970422",
      bankShortName: "MBBank",
      accountNumber: "0123456789",
      accountHolderName: "TEST",
    },
  });
  fs.seed("venues/v1/courts/c1", { name: "Sân 1", surfaceType: "PU" });
  fs.seed("venues/v1/priceRules/r1", { daysOfWeek: [5], startTime: "0600", endTime: "2200", pricePerHour: 120000 });
  fs.seed("venues/v1/priceRules/r2", { daysOfWeek: [6], startTime: "0600", endTime: "2200", pricePerHour: 151000 });
  fs.seed("systemVouchers/ODD10", {
    type: "FIXED",
    value: 10001,
    minOrderTotal: 0,
    validFrom: "2026-11-01T00:00:00+07:00",
    validTo: "2026-11-30T23:59:59+07:00",
    usageLimit: 10,
    usedCount: 0,
    perUserLimit: 1,
    isActive: true,
  });
  fs.seed(groupPath, {
    userId: uid,
    venueId: "v1",
    status: "HOLD",
    holdExpiresAt: until,
    total: 480000,
    subtotal: 480000,
    depositAmount: 144000,
    paymentStatus: "PENDING",
    totalSessions: 4,
  });
  // 041 chỉ có price, thiếu total và items. Ghi ngược thứ tự ngày để kiểm tra phân bổ.
  for (const date of [...(mixed ? mixedDates : dates)].reverse()) {
    const slotIds = ["1800", "1830"].map((t) => "c1_" + date + "_" + t);
    for (const s of slotIds) {
      fs.seed("slots/" + s, {
        venueId: "v1",
        courtId: "c1",
        date,
        status: "HELD",
        holdBy: uid,
        holdExpiresAt: until,
        bookingId: id,
      });
    }
    fs.seed("bookings/" + date, {
      userId: uid,
      recurringGroupId: id,
      venueId: "v1",
      courtId: "c1",
      courtName: "Sân 1",
      date,
      startTime: "1800",
      endTime: "1900",
      slotIds,
      status: "HOLD",
      price: 120000,
      depositAmount: 36000,
    });
  }
  return fs;
}
async function start(fs: FakeFirestore, option: Option, mixed = false) {
  const api = new Request("http://localhost/functions/v1/booking-payment-transfer", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      requestId: id,
      recurringGroupId: id,
      venueId: "v1",
      slotIds: [],
      option,
      voucherCode: mixed ? "ODD10" : null,
      expectedTotal: mixed ? 531999 : 480000,
    }),
  });
  const result = await handleBookingPaymentTransfer(api, {
    firestore: fs,
    now: () => now,
    newCode: () => code,
    sleep: () => Promise.resolve(),
    authenticate: () => Promise.resolve({ uid }),
  });
  return result;
}

async function callback(fs: FakeFirestore, amount: number) {
  const secret = "fake",
    ts = String(+now / 1000),
    raw = JSON.stringify({
      id: 2,
      gateway: "MBBank",
      transactionDate: "2026-11-20 10:00:00",
      accountNumber: "0123456789",
      code,
      content: code + " dat san",
      transferType: "in",
      transferAmount: amount,
      accumulated: 0,
      referenceCode: "FAKE",
    });
  const signature = "sha256=" + await hmacSha256Hex(secret, ts + "." + raw);
  const hook = new Request("http://localhost/sepay-webhook", {
    method: "POST",
    headers: { "Content-Type": "application/json", "x-sepay-signature": signature, "x-sepay-timestamp": ts },
    body: raw,
  });
  const res = await handleSepayWebhook(hook, { firestore: fs, secret, now: () => now, nowSeconds: () => +now / 1000 });
  assertEquals(res.status, 200);
  return (await res.json()).outcome;
}

for (const option of options) {
  Deno.test("041 → 050 → 060 · " + option + " · 4 × 120.000đ, retry và webhook lặp", async () => {
    const fs = setup();
    const full = option === "TRANSFER_FULL";
    const paid = full ? 120000 : 36000;
    for (let i = 0; i < 2; i++) {
      const res = await start(fs, option);
      assertEquals(res.status, 200);
      assertEquals((await res.json()).amountDue, 4 * paid);
    }
    for (const date of dates) {
      const row = fs.read("bookings/" + date)!;
      assertEquals([row.amountDue, row.paidAmount, row.remainingAmount], [paid, 0, 120000]);
    }
    assertEquals(await callback(fs, 4 * paid), "CONFIRMED");
    assertEquals(await callback(fs, 4 * paid), "DUPLICATE");
    assertEquals(fs.children("refunds").length, 0);
    const group = fs.read(groupPath)!;
    assertEquals([group.status, group.total, group.paidAmount, group.remainingAmount], [
      "DONE",
      480000,
      4 * paid,
      480000 - 4 * paid,
    ]);
    for (const date of dates) {
      const session = fs.read("bookings/" + date)!;
      assertEquals([session.status, session.paymentStatus, session.paymentMethod], [
        "PENDING",
        full ? "PAID" : "DEPOSITED",
        option,
      ]);
      assertEquals([session.total, session.depositAmount, session.paidAmount, session.remainingAmount], [
        120000,
        full ? 0 : paid,
        paid,
        120000 - paid,
      ]);
      assert(session.createdAt instanceof Date && session.updatedAt instanceof Date);
      assert(session.startAt instanceof Date && session.endAt instanceof Date);
      assertEquals(+session.endAt - +session.startAt, 3600000);
      assertEquals((session.items as { price: number }[]).map((item) => item.price), [60000, 60000]);
      for (const slotId of session.slotIds as string[]) {
        const slot = fs.read("slots/" + slotId)!;
        assertEquals([slot.status, slot.bookingId, slot.holdExpiresAt], ["BOOKED", date, null]);
      }
    }
    // Mapper Kotlin 060 đọc lại chính bản ghi mẫu này.
    assertEquals(JSON.parse(JSON.stringify(fs.read("bookings/" + dates[0]))), samples[option]);
  });

  Deno.test("Giá khác nhau, giá client cũ và voucher lẻ · " + option, async () => {
    const fs = setup(true);
    const res = await start(fs, option, true);
    assertEquals(res.status, 200);
    const due = option === "TRANSFER_FULL" ? 531999 : 160000;
    assertEquals((await res.json()).amountDue, due);
    assertEquals(await callback(fs, due), "CONFIRMED");
    const group = fs.read(groupPath)!;
    const rows = mixedDates.map((date) => fs.read("bookings/" + date)!);
    assertEquals(rows.map((r) => r.subtotal), [120000, 151000, 120000, 151000]);
    assertEquals(rows.map((r) => r.discount), [2214, 2786, 2214, 2787]);
    for (
      const key of ["subtotal", "discount", "total", "amountDue", "depositAmount", "paidAmount", "remainingAmount"]
    ) {
      assertEquals(rows.reduce((sum, r) => sum + Number(r[key]), 0), group[key], key);
    }
    for (const row of rows) {
      assertEquals(Number(row.total), Number(row.subtotal) - Number(row.discount));
      assertEquals(Number(row.paidAmount) + Number(row.remainingAmount), row.total);
      assert(Number(row.remainingAmount) >= 0 && Number(row.paidAmount) >= 0);
    }
  });
}

Deno.test("Từ chối slot trùng giữa hai buổi trước khi cấp mã", async () => {
  const fs = setup();
  fs.seed("bookings/" + dates[1], {
    ...fs.read("bookings/" + dates[1]),
    slotIds: fs.read("bookings/" + dates[0])!.slotIds,
  });
  const res = await start(fs, "TRANSFER_FULL");
  assertEquals(res.status, 409);
  assertEquals(fs.children("paymentCodes").length, 0);
});

for (const bad of [{ total: null }, { total: 120001 }, { status: "EXPIRED" }, { userId: "other" }, { amountDue: 0 }]) {
  Deno.test("Webhook không chốt nhóm bị lệch · " + JSON.stringify(bad), async () => {
    const fs = setup();
    const res = await start(fs, "TRANSFER_DEPOSIT");
    assertEquals(res.status, 200);
    const path = "bookings/" + dates[0];
    fs.seed(path, { ...fs.read(path), ...bad });
    assertEquals(await callback(fs, 144000), "LATE_TRANSFER");
    assertEquals(await callback(fs, 144000), "DUPLICATE");
    assertEquals(fs.children("refunds").length, 1);
    assertEquals(fs.children("refunds")[0].data.amount, 144000);
    assertEquals(fs.read(groupPath)!.paidAmount, 0);
    assert(fs.children("slots").every((s) => s.data.status === "HELD"));
  });
}

Deno.test("Phần lẻ không làm âm buổi cuối miễn phí hoặc giá thấp", () => {
  assertEquals(allocateAmount(3, [2, 2, 0]), [1, 2, 0]);
  assertEquals(allocateAmount(5, [2, 2, 2, 1]), [1, 1, 2, 1]);
  assertEquals(allocateAmount(0, [0, 0]), [0, 0]);
});

for (const released of [false, true]) {
  Deno.test("R4 · trong lúc chờ cron, chỉ chốt khi mọi slot còn thuộc nhóm · released=" + released, async () => {
    const fs = setup();
    assertEquals((await start(fs, "TRANSFER_FULL")).status, 200);
    const expired = new Date(+now - 1);
    for (
      const path of [
        groupPath,
        ...dates.map((date) => "bookings/" + date),
        ...fs.children("slots").map((s) => "slots/" + s.id),
      ]
    ) {
      fs.seed(path, { ...fs.read(path), holdExpiresAt: expired });
    }
    if (released) {
      fs.seed("slots/c1_20261127_1800", { status: "HELD", bookingId: "another", holdBy: "p1", holdExpiresAt: until });
    }
    assertEquals(await callback(fs, 480000), released ? "LATE_TRANSFER" : "CONFIRMED");
    assertEquals(fs.read(groupPath)!.paidAmount, released ? 0 : 480000);
    assertEquals(fs.children("refunds").length, released ? 1 : 0);
  });
}

Deno.test("Mở lại QR không đổi từ cọc sang trả đủ hoặc khôi phục slot đã nhả", async () => {
  const fs = setup();
  assertEquals((await start(fs, "TRANSFER_DEPOSIT")).status, 200);
  assertEquals((await start(fs, "TRANSFER_FULL")).status, 409);
  fs.seed("slots/c1_20261127_1800", { status: "AVAILABLE" });
  assertEquals((await start(fs, "TRANSFER_DEPOSIT")).status, 409);
  assertEquals(fs.children("paymentCodes").length, 1);
  assertEquals(fs.read(groupPath)!.amountDue, 144000);
});

Deno.test("Đổi sang tại sân giữ từng buổi, tiền về theo mã cũ chỉ tạo một khoản hoàn", async () => {
  const fs = setup(true);
  assertEquals((await start(fs, "TRANSFER_DEPOSIT", true)).status, 200);
  const api = new Request("http://localhost/booking-payment-confirm", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      requestId: id,
      recurringGroupId: id,
      venueId: "v1",
      slotIds: [],
      voucherCode: "ODD10",
      expectedTotal: 531999,
    }),
  });
  const res = await handleBookingPaymentConfirm(api, {
    firestore: fs,
    now: () => now,
    authenticate: () => Promise.resolve({ uid }),
  });
  assertEquals(res.status, 200, await res.text());
  assertEquals(fs.read("paymentCodes/" + code)!.active, false);
  assertEquals(fs.read("systemVouchers/ODD10")!.usedCount, 1);
  for (const date of mixedDates) {
    const s = fs.read("bookings/" + date)!;
    assertEquals([s.paymentMethod, s.paymentStatus, s.amountDue, s.depositAmount, s.paidAmount, s.remainingAmount], [
      "AT_VENUE",
      "UNPAID",
      0,
      0,
      0,
      s.total,
    ]);
    assert(s.createdAt instanceof Date && s.startAt instanceof Date);
    assertEquals(fs.read("slots/c1_" + date + "_1800")!.bookingId, date);
  }
  assertEquals(await callback(fs, 160000), "LATE_TRANSFER");
  assertEquals(await callback(fs, 160000), "DUPLICATE");
  assertEquals(fs.children("refunds").length, 1);
  assertEquals(fs.read(groupPath)!.paidAmount, 0);
});

Deno.test("Không cấp mã khi thiếu địa chỉ bắt buộc cho 060", async () => {
  const fs = setup();
  fs.seed("venues/v1", { ...fs.read("venues/v1"), address: " " });
  const res = await start(fs, "TRANSFER_DEPOSIT");
  assertEquals(res.status, 409);
  assertEquals(fs.children("paymentCodes").length, 0);
});

Deno.test("4–84 buổi · tổng từng khoản được bảo toàn kể cả buổi miễn phí và giảm toàn bộ", () => {
  // Cố định seed để có thể chạy lại đúng bộ giá và mức giảm đã kiểm tra.
  let seed = 123;
  function sample(limit: number) {
    seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0;
    return seed % limit;
  }
  const sum = (values: number[]) => values.reduce((a, b) => a + b, 0);
  for (let size = 4; size <= 84; size++) {
    for (let i = 0; i < 100; i++) {
      const prices = Array.from({ length: size }, () => sample(8) ? sample(10_000_000) : 0);
      const subtotal = sum(prices);
      const discount = i === 0 ? subtotal : sample(subtotal + 1);
      const discounts = allocateAmount(discount, prices);
      const totals = prices.map((price, j) => price - discounts[j]);
      const total = subtotal - discount;
      assertEquals(sum(totals), total);
      for (const due of [total, computeDeposit(total)]) {
        const paid = allocateAmount(due, totals);
        assertEquals(sum(paid), due);
        assert(paid.every((v, j) => Number.isSafeInteger(v) && v >= 0 && v <= totals[j]));
      }
    }
  }
});
