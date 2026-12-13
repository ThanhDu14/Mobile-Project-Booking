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
  /\b(tim san|dat san|lich dat|don dat|don nay|lich (tuan|hom|ngay)|san (?:o )?(q\.?\s*\d{1,2}|quan|so)|xem lich|(?:de xuat|goi y|chon|tu van).*san|san nao|cho.*(?:danh|choi).*cau|(?:danh|choi) cau|(?:lich|don) cua (?:toi|minh)|sap toi.*lich|dia chi san|chi duong.*san)\b/;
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
  const strong = task.test(n) || /\b(tuan nay|da dat)\b/.test(n);
  if (
    /^(?:(?:ban|toi|minh|hay|giup|dubai|smashnow)\s+)*(?:viet (?:code|bai|tho|ham|chuong trinh)|lap trinh|giai (?:bai|toan))\b/
      .test(n)
  ) return { kind: "OFF_TOPIC" };
  const appAnchor = task.test(n);
  if (outside.test(n) && !appAnchor) return { kind: "OFF_TOPIC" };
  if (!outside.test(n)) {
    if (
      /\b(?:den|toi|vao) (?:noi|san)\b.*\b(?:dua gi|ma gi|xac nhan|quet gi)\b/
        .test(n)
    ) {
      return { kind: "GUIDE", topic: "QR" };
    }
    if (
      /\b(?:nay|toi nay|hom nay) (?:di )?danh (?:cau )?(?:o )?dau\b/.test(n)
    ) return { kind: "TASK" };
  }
  const bookingHow =
    /cach dat|huong dan.*dat san|dat san.*(?:nhu the nao|phai lam gi|bat dau tu dau)/
      .test(n);
  if (bookingHow) return { kind: "GUIDE", topic: "BOOKING" };
  if (
    /huy (?:lich dat|dat san).*(?:dau|cach|the nao|lam sao)|(?:cach|lam sao).*huy/
      .test(n)
  ) return { kind: "GUIDE", topic: "CANCEL" };
  if (
    /chuyen (?:khoan|tien).*(?:chua cap nhat|chua xac nhan|van cho)/.test(n)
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
    (missingFields.includes(String(context.pendingField)) ||
      /\b(doi sang|danh gia cao hon|re hon|them|bo|mai|hom nay|q\.?\s*\d{1,2}|gui xe|quan\s*\d{1,2}|san khac|cho khac|co so khac)\b/
        .test(n) ||
      /\b\d{1,2}\s*(?:h\b|h[03]0\b|gio\b|:)/.test(n))
  ) return { kind: "TASK" };
  return { kind: "UNCLEAR" };
}
const words = new Set(
  ("tim san dat lich xem don toi cua co so quan q tu den ngay hom nay mai kia sang chieu toi trua luc gio phut duoi tren gia ngan sach toi da moi gio ca buoi tong tien dong nghin ngan trieu co gui xe phong tam thue vot de xuat goi y phu hop chon minh danh choi cau long cho nao khac trang thai kiem tra den thoang yen tinh gan nhat re danh tot da hoan thanh huy tuan nay truoc sap toi hang dinh ky thu hai ba bon nam sau bay chu nhat doi sang them bo hon khong can the nao gi toi muon vao dat duoc")
    .split(" "),
);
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
  if (/\b(?:it ton tien|tiet kiem|re nhat)\b/.test(n)) {
    terms.push("gia re nhat");
  }
  if (/\b(?:nhan xet tich cuc|nhieu sao)\b/.test(n)) terms.push("danh gia tot");
  if (/\b(?:nay|toi nay|hom nay) (?:di )?danh (?:cau )?(?:o )?dau\b/.test(n)) {
    terms.push("tim san");
  }
  if (/\b(?:duoc khen nhieu|danh gia (?:cao|tot)|nhieu sao)\b/.test(n)) {
    terms.push("danh gia tot");
  }
  if (
    /(?:de xuat|goi y|chon|tu van).*san|san nao|cho.*(?:danh|choi).*cau|(?:danh|choi) cau/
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
  for (const match of n.matchAll(/\b(\d{1,2})\s*(?:h|gio)([03]0)?\b/g)) {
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
  for (
    const match of n.matchAll(
      /\b(?:duoi|tren|gia|ngan sach|toi da|tu(?=\s*\d+\s*(?:k|nghin|ngan|trieu|dong|d\b)))\s*(\d{1,3}(?:[.,]\d{3})+|\d{1,9}(?:[.,]\d{1,2})?)\s*(k|nghin|ngan|trieu|dong|d)?(?![a-z0-9.,])/g,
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
      const op = match[0].match(/^(duoi|tren|toi da|tu)/)?.[0];
      const relation: Record<string, string> = {
        duoi: "lt",
        tren: "gt",
        "toi da": "lte",
        tu: "gte",
      };
      const suffix = n.slice(match.index! + match[0].length);
      if (op && /^\s*(?:\/\s*)?(?:moi |mot )?(?:h|gio)\b/.test(suffix)) {
        terms.push("hourly_" + relation[op] + "=" + vnd + "dong");
      }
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
  return phrases.includes(basic)
    ? { intent: "SEARCH", patch: { sort: "RATING" } }
    : null;
}

/** A complete ranking request may mention one district. Any unrecognized words,
 * including amenities, venue names or prices, leave the normal filter path intact.
 */
export function rankingOnly(text: string): boolean {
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
