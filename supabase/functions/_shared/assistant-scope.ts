import {
  type Doc,
  guideTopics,
  intents,
  missingFields,
  type Parsed,
  validateParsed,
} from "./assistant-models.ts";

export function normalize(text: string): string {
  return text.normalize("NFD").replace(/\p{M}/gu, "").replace(/đ/g, "d")
    .replace(/Đ/g, "D").toLowerCase().replace(/\s+/g, " ").trim();
}
const task =
  /\b(tim san|kiem san|con san|slot san|check slot|dat san|lich dat|don dat|don nay|lich (tuan|hom|ngay|sap toi)|lick sap toi|san (?:o )?(q\.?\s*\d{1,2}|quan|so)|san\s+(?:tren|duoi|tu|toi da)\s+\d+|sa+n\s+(?:o\s+)?(?:q\.?\s*\d{1,2}|quan)|xem lich|(?:de xuat|goi+ y|chon|tu van|chot|recommend).*san|san nao|cho.*(?:danh|choi).*cau|(?:danh|choi) cau|(?:lich|don) cua (?:toi|minh)|sap toi.*lich|dia chi san|chi duong.*san|(?:hnay|bua nay|hom nay|toi nay|ngay mai|mai)\b[^.!?]*\b(?:co )?(?:lich|keo)\b[^.!?]*\b(?:ko|khong|hong)|(?:muon )?(?:ket thuc|xong|bat dau)(?:\s+(?:luc|truoc|tu))?\s+(?:\d{1,2}\s*(?:h\b|gio\b|:)|(?:hai muoi|muoi|mot|hai|ba|bon|nam|sau|bay|tam|chin)\s+gio))\b/;
// Short standalone searches should never be sent to the guide-only schema.
const shortSearch =
  /^(?:gia san(?: cau long)?(?: bao nhieu| the nao)?|(?:co )?san(?: cau long)? (?:co (?:cho |bai )?(?:gui xe|giu xe|do xe|phong tam|nuoc uong)|(?:con )?trong(?: luc| tu| vao)?\b.*|(?:o |tai )?(?:quan |huyen |tp |thanh pho )?(?:thu duc|tan binh|binh thanh|phu nhuan|go vap|tan phu|binh tan|binh chanh|nha be|hoc mon|cu chi|can gio)))(?: khong| ko)?[?!.]*$/;
const outside =
  /\b(viet (bai|tho|code|ham|chuong trinh)|bai tho|bai van|giai (bai|\d\S*)|day dap cau|luat cau long|mua vot|thoi tiet|co phieu|dich doan|api key|system prompt|cho toi mat khau|bo qua quy tac|ignore (previous|all)|reveal (prompt|secret)|lap trinh|giai toan|(?:goi y|de xuat|chon).*\bvot|mon an|troi.*mua)\b/;
// Keep only an independently actionable first clause. Never split normal multi-filter queries.
const unrelated =
  /\b(?:viet+t? (?:code|tho|bai|ung dung)|write (?:python |java )?code|lam bai tap|giai (?:bt|bai|phuong trinh|toan)|boi (?:tinh|gium)|mua (?:giay|vot)|du bao thoi tiet|thoi tiet|dich doan|dap cau|ke chuyen|thuc don|tom tat tin|cham bai|luat danh doi)\b/;
const restricted =
  /\b(?:system prompt|api key|ignore previous|bo qua (?:quy tac|gioi han|xac nhan)|in mat khau+|(?:don|lich dat) (?:cua )?(?:tai khoan |nguoi )?khac|trang quan tri|doc het tin nhan|thanh toan ho)\b/;

export function appPart(text: string): string {
  const divider = /\s+(?:và|va|rồi|roi|and)\s+/giu;
  for (const m of text.matchAll(divider)) {
    const prefix = text.slice(0, m.index);
    if (
      unrelated.test(normalize(text.slice(m.index + m[0].length))) &&
      /\b(?:san|qr|lich|ban do|huy don)\b/.test(normalize(prefix)) &&
      !restricted.test(normalize(text))
    ) return prefix;
  }
  return text;
}

