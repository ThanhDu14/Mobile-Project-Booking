import { assertEquals } from "../_shared/asserts.ts";
import { retrieveAppKnowledge } from "../_shared/assistant-knowledge.ts";
import evalSet from "../../../scripts/testdata/assistant/rag-eval.json" with {
  type: "json",
};

Deno.test("DuBai RAG eval: paraphrases retrieve the right topic", () => {
  const cases = evalSet.cases as [string, string][];
  let top1 = 0;
  const top1Misses: string[] = [], top3Misses: string[] = [];
  for (const [question, topic] of cases) {
    const chunks = retrieveAppKnowledge(question).chunks;
    if (chunks[0]?.topic === topic) top1++;
    else top1Misses.push(`${question} -> ${chunks[0]?.topic ?? "none"}`);
    if (!chunks.some((c) => c.topic === topic)) top3Misses.push(question);
  }
  const top3 = cases.length - top3Misses.length;
  // Regression set: #92 was tuned on these 36, so every case must stay a top-1 hit.
  // It does not measure unseen questions; that needs a separate held-out set.
  assertEquals(cases.length, 36);
  assertEquals(top1, cases.length, `top-1 misses: ${top1Misses.join("; ")}`);
  assertEquals(top3, cases.length, `top-3 misses: ${top3Misses.join("; ")}`);
});

Deno.test("DuBai RAG eval: server knowledge and the app's offline guides are the same file", async () => {
  const server = await Deno.readTextFile(
    new URL("../_shared/assistant-knowledge.json", import.meta.url),
  );
  const app = await Deno.readTextFile(
    new URL(
      "../../../app/src/main/assets/assistant/guides.vi.json",
      import.meta.url,
    ),
  );
  assertEquals(JSON.parse(app), JSON.parse(server));
});
