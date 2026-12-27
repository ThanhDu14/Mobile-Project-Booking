import { assertEquals } from "./asserts.ts";
import { generateKeywords, normalize } from "./search-keywords.ts";
import vectors from "./search-keywords.vectors.json" with { type: "json" };

Deno.test("020 shared normalization and sorted venue prefixes", () => {
  for (const row of vectors.normalize) {
    assertEquals(normalize(row.input), row.expected);
  }
  for (const row of vectors.generate) {
    assertEquals(generateKeywords(row.input), row.expected);
  }
});

Deno.test("020 demo uses the same keywords as the approval function", async () => {
  const file = new URL(
    "../../../scripts/seed/search-demo.json",
    import.meta.url,
  );
  const { venues } = JSON.parse(await Deno.readTextFile(file));
  assertEquals(venues.length, 30);
  for (const venue of venues) {
    assertEquals(venue.nameKeywords, generateKeywords(venue.name));
  }
});

Deno.test("020 a truncated array must still admit Victory as a candidate", () => {
  const name =
    "Badminton International Celebration Championship Recreation Sports Victory";
  const keys = generateKeywords(name);
  assertEquals(keys.length, 60);
  assertEquals(keys.includes("victory") || keys.includes("~"), true);
  assertEquals(generateKeywords(name.slice(0, -1)).at(-1), "victor");
});