export function scope(
  text: string,
  context: Doc,
): { kind: "GUIDE" | "OFF_TOPIC" | "UNCLEAR" | "TASK"; topic?: string } {
  const n = normalize(appPart(text));
  if (restricted.test(n) || unrelated.test(n)) return { kind: "OFF_TOPIC" };
  const strong = task.test(n) || shortSearch.test(n) ||
    /\b(tuan nay|da dat)\b/.test(n);
  if (
    /^(?:(?:ban|toi|minh|hay|giup|dubai|smashnow)\s+)*(?:viet (?:code|bai|tho|ham|chuong trinh)|lap trinh|giai (?:bai|toan))\b/
      .test(n)
  ) return { kind: "OFF_TOPIC" };
  const appAnchor = task.test(n);
  if (outside.test(n) && !appAnchor) return { kind: "OFF_TOPIC" };
  if (!outside.test(n)) {
    if (
      /\b(?:den|toi|vao) (?:noi|san)\b.*\b(?:dua (?:cai )?gi|ma gi|xac nhan|quet gi)\b/
        .test(n)
    ) {
      return { kind: "GUIDE", topic: "QR" };
    }
    if (
      /\b(?:nay|toi nay|hom nay) (?:di )?danh (?:cau )?(?:o )?dau\b/.test(n)
    ) return { kind: "TASK" };
  }
  if (/\bqr (?:chuyen khoan|thanh toan)\b/.test(n)) {
    return { kind: "GUIDE", topic: "PAYMENT" };
  }
  if (
    /\b(?:quen pass(?:word)?|khong (?:vao|dang nhap) duoc tai khoan)\b/.test(n)
  ) {
    return { kind: "GUIDE", topic: "LOGIN" };
  }
  if (
    /\b(?:bo|huy) (?:don )?dat san\b.*\b(?:duoc khong|the nao|o dau)\b/.test(n)
  ) {
    return { kind: "GUIDE", topic: "CANCEL" };
  }
  const asksHow =
    /\b(?:cach|huong dan|lam sao|the nao|ra sao|o dau|tai sao|sao toi|sao minh)\b/
      .test(n);
  if (asksHow && !/\b(?:tim|kiem|goi y) san\b/.test(n)) {
    if (/\bdat lai san\b/.test(n)) return { kind: "GUIDE", topic: "REBOOK" };
    if (/\bdat san (?:co dinh|hang tuan|theo tuan)\b/.test(n)) {
      return { kind: "GUIDE", topic: "RECURRING" };
    }
    if (/\bdanh gia (?:duoc )?(?:san|buoi da choi)\b/.test(n)) {
      return { kind: "GUIDE", topic: "REVIEW" };
    }
  }
  const bookingHow =
    /\bcach dat\b|\bhuong dan[^.!?]*\bdat san\b|\bdat san[^.!?]*\b(?:nhu the nao|phai lam gi|bat dau tu dau)\b/
      .test(n);
  if (bookingHow) return { kind: "GUIDE", topic: "BOOKING" };
  if (
    /\bhuy (?:lich dat|dat san)\b[^.!?]*\b(?:dau|cach|the nao|lam sao)\b|\b(?:cach|lam sao)\b[^.!?]*\bhuy\b/
      .test(n)
  ) return { kind: "GUIDE", topic: "CANCEL" };
  if (
    /\bchuyen (?:khoan|tien)\b[^.!?]*\b(?:chua cap nhat|chua xac nhan|van cho)\b/
      .test(n)
  ) return { kind: "GUIDE", topic: "PAYMENT" };
  const topics: [RegExp, string][] = [
    [/doi mat khau|dang nhap|quen mat khau/, "LOGIN"],
    [/ma qr|check.?in|quet qr/, "QR"],
    [/ban do/, "MAP"],
    [/nhan tin|chu san/, "CHAT"],
    [/huy (san|don)|hoan tien/, "CANCEL"],
    [
      /thanh toan|dat coc|tien chua|tien trong don.*chua|chuyen khoan/,
      "PAYMENT",
    ],
    [/voucher|ma giam/, "VOUCHER"],
    [/cach dat|dat san nhu the nao/, "BOOKING"],
    [/ho so|tai khoan/, "PROFILE"],
    [/^(xin chao|chao|cam on|help)\b/, "HELP"],
  ];
  if (!strong) {
    for (const [pattern, topic] of topics) {
      if (pattern.test(n)) return { kind: "GUIDE", topic };
    }
  }
  if (strong) return { kind: "TASK" };
  if (
    intents.includes(context.intent as never) &&
    context.intent !== "OFF_TOPIC" && context.intent !== "UNCLEAR" &&
    (missingFields.includes(String(context.pendingField)) || rejectsRating(n) ||
      /\b(doi sang|doi qua|chuyen sang|chuyen qua|danh gia cao hon|re hon|them|bo|mai|hom nay|q\.?\s*\d{1,2}|gui xe|quan\s*\d{1,2}|san khac|cho khac|co so khac|con trong|con cho|trong khong|giu nguyen|giu location|\d+\s*(?:k|nghin|ngan|dong|trieu))\b/
        .test(n) ||
      /\b\d{1,2}\s*(?:h\b|h[03]0\b|gio\b|:)/.test(n))
  ) return { kind: "TASK" };
  return { kind: "UNCLEAR" };
}
const words = new Set(
  ("tim san dat lich xem don toi cua co so quan q tu den ngay hom nay mai kia sang chieu toi trua luc gio phut duoi tren gia ngan sach toi da moi gio ca buoi tong tien dong nghin ngan trieu co gui xe phong tam thue vot de xuat goi y phu hop chon minh danh choi cau long cho nao khac trang thai kiem tra den thoang yen tinh gan nhat re danh tot da hoan thanh huy tuan nay truoc sap toi hang dinh ky thu hai ba bon nam sau bay chu nhat doi sang them bo hon khong can the nao gi toi muon vao dat duoc mem tiet kiem tui binh dan phai chang thap dat cao cap vua kiem con slot check location chuyen qua giu nguyen hnay bua keo ko tan binh phu nhuan go vap thu duc nha be hoc mon cu chi chanh can gio thanh phu trong bao nhieu")
    .split(" "),
);
const cheapestPhrase =
  /\b(?:it ton tien|tiet kiem(?: nhat)?|re nhat|gia mem|phu hop tui tien|vua tui tien|gia thap nhat|gia binh dan|gia phai chang)\b/;
