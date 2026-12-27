import * as firestore from "../_shared/firestore.ts";

const vietnamOffset = 7 * 60 * 60_000;
const dayMillis = 24 * 60 * 60_000;
const eligible = new Set(["CONFIRMED", "COMPLETED", "NO_SHOW"]);

function alreadyCurrent(value: unknown, now: Date): boolean {
  const timestamp = value instanceof Date ? value.getTime() : typeof value === "string" ? Date.parse(value) : NaN;
  return timestamp >= now.getTime();
}

export async function handleDailyStats(
  request: Request,
  deps: { store?: Pick<typeof firestore, "query" | "count" | "runTransaction">; now?: Date; cronSecret?: string } = {},
): Promise<Response> {
  if (request.method !== "POST") return new Response(null, { status: 405 });
  const secret = deps.cronSecret ?? Deno.env.get("CRON_SECRET");
  if (!secret || request.headers.get("x-cron-secret") !== secret) return new Response(null, { status: 401 });
  const store = deps.store ?? firestore;
  const now = deps.now ?? new Date();
  const localMidnight = Math.floor((now.getTime() + vietnamOffset) / dayMillis) * dayMillis;
  const end = new Date(localMidnight - vietnamOffset);
  const start = new Date(end.getTime() - dayMillis);
  const day = new Date(start.getTime() + vietnamOffset).toISOString().slice(0, 10).replaceAll("-", "");

  try {
    const select = ["venueId", "status", "paymentStatus", "total", "date", "startAt"];
    const queryLimit = 5001;
    const queryRange = (from: Date | string, to: Date | string) => store.query("bookings", [
      { field: "startAt", op: "GREATER_THAN_OR_EQUAL", value: from },
      { field: "startAt", op: "LESS_THAN", value: to },
    ], { select, limit: queryLimit });
    const batches = await Promise.all([
      queryRange(start, end),
      queryRange(new Date(start.getTime() - dayMillis).toISOString(), new Date(end.getTime() + dayMillis).toISOString()),
      store.query("bookings", [{ field: "date", op: "EQUAL", value: day }], { select, limit: queryLimit }),
    ]);
    if (batches.some((rows) => rows.length >= queryLimit)) throw new Error("Daily booking read limit reached");
    const totals = new Map<string, { bookingCount: number; paidRevenueVnd: number }>();
    for (const { data } of new Map(batches.flat().map((row) => [row.id, row])).values()) {
      const { venueId, startAt, status, paymentStatus, total } = data;
      if (typeof venueId !== "string" || !venueId || venueId.includes("/")) continue;
      const timestamp = startAt instanceof Date ? startAt.getTime() : typeof startAt === "string" ? Date.parse(startAt) : NaN;
      const isSameDay = Number.isFinite(timestamp) ? timestamp >= start.getTime() && timestamp < end.getTime() : data.date === day;
      if (!isSameDay) continue;
      const summary = totals.get(venueId) ?? { bookingCount: 0, paidRevenueVnd: 0 };
      totals.set(venueId, summary);
      if (!eligible.has(String(status))) continue;
      summary.bookingCount++;
      if (paymentStatus === "PAID") {
        if (typeof total !== "number" || !Number.isSafeInteger(total) || total < 0 ||
          !Number.isSafeInteger(summary.paidRevenueVnd + total)) throw new Error("Invalid paid booking total");
        summary.paidRevenueVnd += total;
      }
    }

    const rows = [...totals];
    const [totalUsers, totalVenues] = await Promise.all([store.count("users"), store.count("venues")]);
    const totalBookings = rows.reduce((sum, [, values]) => sum + values.bookingCount, 0);
    const totalRevenue = rows.reduce((sum, [, values]) => sum + values.paidRevenueVnd, 0);
    if (!Number.isSafeInteger(totalRevenue)) throw new Error("Invalid system paid booking total");

    for (let offset = 0; offset < rows.length; offset += 100) {
      await store.runTransaction(async (tx) => {
        const snapshots = await Promise.all(rows.slice(offset, offset + 100).map(async ([venueId, values]) => {
          const path = `venues/${venueId}/dailyStats/${day}`;
          const snapshot = await tx.get(path);
          if (alreadyCurrent(snapshot?.updatedAt, now)) return null;
          const data = { ...values, updatedAt: now };
          return snapshot ? firestore.updateWrite(path, data) : firestore.createWrite(path, data);
        }));
        for (const write of snapshots) if (write) tx.write(write);
      });
    }
    const path = `systemStats/${day}`;
    await store.runTransaction(async (tx) => {
      const previous = await tx.get(path);
      if (alreadyCurrent(previous?.updatedAt, now)) return;
      const snapshot = { totalUsers, totalVenues, totalBookings, totalRevenue, updatedAt: now };
      tx.write(previous ? firestore.updateWrite(path, snapshot) : firestore.createWrite(path, snapshot));
    });
    return Response.json({ day, venues: rows.length });
  } catch {
    return Response.json({ error: "DAILY_STATS_UNAVAILABLE" }, { status: 503 });
  }
}
