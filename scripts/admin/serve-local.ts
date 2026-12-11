import { handleAdminReviewApplication } from "../../supabase/functions/admin-review-application/handler.ts";
import { handleAdminRevokeOwner } from "../../supabase/functions/admin-revoke-owner/handler.ts";
import { handleAdminManageUser } from "../../supabase/functions/admin-manage-user/handler.ts";
import { handleAdminManageVenue } from "../../supabase/functions/admin-manage-venue/handler.ts";
import { handleAdminModerateReport } from "../../supabase/functions/admin-moderate-report/handler.ts";
import { handleAdminManageVoucher } from "../../supabase/functions/admin-manage-voucher/handler.ts";
import { handleAdminBroadcastNotification } from "../../supabase/functions/admin-broadcast-notification/handler.ts";
import { handleOwnerDocs } from "../../supabase/functions/owner-docs/handler.ts";
import { handleOwnerApplications } from "../../supabase/functions/owner-applications/handler.ts";
import { handleCheckinBooking } from "../../supabase/functions/checkin-booking/handler.ts";
import { handleAiSearch } from "../../supabase/functions/ai-search-parse/handler.ts";
import { handleOwnerStatisticsSource } from "../../supabase/functions/owner-statistics-source/handler.ts";
import * as firestore from "../../supabase/functions/_shared/firestore.ts";

const storage = Deno.env.get("SUPABASE_URL") ?? "";
const expected = {
  FIREBASE_PROJECT_ID: "demo-admin-repair",
  FIRESTORE_EMULATOR_HOST: "127.0.0.1:18080",
  FIREBASE_AUTH_EMULATOR_HOST: "127.0.0.1:19099",
  PUBLIC_STORAGE_URL: "http://127.0.0.1:54321",
};
for (const [name, value] of Object.entries(expected)) {
  if (Deno.env.get(name) !== value) throw new Error(`Local admin environment required: ${name}`);
}
if (!/^http:\/\/127\.0\.0\.1:\d+$/.test(storage)) throw new Error("Local Supabase Storage required");

const handlers = new Map<string, (request: Request) => Promise<Response>>([
  ["/functions/v1/admin-review-application", handleAdminReviewApplication],
  ["/functions/v1/admin-revoke-owner", handleAdminRevokeOwner],
  ["/functions/v1/admin-manage-user", handleAdminManageUser],
  ["/functions/v1/admin-manage-venue", handleAdminManageVenue],
  ["/functions/v1/admin-moderate-report", handleAdminModerateReport],
  ["/functions/v1/admin-manage-voucher", handleAdminManageVoucher],
  ["/functions/v1/admin-broadcast-notification", handleAdminBroadcastNotification],
  ["/functions/v1/owner-docs", handleOwnerDocs],
  ["/functions/v1/owner-applications", handleOwnerApplications],
  ["/functions/v1/checkin-booking", handleCheckinBooking],
  ["/functions/v1/ai-search-parse", handleAiSearch],
  ["/functions/v1/owner-statistics-source", handleOwnerStatisticsSource],
]);
const loseRecoveryResponse = Deno.env.get("ADMIN_LOCAL_LOST_RESPONSE") === "1";
const interruptedCommands = new Set<string>();
const failedClaimDemoApplication = "00000000-0000-4000-8000-000000000122";
const bridgePort = Number(Deno.env.get("ADMIN_LOCAL_BRIDGE_PORT") ?? "55431");
if (!Number.isInteger(bridgePort) || bridgePort < 1024 || bridgePort > 65535) {
  throw new Error("Invalid local admin bridge port");
}
const expiringDemoDocument = "ui-addition/00000000-0000-4000-8000-000000000121/license.jpg";

Deno.serve({ hostname: "127.0.0.1", port: bridgePort }, async (request) => {
  const url = new URL(request.url);
  const handler = handlers.get(url.pathname);
  if (handler) {
    const documentRoute = url.pathname.endsWith("/owner-docs");
    const reviewRoute = url.pathname.endsWith("/admin-review-application");
    const recoveryRoute = loseRecoveryResponse &&
      (url.pathname.endsWith("/admin-broadcast-notification") || url.pathname.endsWith("/admin-revoke-owner"))
    const operation = request.method === "POST" && (documentRoute || recoveryRoute || reviewRoute)
      ? await request.clone().json().catch(() => null) : null;
    const response = reviewRoute && operation?.applicationId === failedClaimDemoApplication &&
        operation?.decision === "APPROVE"
      ? await handleAdminReviewApplication(request, {
        firestore,
        mergeClaims: () => Promise.reject(new Error("Injected demo Auth claim failure")),
      })
      : await handler(request);
    if (documentRoute && response.ok && operation?.action === "SIGN_DOWNLOAD" && operation.path === expiringDemoDocument) {
      const key = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";
      const signed = await fetch(`${storage}/storage/v1/object/sign/owner-docs/${expiringDemoDocument}`, {
        method: "POST", headers: { Authorization: `Bearer ${key}`, apikey: key, "Content-Type": "application/json" },
        body: JSON.stringify({ expiresIn: 3 }),
      });
      if (!signed.ok) return signed;
      const result = await signed.json();
      await response.body?.cancel();
      return Response.json({ signedUrl: `${expected.PUBLIC_STORAGE_URL}/storage/v1${result.signedURL}`, expiresInSeconds: 3 });
    }
    const recoveryMarker = operation?.title ?? operation?.reason;
    if (typeof recoveryMarker === "string" && recoveryMarker.startsWith("R120 recovery ") && response.ok) {
      console.log("Demo recovery", url.pathname, operation.requestId);
      if (!interruptedCommands.has(recoveryMarker)) {
        interruptedCommands.add(recoveryMarker);
        await new Promise((resolve) => setTimeout(resolve, 4000));
        await response.body?.cancel();
        return Response.json({ error: { code: "DEMO_LOST_RESPONSE", message: "Mất phản hồi kiểm thử" } }, { status: 503 });
      }
    }
    console.log(request.method, url.pathname, response.status);
    // Recovery tests interrupt the forwarding route. End each request's TCP
    // connection so a pooled socket cannot reach Edge after ADB removes it.
    const headers = new Headers(response.headers);
    headers.set("Connection", "close");
    return new Response(response.body, { status: response.status, headers });
  }
  if (url.pathname.startsWith("/storage/v1/")) {
    return await fetch(new Request(new URL(url.pathname + url.search, storage), request));
  }
  return new Response(null, { status: 404 });
});