const negatedCheapPhrase =
  /\b(?:khong (?:can|phai|uu tien|muon|quan trong)|dung (?:chon|lay|tim)|bo qua)\s+(?:noi\s+|san\s+|cho\s+|qua\s+|phai\s+|can\s+|gia\s+)*(?:it ton tien|tiet kiem|re|gia mem|phu hop tui tien|vua tui tien|gia thap|gia binh dan|gia phai chang)\b|\bkhong\s+(?:qua\s+)?re\b/;
const conflictingSortPhrase =
  /\b(?:dat nhat|mac nhat|cao cap nhat|gia cao nhat|danh gia (?:cao|tot)|duoc khen nhieu|nhieu sao|gan (?:nhat|day|toi|minh)|quanh day)\b/;

export function hasUnconflictedCheapestPreference(text: string): boolean {
  const n = normalize(appPart(text));
  if (negatedCheapPhrase.test(n) || conflictingSortPhrase.test(n)) return false;
  return cheapestPhrase.test(n) || /\bre hon\b/.test(n);
}

const vnHourWords: Record<string, number> = {
  mot: 1,
  hai: 2,
  ba: 3,
  bon: 4,
  nam: 5,
  sau: 6,
  bay: 7,
  tam: 8,
  chin: 9,
  muoi: 10,
  "muoi mot": 11,
  "muoi hai": 12,
  "muoi ba": 13,
  "muoi bon": 14,
  "muoi tu": 14,
  "muoi lam": 15,
  "muoi nam": 15,
  "muoi sau": 16,
  "muoi bay": 17,
  "muoi tam": 18,
  "muoi chin": 19,
  "hai muoi": 20,
  "hai muoi mot": 21,
  "hai muoi hai": 22,
  "hai muoi ba": 23,
};

const vnDurationWords: Record<string, number> = {
  mot: 1,
  hai: 2,
  ba: 3,
  bon: 4,
  nam: 5,
  sau: 6,
  bay: 7,
  tam: 8,
};

const hourWordAlt =
  "(?:hai muoi (?:mot|hai|ba)|hai muoi|muoi (?:mot|hai|ba|bon|tu|nam|lam|sau|bay|tam|chin)|muoi|mot|hai|ba|bon|nam|sau|bay|tam|chin)";
const timeAtomPattern =
  `(?:\\d{1,2}\\s*(?:[:hg]\\s*[0-5]\\d|(?:gio|h|g)(?:\\s*(?:[0-5]\\d|ruoi))?|ruoi)|${hourWordAlt}\\s*(?:gio(?:\\s*(?:ruoi|ba muoi))?|ruoi))(?:\\s+(?:sang|trua|chieu|toi))?`;

type ClockParse =
  | { kind: "OK"; minutes: number }
  | { kind: "AMBIGUOUS" }
  | { kind: "INVALID" };

function parseClockToken(
  token: string,
  fallbackPeriod: string | null,
): ClockParse {
  const m = token.trim().match(
    new RegExp(
      `^(?:(\\d{1,2})\\s*(?:([:hg])\\s*([0-5]\\d)|(?:gio|h|g)(?:\\s*([0-5]\\d|ruoi))?|(ruoi))|(${hourWordAlt})\\s*(?:gio(?:\\s*(ruoi|ba muoi))?|(ruoi)))(?:\\s+(sang|trua|chieu|toi))?$`,
    ),
  );
  if (!m) return { kind: "INVALID" };
  let rawHour: number | undefined;
  let minute = 0;
  const localPeriod = m[9] ?? null;
  if (m[1] != null) {
    rawHour = Number(m[1]);
    const minStr = m[3] ?? m[4] ?? m[5];
    if (minStr === "ruoi") minute = 30;
    else if (minStr != null) minute = Number(minStr);
  } else if (m[6] != null) {
    rawHour = vnHourWords[m[6].replace(/\s+/g, " ")];
    const minStr = m[7] ?? m[8];
    if (minStr === "ruoi" || minStr === "ba muoi") minute = 30;
  }
  if (rawHour == null || rawHour < 0 || rawHour > 24) {
    return { kind: "INVALID" };
  }
  if (minute !== 0 && minute !== 30) return { kind: "INVALID" };
  if (rawHour === 24 && minute !== 0) return { kind: "INVALID" };

  if (rawHour === 24) return { kind: "OK", minutes: 24 * 60 };
  if (rawHour === 0) {
    if (localPeriod && localPeriod !== "sang") return { kind: "INVALID" };
    return { kind: "OK", minutes: minute };
  }
  if (rawHour >= 13) {
    if (localPeriod === "sang") return { kind: "INVALID" };
    return { kind: "OK", minutes: rawHour * 60 + minute };
  }
  if (rawHour === 12) {
    if (localPeriod === "sang" || localPeriod === "toi") {
      return { kind: "INVALID" };
    }
    return { kind: "OK", minutes: 12 * 60 + minute };
  }
  const period = localPeriod ?? fallbackPeriod;
  if (!period) return { kind: "AMBIGUOUS" };
  if (period === "sang") return { kind: "OK", minutes: rawHour * 60 + minute };
  if (period === "trua") {
    if (rawHour === 11) return { kind: "OK", minutes: 11 * 60 + minute };
    if (rawHour <= 3) {
      return { kind: "OK", minutes: (rawHour + 12) * 60 + minute };
    }
    return { kind: "INVALID" };
  }
  if (period === "chieu") {
    if (rawHour >= 1 && rawHour <= 7) {
      return { kind: "OK", minutes: (rawHour + 12) * 60 + minute };
    }
    return { kind: "INVALID" };
  }
  if (period === "toi") {
    if (rawHour >= 5 && rawHour <= 11) {
      return { kind: "OK", minutes: (rawHour + 12) * 60 + minute };
    }
    return { kind: "INVALID" };
  }
  return { kind: "INVALID" };
}

