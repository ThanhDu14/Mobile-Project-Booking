import catalog from "./assistant-knowledge.json" with { type: "json" };
import { digest } from "./assistant-config.ts";
import { AssistantError, type Parsed } from "./assistant-models.ts";
import { normalize, scope } from "./assistant-scope.ts";

export type KnowledgeChunk = {
  id: string;
  topic: string;
  excerpt: string;
  sources: string[];
};
const stop = new Set(
  "toi minh ban cua va la de co cac mot nhung cho trong voi neu thi duoc nay do nhu nao o dau cach lam muon the gi"
    .split(" "),
);
function tokens(text: string) {
  return [...new Set(normalize(text).match(/[a-z]+/g) ?? [])].filter((v) =>
    !stop.has(v)
  );
}
// Phrase cues disambiguate vocabulary shared across multiple screens, e.g. "đơn" and "mã".
const topicCues: Record<string, RegExp> = {
  QR: /\b(?:check[ -]?in|quet ma|ma vao san|ma nhan san|dua ma)\b/,
  MAP: /\b(?:ban do|map|marker|dinh vi|ghim vi tri)\b/,
  BOOKING:
    /\b(?:bat dau dat|dat san tu dau|chon gio|chon khung gio|huong dan dat|cach dat|dat san (?:thi )?lam gi)\b/,
  PAYMENT:
    /\b(?:chuyen tien|tru tien|tien da tru|chuyen khoan|thanh toan|dat coc)\b/,
  CANCEL: /\b(?:huy (?:san|don|lich)|cancel|hoan tien|hoan coc)\b/,
  RECURRING: /\bdat san (?:co dinh|hang tuan|theo tuan)\b/,
  REVIEW: /\bdanh gia (?:san|duoc)\b/,
  CHAT: /\b(?:nhan tin|lien he|chat voi|hoi chu san)\b/,
  PROFILE: /\b(?:anh dai dien|avatar|ho so|thong tin ca nhan)\b/,
  LOGIN: /\b(?:dang nhap|khoi phuc|mat khau)\b/,
  VOUCHER: /\b(?:voucher|khuyen mai|ma giam|uu dai)\b/,
  HELP: /\b(?:tro ly|giup duoc gi|ho tro duoc|chuc nang cua dubai)\b/,
};

