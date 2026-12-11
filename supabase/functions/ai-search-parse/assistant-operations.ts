import { requireCurrentAdmin } from "../_shared/admin-authorization.ts";
import { HttpError, verifyIdToken } from "../_shared/auth.ts";
import {
  AssistantError,
  type Doc,
  object,
  uuid,
} from "../_shared/assistant-models.ts";
import { normalize } from "../_shared/assistant-scope.ts";
import * as firestore from "../_shared/firestore.ts";
import {
  ownerReportRange,
  readOwnerReportBookings,
  readOwnerReportSlots,
  vietnamDate,
} from "../_shared/owner-report-source.ts";

const ownerTargets = [
  "OPEN_OWNER_BOOKINGS",
  "OPEN_OWNER_CALENDAR",
  "OPEN_OWNER_MESSAGES",
  "OPEN_OWNER_VENUES",
  "OPEN_OWNER_STATISTICS",
];
const adminTargets = [
  "OPEN_ADMIN_APPLICATIONS",
  "OPEN_ADMIN_REPORTS",
  "OPEN_ADMIN_USERS",
  "OPEN_ADMIN_VENUES",
  "OPEN_ADMIN_TOOLS",
];
const bookingStatuses = new Set([
  "HOLD",
  "PENDING",
  "CONFIRMED",
  "COMPLETED",
  "REJECTED",
  "CANCELLED",
  "NO_SHOW",
  "EXPIRED",
]);
const slotStatuses = new Set([
  "AVAILABLE",
  "HOLD",
  "HELD",
  "BOOKED",
  "BLOCKED",
]);
const idPattern = /^[a-z\d_-]{1,128}$/i;
const dayMs = 86_400_000;
const venueLimit = 101;
const queueLimit = 1001;

export interface AssistantOperationsDeps {
  verify: typeof verifyIdToken;
  now(): Date;
  transact<T>(
    operation: (tx: firestore.FirestoreTransaction) => Promise<T>,
  ): Promise<T>;
}
const defaults: AssistantOperationsDeps = {
  verify: verifyIdToken,
  now: () => new Date(),
  transact: firestore.runTransaction,
};

const invalid = () => new AssistantError("INVALID_INPUT");
const forbidden = () => new AssistantError("ASSISTANT_FORBIDDEN", 403);
const venueUnavailable = () =>
  new AssistantError("ASSISTANT_VENUE_UNAVAILABLE", 404);

function checkedVenueId(value: unknown): string | undefined {
  if (value == null) return undefined;
  if (typeof value !== "string" || !idPattern.test(value)) throw invalid();
  return value;
}

function requireManagement(profile: Doc | null, mode: "OWNER" | "ADMIN") {
  if (profile?.accountStatus === "LOCKED") {
    throw new AssistantError("ACCOUNT_LOCKED", 403);
  }
  if (profile?.deletionRequestedAt != null) {
    throw new AssistantError("ACCOUNT_DELETING", 403);
  }
  if (mode === "ADMIN") {
    try {
      requireCurrentAdmin({ profile });
    } catch {
      throw forbidden();
    }
  } else if (
    profile?.role !== "OWNER" || profile.ownerStatus !== "APPROVED" ||
    profile.accountStatus !== "ACTIVE"
  ) {
    throw forbidden();
  }
}

async function ownedVenue(
  tx: firestore.FirestoreTransaction,
  uid: string,
  id: string,
) {
  const venue = await tx.get(`venues/${id}`);
  if (!venue || venue.ownerId !== uid) throw venueUnavailable();
  return { id, name: venueName(venue.name) };
}

function venueName(value: unknown) {
  return typeof value === "string" && value.trim()
    ? [...value.trim().replace(/\s+/g, " ")].slice(0, 120).join("")
    : "Cơ sở chưa đặt tên";
}

function ownerPeriod(text: string, now: Date) {
  const today = vietnamDate(now);
  const localDay = new Date(today + "T00:00:00Z");
  const offset = (days: number) =>
    new Date(localDay.getTime() + days * dayMs).toISOString().slice(0, 10);
  const monday = -(localDay.getUTCDay() + 6) % 7;
  const iso = [...text.matchAll(/\b\d{4}-\d{2}-\d{2}\b/g)].map((match) =>
    match[0]
  );
  const local = [...text.matchAll(/\b(\d{1,2})\/(\d{1,2})(?:\/(\d{4}))?\b/g)]
    .map((match) =>
      `${match[3] ?? today.slice(0, 4)}-${match[2].padStart(2, "0")}-${
        match[1].padStart(2, "0")
      }`
    );
  const dates = [...iso, ...local];
  if (dates.length === 1) return { from: dates[0], to: dates[0] };
  if (dates.length === 2 && iso.length !== 1) {
    return { from: dates[0], to: dates[1] };
  }
  if (dates.length > 0) return null;
  if (/\btuan nay\b/.test(text)) {
    return { from: offset(monday), to: offset(monday + 6) };
  }
  if (/\btuan truoc\b/.test(text)) {
    return { from: offset(monday - 7), to: offset(monday - 1) };
  }
  if (/\b(hom qua|hom nay|ngay mai|mai)\b/.test(text)) {
    const day = offset(
      /\bhom qua\b/.test(text) ? -1 : /\bmai\b/.test(text) ? 1 : 0,
    );
    return { from: day, to: day };
  }
  if (
    /\b(tuan|thang|quy|nam nay|nam truoc|ngay \d|\d+ ngay|gan day)\b/.test(text)
  ) return null;
  return { from: today, to: today };
}