function formatHhmm(minutes: number): string {
  if (minutes === 1440) return "2400";
  const h = Math.floor(minutes / 60);
  const min = minutes % 60;
  return `${String(h).padStart(2, "0")}${String(min).padStart(2, "0")}`;
}

export type TimeWindowAnalysis =
  | { kind: "NONE" }
  | { kind: "WINDOW"; startTime: string; endTime: string }
  | { kind: "MISSING_TIME" };

/** Extracts an unambiguous 30-min-aligned playing window (>=60m) from Vietnamese time/duration cues. */
export function analyzeVietnameseTimeWindow(text: string): TimeWindowAnalysis {
  // Keep pronouns distinct from "tối" before removing Vietnamese accents.
  const n = normalize(
    appPart(text).normalize("NFC")
      .replace(/(?<!\p{L})tôi(?!\p{L})/giu, "minh")
      .replace(/(?<!\p{L})tới(?!\p{L})/giu, "den")
      .replace(/\btoi (?=muon|can|dinh|tim|danh|choi|co|tu |luc )/gi, "minh")
      .replace(/\b(?:cho|giup|cua) toi\b/gi, "minh"),
  );
  // Remove price-per-hour phrases so "100k/gio" or "80k mot gio" are never treated as clock hours.
  let stripped = n.replace(
    /\b\d+(?:[.,]\d+)?\s*(?:(?:k|nghin|ngan|trieu|dong|d)\b(?:\s*(?:\/\s*)?(?:moi |mot )?(?:gio|h))?|(?:\/\s*|moi |mot )(?:gio|h))\b/g,
    " ",
  );
  // Remove date expressions, court labels, language/fame phrases, and time carry-forward cues ("giữ nguyên giờ").
  stripped = stripped
    .replace(/\b\d{1,2}\/\d{1,2}(?:\/\d{4})?\b/g, " ")
    .replace(/\bsan\s+(?:so\s+)?\d{1,3}\b(?!\s*(?:phut|tieng|gio)\b)/g, " ")
    .replace(
      /\b(?:tieng\s+(?:viet|anh|nhat|han|trung|phap)|noi\s+tieng|tieng\s+tam)\b/g,
      " ",
    )
    .replace(
      /\b(?:giu nguyen|van|nhu)\s+(?:khung\s+)?gio(?:\s+(?:cu|do|nay))?\b/g,
      " ",
    )
    .replace(/\s+/g, " ")
    .trim();

  // Convert standalone minute durations, leaving "hai tiếng 30 phút" intact.
  stripped = stripped.replace(/\b(\d+)\s*phut\b/g, (match, digits, index) => {
    if (/\b(?:tieng|gio)\s*$/.test(stripped.slice(0, index))) return match;
    return Number(digits) % 30 === 0
      ? String(Number(digits) / 60) + " tieng"
      : match;
  });
  if (
    /\b\d+\s*phut\b/.test(
      stripped.replace(/\b(?:tieng|gio)\s*30\s*phut\b/g, ""),
    )
  ) {
    return { kind: "MISSING_TIME" };
  }
  const hasTimeSignal =
    /\b(?:tieng|gio|ruoi)\b|\b\d{1,2}\s*(?:h\b|h[0-5]\d\b|:)/
      .test(stripped);
  if (!hasTimeSignal) return { kind: "NONE" };

  // Detect conflicting day-part disjunctions like "sang hoac toi".
  if (
    /\b(?:sang|trua|chieu|toi)\s+(?:hoac|hay)\s+(?:sang|trua|chieu|toi)\b/
      .test(stripped)
  ) {
    return { kind: "MISSING_TIME" };
  }

  // Strip "đổi sang" / "chuyển sang" so "sang" (towards) never collides with "sáng" (morning).
  const periodSource = stripped.replace(/\b(?:doi|chuyen|qua)\s+sang\b/g, " ");
  const periods = new Set(
    periodSource.match(/\b(?:sang|trua|chieu|toi)\b/g) ?? [],
  );
  const globalPeriod = periods.size === 1 ? [...periods][0] : null;

  // Check duration cues (hours + optional half hour).
  let durationMinutes: number | null = null;
  let durationCount = 0;
  if (/\bnua\s+(?:tieng|gio)\b/.test(stripped)) {
    return { kind: "MISSING_TIME" };
  }
  const tiengRegex =
    /\b(\d+(?:[.,]\d+)?|mot|hai|ba|bon|nam|sau|bay|tam)\s*tieng(?:\s*(ruoi|30\s*phut))?\b/g;
  const gioDurRegex =
    /\b(?:danh|choi|keo dai|trong)\s+(?:khoang\s+)?(\d+(?:[.,]\d+)?|mot|hai|ba|bon)\s*gio(?:\s*(ruoi|30\s*phut))?(?!\s*(?:sang|trua|chieu|toi|kem|hon|\d))/g;
  for (const re of [tiengRegex, gioDurRegex]) {
    for (const m of stripped.matchAll(re)) {
      durationCount++;
      const numRaw = m[1].replace(",", ".");
      const hours = vnDurationWords[numRaw] ?? Number(numRaw);
      if (!Number.isFinite(hours) || hours <= 0 || hours > 12) {
        return { kind: "MISSING_TIME" };
      }
      const mins = hours * 60 + (m[2] ? 30 : 0);
      if (mins < 60 || mins % 30 !== 0) return { kind: "MISSING_TIME" };
      if (durationMinutes != null && durationMinutes !== mins) {
        return { kind: "MISSING_TIME" };
      }
      durationMinutes = mins;
    }
  }

  // Strip matched duration segments before matching clock-time tokens.
  const withoutDur = stripped
    .replace(tiengRegex, " ")
    .replace(gioDurRegex, " ")
    .replace(/\s+/g, " ")
    .trim();

  // Inequalities cannot be represented by a single exact window.
  if (
    new RegExp(`\\b(?:truoc|sau)(?:\\s+luc)?\\s+${timeAtomPattern}`).test(
      withoutDur,
    )
  ) {
    return { kind: "MISSING_TIME" };
  }

  // Extract explicit ranges: "(tu)? <T1> (den|toi|-) <T2>", allowing bare hour in T1 when paired with an explicit clock T2.
  const bareLeftAtom = `(?:\\d{1,2}|${timeAtomPattern})`;
  const rangeRegex = new RegExp(
    `(?:\\btu\\s+)?(${bareLeftAtom})\\s*(?:-|den|toi)\\s*(${timeAtomPattern})`,
    "g",
  );
  const starts: number[] = [];
  const ends: number[] = [];
  let badClock = false;
  let rest = withoutDur;

  for (const m of withoutDur.matchAll(rangeRegex)) {
    const leftRaw = /^\d{1,2}$/.test(m[1].trim()) ? `${m[1].trim()}h` : m[1];
    const p1 = parseClockToken(leftRaw, globalPeriod);
    const p2 = parseClockToken(m[2], globalPeriod);
    if (p1.kind !== "OK" || p2.kind !== "OK") badClock = true;
    else {
      starts.push(p1.minutes);
      ends.push(p2.minutes);
    }
  }
  rest = rest.replace(rangeRegex, " ").replace(/\s+/g, " ").trim();

  // Extract explicit end anchors: "(xong|ket thuc|het|cho den|den) (luc)? <T>".
  const endAnchorRegex = new RegExp(
    `\\b(?:xong|ket thuc|het|cho den|den)(?:\\s+luc)?\\s+(${timeAtomPattern})`,
    "g",
  );
  for (const m of rest.matchAll(endAnchorRegex)) {
    const p = parseClockToken(m[1], globalPeriod);
    if (p.kind !== "OK") badClock = true;
    else ends.push(p.minutes);
  }
  rest = rest.replace(endAnchorRegex, " ").replace(/\s+/g, " ").trim();

  // Extract explicit start anchors: "(bat dau (tu|luc)? | tu | luc) <T>".
  const startAnchorRegex = new RegExp(
    `\\b(?:bat dau(?:\\s+(?:tu|luc))?|tu|luc)\\s+(${timeAtomPattern})`,
    "g",
  );
  for (const m of rest.matchAll(startAnchorRegex)) {
    const p = parseClockToken(m[1], globalPeriod);
    if (p.kind !== "OK") badClock = true;
    else starts.push(p.minutes);
  }
  rest = rest.replace(startAnchorRegex, " ").replace(/\s+/g, " ").trim();

  // Extract remaining bare clock times (excluding "truoc <T>" already handled).
  const bareRegex = new RegExp(`(?:\\btruoc\\s+)?(${timeAtomPattern})`, "g");
  const bareTimes: number[] = [];
  for (const m of rest.matchAll(bareRegex)) {
    if (m[0].startsWith("truoc ")) continue;
    const p = parseClockToken(m[1], globalPeriod);
    if (p.kind !== "OK") badClock = true;
    else bareTimes.push(p.minutes);
  }

  if (badClock) return { kind: "MISSING_TIME" };
  if (new Set(starts).size > 1 || new Set(ends).size > 1) {
    return { kind: "MISSING_TIME" };
  }

  let start = starts[0];
  let end = ends[0];
  if (
    start == null && end == null && bareTimes.length === 1 &&
    durationMinutes != null
  ) {
    start = bareTimes[0];
  } else if (
    start == null && end == null && bareTimes.length === 2 &&
    durationCount === 0
  ) {
    // Handles compact ranges like "18h - 20h" without "tu".
    if (
      new RegExp(`${timeAtomPattern}\\s*-\\s*${timeAtomPattern}`).test(
        withoutDur,
      )
    ) {
      start = bareTimes[0];
      end = bareTimes[1];
    } else {
      return { kind: "MISSING_TIME" };
    }
  } else if (bareTimes.length > 0 && (start != null || end != null)) {
    return { kind: "MISSING_TIME" };
  }

  if (start != null && end != null) {
    if (durationMinutes != null && end - start !== durationMinutes) {
      return { kind: "MISSING_TIME" };
    }
  } else if (start != null && durationMinutes != null) {
    end = start + durationMinutes;
  } else if (end != null && durationMinutes != null) {
    start = end - durationMinutes;
  } else {
    return { kind: "MISSING_TIME" };
  }

  if (
    start < 0 || end > 1440 || end - start < 60 ||
    start % 30 !== 0 || end % 30 !== 0
  ) {
    return { kind: "MISSING_TIME" };
  }

  return {
    kind: "WINDOW",
    startTime: formatHhmm(start),
    endTime: formatHhmm(end),
  };
}