/** Public app documentation only. This stage never reads user/booking records or calls a provider. */
export function retrieveAppKnowledge(
  question: string,
  previousTopic?: string,
): { version: string; safeQuestion: string; chunks: KnowledgeChunk[] } {
  const kind = scope(question, {});
  const empty = {
    version: catalog.version,
    safeQuestion: "",
    chunks: [] as KnowledgeChunk[],
  };
  if (kind.kind === "OFF_TOPIC" || [...question].length > 1000) return empty;
  const publicQuestion = question.replace(
    /https?:\/\/\S+|\S+@\S+|(?:\+?84|0)(?:[ .()-]*\d){8,10}\b|\b\d{7,}\b/gi,
    " ",
  );
  // Map colloquial expressions to public guide vocabulary before filtering.
  // The same words must be used for both ranking and the sanitized prompt.
  const normalized = normalize(publicQuestion)
    .replace(/\bquen pass(?:word)?\b/g, "quen mat khau")
    .replace(/\b(?:doi|sua) ten hien thi\b/g, "sua ho so")
    .replace(/\b(?:thue|dat) san dai han\b/g, "dat san co dinh")
    .replace(/\bthue san\b/g, "dat san")
    .replace(/\blien lac voi (?:chu )?san\b/g, "lien he chu san")
    .replace(/\b(?:cham diem|viet nhan xet cho) san\b/g, "danh gia san")
    .replace(/\breview\b/g, "danh gia")
    .replace(/\b(?:ban|dubai) lam duoc gi\b/g, "tro ly giup duoc gi")
    .replace(/\bhuong dan dung app\b/g, "cach dung tro ly")
    .replace(/\btra (?:lai tien|tien lai)\b/g, "hoan tien")
    .replace(/\bbo don dat san\b/g, "huy don");
  const asked = tokens(normalized);
  const followup = kind.kind === "UNCLEAR" &&
    /khong thay|khong duoc|het han|mat mang|bi loi|khong co ma/.test(
      normalize(question),
    );
  const ranked = catalog.guides.map((g) => {
    const vocabulary = new Set(tokens(g.text + " " + g.examples.join(" ")));
    const overlap = asked.filter((word) => vocabulary.has(word));
    const explicit = (kind.kind === "GUIDE" && kind.topic === g.topic) ||
      (followup && previousTopic === g.topic);
    return {
      guide: g,
      overlap,
      score: (explicit ? 100 : 0) +
        (topicCues[g.topic]?.test(normalized) ? 30 : 0) + overlap.length,
    };
  }).filter((g) => g.score >= 2).sort((a, b) => b.score - a.score).slice(0, 3);
  if (!ranked.length) return empty;
  // A definite guide topic outranks incidental shared words ("sân", "đặt").
  // Keep alternatives when another topic has its own phrase cue.
  if (ranked[0].score >= 100 && (ranked[1]?.score ?? 0) < 30) {
    ranked.splice(1);
  }
  const publicTerms = new Set(
    ranked.flatMap((g) =>
      tokens(g.guide.text + " " + g.guide.examples.join(" "))
    ),
  );
  return {
    version: catalog.version,
    // Unknown strings, URLs, names and authority claims never become question text sent to a model.
    safeQuestion: (normalized.match(/[a-z]+/g) ?? []).filter((
      word,
    ) =>
      publicTerms.has(word) || stop.has(word) ||
      ["khong", "chua", "da", "mat", "mang", "loi", "het", "han"].includes(word)
    ).join(" ").slice(
      0,
      600,
    ),
    chunks: ranked.map(({ guide }) => ({
      id: `guide:${guide.topic}`,
      topic: guide.topic,
      excerpt: guide.text,
      sources: guide.sources,
    })),
  };
}

/** Server-owned corpus identity; clients cannot pin an obsolete answer cache. */
export const knowledgeIdentity = digest(catalog);
export function isFixedAppGuide(question: string): boolean {
  const n = normalize(question).replace(/[?!.,]+$/g, "").trim();
  return catalog.guides.some((g) => g.examples.some((e) => normalize(e) === n));
}
export function validateGrounding(
  parsed: Parsed,
  chunks: KnowledgeChunk[],
): Parsed {
  if (parsed.answerText != null) {
    const evidence = parsed.evidenceIds ?? [];
    // An evidence ID alone is insufficient to guarantee a refund or a payment outcome.
    const guarantee =
      /\b(?:luon duoc hoan|hoan (?:lai )?(?:toan bo|day du)|chac chan (?:duoc |se )?(?:hoan|thanh cong)|dam bao hoan|mien phi huy|huy mien phi|hoan tien vo dieu kien)\b/;
    if (
      guarantee.test(normalize(parsed.answerText)) ||
      evidence.length > 3 || new Set(evidence).size !== evidence.length
    ) {
      throw new AssistantError("INVALID_MODEL_RESULT", 502);
    }
    if (
      !evidence.length || evidence.some((id) =>
        !chunks.some((c) => c.id === id)
      ) ||
      (parsed.guideTopic &&
        !chunks.some((c) =>
          c.topic === parsed.guideTopic && evidence.includes(c.id)
        )) ||
      Object.keys(parsed.patch).length || parsed.missingField != null
    ) {
      throw new AssistantError("INVALID_MODEL_RESULT", 502);
    }
  } else if (parsed.intent === "GUIDE" && chunks.length) {
    // A GUIDE model response must include prose grounded in retrieved evidence.
    throw new AssistantError("INVALID_MODEL_RESULT", 502);
  }
  return parsed;
}