function ownerTopic(text: string) {
  if (/\b(check[ -]?in|quet ma|ma qr)\b/.test(text)) return "CHECK_IN";
  if (/\b(thong ke|doanh thu|lap day|gio cao diem)\b/.test(text)) {
    return "STATISTICS";
  }
  if (
    /\b(don dat|don cho|don da|don hom|bao nhieu don|phe duyet don|huy don|dat san|booking)\b/
      .test(text)
  ) return "BOOKINGS";
  if (
    /\b(lich san|lich dat|lich hom|khung gio|khoa gio|gio trong|san trong)\b/
      .test(text)
  ) return "CALENDAR";
  if (/\b(tin nhan|nhan tin|lien he khach)\b/.test(text)) return "MESSAGES";
  if (/\b(co so|them san|chinh sua san)\b/.test(text)) return "VENUES";
  return null;
}

const guidance =
  /\b(cach|lam sao|huong dan|o dau|the nao|mo (man|trang)|vao man|chi tiet|noi dung|thong tin khach|qr|quet ma|huy|tu choi|khoa tai khoan|gui thong bao)\b/;
const countQuestion = /\b(bao nhieu|may don|so luong|dem)\b/;
function shouldGuide(text: string) {
  return !countQuestion.test(text) && (guidance.test(text) ||
    /^(mo|vao|duyet|xu ly|huy|tu choi|khoa|gui)\b/.test(text));
}

const words = (input: string) =>
  normalize(input).replace(/[^a-z0-9]+/g, " ").trim();
const venueKey = (name: string) => words(name).replace(/^co so /, "");
function venueReferences(text: string) {
  return text.split(/\bco so\b/).slice(1)
    .map((part) => part.trim())
    .filter((part) =>
      !/^(cua|nay|nao|minh|toi|dang|hom|co|quan ly|chu)\b/.test(part)
    )
    .map((part) =>
      words(
        part.split(
          /[?!,;:]|\b(?:(?:co|con) (?:bao nhieu|may|don|lich)|hom (?:nay|qua)|ngay (?:mai|\d+)|(?:trong )?tuan (?:nay|truoc)|cho (?:toi|minh)|dang co|tu \d+)\b/,
        )[0],
      ).replace(/\bva$/, "").trim()
    )
    .filter(Boolean);
}

