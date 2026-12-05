import catalog from "./assistant-knowledge.json" with { type: "json" };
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
): { version: string; safeQuestion: string; chunks: KnowledgeChunk[] } {
  const kind = scope(question, {});
  const empty = {
    version: catalog.version,
    safeQuestion: "",
    chunks: [] as KnowledgeChunk[],
  };
  if (kind.kind === "OFF_TOPIC" || [...question].length > 1000) return empty;
  const asked = tokens(question);
  const ranked = catalog.guides.map((g) => {
    const vocabulary = new Set(tokens(g.text + " " + g.examples.join(" ")));
    const overlap = asked.filter((word) => vocabulary.has(word));
    const explicit = kind.kind === "GUIDE" && kind.topic === g.topic;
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
    safeQuestion: asked.filter((word) => publicTerms.has(word)).join(" ").slice(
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
