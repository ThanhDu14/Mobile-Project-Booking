import { type Config, type Doc } from "./assistant-models.ts";
export function stable(value: unknown): string {
  if (Array.isArray(value)) return `[${value.map(stable).join(",")}]`;
  if (value && typeof value === "object") {
    return `{${
      Object.entries(value as Doc).filter(([, v]) => v !== undefined).sort((
        [a],
        [b],
      ) => a.localeCompare(b)).map(([k, v]) =>
        `${JSON.stringify(k)}:${stable(v)}`
      ).join(",")
    }}`;
  }
  return JSON.stringify(value) ?? "null";
}
export async function digest(value: unknown, secret?: string): Promise<string> {
  const bytes = new TextEncoder().encode(stable(value));
  const hash = secret
    ? await crypto.subtle.sign(
      "HMAC",
      await crypto.subtle.importKey(
        "raw",
        new TextEncoder().encode(secret),
        { name: "HMAC", hash: "SHA-256" },
        false,
        ["sign"],
      ),
      bytes,
    )
    : await crypto.subtle.digest("SHA-256", bytes);
  return [...new Uint8Array(hash)].map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}
const limits = {
  input: 4096,
  output: 384,
  userTurns: 20,
  userTokens: 20000,
  globalTurns: 200,
  globalTokens: 200000,
};
const envNames = {
  input: "AI_CHAT_INPUT_MAX",
  output: "AI_CHAT_OUTPUT_MAX",
  userTurns: "AI_CHAT_USER_DAILY_TURNS",
  userTokens: "AI_CHAT_USER_DAILY_TOKENS",
  globalTurns: "AI_CHAT_GLOBAL_DAILY_TURNS",
  globalTokens: "AI_CHAT_GLOBAL_DAILY_TOKENS",
};
export async function effectiveConfig(
  env: Record<string, string | undefined>,
  doc: Doc | null,
): Promise<Config> {
  let valid = true;
  const caps = doc?.caps && typeof doc.caps === "object" ? doc.caps as Doc : {};
  const values = {} as Record<keyof typeof limits, number>;
  for (const key of Object.keys(limits) as (keyof typeof limits)[]) {
    const a = Number(env[envNames[key]] ?? limits[key]);
    const b = Number(caps[key]);
    if (
      !Number.isSafeInteger(a) || a <= 0 || typeof caps[key] !== "number" ||
      !Number.isSafeInteger(b) || b <= 0
    ) valid = false;
    values[key] = valid ? Math.min(a, b, limits[key]) : limits[key];
  }
  const model = env.AI_CHAT_MODEL ?? "";
  const capability = doc?.capability as Doc | undefined;
  const enabled = valid && env.AI_CHAT_ENABLED === "true" &&
    doc?.enabled === true &&
    /^[a-zA-Z0-9._/-]{1,100}$/.test(model) && doc.approvedModelId === model &&
    capability?.verified === true && capability.countTokens === true &&
    capability.structured === true &&
    capability.combinedOutputCap === true &&
    typeof capability.modelVersion === "string" &&
    capability.modelVersion.length > 0;
  return {
    enabled,
    modelVersion: String(capability?.modelVersion ?? ""),
    model,
    ...values,
    version: await digest({
      enabled,
      model,
      values,
      configVersion: doc?.configVersion ?? null,
      capability: capability ?? null,
    }),
  };
}
export function assistantEnvironment(): Record<string, string | undefined> {
  return Object.fromEntries(
    ["AI_CHAT_ENABLED", "AI_CHAT_MODEL", ...Object.values(envNames)].map((
      k,
    ) => [k, Deno.env.get(k)]),
  );
}
/** Domain filters and the public model schema require an ISO date. */
export function vietnamDateIso(now: Date): string {
  return new Date(now.getTime() + 7 * 3600000).toISOString().slice(0, 10);
}

/** Compact keys are only for the quota ledger and cache partitions. */
export function vietnamDay(now: Date): string {
  return vietnamDateIso(now).replaceAll("-", "");
}

/** Resolve once per request. A configured but empty override fails closed.
 * Legacy installations without an override keep the original shared key.
 * No retries or switching credentials on provider errors.
 */
export function assistantGeminiKey(
  read: (name: string) => string | undefined = (name) => Deno.env.get(name),
): string {
  return (read("AI_CHAT_GEMINI_API_KEY") ?? read("GEMINI_API_KEY") ?? "")
    .trim();
}