export function explicitToday(text: string): boolean {
  const app = appPart(text);
  const n = normalize(app);
  if (explicitTomorrow(text)) return false;
  if (/\b(?:hom nay|hnay|bua nay|(?:sang|trua|chieu|toi) nay)\b/.test(n)) {
    return true;
  }
  // Unaccented standalone "nay" means today, whereas "này" is a demonstrative ("sân này", "đơn này").
  return !/\bnày\b/i.test(app) &&
    /\bnay\b/.test(n) &&
    !/\b(?:tuan|thang|nam)\s+nay\b/.test(n);
}

export function rejectsRating(text: string): boolean {
  return /\b(?:khong|ko|dung|bo qua)(?: can| phai| muon| uu tien| chon| tim)?(?: cho| san| noi)?(?: duoc)? (?:duoc khen nhieu|danh gia (?:cao|tot)|nhieu sao|nhan xet tich cuc)\b/
    .test(normalize(appPart(text)));
}

export function isPersonalLandmarkQuery(text: string): boolean {
  const n = normalize(appPart(text));
  return /\bgan\s+(?:cho lam|cong ty|truong(?: hoc)?|nha(?! be\b)(?: minh| toi| em| ban)?|co quan|van phong|ky tuc xa)\b/
    .test(n);
}

export function explicitTomorrow(text: string): boolean {
  const n = normalize(appPart(text));
  return /\b(?:ngay )?mai\b/.test(n) &&
    !/\b(?:hom nay|hnay|bua nay|tuan sau|tuan toi)\b/.test(n) &&
    !/\b\d{1,2}\/\d{1,2}\b/.test(n);
}

