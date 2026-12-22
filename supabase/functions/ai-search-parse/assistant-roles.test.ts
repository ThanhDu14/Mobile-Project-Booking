// Exercise the shared HTTP router with Auth Emulator sign-ins and real Firestore
// transactions. No production credentials, provider calls or global database reset.
// deno-lint-ignore no-import-prefix
import { assert, assertEquals } from "jsr:@std/assert@1";
import * as db from "../_shared/firestore.ts";
import { requireUser } from "../_shared/auth.ts";
import { deleteUser, setCustomClaims } from "../_shared/identity.ts";
import { bearer, signInEmail, signUpEmail } from "../_shared/testing.ts";
import { type AiSearchDeps, handleAiSearch } from "./handler.ts";

const emulated = Boolean(
  Deno.env.get("FIRESTORE_EMULATOR_HOST") &&
    Deno.env.get("FIREBASE_AUTH_EMULATOR_HOST"),
);
type Role = "PLAYER" | "OWNER" | "ADMIN";

function question(text: string) {
  return {
    requestId: crypto.randomUUID(),
    conversationId: crypto.randomUUID(),
    contextRevision: 1,
    text,
  };
}

Deno.test({
  name:
    "023 Emulator: Player replay, Owner and Admin lookup and open share the same router",
  ignore: !emulated,
  async fn() {
    const uidList: string[] = [];
    const paths = new Set<string>();
    const now = () => new Date("2026-12-05T03:00:00Z");
    const deps: AiSearchDeps = {
      db,
      authenticate: requireUser,
      now,
      providers: [],
      assistant: {
        db,
        now,
        secret: crypto.randomUUID(),
        env: {},
        authenticate: async (req) => {
          const user = await requireUser(req);
          return { uid: user.uid, authScope: user.appRole };
        },
        provider: () => {
          throw Error("Unexpected Gemini call");
        },
      },
    };
    async function account(role: Role) {
      const email = "dubai-" + crypto.randomUUID() + "@example.com";
      const { uid } = await signUpEmail(email);
      uidList.push(uid);
      await setCustomClaims(uid, { appRole: role });
      const login = await signInEmail(email);
      assert(login.ok);
      const { idToken } = await login.json();
      const profile = "users/" + uid;
      paths.add(profile);
      paths.add(profile + "/assistantControl/current");
      await db.commit([db.createWrite(profile, {
        role,
        accountStatus: "ACTIVE",
        ...(role === "OWNER" ? { ownerStatus: "APPROVED" } : {}),
      })]);
      const send = async (body: object) => {
        const req = bearer(idToken, {
          headers: { "X-Assistant-Version": "2" },
          body: JSON.stringify(body),
        });
        const res = await handleAiSearch(req, deps);
        return { status: res.status, body: await res.json() };
      };
      return { uid, send };
    }
    try {
      const player = await account("PLAYER");
      const owner = await account("OWNER");
      const admin = await account("ADMIN");
      const venueId = crypto.randomUUID();
      const rows: [string, Record<string, unknown>][] = [
        ["venues/" + venueId, { ownerId: owner.uid, name: "Sân thử" }],
        ["bookings/" + venueId, {
          venueId,
          date: "20261205",
          startTime: "1800",
          endTime: "1900",
          status: "CONFIRMED",
          userName: "PRIVATE_PLAYER",
          qrToken: "PRIVATE_QR",
        }],
        ["reports/" + venueId, {
          status: "OPEN",
          description: "PRIVATE_REPORT",
        }],
      ];
      await db.commit(
        rows.map(([path, fields]) => db.createWrite(path, fields)),
      );
      for (const [path] of rows) paths.add(path);

      const turn = question("Cách đăng nhập");
      paths.add("users/" + player.uid + "/assistantUsage/20261205");
      paths.add("users/" + player.uid + "/assistantRequests/" + turn.requestId);
      const parsed = await player.send({
        action: "ASSISTANT_PARSE",
        ...turn,
        context: {},
        recentTaskMessages: [],
        knowledgeVersion: "fixture-1",
      });
      const poll = { action: "ASSISTANT_USAGE", requestId: turn.requestId };
      const replay = await player.send(poll);
      const ownerRead = {
        action: "ASSISTANT_OPERATIONS",
        mode: "OWNER",
        venueId,
        ...question("Ngày 05/12/2026 có bao nhiêu đơn đặt?"),
      };
      const ownerOpen = {
        action: "ASSISTANT_OPEN",
        mode: "OWNER",
        venueId,
        target: "OPEN_OWNER_BOOKINGS",
      };
      const adminRead = {
        action: "ASSISTANT_OPERATIONS",
        mode: "ADMIN",
        ...question("Có bao nhiêu báo cáo đang mở?"),
      };
      const adminOpen = {
        action: "ASSISTANT_OPEN",
        mode: "ADMIN",
        target: "OPEN_ADMIN_REPORTS",
      };
      const bookings = await owner.send(ownerRead);
      const openBookings = await owner.send(ownerOpen);
      const reports = await admin.send(adminRead);
      const openReports = await admin.send(adminOpen);
      const expected = [200, 200];
      assertEquals({
        player: [parsed.status, replay.status],
        owner: [bookings.status, openBookings.status],
        admin: [reports.status, openReports.status],
      }, { player: expected, owner: expected, admin: expected });
      assertEquals(parsed.body.guideTopic, "LOGIN");
      assertEquals(replay.body.source, "REPLAY");
      assertEquals(replay.body.requestId, turn.requestId);
      assertEquals(replay.body.usage.turnsUsed, 0);
      assertEquals(bookings.body.operations.counts.confirmedBookings, 1);
      assert(reports.body.operations.counts.openReports >= 1);
      assertEquals(openBookings.body.allowed, true);
      assertEquals(openReports.body.allowed, true);
      assert(!JSON.stringify([bookings, reports]).includes("PRIVATE_"));

      // Replay is scoped to the authenticated account, including for an Admin.
      const otherAccount = await admin.send(poll);
      assertEquals(otherAccount.status, 200);
      assertEquals(otherAccount.body.requestId, undefined);
      assertEquals(otherAccount.body.guideTopic, undefined);
      assertEquals(otherAccount.body.source, "FIXED");
      for (const body of [ownerRead, ownerOpen, adminRead, adminOpen]) {
        assertEquals((await player.send(body)).status, 403);
        assertEquals(
          (await (body.mode === "OWNER" ? admin : owner).send(body)).status,
          403,
        );
      }
      await db.commit([
        db.updateWrite("users/" + owner.uid, { ownerStatus: "REVOKED" }),
        db.updateWrite("users/" + admin.uid, { role: "PLAYER" }),
      ]);
      for (const body of [ownerRead, ownerOpen]) {
        assertEquals((await owner.send(body)).status, 403);
      }
      for (const body of [adminRead, adminOpen]) {
        assertEquals((await admin.send(body)).status, 403);
      }
    } finally {
      if (paths.size) {
        await db.commit([...paths].map((path) => db.deleteWrite(path, false)));
      }
      for (const uid of uidList) await deleteUser(uid);
    }
  },
});
