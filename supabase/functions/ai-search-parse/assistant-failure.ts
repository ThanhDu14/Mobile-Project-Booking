import { AssistantError, type Doc } from "../_shared/assistant-models.ts";

type Stage = "COUNT" | "GENERATE";
export class ProviderFailure extends AssistantError {
  constructor(
    readonly stage: Stage,
    readonly diagnostic: string,
    readonly httpStatus?: number,
    readonly retryAfterSeconds?: number,
  ) {
    super(
      httpStatus
        ? "MODEL_HTTP_" + httpStatus
        : diagnostic === "TIMEOUT"
        ? "MODEL_TIMEOUT"
        : diagnostic === "INVALID_RESULT"
        ? "INVALID_MODEL_RESULT"
        : diagnostic === "CAPABILITY_CHANGED"
        ? "MODEL_CAPABILITY_CHANGED"
        : "MODEL_UNAVAILABLE",
      diagnostic === "TIMEOUT"
        ? 504
        : diagnostic === "INVALID_RESULT"
        ? 502
        : 503,
    );
  }
}
// Never log or propagate the provider message, metadata, quota identifiers or user text.
export function classifyHttp(status: number, value: unknown): string {
  const error = (value as { error?: Doc } | null)?.error;
  if (error?.code != null && error.code !== status) return "UNKNOWN";
  const reasons = new Set<string>();
  if (Array.isArray(error?.details)) {
    for (const d of error.details) {
      if (typeof d?.reason === "string" && d.reason) reasons.add(d.reason);
    }
  }
  const statuses: Record<number, string[]> = {
    400: ["INVALID_ARGUMENT", "FAILED_PRECONDITION"],
    401: ["UNAUTHENTICATED"],
    403: ["PERMISSION_DENIED"],
    404: ["NOT_FOUND"],
    429: ["RESOURCE_EXHAUSTED"],
    500: ["INTERNAL"],
    503: ["UNAVAILABLE"],
  };
  if (
    error?.status != null && !statuses[status]?.includes(String(error.status))
  ) return "UNKNOWN";
  if (reasons.size > 1) return "UNKNOWN";
  const [reason] = reasons;
  if ([400, 401, 403].includes(status) && reason === "API_KEY_INVALID") {
    return "PROVIDER_AUTH";
  }
  if (status === 403 && reason === "API_KEY_SERVICE_BLOCKED") {
    return "PROVIDER_PERMISSION";
  }
  if (
    status === 400 &&
    (reason === "INVALID_ARGUMENT" ||
      error?.status === "INVALID_ARGUMENT" && !reason) &&
    Array.isArray(error?.details) &&
    error.details.some((d) =>
      Array.isArray(d?.fieldViolations) &&
      d.fieldViolations.some((v: Doc) =>
        typeof v?.field === "string" && v.field.length > 0
      )
    )
  ) return "INVALID_PAYLOAD";
  if (status === 404 && reason === "MODEL_NOT_FOUND") {
    return "MODEL_UNSUPPORTED";
  }
  if (
    status === 429 && error?.status === "RESOURCE_EXHAUSTED" &&
    (!reason || reason === "QUOTA_EXCEEDED") && Array.isArray(error.details)
  ) {
    const failures = error.details.filter((d) =>
      d?.["@type"] === "type.googleapis.com/google.rpc.QuotaFailure"
    );
    if (
      failures.length &&
      failures.every((d) =>
        Array.isArray(d.violations) && d.violations.length &&
        d.violations.every((v: Doc) =>
          typeof v?.quotaId === "string" &&
          /^Generate(?:Content)?RequestsPerDayPerProjectPerModel(?:-(?:Free|Paid)Tier)?$/
            .test(v.quotaId)
        )
      )
    ) return "DAILY_QUOTA";
  }
  if (status === 429 && reason === "RATE_LIMIT_EXCEEDED") return "RATE";
  if (status === 429 && reason === "QUOTA_EXCEEDED") return "PROVIDER_QUOTA";
  if (
    [500, 503].includes(status) &&
    statuses[status].includes(reason ?? String(error?.status))
  ) return "SERVICE_DOWN";
  return "UNKNOWN";
}
