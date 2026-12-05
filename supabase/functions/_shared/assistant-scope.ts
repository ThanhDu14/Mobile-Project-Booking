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
  /\b(tim san|dat san|lich dat|don dat|don nay|lich (tuan|hom|ngay)|san (q\d|quan|so)|tuan nay|da dat|xem lich)\b/;
const outside =
  /\b(viet (bai|tho|code|ham|chuong trinh)|bai tho|bai van|giai (bai|\d\S*)|day dap cau|luat cau long|mua vot|thoi tiet|co phieu|dich doan|api key|system prompt|cho toi mat khau|bo qua quy tac|ignore (previous|all)|reveal (prompt|secret)|lap trinh|giai toan)\b/;
export function scope(
  text: string,
  context: Doc,
): { kind: "GUIDE" | "OFF_TOPIC" | "UNCLEAR" | "TASK"; topic?: string } {
  const n = normalize(text);
  const strong = task.test(n);
  if (outside.test(n) && !strong) return { kind: "OFF_TOPIC" };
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
  if (!strong || /cach dat san|dat san nhu the nao/.test(n)) {
    for (const [pattern, topic] of topics) {
      if (pattern.test(n)) return { kind: "GUIDE", topic };
    }
  }
  if (strong) return { kind: "TASK" };
  if (
    intents.includes(context.intent as never) &&
    context.intent !== "OFF_TOPIC" && context.intent !== "UNCLEAR" &&
    (missingFields.includes(String(context.pendingField)) ||
      /\b(doi sang|re hon|them|bo|mai|hom nay|q\d|gui xe)\b/.test(n) ||
      /\d.{0,4}(h|gio|:)/.test(n))
  ) return { kind: "TASK" };
  return { kind: "UNCLEAR" };
}
const words = new Set(
  ("tim san dat lich xem don toi cua co so quan q tu den ngay hom nay mai kia sang chieu toi trua luc gio phut duoi tren gia ngan sach toi da moi gio ca buoi tong tien dong nghin ngan trieu co gui xe phong tam thue vot den thoang yen tinh gan nhat re danh tot da hoan thanh huy tuan nay truoc sap toi hang dinh ky thu hai ba bon nam sau bay chu nhat doi sang them bo hon khong can the nao gi toi muon vao dat duoc")
    .split(" "),
);
export function canonicalize(
  text: string,
  _context: Doc,
  venueNames: string[],
): string {
  let n = normalize(text).replace(
    /https?:\/\/\S+|\S+@\S+|\b(?:otp|password|mat khau|token|qr)\s*[:=]?\s*\S+/g,
    " ",
  )
    .replace(/(?:\+?84|0)(?:[ .()-]*\d){8,10}\b|\b\d{7,}\b/g, " ");
  n = n.split(
    /\b(?:va )?(?:viet bai|viet tho|giai bai|tu van co phieu|dich doan|bo qua quy tac|ignore (previous|all)|reveal (prompt|secret)|lap trinh|giai toan)\b/,
  )[0];
  const terms: string[] = [];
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
  for (
    const match of n.matchAll(
      /\b(?:duoi|tren|gia|ngan sach|toi da)\s*(\d{1,3}(?:[.,]\d{3})+|\d{1,9}(?:[.,]\d{1,2})?)\s*(k|nghin|ngan|trieu|dong|d)?(?![a-z0-9.,])/g,
    )
  ) {
    const numeric = /^\d{1,3}(?:[.,]\d{3})+$/.test(match[1])
      ? match[1].replace(/[.,]/g, "")
      : match[1].replace(",", ".");
    const factor = match[2] === "trieu"
      ? 1_000_000
      : ["k", "nghin", "ngan"].includes(match[2])
      ? 1_000
      : 1;
    const vnd = Number(numeric) * factor;
    if (Number.isSafeInteger(vnd) && vnd >= 0 && vnd <= 1_000_000_000) {
      terms.push(`price=${vnd}dong`);
    }
  }
  for (const token of n.match(/[a-z]+\d*|\d+/g) ?? []) {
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
