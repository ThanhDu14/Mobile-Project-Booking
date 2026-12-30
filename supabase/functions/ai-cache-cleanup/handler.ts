import { deleteWrite, runTransaction } from "../_shared/firestore.ts";

// Query and delete in the same transaction so a renewed document cannot be removed.
export async function cleanup(now: Date, transact = runTransaction) {
  const removed: Record<string, number> = {};
  for (const collection of ["aiSearchCache", "aiMetrics", "aiUsage"]) {
    removed[collection] = 0;
    // Bound each invocation. A later cron resumes from the oldest remaining row.
    for (let batch = 0; batch < 10; batch++) {
      const count = await transact<number>(async (tx) => {
        const rows = await tx.query(collection, [{
          field: "expiresAt",
          op: "LESS_THAN",
          value: now,
        }], {
          limit: 300,
          allDescendants: collection === "aiUsage",
          select: ["expiresAt"],
        });
        let deleted = 0;
        for (const row of rows) {
          const parts = row.path.split("/");
          const owned = collection === "aiUsage"
            ? parts.length === 4 && parts[0] === "users" &&
              parts[2] === "aiUsage"
            : parts.length === 2 && parts[0] === collection;
          if (
            !owned || !(row.data.expiresAt instanceof Date) ||
            row.data.expiresAt >= now
          ) continue;
          tx.write(deleteWrite(row.path));
          deleted++;
        }
        return deleted;
      });
      removed[collection] += count;
      if (count < 300) break;
    }
  }
  return removed;
}
export async function handleCleanup(
  req: Request,
  secret = Deno.env.get("CRON_SECRET"),
  run = cleanup,
) {
  if (req.method !== "POST") return new Response(null, { status: 405 });
  if (!secret || req.headers.get("x-cron-secret") !== secret) {
    return new Response(null, { status: 401 });
  }
  try {
    return Response.json(await run(new Date()));
  } catch {
    return Response.json({ error: "CLEANUP_FAILED" }, { status: 500 });
  }
}
