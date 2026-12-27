import { HttpError } from "./auth.ts";

export const OWNER_DOCS_RETENTION_MS = 30 * 24 * 60 * 60_000;
// Firestore transactions can run for up to 270 seconds. Leave time for a
// verified new reference to commit before a sweeper can see the file as expired.
export const OWNER_DOCS_SUBMIT_MARGIN_MS = 5 * 60_000;

export function applicationOwnerDocPaths(
  application: Record<string, unknown> | null,
): string[] {
  const draft = application?.venueDraft as Record<string, unknown> | undefined;
  return [
    ...(Array.isArray(application?.documentPaths)
      ? application.documentPaths
      : []),
    ...(Array.isArray(draft?.photoPaths) ? draft.photoPaths : []),
  ].filter((path): path is string => typeof path === "string");
}

export async function ownerStorageRequest<T>(
  path: string,
  init: RequestInit,
): Promise<T | undefined> {
  const base = Deno.env.get("SUPABASE_URL");
  const key = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!base || !key) throw new Error("Thiếu cấu hình Supabase Storage server");
  const response = await fetch(`${base}/storage/v1${path}`, {
    ...init,
    signal: AbortSignal.timeout(15_000),
    headers: {
      Authorization: `Bearer ${key}`,
      apikey: key,
      "Content-Type": "application/json",
      ...init.headers,
    },
  });
  if (!response.ok) {
    await response.body?.cancel();
    if (response.status === 404) {
      throw new HttpError(404, "FILE_NOT_FOUND", "Không tìm thấy tệp");
    }
    throw new HttpError(
      response.status >= 500 ? 503 : response.status,
      "STORAGE_ERROR",
      "Không thể xử lý tệp, vui lòng thử lại",
    );
  }
  return response.status === 204 ? undefined : await response.json() as T;
}

type StagedObject = { name: string; created_at: string };
type StagedPage = {
  objects: StagedObject[];
  hasNext: boolean;
  nextCursor?: string;
};

export async function* listOwnerDocPages(
  prefix: string,
  column: "name" | "created_at",
): AsyncGenerator<StagedObject[]> {
  let cursor: string | undefined;
  do {
    const page = await ownerStorageRequest<StagedPage>(
      "/object/list-v2/owner-docs",
      {
        method: "POST",
        body: JSON.stringify({
          prefix,
          cursor,
          limit: 100,
          with_delimiter: false,
          sortBy: { column, order: "asc" },
        }),
      },
    );
    if (!page) throw new Error("Storage returned no object list");
    if (page.hasNext && (!page.nextCursor || page.nextCursor === cursor)) {
      throw new Error("Invalid Storage cursor");
    }
    yield page.objects;
    cursor = page.hasNext ? page.nextCursor : undefined;
  } while (cursor);
}

export async function removeOwnerDocs(paths: string[]): Promise<number> {
  if (!paths.length) return 0;
  const removed = await ownerStorageRequest<unknown[]>("/object/owner-docs", {
    method: "DELETE",
    body: JSON.stringify({ prefixes: paths }),
  });
  return removed?.length ?? 0;
}
