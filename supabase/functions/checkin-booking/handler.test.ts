import { assertEquals } from "jsr:@std/assert@1.0.19";
import { handleCheckinBooking } from "./handler.ts";
import { bearer, emulatorToken } from "../_shared/testing.ts";
import { decodeFields, type QueryFilter, type QueryOptions, type Write } from "../_shared/firestore.ts";

Deno.test("checkin-booking: rejects non-POST requests", async () => {
  const req = new Request("https://localhost/checkin-booking", { method: "GET" });
  const res = await handleCheckinBooking(req);
  assertEquals(res.status, 405);
});

Deno.test("checkin-booking: rejects unauthenticated requests", async () => {
  const req = new Request("https://localhost/checkin-booking", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      venueId: "v1",
      bookingId: "b1",
      confirmPayment: true,
    }),
  });
  const res = await handleCheckinBooking(req);
  assertEquals(res.status, 401);
});

// ---- Tra đơn ở server (Rules spec 112 T012: client không query qrToken được) ----


Deno.env.set("FIREBASE_PROJECT_ID", "demo-owner-checkin");
Deno.env.set("FIREBASE_AUTH_EMULATOR_HOST", Deno.env.get("FIREBASE_AUTH_EMULATOR_HOST") ?? "127.0.0.1:9099");

function fakeFirestore(store: Record<string, Record<string, unknown>>) {
  const commits: Write[] = [];
  const queries: { collection: string; filters: QueryFilter[] }[] = [];
  return {
    commits,
    queries,
    firestore: {
      get: async (path: string) => store[path] ?? null,
      commit: async (writes: Write[]) => {
        commits.push(...writes);
        for (const { update } of writes) {
          if (!update) continue;
          const path = update.name.split("/documents/")[1];
          Object.assign(store[path], decodeFields(update.fields));
        }
      },
      query: async (collection: string, filters: QueryFilter[], options: QueryOptions = {}) => {
        queries.push({ collection, filters });
        const cursor = options.startAfter?.[0];
        const after = cursor && "referenceValue" in cursor ? cursor.referenceValue : "";
        return Object.entries(store)
          .filter(([path, data]) =>
            path.startsWith(`${collection}/`) && path > after && filters.every((f) => data[f.field] === f.value))
          .sort(([a], [b]) => a < b ? -1 : a > b ? 1 : 0)
          .slice(0, options.limit)
          .map(([path, data]) => ({
            id: path.split("/").pop()!, path, data, cursorValues: [{ referenceValue: path }],
          }));
      },
    },
  };
}

function seed(): Record<string, Record<string, unknown>> {
  const startAt = new Date(Date.now() + 10 * 60 * 1000).toISOString();
  return {
    "users/owner-a": { ownerStatus: "APPROVED", role:"OWNER", accountStatus:"ACTIVE" },
    "users/owner-b": { ownerStatus: "APPROVED", role:"OWNER", accountStatus:"ACTIVE" },
    "venues/venue-a": { ownerId: "owner-a", status: "ACTIVE" },
    "bookings/booking-1": { venueId: "venue-a", status: "CONFIRMED", qrToken: "qr-abc", startAt,
      endAt:new Date(Date.now()+3600000).toISOString(),total:100000,paymentStatus:"PAID",paymentMethod:"MOCK_WALLET" },
  };
}

function checkinAs(uid: string, body: Record<string, unknown>): Request {
  return bearer(emulatorToken({ sub: uid, user_id: uid, appRole: "OWNER" }), {
    body: JSON.stringify(body),
  });
}

Deno.test("checkin-booking: tra theo qrToken không cần venueId, lấy venueId từ đơn", async () => {
  const { firestore, commits } = fakeFirestore(seed());
  const res = await handleCheckinBooking(checkinAs("owner-a", { bookingId: "qr-abc" }), { firestore });
  assertEquals(res.status, 200);
  assertEquals((await res.json()).bookingId, "booking-1");
  assertEquals(commits.length, 1);
});

Deno.test("checkin-booking: check-in bằng mã đơn không cần venueId", async () => {
  const { firestore } = fakeFirestore(seed());
  const res = await handleCheckinBooking(checkinAs("owner-a", { bookingId: "booking-1" }), { firestore });
  assertEquals(res.status, 200);
});

