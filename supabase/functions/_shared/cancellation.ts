import { HttpError } from "./auth.ts";
import { type FirestoreTransaction, type Write } from "./firestore.ts";
import { type Doc } from "./payment-order.ts";
import {
  loadRedemption,
  loadUserUsageCount,
  returnUsedWrites,
  voucherPath,
  type VoucherRef,
} from "./payment-voucher.ts";

type Session = { id: string; data: Doc };
const invalid = () =>
  new HttpError(
    409,
    "INVALID_STATE",
    "Không thể đối chiếu số tiền hoặc các buổi trong nhóm",
  );
export function money(value: unknown): number {
  if (typeof value !== "number" || !Number.isSafeInteger(value) || value < 0) {
    throw invalid();
  }
  return value;
}

/** Never use the proposed deposit as evidence of an actual payment. */
export function paidByPlayer(row: Doc): number {
  if (row.paymentStatus === "PAID") {
    const paid = money(row.paidAmount ?? row.total);
    if (row.total != null && paid !== row.total) throw invalid();
    return paid;
  }
  if (row.paymentStatus === "DEPOSITED") {
    const paid = money(row.paidAmount ?? row.depositAmount);
    if (
      (row.depositAmount != null && paid !== row.depositAmount) ||
      (row.total != null && paid > money(row.total))
    ) {
      throw invalid();
    }
    return paid;
  }
  if (
    row.paymentStatus == null &&
    ["DEPOSIT", "MOCK_WALLET", "WALLET"].includes(String(row.paymentMethod))
  ) {
    return money(row.paidAmount);
  }
  if (row.paymentMethod === "AT_VENUE" && !row.paidAmount) return 0;
  throw invalid();
}

export async function readGroup(
  tx: FirestoreTransaction,
  key: string,
  uid: string,
) {
  const group = await tx.get(`recurringGroups/${key}`);
  if (!group || group.userId !== uid) {
    throw new HttpError(404, "GROUP_NOT_FOUND", "Không tìm thấy lịch");
  }
  if (group.status !== "DONE") throw invalid();
  const rows = (await tx.query("bookings", [{
    field: "recurringGroupId",
    op: "EQUAL",
    value: key,
  }]))
    .filter((row) => row.data.userId === uid);
  const ids = group.paymentSessionIds;
  if (
    !rows.length || rows.length !== group.totalSessions ||
    (ids != null &&
      (!Array.isArray(ids) || ids.length !== rows.length ||
        rows.some((r) => !ids.includes(r.id))))
  ) throw invalid();
  let total = 0, paid = 0;
  for (const { data } of rows) {
    if (
      data.venueId !== group.venueId ||
      data.paymentMethod !== group.paymentMethod ||
      money(data.total) !== money(data.paidAmount) + money(data.remainingAmount)
    ) throw invalid();
    total += money(data.total);
    paid += money(data.checkedInAt ? data.amountDue : data.paidAmount);
  }
  if (money(group.total) !== total || money(group.paidAmount) !== paid) {
    throw invalid();
  }
  return { group, rows };
}

/** Project this transaction's edits onto the original rows. A partial or late cancellation never returns a shared use. */
export async function voucherReturn(
  tx: FirestoreTransaction,
  key: string,
  order: Doc,
  rows: Session[],
  eligibleIds: Set<string>,
): Promise<Write[]> {
  if (
    !order.voucherCode || !rows.every(({ id, data }) =>
      eligibleIds.has(id) ||
      (["CANCELLED", "REJECTED"].includes(String(data.status)) &&
        data.fullRefundEligible === true)
    )
  ) return [];
  if (
    typeof order.voucherCode !== "string" || order.voucherCode.includes("/") ||
    (order.voucherScope !== "VENUE" && order.voucherScope !== "SYSTEM") ||
    typeof order.venueId !== "string" || typeof order.userId !== "string"
  ) throw invalid();
  const ref: VoucherRef = {
    scope: order.voucherScope,
    venueId: order.venueId,
    code: order.voucherCode,
  };
  const redemption = await loadRedemption(tx, ref, key);
  if (
    redemption?.status !== "USED" || redemption.userId !== order.userId ||
    !money((await tx.get(voucherPath(ref)))?.usedCount) ||
    (await loadUserUsageCount(tx, ref, order.userId)) < 1
  ) throw invalid();
  return returnUsedWrites(ref, key, redemption);
}

export async function returnAfterRejection(
  tx: FirestoreTransaction,
  id: string,
  booking: Doc,
) {
  if (!booking.voucherCode) return [];
  const key = booking.recurringGroupId;
  if (key == null) {
    return voucherReturn(
      tx,
      id,
      booking,
      [{ id, data: booking }],
      new Set([id]),
    );
  }
  if (typeof key !== "string" || key.includes("/")) throw invalid();
  const { group, rows } = await readGroup(tx, key, String(booking.userId));
  return voucherReturn(tx, key, group, rows, new Set([id]));
}
