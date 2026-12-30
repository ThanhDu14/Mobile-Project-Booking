import { FakeFirestore } from "../_shared/fake-firestore.ts";
import type * as firestore from "../_shared/firestore.ts";
if (Deno.env.get("FIREBASE_PROJECT_ID") !== "demo-smashnow") {
  Deno.env.set("FIREBASE_PROJECT_ID", "demo-smashnow");
}
export const fixtureEnv = {
  AI_CHAT_ENABLED: "true",
  AI_CHAT_MODEL: "fake-model",
};
export const runtimeDoc = {
  enabled: true,
  approvedModelId: "fake-model",
  configVersion: "fixture-1",
  caps: {
    input: 4096,
    output: 384,
    userTurns: 20,
    userTokens: 20000,
    globalTurns: 200,
    globalTokens: 200000,
  },
  capability: {
    verified: true,
    modelVersion: "fixture-model-v1",
    countTokens: true,
    structured: true,
    combinedOutputCap: true,
  },
};
export function fixtureDb(optimistic = false) {
  const fake = new FakeFirestore(() => new Date("2026-12-05T03:00:00Z"), {
    optimistic,
  });
  fake.seed("assistantRuntime/config", runtimeDoc);
  const db = {
    get: (path: string) => Promise.resolve(fake.read(path)),
    query: (...args: Parameters<typeof firestore.query>) =>
      Promise.resolve(fake.query(...args)),
    runTransaction: fake.runTransaction,
  };
  return { fake, db };
}
export function message() {
  return {
    action: "ASSISTANT_PARSE" as const,
    requestId: crypto.randomUUID(),
    conversationId: crypto.randomUUID(),
    contextRevision: 1,
    text: "tìm sân q10",
    context: {},
    recentTaskMessages: [],
    knowledgeVersion: "fixture-1",
  };
}
