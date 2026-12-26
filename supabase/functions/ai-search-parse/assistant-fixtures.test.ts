import { assert, assertEquals } from "../_shared/asserts.ts";
import { scope } from "../_shared/assistant-scope.ts";
const fixture = JSON.parse(
  await Deno.readTextFile(
    new URL("../../../scripts/testdata/assistant/cases.json", import.meta.url),
  ),
);
Deno.test("assistant shared fixtures: 44 cases have separate intent/count/generation expectations", () => {
  assertEquals(fixture.cases.length, 44);
  assertEquals(
    new Set(fixture.cases.map((c: { id: string }) => c.id)).size,
    44,
  );
  assertEquals(fixture.users.length, 2);
  assertEquals(fixture.runtimeConfig.enabled, false);
  for (const c of fixture.cases) {
    assert(Array.isArray(c.expectedIntents));
    assert(c.countMax === 0 || c.countMax === 1);
    assert(c.generationMax === 0 || c.generationMax === 1);
    assert(c.generationMax <= c.countMax);
    if (c.scenarioType === "TEXT") {
      const result = scope(c.text, {});
      assert(c.expectedScopes.includes(result.kind), `${c.id}: ${result.kind}`);
      if (c.countMax === 0) assert(result.kind !== "TASK", c.id);
    }
  }
  assertEquals(
    fixture.cases.find((c: { id: string }) => c.id === "39").recentTaskMessages,
    [],
  );
  assert(
    fixture.bookings.some((b: { kind: string }) => b.kind === "RECURRING"),
  );
});