async function ownerLookup(
  tx: firestore.FirestoreTransaction,
  uid: string,
  text: string,
  id: string | undefined,
  now: Date,
) {
  const topic = ownerTopic(text);
  const target = topic === "CHECK_IN"
    ? "OPEN_OWNER_BOOKINGS"
    : `OPEN_OWNER_${topic}`;
  const chosen = id ? await ownedVenue(tx, uid, id) : undefined;
  if (!topic) return { status: "UNCLEAR" };
  const base = { targets: [target], topic };
  if (shouldGuide(text) || topic === "MESSAGES" || topic === "VENUES") {
    return { ...base, status: "GUIDE" };
  }
  const period = ownerPeriod(text, now);
  let range: ReturnType<typeof ownerReportRange>;
  try {
    if (!period) throw invalid();
    range = ownerReportRange(period.from, period.to);
  } catch {
    return { ...base, status: "INVALID_PERIOD" };
  }
  const references = venueReferences(text);
  let venue: { id: string; name: string };
  if (chosen) {
    if (references.length && !references.includes(venueKey(chosen.name))) {
      throw venueUnavailable();
    }
    venue = chosen;
  } else {
    const rows = await tx.query("venues", [{
      field: "ownerId",
      op: "EQUAL",
      value: uid,
    }], {
      limit: venueLimit,
      select: ["name", "address"],
    });
    // A truncated list could make two matching venues look unique.
    if (rows.length >= venueLimit) return { ...base, status: "INCOMPLETE" };
    const choices = rows.filter((row) => idPattern.test(row.id)).map((row) => ({
      id: row.id,
      name: venueName(row.data.name),
      address: typeof row.data.address === "string"
        ? [...row.data.address.trim()].slice(0, 120).join("")
        : "",
    }));
    if (
      references.some((ref) =>
        choices.every((venue) => venueKey(venue.name) !== ref)
      )
    ) {
      throw venueUnavailable();
    }
    if (!choices.length) return { ...base, status: "NO_VENUE" };
    const normalized = ` ${words(text)} `;
    const matched = choices.filter(({ name }) => {
      if (references.length) return references.includes(venueKey(name));
      const fullName = words(name);
      return fullName.length > 2 && normalized.includes(` ${fullName} `);
    });
    if (matched.length !== 1) {
      const options = matched.length ? matched : choices;
      return {
        ...base,
        status: "SELECT_VENUE",
        choices: options.map(({ id, name, address }) => ({
          id,
          name: address && options.some((other) =>
              other.id !== id && venueKey(other.name) === venueKey(name)
            )
            ? `${name} · ${address}`
            : name,
        })),
      };
    }
    venue = { id: matched[0].id, name: matched[0].name };
  }
  const scoped = { ...base, venue, ...period };
  if (topic === "STATISTICS") return { ...scoped, status: "STATISTICS" };
  try {
    const bookings = await readOwnerReportBookings(tx, venue.id, range, [
      "status",
      "checkedInAt",
      "paymentStatus",
    ]);
    const status = (v: unknown) => typeof v === "string" ? v.toUpperCase() : "";
    const checkedIn = (v: unknown) =>
      v instanceof Date ||
      typeof v === "string" && Number.isFinite(Date.parse(v));
    if (
      bookings.some(({ fields }) =>
        !bookingStatuses.has(status(fields.status)) ||
        topic === "CHECK_IN" && fields.checkedInAt != null &&
          !checkedIn(fields.checkedInAt)
      )
    ) {
      return { ...scoped, status: "INCOMPLETE" };
    }
    let counts: Record<string, number>;
    if (topic === "CHECK_IN") {
      counts = {
        waitingCheckIn: bookings.filter(({ fields, endAt }) =>
          status(fields.status) === "CONFIRMED" && fields.checkedInAt == null &&
          fields.paymentStatus !== "REFUNDED" && endAt > now
        ).length,
        checkedIn: bookings.filter(({ fields }) =>
          checkedIn(fields.checkedInAt)
        ).length,
      };
    } else if (topic === "CALENDAR") {
      const slots = await readOwnerReportSlots(tx, venue.id, range, ["status"]);
      if (
        slots.some(({ fields }) => !slotStatuses.has(status(fields.status))) ||
        (slots.every(({ fields }) => status(fields.status) !== "BOOKED") &&
          bookings.some(({ fields }) =>
            ["CONFIRMED", "COMPLETED", "NO_SHOW"].includes(
              status(fields.status),
            )
          ))
      ) return { ...scoped, status: "INCOMPLETE" };
      counts = {
        bookedSlots: slots.filter(({ fields }) =>
          status(fields.status) === "BOOKED"
        ).length,
        blockedSlots: slots.filter(({ fields }) =>
          status(fields.status) === "BLOCKED"
        ).length,
      };
    } else {
      counts = {
        pendingBookings: bookings.filter(({ fields }) =>
          status(fields.status) === "PENDING"
        ).length,
        confirmedBookings: bookings.filter(({ fields }) =>
          status(fields.status) === "CONFIRMED"
        ).length,
        completedBookings: bookings.filter(({ fields }) =>
          status(fields.status) === "COMPLETED"
        ).length,
      };
    }
    return { ...scoped, status: "SUMMARY", counts, checkedAt: now.getTime() };
  } catch (error) {
    if (
      error instanceof HttpError || error instanceof firestore.FirestoreError
    ) {
      return { ...scoped, status: "INCOMPLETE" };
    }
    throw error;
  }
}

