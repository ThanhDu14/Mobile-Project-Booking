import type { AssistantDb } from "../_shared/assistant-budget.ts";
import * as fs from "../_shared/firestore.ts";
import { AssistantError } from "../_shared/assistant-models.ts";

export type Slot = "primary" | "backup";
export type Keys = readonly [string, string];
const path = "assistantRuntime/providerQuota";
const day = new Intl.DateTimeFormat("en-CA", {
  timeZone: "America/Los_Angeles",
  year: "numeric",
  month: "2-digit",
  day: "2-digit",
});

// Pin one slot before reservation. Never replay a possibly billed generation.
export async function chooseSlot(
  db: AssistantDb,
  keys: Keys,
  now: Date,
): Promise<Slot> {
  const current = await db.get(path);
  const date = day.format(now);
  if (current?.primary !== date) return "primary";
  if (keys[0] && keys[1] && keys[1] !== keys[0] && current.backup !== date) {
    return "backup";
  }
  throw new AssistantError("SERVICE_BUDGET_LIMIT", 503);
}

export async function markExhausted(db: AssistantDb, slot: Slot, now: Date) {
  await db.runTransaction(async (tx) => {
    const old = await tx.get(path);
    const fields = { ...old, [slot]: day.format(now) };
    tx.write(old ? fs.updateWrite(path, fields) : fs.createWrite(path, fields));
  });
}