Deno.test("checkin-booking: đơn của cơ sở người khác trả BOOKING_NOT_FOUND, không ghi gì", async () => {
  const { firestore, commits } = fakeFirestore(seed());
  const res = await handleCheckinBooking(checkinAs("owner-b", { bookingId: "qr-abc" }), { firestore });
  assertEquals(res.status, 404);
  assertEquals((await res.json()).error.code, "BOOKING_NOT_FOUND");
  assertEquals(commits.length, 0);
});

Deno.test("checkin-booking: venueId gửi lên khác cơ sở của đơn → BOOKING_NOT_FOUND", async () => {
  const { firestore } = fakeFirestore(seed());
  const res = await handleCheckinBooking(
    checkinAs("owner-a", { venueId: "venue-x", bookingId: "booking-1" }),
    { firestore },
  );
  assertEquals(res.status, 404);
});

Deno.test("checkin-booking: mã không tồn tại → BOOKING_NOT_FOUND", async () => {
  const { firestore } = fakeFirestore(seed());
  const res = await handleCheckinBooking(checkinAs("owner-a", { bookingId: "khong-co" }), { firestore });
  assertEquals(res.status, 404);
});

function seedShortCode() {
  const store = seed();
  store["bookings/legacy-2812"] = { ...store["bookings/booking-1"], qrToken: "qr-2812" };
  return store;
}

Deno.test("checkin-booking: mã chữ của đơn cũ và QR trả cùng đơn, chỉ check-in một lần", async () => {
  const store = seedShortCode();
  Object.assign(store["bookings/legacy-2812"], { paymentMethod: "AT_VENUE", paymentStatus: "UNPAID" });
  const { firestore, commits } = fakeFirestore(store);
  for (const bookingId of ["SN2812", " #sn2812 ", "SN-2812", " #sn-2812 ", "qr-2812"]) {
    const response = await handleCheckinBooking(checkinAs("owner-a", { bookingId }), { firestore });
    assertEquals(response.status, 200);
    const result = await response.json();
    assertEquals(result.bookingId, "legacy-2812");
    assertEquals(result.requiresPaymentConfirmation, true);
  }
  assertEquals(commits.length, 0);
  const confirmed = await handleCheckinBooking(
    checkinAs("owner-a", { bookingId: "legacy-2812", confirmPayment: true }), { firestore },
  );
  assertEquals(confirmed.status, 200);
  await confirmed.body?.cancel();
  const retry = await handleCheckinBooking(checkinAs("owner-a", { bookingId: "SN2812" }), { firestore });
  assertEquals(retry.status, 409);
  assertEquals((await retry.json()).error.code, "ALREADY_CHECKED_IN");
  assertEquals(commits.length, 1);
});

Deno.test("checkin-booking: legacy ID containing separators resolves with both display formats", async () => {
  const store = seed();
  Object.assign(store["bookings/booking-1"], { paymentMethod: "AT_VENUE", paymentStatus: "UNPAID" });
  const { firestore, commits } = fakeFirestore(store);
  for (const bookingId of ["SNING1", "SN-NG-1"]) {
    const response = await handleCheckinBooking(checkinAs("owner-a", { bookingId }), { firestore });
    assertEquals(response.status, 200);
    assertEquals((await response.json()).bookingId, "booking-1");
  }
  assertEquals(commits.length, 0);
});

Deno.test("checkin-booking: mã trùng qua nhiều trang hoặc nhiều cơ sở dừng trước khi ghi", async () => {
  for (const secondVenue of ["venue-a", "venue-b"]) {
    const store = seedShortCode();
    store["venues/venue-b"] = { ownerId: "owner-a", status: "ACTIVE" };
    store["bookings/zz-old-2812"] = { venueId: secondVenue, status: "CANCELLED" };
    for (let n = 0; n < 132; n++) store[`bookings/page-${n}-5000`] = { venueId: "venue-a" };
    const { firestore, commits } = fakeFirestore(store);
    const response = await handleCheckinBooking(checkinAs("owner-a", { bookingId: "SN2812" }), { firestore });
    assertEquals(response.status, 409);
    assertEquals((await response.json()).error.code, "AMBIGUOUS_BOOKING_CODE");
    assertEquals(commits.length, 0);
    if (secondVenue === "venue-b") {
      const selected = await handleCheckinBooking(
        checkinAs("owner-a", { bookingId: "SN-2812", venueId: "venue-a" }), { firestore },
      );
      assertEquals(selected.status, 200);
      assertEquals((await selected.json()).bookingId, "legacy-2812");
    }
  }
});