async function adminLookup(
  tx: firestore.FirestoreTransaction,
  text: string,
  now: Date,
) {
  const applications = /\b(ho so|chu san cho duyet|don dang ky chu san)\b/.test(
    text,
  );
  const reports = /\b(bao cao|to cao|kiem duyet)\b/.test(text);
  const targets = [
    ...(applications ? ["OPEN_ADMIN_APPLICATIONS"] : []),
    ...(reports ? ["OPEN_ADMIN_REPORTS"] : []),
  ];
  if (!targets.length) {
    const target = /\b(nguoi dung|tai khoan|thanh vien)\b/.test(text)
      ? "OPEN_ADMIN_USERS"
      : /\b(co so|quan ly san)\b/.test(text)
      ? "OPEN_ADMIN_VENUES"
      : /\b(cong cu|voucher|thong bao|danh muc)\b/.test(text)
      ? "OPEN_ADMIN_TOOLS"
      : null;
    return target
      ? { status: "GUIDE", targets: [target] }
      : { status: "UNCLEAR" };
  }
  if (shouldGuide(text)) return { status: "GUIDE", targets };
  // Same queues as the Admin screens. The response contains no rows or record IDs.
  async function count(collection: string, status: string) {
    const rows = await tx.query(collection, [{
      field: "status",
      op: "EQUAL",
      value: status,
    }], {
      limit: queueLimit,
      select: ["status"],
    });
    return rows.length < queueLimit ? rows.length : undefined;
  }
  try {
    const pendingApplications = applications
      ? await count("ownerApplications", "PENDING")
      : undefined;
    const openReports = reports ? await count("reports", "OPEN") : undefined;
    if (
      applications && pendingApplications == null ||
      reports && openReports == null
    ) {
      return { status: "INCOMPLETE", targets };
    }
    return {
      status: "SUMMARY",
      targets,
      counts: { pendingApplications, openReports },
      checkedAt: now.getTime(),
    };
  } catch (error) {
    if (error instanceof firestore.FirestoreError) {
      return { status: "INCOMPLETE", targets };
    }
    throw error;
  }
}

export async function handleAssistantOperations(
  request: Request,
  body: unknown,
  deps = defaults,
): Promise<Response> {
  const json = (payload: Doc, status = 200) =>
    Response.json(payload, {
      status,
      headers: { "Cache-Control": "no-store" },
    });
  try {
    const input = object(body);
    const mode = input.mode;
    const open = input.action === "ASSISTANT_OPEN";
    if (
      request.method !== "POST" || (mode !== "OWNER" && mode !== "ADMIN") ||
      (!open && input.action !== "ASSISTANT_OPERATIONS") ||
      Object.keys(input).some((key) =>
        !(open ? ["action", "mode", "venueId", "target"] : [
          "action",
          "mode",
          "venueId",
          "text",
          "requestId",
          "conversationId",
          "contextRevision",
        ]).includes(key)
      )
    ) {
      throw invalid();
    }
    const user = await deps.verify(request);
    if (user.appRole !== mode) throw forbidden();
    const id = checkedVenueId(input.venueId);
    if (mode === "ADMIN" && id) throw invalid();
    if (open) {
      if (
        typeof input.target !== "string" ||
        !(mode === "OWNER" ? ownerTargets : adminTargets).includes(input.target)
      ) throw forbidden();
      await deps.transact(async (tx) => {
        requireManagement(await tx.get(`users/${user.uid}`), mode);
        if (id) await ownedVenue(tx, user.uid, id);
      });
      return json({ allowed: true });
    }
    const { requestId, conversationId, contextRevision } = input;
    const text = typeof input.text === "string" ? input.text.trim() : "";
    if (
      !text || [...text].length > 1000 || typeof requestId !== "string" ||
      !uuid.test(requestId) ||
      typeof conversationId !== "string" || !uuid.test(conversationId) ||
      !Number.isSafeInteger(contextRevision) || Number(contextRevision) < 0
    ) throw invalid();
    const now = deps.now();
    const operations = await deps.transact(async (tx) => {
      requireManagement(await tx.get(`users/${user.uid}`), mode);
      const path = `users/${user.uid}/assistantControl/current`;
      const control = await tx.get(path);
      const minute = Math.floor(now.getTime() / 60_000);
      const messages = control?.minute === minute
        ? Number(control.messagesInWindow) || 0
        : 0;
      if (messages >= 10) throw new AssistantError("RATE_LIMITED", 429);
      const result = await (mode === "OWNER"
        ? ownerLookup(tx, user.uid, normalize(text), id, now)
        : adminLookup(tx, normalize(text), now)).catch((error) => {
          if (
            error instanceof AssistantError &&
            error.code === "ASSISTANT_VENUE_UNAVAILABLE"
          ) {
            return null;
          }
          throw error;
        });
      const update = { minute, messagesInWindow: messages + 1 };
      tx.write(
        control
          ? firestore.updateWrite(path, update)
          : firestore.createWrite(path, update),
      );
      return result;
    });
    if (!operations) throw venueUnavailable();
    return json({ requestId, conversationId, contextRevision, operations });
  } catch (error) {
    const code = error instanceof AssistantError || error instanceof HttpError
      ? error.code
      : "SERVICE_UNAVAILABLE";
    const status = error instanceof AssistantError || error instanceof HttpError
      ? error.status
      : 503;
    return json({
      error: { code, message: "DuBai chưa thể tra cứu hoặc mở mục này." },
    }, status);
  }
}
