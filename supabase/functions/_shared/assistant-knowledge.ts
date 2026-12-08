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
  const asked = tokens(publicQuestion);
  const followup = kind.kind === "UNCLEAR" &&
    /khong thay|khong duoc|het han|mat mang|bi loi|khong co ma/.test(
      normalize(question),
    );
  const ranked = catalog.guides.map((g) => {
    const vocabulary = new Set(tokens(g.text + " " + g.examples.join(" ")));
    const overlap = asked.filter((word) => vocabulary.has(word));
    const explicit = (kind.kind === "GUIDE" && kind.topic === g.topic) ||
      (followup && previousTopic === g.topic);
    return { guide: g, overlap, score: (explicit ? 100 : 0) + overlap.length };
  }).filter((g) => g.score >= 2).sort((a, b) => b.score - a.score).slice(0, 3);
  if (!ranked.length) return empty;
  const publicTerms = new Set(
    ranked.flatMap((g) =>
      tokens(g.guide.text + " " + g.guide.examples.join(" "))
    ),
  );
  return {
    version: catalog.version,
    // Unknown strings, URLs, names and authority claims never become question text sent to a model.
    safeQuestion: (normalize(publicQuestion).match(/[a-z]+/g) ?? []).filter((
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
