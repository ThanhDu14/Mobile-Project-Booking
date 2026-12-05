import * as fs from "../_shared/firestore.ts";
import { readNotificationCutover } from "../_shared/notification-enqueue.ts";
import { checkFcmConfiguration, httpV1Sender } from "../_shared/notification-fcm.ts";
import { cleanupDeliveries, runDeliveryWorker, type DeliveryStore, type Sender } from "../_shared/notification-worker.ts";
import { processDropInChangeFanouts } from "../_shared/dropin-change-notification.ts";
import { processGroupFanouts } from "../_shared/group-notification.ts";
import { processPromotionFanouts, publishDueVouchers } from "../_shared/promotion-notification.ts";

export async function handleNotificationDelivery(req: Request, deps: {
  store?: DeliveryStore; send?: Sender; cronSecret?: string; now?: () => Date;
} = {}): Promise<Response> {
  if (req.method !== "POST") return new Response(null, { status: 405 });
  const secret = deps.cronSecret ?? Deno.env.get("CRON_SECRET");
  if (!secret || req.headers.get("x-cron-secret") !== secret) return new Response(null, { status: 401 });
  const emulator = Deno.env.get("FIRESTORE_EMULATOR_HOST");
  if (new URL(req.url).searchParams.get("check") === "fcm-config") {
    if (emulator) return Response.json({ error: "HOSTED_CONFIGURATION_ONLY" }, { status: 503 });
    try { return Response.json(await checkFcmConfiguration()); }
    catch { return Response.json({ error: "FCM_CONFIG_UNAVAILABLE" }, { status: 503 }); }
  }
  // Emulator invocations must explicitly inject a fake: never send real FCM from a local harness.
  if (emulator && !deps.send) return Response.json({ error: "FAKE_SENDER_REQUIRED" }, { status: 503 });
  // One fixed deployment boundary for a paused queue. New events keep the usual retry policy.
  const pushNotBefore = readNotificationCutover(req);
  if (pushNotBefore === null) return Response.json({ error: "INVALID_PUSH_CUTOVER" }, { status: 503 });
  let phase = "delivery";
  try {
    const store = deps.store ?? fs, clock = deps.now ?? (() => new Date());
    const result = await runDeliveryWorker(store, deps.send ?? httpV1Sender(), clock, pushNotBefore);
    phase = "retention";
    const cleaned = await cleanupDeliveries(store, clock());
    phase = "fanout";
    const fanouts = await Promise.allSettled([
      processDropInChangeFanouts(store, clock(), pushNotBefore), processGroupFanouts(store, clock(), pushNotBefore),
      publishDueVouchers(store, clock(), pushNotBefore)
        .then(async published => ({ published, pages: await processPromotionFanouts(store, clock(), pushNotBefore) })),
    ]);
    const [dropIn, group, promotion] = fanouts;
    if (dropIn.status === "rejected") { phase = "drop-in-fanout"; throw dropIn.reason; }
    if (group.status === "rejected") { phase = "group-fanout"; throw group.reason; }
    if (promotion.status === "rejected") { phase = "promotion-fanout"; throw promotion.reason; }
    return Response.json({
      ...result, cleaned, dropInPages: dropIn.value, groupPages: group.value,
      vouchersPublished: promotion.value.published, promotionPages: promotion.value.pages,
    });
  } catch (error) {
    console.warn(JSON.stringify({ event: "notification-delivery", phase, code: error instanceof fs.FirestoreError ? error.code : "UNKNOWN" }));
    return Response.json({ error: "DELIVERY_UNAVAILABLE" }, { status: 503 });
  }
}
