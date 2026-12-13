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
        : "MODEL_UNAVAILABLE",
      diagnostic === "TIMEOUT" ? 504 : 503,
    );
  }
}
// Never log or propagate the provider message, metadata, quota identifiers or user text.
export function classifyHttp(status: number, value: unknown): string {
  const error = (value as { error?: Doc } | null)?.error;
  const reasons = new Set<string>();
  if (Array.isArray(error?.details)) {
    for (const d of error.details) {
      if (typeof d?.reason === "string") reasons.add(d.reason);
    }
  }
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
      error?.status === "INVALID_ARGUMENT" && !reason)
  ) return "INVALID_PAYLOAD";
  if (status === 404 && reason === "MODEL_NOT_FOUND") {
    return "MODEL_UNSUPPORTED";
  }
  if (status === 429 && reason === "RATE_LIMIT_EXCEEDED") return "RATE";
  if (status === 429 && reason === "QUOTA_EXCEEDED") return "PROVIDER_QUOTA";
  if ([500, 503].includes(status) && !reason) return "SERVICE_DOWN";
  return "UNKNOWN";
}
