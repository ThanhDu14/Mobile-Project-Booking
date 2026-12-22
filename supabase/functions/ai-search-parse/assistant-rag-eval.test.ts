import { assert, assertEquals } from "jsr:@std/assert@1";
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
  // Target is top-1 >= 90% with no top-3 miss. PR #92's keyword retrieval measures
  // top-1 22/36 (61%) and top-3 27/36 (75%); these floors only stop regressions.
  // Raise them as retrieval improves; never lower them to make a change pass.
  assert(top1 >= 22, `top-1 ${top1}/${cases.length}: ${top1Misses.join("; ")}`);
  assert(top3 >= 27, `top-3 ${top3}/${cases.length}: ${top3Misses.join("; ")}`);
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
