import { HttpError } from "./auth.ts";
import type {
  FirestoreTransaction,
  QueryDocument,
  QueryFilter,
} from "./firestore.ts";

const DAY = 86_400_000;
const LIMIT = 5001;
const timing = ["startAt", "endAt", "date", "startTime", "endTime"];

export const vietnamDate = (date: Date) =>
  new Date(date.getTime() + 7 * 3_600_000).toISOString().slice(0, 10);

export function ownerReportRange(startDate: unknown, endDate: unknown) {
  function midnight(value: unknown) {
    if (typeof value !== "string" || !/^\d{4}-\d{2}-\d{2}$/.test(value)) {
      throw new HttpError(400, "INVALID_DATE", "Ngày không hợp lệ");
    }
    const parsed = new Date(value + "T00:00:00+07:00");
    if (!Number.isFinite(parsed.getTime()) || vietnamDate(parsed) !== value) {
      throw new HttpError(400, "INVALID_DATE", "Ngày không hợp lệ");
    }
    return parsed;
  }
  const start = midnight(startDate);
  const end = new Date(midnight(endDate).getTime() + DAY);
  const days = (end.getTime() - start.getTime()) / DAY;
  if (days < 1 || days > 30) {
    throw new HttpError(400, "INVALID_RANGE", "Chọn khoảng từ 1 đến 30 ngày");
  }
  const dates = Array.from(
    { length: days },
    (_, i) =>
      vietnamDate(new Date(start.getTime() + i * DAY)).replaceAll("-", ""),
  );
  return { start, end, dates };
}

type Range = ReturnType<typeof ownerReportRange>;
type TimedRow = {
  id: string;
  fields: Record<string, unknown>;
  startAt: Date;
  endAt: Date;
};

function instant(
  data: Record<string, unknown>,
  field: "startAt" | "endAt",
): Date | null {
  const value = data[field];
  const direct = value instanceof Date
    ? value
    : typeof value === "string"
    ? new Date(value)
    : null;
  if (direct && Number.isFinite(direct.getTime())) return direct;
  const date = String(data.date ?? "");
  const time = String(
    data[field === "startAt" ? "startTime" : "endTime"] ?? "",
  );
  if (!/^\d{8}$/.test(date) || !/^\d{4}$/.test(time)) return null;
  const parsed = new Date(
    `${date.slice(0, 4)}-${date.slice(4, 6)}-${date.slice(6, 8)}T${
      time.slice(0, 2)
    }:${time.slice(2)}:00+07:00`,
  );
  return Number.isFinite(parsed.getTime()) ? parsed : null;
}

function rowsWithTimes(
  groups: QueryDocument[][],
  fields: string[],
): TimedRow[] {
  if (groups.some((rows) => rows.length >= LIMIT)) {
    throw new HttpError(
      409,
      "REPORT_LIMIT",
      "Quá nhiều dữ liệu trong kỳ. Chọn khoảng ngắn hơn.",
    );
  }
  const unique = new Map(groups.flat().map((row) => [row.id, row]));
  return [...unique.values()].map(({ id, data }) => {
    const startAt = instant(data, "startAt");
    const endAt = instant(data, "endAt");
    if (!startAt || !endAt || endAt <= startAt) {
      throw new HttpError(
        409,
        "INVALID_REPORT_DATA",
        "Dữ liệu thời gian chưa đầy đủ",
      );
    }
    return {
      id,
      fields: Object.fromEntries(
        fields.filter((key) => key in data).map((key) => [key, data[key]]),
      ),
      startAt,
      endAt,
    };
  });
}

const venueFilter = (venueId: string): QueryFilter => ({
  field: "venueId",
  op: "EQUAL",
  value: venueId,
});

/** Call after proving current authority over venueId in the same transaction. */
export async function readOwnerReportBookings(
  tx: FirestoreTransaction,
  venueId: string,
  range: Range,
  fields: string[],
) {
  const { start, end, dates } = range;
  const select = [...timing, ...fields];
  const venue = venueFilter(venueId);
  const lower = new Date(start.getTime() - DAY);
  const groups: QueryDocument[][] = [];
  // Firestore orders timestamps and legacy ISO strings as different types.
  for (
    const [from, to] of [[lower, end], [
      lower.toISOString(),
      new Date(end.getTime() + DAY).toISOString(),
    ]] as const
  ) {
    groups.push(
      await tx.query("bookings", [
        venue,
        { field: "startAt", op: "GREATER_THAN_OR_EQUAL", value: from },
        { field: "startAt", op: "LESS_THAN", value: to },
      ], { limit: LIMIT, select }),
    );
  }
  groups.push(
    await tx.query("bookings", [venue, {
      field: "date",
      op: "IN",
      value: dates,
    }], { limit: LIMIT, select }),
  );
  return rowsWithTimes(groups, select).filter((row) =>
    row.startAt < end && row.endAt > start
  );
}

export async function readOwnerReportSlots(
  tx: FirestoreTransaction,
  venueId: string,
  range: Range,
  fields: string[],
) {
  const select = [...timing, ...fields];
  const rows = await tx.query("slots", [venueFilter(venueId), {
    field: "date",
    op: "IN",
    value: range.dates,
  }], { limit: LIMIT, select });
  return rowsWithTimes([rows], select);
}
