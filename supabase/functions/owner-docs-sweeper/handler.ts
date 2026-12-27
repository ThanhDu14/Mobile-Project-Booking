import * as firestore from "../_shared/firestore.ts";
import {
  applicationOwnerDocPaths,
  listOwnerDocPages,
  OWNER_DOCS_RETENTION_MS,
  removeOwnerDocs,
} from "../_shared/owner-docs-storage.ts";

export async function handleOwnerDocsSweeper(
  request: Request,
  now = new Date(),
): Promise<Response> {
  if (request.method !== "POST") return new Response(null, { status: 405 });
  const secret = Deno.env.get("CRON_SECRET");
  if (!secret || request.headers.get("x-cron-secret") !== secret) {
    return new Response(null, { status: 401 });
  }

  const cutoff = now.getTime() - OWNER_DOCS_RETENTION_MS;
  let candidates = 0;
  let retained = 0;
  let deleted = 0;
  try {
    for await (const objects of listOwnerDocPages("", "created_at")) {
      const byApplication = new Map<string, string[]>();
      let reachedRecent = false;
      for (const object of objects) {
        const created = Date.parse(object.created_at);
        if (!Number.isFinite(created)) continue;
        if (created >= cutoff) {
          reachedRecent = true;
          break;
        }
        const parts = object.name.split("/");
        if (
          parts.length !== 3 ||
          parts.some((part) => !part || part === "." || part === "..")
        ) continue;
        const paths = byApplication.get(parts[1]) ?? [];
        paths.push(object.name);
        byApplication.set(parts[1], paths);
      }

      const groups = [...byApplication];
      for (let offset = 0; offset < groups.length; offset += 10) {
        const orphanGroups = await Promise.all(
          groups.slice(offset, offset + 10).map(async ([id, paths]) => {
            const [application, venue] = await Promise.all([
              firestore.get(`ownerApplications/${id}`),
              firestore.get(`venues/${id}`),
            ]);
            const referenced = new Set([
              ...applicationOwnerDocPaths(application),
              ...(Array.isArray(venue?.photoPaths) ? venue.photoPaths : []),
            ]);
            candidates += paths.length;
            const orphanPaths = paths.filter((path) => !referenced.has(path));
            retained += paths.length - orphanPaths.length;
            return orphanPaths;
          }),
        );
        deleted += await removeOwnerDocs(orphanGroups.flat());
      }
      if (reachedRecent) break;
    }
    return Response.json({ candidates, retained, deleted });
  } catch (error) {
    console.error(
      "Owner staging cleanup failed",
      error instanceof Error ? error.name : "unknown",
    );
    return Response.json({ error: "OWNER_DOCS_SWEEP_FAILED" }, { status: 503 });
  }
}
