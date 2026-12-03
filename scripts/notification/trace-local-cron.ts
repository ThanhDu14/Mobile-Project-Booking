import { assert, assertEquals } from "jsr:@std/assert@1.0.19";
import * as fs from "../../supabase/functions/_shared/firestore.ts";
import { seedDirectChat } from "../../supabase/functions/_shared/chats_fixtures.ts";
import { bookingEventIdentity } from "../../supabase/functions/_shared/booking-notification.ts";
import { notificationInboxId, sha256 } from "../../supabase/functions/_shared/notification-enqueue.ts";
import { AUTH_HOST, signInEmail, signUpEmail } from "../../supabase/functions/_shared/testing.ts";

type Trace = { type: string; sourceId: string; recipient: string; notificationId: string; jobId: string; tokenHash: string };
const [phase, statePath] = Deno.args;
const secret = Deno.env.get("NOTIFICATION_LOCAL_CRON_SECRET");
if (!fs.projectId().startsWith("demo-") || !secret || !statePath || !["seed", "verify"].includes(phase) ||
  !["FIRESTORE_EMULATOR_HOST", "FIREBASE_AUTH_EMULATOR_HOST"].every(key => /^127\.0\.0\.1:\d+$/.test(Deno.env.get(key) ?? ""))) {
  throw new Error("Use a demo project with localhost Auth/Firestore, a local harness secret, and seed|verify <state-file>.");
}

async function post(path: string, idToken: string, data: object, status: number) {
  const response = await fetch(`http://127.0.0.1:18765/functions/v1/${path}`, {
    method: "POST",
    headers: { "Content-Type": "application/json", Authorization: `Bearer ${idToken}`, "x-cron-secret": secret! },
    body: JSON.stringify(data),
  });
  if (response.status !== status) {
    const code = (await response.json().catch(() => ({}))).error?.code;
    assertEquals(response.status, status, `${path} (${typeof code === "string" && /^[A-Z_]+$/.test(code) ? code : "unknown"})`);
  }
  await response.body?.cancel();
}

async function trace(family: string, identity: string, type: string, sourceId: string, recipient: string, token: string, inboxId?: string): Promise<Trace> {
  const notificationId = inboxId ?? await notificationInboxId(family, identity, recipient, type);
  const jobId = await sha256(JSON.stringify([family, identity, recipient, type]));
  return { type, sourceId, recipient, notificationId, jobId, tokenHash: await sha256(token) };
}

async function log(value: Trace, stage: string) {
  const mask = async (id: string) => (await sha256(id)).slice(0, 12);
  console.log(JSON.stringify({ type: value.type, source: await mask(value.sourceId), recipient: await mask(value.recipient),
    inbox: await mask(value.notificationId), job: await mask(value.jobId), stage }));
}

const inboxPath = (entry: Trace) => `users/${entry.recipient}/notifications/${entry.notificationId}`;
const jobPath = (entry: Trace) => `notificationDeliveries/${entry.jobId}`;

async function createAccount(email: string, appRole: "PLAYER" | "OWNER") {
  const password = "local-cron-fixture";
  const { uid } = await signUpEmail(email, password);
  const update = await fetch(`http://${AUTH_HOST()}/identitytoolkit.googleapis.com/v1/projects/${fs.projectId()}/accounts:update`, {
    method: "POST",
    headers: { Authorization: "Bearer owner", "Content-Type": "application/json" },
    body: JSON.stringify({ localId: uid, customAttributes: JSON.stringify({ appRole }) }),
  });
  assertEquals(update.status, 200, "set demo role");
  await update.body?.cancel();
  const signIn = await signInEmail(email, password);
  assertEquals(signIn.status, 200);
  const { idToken } = await signIn.json() as { idToken: string };
  return { uid, idToken };
}

