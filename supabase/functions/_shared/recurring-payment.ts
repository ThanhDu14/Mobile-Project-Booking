import { HttpError } from "./auth.ts";
import {
  asDate,
  asNumber,
  type Doc,
  itemsOf,
  type OrderContext,
} from "./payment-order.ts";

type Session = { id: string; data: Doc };
const invalidGroup = () =>
  new HttpError(
    409,
    "INVALID_STATE",
    "Dữ liệu các buổi đặt cố định không khớp",
  );

/** Chia theo tỷ lệ trên số đồng nguyên. Bù phần lẻ từ cuối, không vượt giá trị mỗi buổi. */
export function allocateAmount(amount: number, weights: number[]): number[] {
  const sum = weights.reduce((a, b) => a + b, 0);
  if (
    !Number.isSafeInteger(amount) || amount < 0 || !Number.isSafeInteger(sum) ||
    amount > sum || weights.some((w) => !Number.isSafeInteger(w) || w < 0)
  ) throw invalidGroup();
  if (amount === 0) return weights.map(() => 0);
  const shares = weights.map((w) =>
    Number(BigInt(amount) * BigInt(w) / BigInt(sum))
  );
  let left = amount - shares.reduce((a, b) => a + b, 0);
  for (let i = shares.length - 1; left > 0; i--) {
    const extra = Math.min(left, weights[i] - shares[i]);
    shares[i] += extra;
    left -= extra;
  }
  return shares;
}

export function heldSessions(group: Doc, sessions: Session[], venueId: string) {
  if (
    !sessions.length ||
    (group.totalSessions != null && group.totalSessions !== sessions.length)
  ) throw invalidGroup();
  const seen = new Set<string>();
  return sessions.map(({ id, data }) => {
    const ids = data.slotIds;
    if (
      data.status !== "HOLD" || data.userId !== group.userId ||
      (data.venueId != null && data.venueId !== venueId) ||
      !Array.isArray(ids) || !ids.length
    ) throw invalidGroup();
    const slotIds = ids.map((slot): string => {
      if (
        typeof slot !== "string" || !slot || slot.includes("/") ||
        seen.has(slot)
      ) throw invalidGroup();
      seen.add(slot);
      return slot;
    });
    return { id, data, slotIds };
  });
}

/** Dựng dữ liệu 060 từ chính các slot đã được máy chủ xác minh và tính giá lại. */
export function priceSessions(
  sessions: ReturnType<typeof heldSessions>,
  order: OrderContext,
  discount: number,
  group: Doc,
  venueId: string,
  now: Date,
) {
  // 060 yêu cầu tên và địa chỉ có thật để đọc mỗi buổi.
  if (
    [order.venueSnapshot.name, order.venueSnapshot.address].some((v) =>
      typeof v !== "string" || !v.trim()
    )
  ) {
    throw new HttpError(
      409,
      "INVALID_STATE",
      "Cơ sở thiếu tên hoặc địa chỉ để lập phiếu đặt sân",
    );
  }
  const byId = new Map(order.slots.map((s) => [s.slotId, s]));
  const rows = sessions.map(({ id, data, slotIds }) => {
    const slots = slotIds.map((key) => byId.get(key)!).sort((a, b) =>
      +a.startAt - +b.startAt
    );
    const first = slots[0];
    if (
      slots.some((s, i) =>
        s.date !== first.date || s.courtId !== first.courtId ||
        (i > 0 && +slots[i - 1].endAt !== +s.startAt)
      )
    ) throw invalidGroup();
    const subtotal = slots.reduce((sum, s) => sum + s.price, 0);
    const end = slots[slots.length - 1].startMinutes + 30;
    const fields = {
      venueId,
      venueSnapshot: order.venueSnapshot,
      items: itemsOf(slots),
      courtId: first.courtId,
      courtName: first.courtName,
      date: first.date,
      startTime: first.startTime,
      endTime: String(Math.floor(end / 60)).padStart(2, "0") +
        String(end % 60).padStart(2, "0"),
      startAt: first.startAt,
      endAt: slots[slots.length - 1].endAt,
      createdAt: asDate(group.createdAt) ?? now,
      updatedAt: now,
      price: subtotal,
      subtotal,
    };
    return { id, data, slotIds, fields };
  }).sort((a, b) =>
    +a.fields.startAt - +b.fields.startAt || a.id.localeCompare(b.id)
  );
  const discounts = allocateAmount(
    discount,
    rows.map((s) => s.fields.subtotal),
  );
  return rows.map(({ fields, ...row }, i) => ({
    ...row,
    fields: {
      ...fields,
      discount: discounts[i],
      total: fields.subtotal - discounts[i],
    },
  }));
}

/** Dùng chung khi mở lại QR và khi chốt. Không xác nhận một phần nhóm bị hỏng. */
export function validPendingGroup(
  group: Doc,
  code: Doc,
  sessions: Session[],
): boolean {
  const ids = group.paymentSessionIds;
  const total = asNumber(group.total);
  const due = asNumber(group.amountDue);
  const expiry = asDate(group.holdExpiresAt);
  if (
    !expiry || code.userId !== group.userId || code.venueId !== group.venueId ||
    code.amount !== due ||
    !Number.isSafeInteger(total) || !Number.isSafeInteger(due) || due <= 0 ||
    due > total ||
    (group.totalSessions != null && group.totalSessions !== sessions.length)
  ) return false;
  if (
    ids != null && (!Array.isArray(ids) || ids.length !== sessions.length ||
      sessions.some((s, i) => s.id !== ids[i]))
  ) return false;

  let sum = 0;
  const seen = new Set<string>();
  for (const { data } of sessions) {
    if (
      data.userId !== group.userId ||
      asDate(data.holdExpiresAt)?.getTime() !== expiry.getTime() ||
      data.status !== "HOLD" || data.paymentStatus !== "AWAITING_TRANSFER" ||
      (data.paymentCode != null && data.paymentCode !== group.paymentCode) ||
      (data.venueId != null && data.venueId !== group.venueId) ||
      !Array.isArray(data.slotIds) || !data.slotIds.length ||
      !asDate(data.startAt) ||
      typeof data.total !== "number" || !Number.isSafeInteger(data.total) ||
      data.total < 0
    ) return false;
    for (const id of data.slotIds) {
      if (typeof id !== "string" || !id || id.includes("/") || seen.has(id)) {
        return false;
      }
      seen.add(id);
    }
    sum += data.total;
  }
  if (sum !== total) return false;
  // Nhóm cũ có tổng từng buổi hợp lệ chưa lưu danh sách ID khi cấp mã.
  if (ids == null) return true;
  const shares = allocateAmount(
    due,
    sessions.map((s) => asNumber(s.data.total)),
  );
  return sessions.every(({ data }, i) => {
    const slotIds = data.slotIds as string[];
    const items = data.items;
    return data.amountDue === shares[i] &&
      data.paymentCode === group.paymentCode &&
      data.paymentMethod === group.paymentMethod &&
      data.venueId === group.venueId &&
      data.total === asNumber(data.subtotal) - asNumber(data.discount) &&
      Array.isArray(items) && items.length === slotIds.length &&
      items.every((item) => slotIds.includes(item?.slotId)) &&
      items.reduce((sum, item) => sum + asNumber(item.price), 0) ===
        data.subtotal;
  });
}