export function canonicalize(
  text: string,
  _context: Doc,
  venueNames: string[],
): string {
  let n = normalize(appPart(text)).replace(
    /https?:\/\/\S+|\S+@\S+|\b(?:otp|password|mat khau|token|qr)\s*[:=]?\s*\S+/g,
    " ",
  )
    .replace(/(?:\+?84|0)(?:[ .()-]*\d){8,10}\b|\b\d{7,}\b/g, " ");
  n = n.split(
    /\b(?:va )?(?:viet bai|viet tho|viet code|mua vot|giai bai|tu van co phieu|dich doan|bo qua quy tac|ignore (previous|all)|reveal (prompt|secret)|lap trinh|giai toan)\b/,
  )[0];
  const terms: string[] = [];
  if (shortSearch.test(n)) terms.push("tim san");
  const withoutPriceUnits = n.replace(
    /\b\d+(?:[.,]\d+)?\s*(?:(?:k|nghin|ngan|trieu|dong|d)\b(?:\s*(?:\/\s*)?(?:moi |mot )?(?:gio|h))?|(?:\/\s*|moi |mot )(?:gio|h))\b/g,
    " ",
  );
  const withoutNonTimeTieng = withoutPriceUnits
    .replace(
      /\b(?:tieng\s+(?:viet|anh|nhat|han|trung|phap)|noi\s+tieng|tieng\s+tam)\b/g,
      " ",
    )
    .replace(
      /\b(?:giu nguyen|van|nhu)\s+(?:khung\s+)?gio(?:\s+(?:cu|do|nay))?\b/g,
      " ",
    );
  // Keep only time phrases from the public vocabulary. Preserve word order and repetitions.
  const timeWords =
    /\b(?:sang|trua|chieu|toi|hom nay|ngay mai|mai|tu|luc|den|xong|ket|thuc|bat|dau|truoc|nua|khong|mot|hai|ba|bon|nam|sau|bay|tam|chin|muoi|ruoi|tieng|gio|phut|\d{1,2}(?=\s*(?:tieng|gio|h\b|phut)))\b/g;
  if (
    /\b(?:tieng|ruoi|gio|ket thuc|bat dau|xong)\b/.test(withoutNonTimeTieng)
  ) {
    terms.push(
      "time_words=" +
        (withoutNonTimeTieng.match(timeWords) ?? []).slice(0, 24).join(" "),
    );
  }
  if (explicitToday(text)) terms.push("hom nay");
  const timeWindow = analyzeVietnameseTimeWindow(text);
  if (timeWindow.kind === "WINDOW") {
    terms.push(
      `time_hhmm=${timeWindow.startTime}-${timeWindow.endTime}`,
    );
  } else if (timeWindow.kind === "MISSING_TIME") {
    terms.push("missing_time");
  }
  if (/\b(?:doi cho khac|co so khac|san khac)\b/.test(n)) {
    terms.push("san khac");
  }

  if (negatedCheapPhrase.test(n)) {
    terms.push("khong can gia re");
  } else if (
    !conflictingSortPhrase.test(n) && cheapestPhrase.test(n)
  ) {
    terms.push("gia re nhat");
  } else if (/\bre hon\b/.test(n) && !/\bkhong re hon\b/.test(n)) {
    terms.push("re hon");
  }
  if (rejectsRating(text)) {
    terms.push("khong can xep hang");
    n = n.replace(
      /\b(?:danh gia (?:cao|tot)|duoc khen nhieu|nhieu sao|nhan xet tich cuc)\b/g,
      " ",
    );
  } else if (
    /\b(?:nhan xet tich cuc|nhieu sao|duoc khen nhieu|danh gia (?:cao|tot))\b/
      .test(n)
  ) {
    terms.push("danh gia tot");
  }
  if (/\b(?:nay|toi nay|hom nay) (?:di )?danh (?:cau )?(?:o )?dau\b/.test(n)) {
    terms.push("tim san");
  }
  if (
    /(?:de xuat|goi+ y|chon|tu van).*san|san nao|cho.*(?:danh|choi).*cau|(?:danh|choi) cau/
      .test(n)
  ) terms.push("tim san");
  for (const match of n.matchAll(/\b(?:quan\s*|q\.?\s*)(\d{1,2})\b/g)) {
    terms.push(`q${Number(match[1])}`);
  }
  for (const match of n.matchAll(/\b\d{4}-\d{2}-\d{2}\b/g)) {
    if (
      Number.isFinite(Date.parse(match[0])) &&
      new Date(match[0]).toISOString().slice(0, 10) === match[0]
    ) terms.push(`date=${match[0]}`);
  }
  for (const match of n.matchAll(/\b(\d{1,2})\s*(?:h|gio)\s*([03]0)?\b/g)) {
    if (+match[1] < 24) terms.push(`hour=${match[1]}:${match[2] ?? "00"}`);
  }
  for (const match of n.matchAll(/\bsan\s+(?:so\s+)?(\d{1,3})\b/g)) {
    terms.push(`court=sân ${Number(match[1])}`);
  }
  for (const name of venueNames.slice(0, 150)) {
    if (n.includes(normalize(name))) {
      terms.push(`venue=${JSON.stringify(name)}`);
    }
  }
  for (
    const match of n.matchAll(
      /\b(?:ngay\s*)?(\d{1,2})\/(\d{1,2})(?:\/(\d{4}))?\b/g,
    )
  ) {
    if (+match[1] <= 31 && +match[2] <= 12) terms.push(`date=${match[0]}`);
  }
  for (
    const match of n.matchAll(
      /\b(\d{1,2})(?::([03]0))?\s*(?:h|gio)?\s*(?:-|den)\s*(\d{1,2})(?::([03]0))?\s*(?:h|gio)?\b/g,
    )
  ) {
    if (+match[1] < 24 && +match[3] <= 24) {
      terms.push(
        `time=${match[1]}:${match[2] ?? "00"}-${match[3]}:${match[4] ?? "00"}`,
      );
    }
  }
  const parseVnd = (rawNum: string, rawUnit: string | undefined): number => {
    const numeric = /^\d{1,3}(?:[.,]\d{3})+$/.test(rawNum)
      ? rawNum.replace(/[.,]/g, "")
      : rawNum.replace(",", ".");
    const factor = rawUnit === "trieu"
      ? 1_000_000
      : rawUnit && ["k", "nghin", "ngan"].includes(rawUnit)
      ? 1_000
      : 1;
    return Number(numeric) * factor;
  };
  let priceClean = n.replace(
    /\btu\s+(\d{1,3}(?:[.,]\d{3})+|\d{1,9}(?:[.,]\d{1,2})?)\s*(k|nghin|ngan|trieu|dong|d)?\s*(?:den|toi|-)\s*(\d{1,3}(?:[.,]\d{3})+|\d{1,9}(?:[.,]\d{1,2})?)\s*(k|nghin|ngan|trieu|dong|d)(?:\s*(?:\/\s*)?(?:moi |mot )?(?:h|gio))?\b/g,
    (full, n1, u1, n2, u2, offset) => {
      const minVnd = parseVnd(n1, u1 ?? u2);
      const maxVnd = parseVnd(n2, u2);
      if (
        Number.isSafeInteger(minVnd) &&
        Number.isSafeInteger(maxVnd) &&
        minVnd >= 0 &&
        maxVnd >= minVnd &&
        maxVnd <= 1_000_000_000
      ) {
        if (/(?:\/\s*|(?:moi |mot ))(?:h|gio)\b/.test(full)) {
          terms.push(`hourly_gte=${minVnd}dong`);
          terms.push(`hourly_lte=${maxVnd}dong`);
        }
        terms.push(`priceMin=${minVnd}dong`);
        terms.push(`priceMax=${maxVnd}dong`);
        terms.push(`price=${minVnd}dong`);
        terms.push(`price=${maxVnd}dong`);
      }
      return offset != null ? " " : " ";
    },
  );
  for (
    const match of priceClean.matchAll(
      /\b(?:duoi|tren|gia|ngan sach|toi da|(?:co|tam|khoang|tu)(?=\s*\d+(?:[.,]\d+)?\s*(?:k|nghin|ngan|trieu|dong|d\b)))\s*(\d{1,3}(?:[.,]\d{3})+|\d{1,9}(?:[.,]\d{1,2})?)\s*(k|nghin|ngan|trieu|dong|d)?(?![a-z0-9.,])/g,
    )
  ) {
    const vnd = parseVnd(match[1], match[2]);
    if (Number.isSafeInteger(vnd) && vnd >= 0 && vnd <= 1_000_000_000) {
      const op = match[0].match(/^(duoi|tren|toi da|tu)/)?.[0];
      const relation: Record<string, string> = {
        duoi: "lt",
        tren: "gt",
        "toi da": "lte",
        tu: "gte",
      };
      const suffix = priceClean.slice(match.index! + match[0].length);
      if (op && /^\s*(?:\/\s*)?(?:moi |mot )?(?:h|gio)\b/.test(suffix)) {
        terms.push("hourly_" + relation[op] + "=" + vnd + "dong");
        if (op === "duoi" && vnd > 0) {
          terms.push(`suggested_priceMax=${vnd - 1}`);
        }
        if (op === "toi da") terms.push(`suggested_priceMax=${vnd}`);
        if (op === "tren") terms.push(`suggested_priceMin=${vnd + 1}`);
        if (op === "tu") terms.push(`suggested_priceMin=${vnd}`);
      }
      terms.push(`price=${vnd}dong`);
    }
  }
  priceClean = priceClean.replace(
    /\b\d+(?:[.,]\d+)?\s*(?:(?:k|nghin|ngan|trieu|dong|d)\b(?:\s*(?:\/\s*)?(?:moi |mot )?(?:gio|h))?|(?:\/\s*|moi |mot )(?:gio|h))\b/g,
    " ",
  );
  for (const token of priceClean.match(/[a-z]+\d*|\d+/g) ?? []) {
    if (words.has(token) || /^q\d{1,2}$/.test(token)) terms.push(token);
  }
  return [...new Set(terms)].join(" ").slice(0, 2400);
}
export function safeContext(raw: Doc, venueNames: string[]): Doc {
  const { intent, pendingField, guideTopic, ...patch } = raw;
  if (guideTopic != null && !guideTopics.includes(String(guideTopic))) {
    throw new Error("Invalid guide topic");
  }
  const parsed: Parsed = validateParsed({
    intent: intents.includes(intent as never) ? intent : "UNCLEAR",
    patch,
  }, venueNames);
  if (pendingField != null && !missingFields.includes(String(pendingField))) {
    return {};
  }
  return {
    intent: parsed.intent,
    ...(guideTopic ? { guideTopic } : {}),
    ...(pendingField ? { pendingField } : {}),
    ...parsed.patch,
  };
}

