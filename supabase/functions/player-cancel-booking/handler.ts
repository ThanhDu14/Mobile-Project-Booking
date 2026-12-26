import { errorResponse, HttpError, requireUser, type verifyIdToken } from "../_shared/auth.ts";
import * as fs from "../_shared/firestore.ts";
import { readJsonObject, runWithBackoff } from "../_shared/dropin-tx.ts";
import { money, paidByPlayer, readGroup, voucherReturn } from "../_shared/cancellation.ts";
import { refundCreateWrite, refundIdFor } from "../_shared/refunds.ts";
import { type Doc } from "../_shared/payment-order.ts";

export interface PlayerCancelBookingDeps {
  firestore?: Pick<typeof fs, "runTransaction">;
  verifyToken?: typeof verifyIdToken;
  now?: () => Date;
}

const idOk = (v: unknown): v is string => typeof v === "string" && /^[A-Za-z0-9_-]{1,256}$/.test(v);
const conflict = (code: string) => new HttpError(409, code, "Lịch hoặc số tiền đã thay đổi. Hãy tải lại.");

function quote(row: Doc, now: Date, single: boolean) {
  let error: string | undefined;
  const start = row.startAt instanceof Date ? +row.startAt : Date.parse(String(row.startAt));
  if (row.status !== "PENDING" && row.status !== "CONFIRMED") {
    if (!["CANCELLED", "REJECTED", "NO_SHOW", "COMPLETED"].includes(String(row.status))) {
      throw conflict("INVALID_BOOKING_STATUS");
    }
    error = "INVALID_BOOKING_STATUS";
  } else if (row.checkedInAt) error = "ALREADY_CHECKED_IN";
  else if (!Number.isFinite(start)) throw conflict("INVALID_BOOKING_TIME");
  else if (start <= +now) error = "BOOKING_ALREADY_STARTED";
  if (error) {
    if (single) throw conflict(error);
    return null;
  }
  const paid = paidByPlayer(row);
  const deposit = ["DEPOSIT", "TRANSFER_DEPOSIT"].includes(String(row.paymentMethod));
  const full = ["MOCK_WALLET", "WALLET", "TRANSFER_FULL"].includes(String(row.paymentMethod));
  if (!deposit && !full && (row.paymentMethod !== "AT_VENUE" || paid !== 0)) throw conflict("INVALID_PAYMENT_DATA");
  const eligible = row.status === "PENDING" || start - +now >= 240 * 60_000;
  const penalty = eligible ? 0 : deposit ? paid : Number(BigInt(paid) * 3n / 10000n) * 1000;
  return { refundAmount: paid - penalty, penaltyAmount: penalty, fullRefundEligible: eligible };
}

async function releaseSlots(tx: fs.FirestoreTransaction, id: string, row: Doc, writes: fs.Write[]) {
  if (!idOk(row.venueId)) throw conflict("INVALID_VENUE");
  const ids = new Set([
    ...(Array.isArray(row.slotIds) ? row.slotIds : []),
    ...(Array.isArray(row.items) ? row.items.map((item) => item?.slotId) : []),
  ]);
  if (!ids.size) throw conflict("SLOT_MISMATCH");
  for (const slotId of ids) {
    if (!idOk(slotId)) throw conflict("SLOT_MISMATCH");
    const path = `slots/${slotId}`;
    const slot = await tx.get(path);
    if (!slot || slot.status !== "BOOKED" || slot.bookingId !== id || slot.venueId !== row.venueId) {
      throw conflict("SLOT_MISMATCH");
    }
    writes.push(fs.deleteWrite(path));
  }
}

