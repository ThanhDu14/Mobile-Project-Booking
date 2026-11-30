import * as fs from "../../supabase/functions/_shared/firestore.ts";
import { mergeClaims } from "../../supabase/functions/_shared/identity.ts";
import { createUser } from "../../supabase/functions/_shared/testing.ts";

if (fs.projectId() !== "demo-admin-repair" ||
    Deno.env.get("FIRESTORE_EMULATOR_HOST") !== "127.0.0.1:18080" ||
    Deno.env.get("FIREBASE_AUTH_EMULATOR_HOST") !== "127.0.0.1:19099") {
  throw new Error("Check-in device fixtures require the local demo emulators");
}

const uid = "ui-checkin-owner";
try {
  await createUser({ localId: uid, email: `${uid}@example.test`, password: "Test123456", emailVerified: true });
} catch (error) {
  if (!/EMAIL_EXISTS|LOCAL_ID_EXISTS|DUPLICATE_LOCAL_ID/.test(String(error))) throw error;
}
await mergeClaims(uid, { appRole: "OWNER", role: "authenticated" });

const now = Date.now();
const booking = {
  venueId: "ui-checkin-a", userId: "ui-checkin-player", status: "CONFIRMED",
  startAt: new Date(now - 60_000), endAt: new Date(now + 90 * 60_000),
  total: 100_000, paymentMethod: "AT_VENUE", paymentStatus: "UNPAID", courtNames: ["Sân kiểm thử A"],
};
const docs: Record<string, Record<string, unknown>> = {
  [`users/${uid}`]: { role: "OWNER", ownerStatus: "APPROVED", accountStatus: "ACTIVE", displayName: "Chủ sân kiểm thử" },
  "venues/ui-checkin-a": { name: "CHECKIN Venue A", ownerId: uid, status: "ACTIVE" },
  "venues/ui-checkin-b": { name: "CHECKIN Venue B", ownerId: uid, status: "ACTIVE" },
  "bookings/ui-checkin-legacy-2812": { ...booking, qrToken: "ui-checkin-demo-token" },
  "bookings/ui-checkin-other-2812": { ...booking, venueId: "ui-checkin-b", status: "CANCELLED" },
};
for (let index = 0; index < 128; index++) {
  docs[`bookings/ui-checkin-page-${index}-9000`] = { venueId: "ui-checkin-a", status: "CANCELLED" };
}
await fs.commit(Object.entries(docs).map(([path, data]) => ({
  update: { name: fs.documentName(path), fields: fs.encodeFields(data) },
})));
console.log("Check-in fixtures ready in demo-admin-repair");
