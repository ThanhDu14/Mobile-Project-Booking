import { assertEquals } from "jsr:@std/assert@1.0.19";
import * as fs from "../_shared/firestore.ts";
import { bearer, createUser, emulatorToken, signInEmail } from "../_shared/testing.ts";
import { handleAdminModerateReport } from "./handler.ts";

Deno.test("moderation writes only the supported target and synchronizes real Auth on replay", async () => {
  for (const key of ["FIRESTORE_EMULATOR_HOST", "FIREBASE_AUTH_EMULATOR_HOST"]) {
    if (!/^127\.0\.0\.1:\d+$/.test(Deno.env.get(key) ?? "")) throw new Error("Demo emulator required");
  }
  if (!fs.projectId().startsWith("demo-")) throw new Error("Demo project required");
  const id = crypto.randomUUID();
  const admin = `admin-${id}`;
  const stale = `stale-${id}`;
  const uid = `target-${id}`;
  const email = `${uid}@example.test`;
  await createUser({ localId: uid, email, password: "abc12345", emailVerified: true });
  const originalUser = { role: "PLAYER", accountStatus: "ACTIVE" };
  await fs.commit([
    fs.createWrite(`users/${admin}`, { role: "ADMIN", accountStatus: "ACTIVE" }),
    fs.createWrite(`users/${stale}`, originalUser),
    fs.createWrite(`users/${uid}`, originalUser),
    fs.createWrite(`groups/${id}`, { status: "ACTIVE" }),
  ]);
  const command = (reportId: string, action: string, actor = admin) => bearer(
    emulatorToken({ sub: actor, appRole: "ADMIN" }),
    { body: JSON.stringify({ reportId, action }) },
  );
  const seedReport = async (type: string, targetPath: string, suffix = type) => {
    const reportId = `${id}-${suffix}`;
    await fs.commit([fs.createWrite(`reports/${reportId}`, { targetType: type, targetPath, status: "OPEN", action: "NONE" })]);
    return reportId;
  };
  const expect = async (response: Response, status: number) => {
    const body = await response.json();
    assertEquals(response.status, status, JSON.stringify(body));
    return body;
  };
  async function closed(reportId: string, action: string) {
    const report = await fs.get(`reports/${reportId}`);
    assertEquals(report?.status, action === "NONE" ? "DISMISSED" : "RESOLVED");
    assertEquals(report?.action, action);
    assertEquals(report?.handledBy, admin);
    assertEquals(report?.handledAt instanceof Date, true);
  }

  for (const [type, target, action, status] of [
    ["POST", `groups/${id}/posts/p`, "HIDE_CONTENT", "HIDDEN"],
    ["MESSAGE", `chats/${id}/messages/m`, "HIDE_CONTENT", "HIDDEN"],
    ["REVIEW", `reviews/${id}`, "HIDE_CONTENT", "HIDDEN"],
    ["VENUE", `venues/${id}`, "LOCK_VENUE", "LOCKED"],
  ]) {
    const original = { status: "VISIBLE", text: "Private text", content: "Private content" };
    await fs.commit([fs.createWrite(target, original)]);
    const reportId = await seedReport(type, target);
    await expect(await handleAdminModerateReport(command(reportId, action, stale)), 403);
    await expect(await handleAdminModerateReport(command(reportId, "LOCK_USER")), 400);
    assertEquals(await fs.get(target), original);
    assertEquals((await fs.get(`reports/${reportId}`))?.status, "OPEN");
    await expect(await handleAdminModerateReport(command(reportId, action)), 200);
    await closed(reportId, action);
    const outcome = await fs.get(target);
    assertEquals(outcome?.status, status);
    if (type === "MESSAGE") assertEquals(outcome?.text, "");
    if (type === "POST") assertEquals(outcome?.hiddenBy, "SYSTEM");
    await expect(await handleAdminModerateReport(command(reportId, "NONE")), 409);
    assertEquals(await fs.get(target), outcome);
    const noAction = await seedReport(type, target, `${type}-dismiss`);
    await expect(await handleAdminModerateReport(command(noAction, "NONE")), 200);
    await closed(noAction, "NONE");
    assertEquals(await fs.get(target), outcome);
  }

  const post = `groups/${id}/posts/another`;
  await fs.commit([fs.createWrite(post, { status: "VISIBLE" })]);
  const parentReport = await seedReport("POST", post, "post-parent");
  await expect(await handleAdminModerateReport(command(parentReport, "LOCK_GROUP")), 200);
  await closed(parentReport, "LOCK_GROUP");
  assertEquals((await fs.get(post))?.status, "VISIBLE");
  assertEquals((await fs.get(`groups/${id}`))?.status, "LOCKED");
  const directGroup = `groups/${id}-direct`;
  await fs.commit([fs.createWrite(directGroup, { status: "ACTIVE" })]);
  const directLock = await seedReport("GROUP", directGroup, "group-direct");
  await expect(await handleAdminModerateReport(command(directLock, "LOCK_GROUP")), 200);
  await closed(directLock, "LOCK_GROUP");
  assertEquals((await fs.get(directGroup))?.status, "LOCKED");
  const groupReport = await seedReport("GROUP", `groups/${id}`);
  await fs.commit([fs.updateWrite(`groups/${id}`, { status: "DELETED" })]);
  await expect(await handleAdminModerateReport(command(groupReport, "LOCK_GROUP")), 409);
  assertEquals((await fs.get(`groups/${id}`))?.status, "DELETED");
  await expect(await handleAdminModerateReport(command(groupReport, "NONE")), 200);
  await closed(groupReport, "NONE");
  const unsupported = await seedReport("DROP_IN", `dropInSessions/${id}`);
  await expect(await handleAdminModerateReport(command(unsupported, "HIDE_CONTENT")), 400);
  await expect(await handleAdminModerateReport(command(unsupported, "NONE")), 200);
  await closed(unsupported, "NONE");

  const account = await seedReport("USER", `users/${uid}`);
  const ignoredAccount = await seedReport("USER", `users/${uid}`, "user-dismiss");
  await expect(await handleAdminModerateReport(command(ignoredAccount, "NONE")), 200);
  await closed(ignoredAccount, "NONE");
  assertEquals(await fs.get(`users/${uid}`), originalUser);
  const fault = await handleAdminModerateReport(command(account, "LOCK_USER"), {
    firestore: fs,
    setUserDisabled: async () => { throw new Error("Injected Auth failure"); },
  });
  assertEquals((await expect(fault, 503)).error.code, "ACCOUNT_SYNC_PENDING");
  await closed(account, "LOCK_USER");
  assertEquals((await fs.get(`users/${uid}`))?.accountStatus, "LOCKED");
  assertEquals((await expect(await handleAdminModerateReport(command(account, "LOCK_USER")), 200)).alreadyCommitted, true);
  const signIn = await signInEmail(email);
  assertEquals(signIn.status, 400);
  assertEquals((await signIn.json()).error.message, "USER_DISABLED");
});