if (phase === "seed") {
  const run = crypto.randomUUID();
  const [a, b] = await Promise.all([createAccount(`f100-a-${run}@example.test`, "PLAYER"), createAccount(`f100-b-${run}@example.test`, "OWNER")]);
  const venue = crypto.randomUUID(), court = crypto.randomUUID(), booking = crypto.randomUUID(), reminder = crypto.randomUUID();
  const chat = await seedDirectChat(a.uid, b.uid, venue);
  const futureDate = new Date(Date.now() + 3 * 86_400_000).toISOString().slice(0, 10).replaceAll("-", "");
  const slot = `${court}_${futureDate}_1800`;
  const holdExpiresAt = new Date(Date.now() + 120_000);
  const startsAt = new Date(Date.now() + 100 * 60_000);
  const tokenA = `fake-a-${run}`, tokenB = `fake-b-${run}`;
  await fs.commit([
    fs.updateWrite(`users/${a.uid}`, { role: "PLAYER", fcmTokens: [tokenA] }),
    fs.updateWrite(`users/${b.uid}`, { role: "OWNER", ownerStatus: "APPROVED", fcmTokens: [tokenB], notificationPrefs: { BOOKING_NEW: false } }),
    fs.createWrite(`venues/${venue}`, { ownerId: b.uid, name: "Demo venue", status: "ACTIVE" }),
    fs.createWrite(`venues/${venue}/courts/${court}`, { name: "Demo court" }),
    fs.createWrite(`venues/${venue}/priceRules/default`, { daysOfWeek: [], startTime: "0600", endTime: "2200", pricePerHour: 120_000 }),
    fs.createWrite(`bookings/${booking}`, { venueId: venue, userId: a.uid, status: "HOLD", items: [{ slotId: slot }] }),
    fs.createWrite(`slots/${slot}`, { venueId: venue, courtId: court, status: "HELD", holdBy: a.uid, bookingId: booking, holdExpiresAt }),
    fs.createWrite(`bookings/${reminder}`, { venueId: venue, userId: a.uid, status: "CONFIRMED", startAt: startsAt, items: [{ startAt: startsAt }] }),
  ]);

  const messageId = crypto.randomUUID();
  const message = { chatId: chat, messageId, text: "Local trace" };
  await post("chat-send", a.idToken, message, 201);
  await post("chat-send", a.idToken, message, 200);
  assertEquals((await fs.get(`chats/${chat}/messages/${messageId}`))?.senderId, a.uid);
  const checkout = { requestId: booking, venueId: venue, slotIds: [slot], expectedTotal: 60_000 };
  await post("booking-payment-confirm", a.idToken, checkout, 200);
  await post("booking-payment-confirm", a.idToken, checkout, 200);
  assertEquals((await fs.get(`bookings/${booking}`))?.status, "PENDING");

  const records = [
    await trace("chat", JSON.stringify([chat, messageId, b.uid, "CHAT_MESSAGE"]), "CHAT_MESSAGE", messageId, b.uid, tokenB),
    await trace("booking", bookingEventIdentity(booking, "BOOKING_NEW"), "BOOKING_NEW", booking, b.uid, tokenB, `booking_new_${booking}`),
    await trace("booking-reminder", bookingEventIdentity(reminder, "BOOKING_REMINDER"), "BOOKING_REMINDER", reminder, a.uid, tokenA),
  ];
  assertEquals(await fs.query("notifications", [], { parent: `users/${a.uid}` }), []);
  assertEquals((await fs.query("notifications", [], { parent: `users/${b.uid}` })).length, 2);
  for (const entry of records.slice(0, 2)) {
    assertEquals((await fs.get(inboxPath(entry)))?.type, entry.type);
    const job = await fs.get(jobPath(entry));
    assertEquals([job?.recipientUid, job?.notificationId, job?.state, job?.attemptCount], [entry.recipient, entry.notificationId, "PENDING", 0]);
    await log(entry, "source→recipient→inbox→PENDING; replay deduped");
  }
  assertEquals(await fs.get(jobPath(records[2])), null);
  await Deno.writeTextFile(statePath, JSON.stringify(records));
} else {
  const records = JSON.parse(await Deno.readTextFile(statePath)) as Trace[];
  const logged = new Set<string>();
  const deadline = Date.now() + 150_000;
  while (Date.now() < deadline && logged.size < records.length) {
    for (const entry of records.filter(record => !logged.has(record.jobId))) {
      const job = await fs.get(jobPath(entry));
      if (job?.state !== "SENT") continue;
      const inbox = await fs.get(inboxPath(entry));
      const receipt = await fs.get(`${jobPath(entry)}/tokens/${entry.tokenHash}`);
      assertEquals([inbox?.type, inbox?.isRead, receipt?.state, receipt?.attemptCount], [entry.type, false, "SENT", 1]);
      assert(receipt?.acceptedAt instanceof Date);
      await log(entry, "pg_cron→pg_net→worker→SENT (fake FCM accepted)");
      logged.add(entry.jobId);
    }
    if (logged.size < records.length) await new Promise(resolve => setTimeout(resolve, 1_000));
  }
  assertEquals(logged.size, records.length, "all fixture jobs should reach fake FCM via the local cron");
}
