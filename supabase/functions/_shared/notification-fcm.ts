import {
  getAccessToken,
  projectId,
  SCOPE_CLOUD_PLATFORM,
} from "./firestore.ts";
import type { Sender } from "./notification-worker.ts";

const messagingScope = "https://www.googleapis.com/auth/firebase.messaging";
const sendPermission = "cloudmessaging.messages.create";

/** Checks the configured identity and IAM permission without making an FCM send request. */
export async function checkFcmConfiguration(
  request: typeof fetch = fetch,
  accessToken: typeof getAccessToken = getAccessToken,
  project: () => string = projectId,
) {
  const firebaseProject = project();
  const [iamToken] = await Promise.all([
    accessToken([SCOPE_CLOUD_PLATFORM]),
    accessToken([messagingScope]),
  ]);
  const response = await request(
    `https://cloudresourcemanager.googleapis.com/v3/projects/${
      encodeURIComponent(firebaseProject)
    }:testIamPermissions`,
    {
      method: "POST",
      signal: AbortSignal.timeout(10_000),
      headers: {
        Authorization: `Bearer ${iamToken}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({ permissions: [sendPermission] }),
    },
  );
  if (!response.ok) {
    await response.body?.cancel();
    return {
      firebaseProject,
      messagingTokenAvailable: true,
      iamHttpStatus: response.status,
      canSend: null,
    };
  }
  const data = await response.json() as { permissions?: string[] };
  return {
    firebaseProject,
    messagingTokenAvailable: true,
    iamHttpStatus: response.status,
    canSend: data.permissions?.includes(sendPermission) === true,
  };
}

/** No provider response/token is logged or persisted. Only UNREGISTERED invalidates a token. */
export function httpV1Sender(
  request: typeof fetch = fetch,
  accessToken: () => Promise<string> = () => getAccessToken([messagingScope]),
  project: () => string = projectId,
): Sender {
  return async (token, data) => {
    let bearer: string;
    try {
      bearer = await accessToken();
    } catch {
      return { kind: "retry", errorCode: "FCM_AUTH_TOKEN_UNAVAILABLE" };
    }
    const response = await request(
      `https://fcm.googleapis.com/v1/projects/${project()}/messages:send`,
      {
        method: "POST",
        signal: AbortSignal.timeout(15_000),
        headers: {
          Authorization: `Bearer ${bearer}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({
          message: { token, data, android: { priority: "high" } },
        }),
      },
    );
    if (response.ok) {
      await response.body?.cancel();
      return { kind: "accepted" };
    }
    const body = await response.json().catch(() => null);
    const details: Record<string, unknown>[] =
      Array.isArray(body?.error?.details) ? body.error.details : [];
    const fcmCode = details.find((d) =>
      d?.["@type"] === "type.googleapis.com/google.firebase.fcm.v1.FcmError"
    )?.errorCode;
    if (response.status === 404 && fcmCode === "UNREGISTERED") {
      return { kind: "unregistered" };
    }
    if (response.status === 429 || response.status >= 500) {
      const header = response.headers.get("Retry-After") ?? "";
      const retryAfterMs = /^\d+$/.test(header)
        ? Number(header) * 1000
        : Math.max(0, Date.parse(header) - Date.now()) || 0;
      return {
        kind: "retry",
        retryAfterMs,
        ...(response.status === 429 ? { errorCode: "FCM_QUOTA" as const } : {}),
      };
    }
    switch (response.status) {
      case 400:
        return { kind: "failed", errorCode: "FCM_INVALID_ARGUMENT" };
      case 401:
        return { kind: "failed", errorCode: "FCM_UNAUTHENTICATED" };
      case 403:
        if (fcmCode === "SENDER_ID_MISMATCH") {
          return { kind: "failed", errorCode: "FCM_SENDER_ID_MISMATCH" };
        }
        if (
          details.some((d) =>
            d?.["@type"] === "type.googleapis.com/google.rpc.ErrorInfo" &&
            d.reason === "SERVICE_DISABLED"
          )
        ) {
          return { kind: "failed", errorCode: "FCM_API_DISABLED" };
        }
        return { kind: "failed", errorCode: "FCM_PERMISSION_DENIED" };
      case 404:
        return { kind: "failed", errorCode: "FCM_NOT_FOUND" };
      default:
        return { kind: "failed" };
    }
  };
}
