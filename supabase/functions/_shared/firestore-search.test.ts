import { assertEquals, assertRejects } from "./asserts.ts";
import * as db from "./firestore.ts";
Deno.test({
  name:
    "022 Firestore: ordered reads, rollback, query, competing increments and delete",
  ignore: !Deno.env.get("FIRESTORE_EMULATOR_HOST"),
  async fn() {
    if (
      !/^127[.]0[.]0[.]1:[0-9]+$/.test(
        Deno.env.get("FIRESTORE_EMULATOR_HOST")!,
      ) || !db.projectId().startsWith("demo-")
    ) throw Error("Local emulator only");
    const id = crypto.randomUUID(), path = "districts/" + id;
    await db.commit([db.createWrite(path, { isActive: true, n: 0 })]);
    try {
      await assertRejects(
        () =>
          db.runTransaction(async (tx) => {
            const rows = await Promise.all(
              [path + "-missing", path].map((p) => tx.get(p)),
            );
            assertEquals(rows, [null, { isActive: true, n: 0 }]);
            tx.write(db.updateWrite(path, { n: 99 }));
            throw Error("abort fixture");
          }),
        Error,
        "abort fixture",
      );
      assertEquals((await db.get(path))?.n, 0);
      assertEquals(
        (await db.query("districts", [{
          field: "isActive",
          op: "EQUAL",
          value: true,
        }])).some((row) => row.id === id),
        true,
      );
      const increment = async () => {
        for (let i = 0; i < 10; i++) {
          await db.runTransaction(async (tx) => {
            const row = await tx.get(path);
            tx.write(db.updateWrite(path, { n: Number(row?.n) + 1 }));
          }, 10);
        }
      };
      await Promise.all([increment(), increment()]);
      assertEquals((await db.get(path))?.n, 20);
    } finally {
      await db.commit([db.deleteWrite(path, false)]);
    }
    assertEquals(await db.get(path), null);
  },
});