export async function handlePlayerCancelBooking(req: Request, deps: PlayerCancelBookingDeps = {}): Promise<Response> {
  if (req.method !== "POST") return errorResponse(405, "METHOD_NOT_ALLOWED", "Chỉ hỗ trợ POST");
  try {
    const token = await (deps.verifyToken ?? requireUser)(req);
    if (!["PLAYER", "ADMIN"].includes(String(token.appRole))) {
      throw new HttpError(403, "FORBIDDEN", "Không có quyền hủy");
    }
    const { bookingId, recurringGroupId, reason, requestId } = await readJsonObject(req);
    const single = idOk(bookingId);
    if (!(single ? recurringGroupId == null : bookingId == null && idOk(recurringGroupId)) || !idOk(requestId)) {
      throw new HttpError(400, "INVALID_ARGUMENT", "Cần mã yêu cầu và đúng một mã đơn hoặc nhóm");
    }
    if (typeof reason !== "string" || !reason.trim() || reason.trim().length > 250) {
      throw new HttpError(400, "INVALID_REASON", "Lý do hủy cần từ 1 đến 250 ký tự");
    }
    const target = single ? { bookingId } : { recurringGroupId };
    const path = `bookingCancellationRequests/${token.uid}/requests/${requestId}`;
    const result = await runWithBackoff<Doc>({ firestore: deps.firestore ?? fs }, async (tx) => {
      const replay = await tx.get(path);
      if (replay) {
        if (
          replay.bookingId !== (bookingId ?? undefined) || replay.recurringGroupId !== (recurringGroupId ?? undefined)
        ) {
          throw conflict("REQUEST_ID_REUSED");
        }
        return { result: replay, writes: [] };
      }
      const booking = single ? await tx.get(`bookings/${bookingId}`) : null;
      if (single && (!booking || booking.userId !== token.uid)) {
        throw new HttpError(404, "BOOKING_NOT_FOUND", "Không tìm thấy đơn");
      }
      if (booking?.status === "CANCELLED" && booking.cancelledBy === "USER") {
        return {
          result: {
            ...target,
            success: true,
            status: "CANCELLED",
            cancelledAt: booking.cancelledAt,
            refundAmount: money(booking.refundAmount),
            penaltyAmount: money(booking.penaltyAmount),
          },
          writes: [],
        };
      }
      const key = booking ? booking.recurringGroupId : recurringGroupId;
      if (key != null && !idOk(key)) throw conflict("INVALID_GROUP");
      const { group, rows } = key != null
        ? await readGroup(tx, key, token.uid)
        : { group: booking!, rows: [{ id: String(bookingId), data: booking! }] };
      const writes: fs.Write[] = [];
      const eligible = new Set<string>();
      const now = deps.now?.() ?? new Date();
      let refundAmount = 0, penaltyAmount = 0, count = 0;
      for (const { id, data } of rows) {
        if (single && id !== bookingId) continue;
        const amounts = quote(data, now, single);
        if (!amounts) continue;
        if (amounts.fullRefundEligible) eligible.add(id);
        count++;
        refundAmount += amounts.refundAmount;
        penaltyAmount += amounts.penaltyAmount;
        await releaseSlots(tx, id, data, writes);
        writes.push(fs.updateWrite(`bookings/${id}`, {
          status: "CANCELLED",
          cancelledBy: "USER",
          cancelReason: reason.trim(),
          cancelledAt: now,
          updatedAt: now,
          ...amounts,
          ...(amounts.refundAmount ? { paymentStatus: "REFUND_PENDING" } : {}),
        }));
        if (amounts.refundAmount) {
          writes.push(
            refundCreateWrite({
              id: refundIdFor({ bookingId: id }),
              bookingId: id,
              recurringGroupId: key ?? null,
              venueId: String(data.venueId),
              userId: token.uid,
              amount: amounts.refundAmount,
              penaltyAmount: amounts.penaltyAmount,
              reason: "CANCELLED",
            }),
          );
        }
      }
      if (!count) throw conflict("NO_ELIGIBLE_SESSIONS");
      writes.push(...await voucherReturn(tx, key ?? String(bookingId), group, rows, eligible));
      const result = {
        ...target,
        success: true,
        status: "CANCELLED",
        count,
        refundAmount: money(refundAmount),
        penaltyAmount: money(penaltyAmount),
        cancelledAt: now,
      };
      writes.push(fs.createWrite(path, result));
      if (writes.length > 500) throw conflict("GROUP_TOO_LARGE");
      return { result, writes };
    });
    return Response.json(result);
  } catch (e) {
    if (e instanceof HttpError) return errorResponse(e.status, e.code, e.message);
    if (e instanceof fs.FirestoreError && ["ABORTED", "ALREADY_EXISTS", "NOT_FOUND"].includes(e.code)) {
      return errorResponse(409, "BOOKING_CONFLICT", "Lịch đã thay đổi. Hãy tải lại.");
    }
    return errorResponse(500, "INTERNAL", "Không xác nhận được kết quả hủy");
  }
}
