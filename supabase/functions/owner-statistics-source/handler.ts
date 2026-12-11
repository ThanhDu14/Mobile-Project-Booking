import { errorResponse, HttpError, verifyIdToken, type VerifiedToken } from "../_shared/auth.ts";
import * as firestore from "../_shared/firestore.ts";
import { requireOwnerVenue } from "../_shared/owner-access.ts";
import { ownerReportRange, readOwnerReportBookings, readOwnerReportSlots } from "../_shared/owner-report-source.ts";

const BOOKING_FIELDS = ["status", "paymentStatus", "paymentMethod", "total", "depositAmount", "refundAmount"];
const SLOT_FIELDS = ["courtId", "status", "blockReason", "bookingId"];
const pick = (data: Record<string, unknown>, fields: string[]) => Object.fromEntries(fields.filter(key => key in data).map(key => [key, data[key]]));

export interface OwnerStatisticsDeps {
  verifyToken?: (request: Request) => Promise<VerifiedToken>;
  runTransaction?: typeof firestore.runTransaction;
}

/** Bounded, venue-scoped snapshot. QR, player identity and other private fields never leave the server. */
export async function handleOwnerStatisticsSource(req: Request, deps: OwnerStatisticsDeps = {}): Promise<Response> {
  if (req.method !== "POST") return errorResponse(405, "METHOD_NOT_ALLOWED", "Chỉ hỗ trợ POST");
  try {
    const token = await (deps.verifyToken ?? verifyIdToken)(req);
    const body = await req.json();
    const venueId = typeof body.venueId === "string" ? body.venueId.trim() : "";
    if (!venueId || venueId.includes("/")) throw new HttpError(400, "INVALID_VENUE", "Cơ sở không hợp lệ");
    const range = ownerReportRange(body.startDate, body.endDate);
    const result = await (deps.runTransaction ?? firestore.runTransaction)(async tx => {
      if (token.appRole !== "OWNER" && token.appRole !== "ADMIN") throw new HttpError(403,"FORBIDDEN","Tài khoản không có quyền quản lý cơ sở");
      const venue = await requireOwnerVenue(tx, token, venueId);
      const courts = await tx.query("courts",[],{parent:`venues/${venueId}`,select:["isActive"]});
      const rules = await tx.query("priceRules",[],{parent:`venues/${venueId}`,select:["daysOfWeek","startTime","endTime","pricePerHour"]});
      const bookings = await readOwnerReportBookings(tx, venueId, range, BOOKING_FIELDS);
      const slots = await readOwnerReportSlots(tx, venueId, range, SLOT_FIELDS);
      return {bookings:bookings.map(row=>({...row.fields,bookingId:row.id,startAt:row.startAt.toISOString(),endAt:row.endAt.toISOString()})),
        slots:slots.map(row=>({...row.fields,slotId:row.id,startAt:row.startAt.toISOString(),endAt:row.endAt.toISOString()})),
        availability:{openTime:venue.openTime,closeTime:venue.closeTime,
        courtIds:courts.filter(row=>row.data.isActive!==false).map(row=>row.id),
        priceRules:rules.map(row=>pick(row.data,["daysOfWeek","startTime","endTime","pricePerHour"]))},computedAt:new Date().toISOString()};
    });
    return Response.json(result);
  } catch(error) {
    if (error instanceof HttpError) return errorResponse(error.status,error.code,error.message);
    return errorResponse(503,"STATS_UNAVAILABLE","Chưa tải được thống kê. Vui lòng thử lại.");
  }
}