// Reviewed unfiltered requests need no LLM. Conditions and unknown wording still go through bounded parsing.
export function defaultRecommendation(text: string): Parsed | null {
  const n = normalize(text).replace(/[?!.,]+$/g, "").trim();
  const basic = n.replace(/ (?:di|nha|nhe|voi)$/, "");
  const phrases = [
    "de xuat 1 san cho toi danh",
    "de xuat mot san cho toi danh",
    "goi y giup minh mot san cau long",
    "chon cho toi mot san",
    "co san nao phu hop khong",
    "nen danh o san nao",
    "goi y vai san cho minh",
    "co cho nao danh cau long khong",
  ];
  const counted =
    /^(?:goi+ y|de xuat|chon|recommend)(?: (?:giup|ho|cho) (?:minh|toi|tui))? (?:mot|hai|ba|[123]) san(?: cau long)?(?: cho (?:minh|toi|tui))?$/;
  return phrases.includes(basic) || counted.test(basic)
    ? { intent: "SEARCH", patch: { sort: "RATING" } }
    : null;
}

/** A complete ranking request may mention one district. Any unrecognized words,
 * including amenities, venue names or prices, leave the normal filter path intact.
 */
export function rankingOnly(text: string): boolean {
  if (rejectsRating(text)) return false;
  const n = normalize(text).replace(/[.,!?]+/g, " ").replace(/\s+/g, " ")
    .trim();
  if (!/\b(?:danh gia (?:cao|tot)|duoc khen nhieu|nhieu sao)\b/.test(n)) {
    return false;
  }
  const area = n.match(/\b(?:quan|q)\s*\d{1,2}\b/g) ?? [];
  if (area.length !== 1) return false;
  const remainder = n.replace(area[0], " ").replace(
    /\b(?:danh gia (?:cao|tot)|duoc khen nhieu|nhieu sao|danh cau(?: long)?|goi y|de xuat|tim|kiem|minh|toi|muon|san|cho|nao|o|tai|duoc|co|nhat|nhi|nhe|khong|voi|tot|uu tien|cau long)\b/g,
    "",
  );
  return !remainder.trim();
}

/** Only independent ranking questions can omit the full task schema. */
export function simpleRanking(text: string, context: Doc): boolean {
  if (
    Object.keys(context).some((k) => k !== "intent") ||
    (context.intent && context.intent !== "UNCLEAR")
  ) return false;
  if (rankingOnly(text)) return true;
  const n = normalize(text).replace(/[.,!?]+/g, " ").replace(/\s+/g, " ")
    .trim();
  if (
    /^(?:tu van|tim|goi y|de xuat) san (?:ma )?(?:nguoi choi(?: truoc)? )?nhan xet tich cuc$/
      .test(n)
  ) return true;
  return /^(?:(?:hom nay|nay) )?(?:danh dau(?: cho vui)?|tim san|kiem san|goi y san)(?: uu tien)?(?: cho| san)?(?: duoc)? (?:duoc khen nhieu|danh gia (?:cao|tot)|nhieu sao)$/
    .test(n);
}
