import { handleAdminReviewApplication } from "../../supabase/functions/admin-review-application/handler.ts";
import { handleAdminRevokeOwner } from "../../supabase/functions/admin-revoke-owner/handler.ts";
import { handleAdminManageUser } from "../../supabase/functions/admin-manage-user/handler.ts";
import { handleAdminManageVenue } from "../../supabase/functions/admin-manage-venue/handler.ts";
import { handleAdminModerateReport } from "../../supabase/functions/admin-moderate-report/handler.ts";
import { handleAdminManageVoucher } from "../../supabase/functions/admin-manage-voucher/handler.ts";
import { handleAdminBroadcastNotification } from "../../supabase/functions/admin-broadcast-notification/handler.ts";
import { handleOwnerDocs } from "../../supabase/functions/owner-docs/handler.ts";
import { handleOwnerApplications } from "../../supabase/functions/owner-applications/handler.ts";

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
]);

Deno.serve({ hostname: "127.0.0.1", port: 55431 }, async (request) => {
  const url = new URL(request.url);
  const handler = handlers.get(url.pathname);
  if (handler) {
    const response = await handler(request);
    console.log(request.method, url.pathname, response.status);
    return response;
  }
  if (url.pathname.startsWith("/storage/v1/")) {
    return await fetch(new Request(new URL(url.pathname + url.search, storage), request));
  }
  return new Response(null, { status: 404 });
});
