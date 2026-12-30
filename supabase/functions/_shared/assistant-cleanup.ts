import { type AssistantDb, AssistantLedger } from "./assistant-budget.ts";
import { assistantEnvironment } from "./assistant-config.ts";
import { deleteWrite } from "./firestore.ts";

const unfinished = ["RECEIVED", "RESERVED", "COUNTING", "COUNTED"];

/**
 * T072: a worker killed mid-request leaves its quota reservation behind for the rest of the day.
 * `reclaim` re-checks state and deadline inside its own fenced transaction and never refunds a
 * DISPATCHED generation. Rows past `expiresAt` (7 days) are deleted here too; the Firestore TTL
 * policy on `expiresAt` is the backstop when the cron is down.
 */
export async function reclaimStuckAssistantRequests(
  db: AssistantDb,
  now: Date,
  env: Record<string, string | undefined> = assistantEnvironment(),
): Promise<number> {
  const rows = await db.query("assistantRequests", [
    { field: "state", op: "IN", value: unfinished },
    // Grace past the 13 s request deadline so a live worker is never raced.
    { field: "deadline", op: "LESS_THAN", value: now.getTime() - 60_000 },
  ], { allDescendants: true, limit: 50 });
  const ledger = new AssistantLedger(db, env, () => now);
  let reclaimed = 0;
  for (const row of rows) {
    const [root, uid, collection] = row.path.split("/");
    if (root !== "users" || collection !== "assistantRequests" || !uid) {
      continue;
    }
    await ledger.reclaim(uid, row.id);
    reclaimed++;
  }
  // A range filter only matches its own type, so rows from before the timestamp fix (ISO strings, which the
  // TTL policy also ignores) need their own query.
  const expired = await Promise.all(
    [now, now.toISOString()].map((value) =>
      db.query("assistantRequests", [
        { field: "expiresAt", op: "LESS_THAN", value },
      ], { allDescendants: true, limit: 50 })
    ),
  );
  const owned = expired.flat().filter((row) => row.path.startsWith("users/"));
  if (owned.length) {
    await db.runTransaction((tx) => {
      for (const row of owned) tx.write(deleteWrite(row.path, false));
      return Promise.resolve();
    });
  }
  return reclaimed;
}