Deno.test("checkin-booking: mã ngắn không dò đơn ngoài quyền của chủ sân", async () => {
  const { firestore, queries, commits } = fakeFirestore(seedShortCode());
  for (const venueId of [undefined, "venue-a"]) {
    const response = await handleCheckinBooking(
      checkinAs("owner-b", { bookingId: "SN-2812", venueId }), { firestore },
    );
    assertEquals(response.status, 404);
    assertEquals((await response.json()).error.code, "BOOKING_NOT_FOUND");
  }
  assertEquals(queries.some(({ collection }) => collection === "bookings"), false);
  assertEquals(commits.length, 0);
});

Deno.test("checkin-booking: phân biệt mã sai định dạng và mã ngắn không tồn tại", async () => {
  const { firestore, commits } = fakeFirestore(seedShortCode());
  for (const [bookingId, status, code] of [
    ["#SN-28/12", 400, "INVALID_BOOKING_ID"],
    ["SN-9999", 404, "BOOKING_NOT_FOUND"],
  ] as const) {
    const response = await handleCheckinBooking(checkinAs("owner-a", { bookingId }), { firestore });
    assertEquals(response.status, status);
    assertEquals((await response.json()).error.code, code);
  }
  assertEquals(commits.length, 0);
});

Deno.test("checkin-booking: quét QR giữ nguyên token có hình dạng mã ngắn", async () => {
  const store = seedShortCode();
  store["bookings/booking-1"].qrToken = "SN-2812";
  const { firestore } = fakeFirestore(store);
  const response = await handleCheckinBooking(
    checkinAs("owner-a", { bookingId: "SN-2812", exactCredential: true }), { firestore },
  );
  assertEquals(response.status, 200);
  assertEquals((await response.json()).bookingId, "booking-1");
});

Deno.test("checkin-booking: preview cash still owed does not check in; explicit confirmation updates amounts",async()=>{
  const store=seed();Object.assign(store["bookings/booking-1"],{paymentMethod:"AT_VENUE",paymentStatus:"UNPAID"});
  const {firestore,commits}=fakeFirestore(store);
  const preview=await handleCheckinBooking(checkinAs("owner-a",{bookingId:"booking-1",confirmPayment:false}),{firestore});
  assertEquals(preview.status,200);
  const data=await preview.json();assertEquals(data.requiresPaymentConfirmation,true);assertEquals(data.remainingAmount,100000);
  assertEquals(commits.length,0);
  const checked=await handleCheckinBooking(checkinAs("owner-a",{bookingId:"booking-1",confirmPayment:true}),{firestore});
  assertEquals(checked.status,200);await checked.body?.cancel();
  const {decodeFields}=await import("../_shared/firestore.ts");
  const fields=decodeFields(commits[0].update!.fields);
  assertEquals(fields.paymentStatus,"PAID");assertEquals(fields.paidAmount,100000);assertEquals(fields.remainingAmount,0);
});

Deno.test("checkin-booking: ended booking and blocked current owner cannot mutate",async()=>{
  for(const blocked of [false,true]){
    const store=seed();
    if(blocked)store["users/owner-a"].accountStatus="BLOCKED";
    else Object.assign(store["bookings/booking-1"],{startAt:new Date(Date.now()-3600000),endAt:new Date(Date.now()-1000)});
    const {firestore,commits}=fakeFirestore(store);
    const response=await handleCheckinBooking(checkinAs("owner-a",{bookingId:"booking-1"}),{firestore});
    assertEquals(response.status,blocked?403:400);await response.body?.cancel();assertEquals(commits.length,0);
  }
});

Deno.test("checkin: transfer deposit requires explicit confirmation of the unpaid balance", async () => {
  const store = seed();
  Object.assign(store["bookings/booking-1"], {
    paymentMethod: "TRANSFER_DEPOSIT", paymentStatus: "DEPOSITED", depositAmount: 30000, paidAmount: 30000,
  });
  const { firestore, commits } = fakeFirestore(store);
  for (const confirmPayment of [false, true]) {
    const response = await handleCheckinBooking(checkinAs("owner-a", { bookingId: "booking-1", confirmPayment }), { firestore });
    assertEquals(response.status, 200);
    const result = await response.json();
    assertEquals([result.requiresPaymentConfirmation, result.remainingAmount, commits.length],
      confirmPayment ? [false, 0, 1] : [true, 70000, 0]);
  }
});
