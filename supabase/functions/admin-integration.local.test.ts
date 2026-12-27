import { assertEquals, assert } from "jsr:@std/assert@1.0.19";
import * as fs from "./_shared/firestore.ts";
import { getCustomClaims, mergeClaims } from "./_shared/identity.ts";
import { bearer, clearEmulators, createUser, emulatorToken } from "./_shared/testing.ts";
import { handleAdminReviewApplication as review } from "./admin-review-application/handler.ts";
import { handleAdminRevokeOwner as revoke } from "./admin-revoke-owner/handler.ts";
import { handleAdminManageUser as user } from "./admin-manage-user/handler.ts";
import { handleAdminManageVenue as venue } from "./admin-manage-venue/handler.ts";
import { handleAdminModerateReport as moderate } from "./admin-moderate-report/handler.ts";
import { handleAdminManageVoucher as voucher } from "./admin-manage-voucher/handler.ts";
import { handleAdminBroadcastNotification as broadcast } from "./admin-broadcast-notification/handler.ts";
import { handleOwnerDocs as docs } from "./owner-docs/handler.ts";
import { handleOwnerCreateVoucher as ownerVoucher } from "./owner-create-voucher/handler.ts";
import { handleOwnerApplications as ownerApplications } from "./owner-applications/handler.ts";
import { handleDailyStats } from "./daily-stats/handler.ts";

// Explicit invocation only. Never skip tests or fall back to a hosted project.
function requireLocal() {
  assert(fs.projectId().startsWith("demo-"));
  for (const key of ["FIRESTORE_EMULATOR_HOST", "FIREBASE_AUTH_EMULATOR_HOST"]) assert(/^127\.0\.0\.1:\d+$/.test(Deno.env.get(key) ?? ""));
}
const request = (body: unknown, uid = "admin-local", appRole = "ADMIN") => bearer(emulatorToken({sub:uid,appRole}), {body:JSON.stringify(body)});
async function status(response: Response, expected = 200) {
  const body = await response.json();
  assertEquals(response.status, expected, JSON.stringify(body));
  return body;
}
const application = (uid: string, id: string, submittedAt = "2026-11-01T00:00:00Z") => ({uid,status:"PENDING",submittedAt,representativeName:"Test representative",representativePhone:"0900000000",venueDraft:{name:"Test venue",address:"Test address",districtId:"test-district",location:{latitude:10.7,longitude:106.6},phone:"0900000000",courtCount:2,openTime:"0600",closeTime:"2200",photoPaths:[`${uid}/${id}/venue.jpg`]},documentPaths:[]});

Deno.test("daily-stats projects real emulator booking documents once per local play date", async () => {
  requireLocal();
  await clearEmulators();
  const now = new Date("2026-11-28T17:15:00Z");
  const start = new Date("2026-11-27T17:00:00Z");
  const id = crypto.randomUUID();
  const venueId = `stats-local-${id}`;
  await fs.commit([
    fs.createWrite(`bookings/stats-paid-${id}`, { venueId, startAt: start, date: "20261128", status: "COMPLETED", paymentStatus: "PAID", total: 120000 }),
    fs.createWrite(`bookings/stats-deposit-${id}`, { venueId, startAt: "2026-11-28T12:00:00+07:00", status: "CONFIRMED", paymentStatus: "DEPOSITED", total: 90000 }),
    fs.createWrite(`bookings/stats-cancelled-${id}`, { venueId, date: "20261128", status: "CANCELLED", paymentStatus: "PAID", total: 80000 }),
    fs.createWrite(`bookings/stats-next-day-${id}`, { venueId, startAt: new Date("2026-11-28T17:00:00Z"), date: "20261128", status: "COMPLETED", paymentStatus: "PAID", total: 70000 }),
  ]);
  const run = (secret: string) => handleDailyStats(new Request("http://127.0.0.1/daily-stats", {
    method: "POST", headers: { "x-cron-secret": secret },
  }), { now, cronSecret: "local-stats-secret" });
  assertEquals((await run("different")).status, 401);
  const path = `venues/${venueId}/dailyStats/20261128`;
  assertEquals(await fs.get(path), null);
  await status(await run("local-stats-secret"));
  await status(await run("local-stats-secret"));
  assertEquals(await fs.get(path), { bookingCount: 2, paidRevenueVnd: 120000, updatedAt: now });
  assertEquals(await fs.get("systemStats/20261128"), {
    totalUsers: await fs.count("users"),
    totalVenues: await fs.count("venues"),
    totalBookings: 2,
    totalRevenue: 120000,
    updatedAt: now,
  });
  assertEquals(await fs.get("systemStats/20261129"), null);
  const newer = "2026-11-28T17:16:00Z";
  await fs.commit([fs.updateWrite("systemStats/20261128", { updatedAt: newer })]);
  await status(await run("local-stats-secret"));
  assertEquals((await fs.get("systemStats/20261128"))?.updatedAt, newer);
});

async function storageFixtures(paths: string[]) {
  const base = Deno.env.get("SUPABASE_URL") ?? "";
  assert(/^http:\/\/127\.0\.0\.1:\d+$/.test(base), "Supabase must be local");
  const key = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  assert(key, "Local Storage service key is required");
  const headers = { Authorization: `Bearer ${key}`, apikey: key, "Content-Type": "application/json" };
  for (const [id, isPublic] of [["owner-docs", false], ["venue-photos", true]] as const) {
    const bucket = await fetch(`${base}/storage/v1/bucket`, {
      method: "POST", headers, body: JSON.stringify({ id, name: id, public: isPublic }),
    });
    assert([200, 400, 409].includes(bucket.status));
    await bucket.body?.cancel();
    const metadata = await fetch(`${base}/storage/v1/bucket/${id}`, { headers });
    const body = await metadata.json();
    assertEquals(metadata.status, 200);
    assertEquals(body.public, isPublic);
  }
  for (const path of paths) {
    // Storage survives Firestore resets and may contain a copy from a previous run.
    const destination = path.split("/").slice(1).join("/");
    const previousCopy = await fetch(`${base}/storage/v1/object/venue-photos`, {
      method: "DELETE", headers, body: JSON.stringify({ prefixes: [destination] }),
    });
    assertEquals(previousCopy.status, 200);
    await previousCopy.body?.cancel();
    const upload = await fetch(`${base}/storage/v1/object/owner-docs/${path}`, {
      method: "POST", headers: { ...headers, "Content-Type": "image/jpeg", "x-upsert": "true" },
      body: new Uint8Array([255, 216, 255, 217]),
    });
    assertEquals(upload.status, 200);
    await upload.body?.cancel();
  }
  return { base, headers };
}

Deno.test("a rejected applicant reads the reason and resubmits with the same private Storage objects", async () => {
  requireLocal();
  const applicationId = crypto.randomUUID();
  const applicant = `resubmit-${applicationId}`;
  const admin = `resubmit-admin-${applicationId}`;
  const districtId = `resubmit-district-${applicationId}`;
  for (const uid of [applicant, admin]) {
    await createUser({ localId: uid, email: `${uid}@example.test`, password: "Test123456", emailVerified: true });
  }
  await mergeClaims(admin, { appRole: "ADMIN", role: "authenticated" });
  await mergeClaims(applicant, { appRole: "PLAYER", role: "authenticated" });
  await fs.commit([
    fs.createWrite(`users/${admin}`, { role: "ADMIN", ownerStatus: "NONE", accountStatus: "ACTIVE" }),
    fs.createWrite(`users/${applicant}`, { role: "PLAYER", ownerStatus: "NONE", accountStatus: "ACTIVE" }),
    fs.createWrite(`districts/${districtId}`, { name: "Quận thử nghiệm", isActive: true }),
  ]);
  const photo = `${applicant}/${applicationId}/venue.jpg`;
  const document = `${applicant}/${applicationId}/license.jpg`;
  await storageFixtures([photo, document]);
  const draft = {
    action: "SUBMIT",
    applicationId,
    representativeName: "Người nộp demo",
    representativePhone: "0900000000",
    documentPaths: [document],
    venueDraft: {
      name: "Cơ sở trước khi sửa",
      address: "Địa chỉ thử nghiệm",
      districtId,
      location: { latitude: 10.7731, longitude: 106.6672 },
      phone: "0900000000",
      courtCount: 2,
      openTime: "0600",
      closeTime: "2200",
      photoPaths: [photo],
    },
  };
  const applicantRequest = (body: unknown) => request(body, applicant, "PLAYER");
  await status(await ownerApplications(applicantRequest(draft)));
  const previous = await fs.get(`ownerApplications/${applicationId}`);
  assert(previous?.submittedAt instanceof Date);
  const expectedSubmittedAt = previous.submittedAt.toISOString();
  const reason = "Bổ sung thông tin cơ sở";
  await status(await review(request({ applicationId, decision: "REJECT", rejectReason: reason, expectedSubmittedAt }, admin)));
  const rejected = await status(await ownerApplications(applicantRequest({ action: "STATUS" })));
  assertEquals(rejected.application.rejectReason, reason);
  assertEquals(rejected.ownerStatus, "REJECTED");
  assertEquals(rejected.role, "PLAYER");

  await status(await ownerApplications(applicantRequest({
    ...draft, venueDraft: { ...draft.venueDraft, name: "Cơ sở đã cập nhật" },
  })));
  const pending = await status(await ownerApplications(applicantRequest({ action: "STATUS" })));
  assertEquals(pending.application.status, "PENDING");
  assertEquals(pending.application.rejectReason, undefined);
  assertEquals(pending.role, "PLAYER");
  await status(await review(request({ applicationId, decision: "REJECT", rejectReason: reason, expectedSubmittedAt }, admin)), 409);
  assertEquals((await fs.get(`ownerApplications/${applicationId}`))?.status, "PENDING");
});

Deno.test("R120 local Firebase: decisions, claim recovery, race, controls, moderation, voucher and broadcast", async () => {
  requireLocal();
  await clearEmulators();
  for (const uid of ["admin-local","admin-second","player-local","reject-local","race-local"]) await createUser({localId:uid,email:`${uid}@example.test`,password:"Test123456",emailVerified:true});
  for (const uid of ["admin-local","admin-second"]) await mergeClaims(uid,{appRole:"ADMIN",role:"authenticated"});
  await fs.commit([
    ...["admin-local","admin-second"].map((uid)=>fs.createWrite(`users/${uid}`,{role:"ADMIN",accountStatus:"ACTIVE"})),
    ...["player-local","reject-local","race-local"].map((uid)=>fs.createWrite(`users/${uid}`,{role:"PLAYER",ownerStatus:"PENDING",accountStatus:"ACTIVE"})),
    fs.createWrite("ownerApplications/approve-local",application("player-local", "approve-local")),
    fs.createWrite("ownerApplications/reject-local",application("reject-local", "reject-local")),
    fs.createWrite("ownerApplications/race-local",application("race-local", "race-local")),
  ]);
  const { base } = await storageFixtures([
    "player-local/approve-local/venue.jpg", "reject-local/reject-local/venue.jpg", "race-local/race-local/venue.jpg",
  ]);
  const approveBody = {applicationId:"approve-local",decision:"APPROVE",expectedSubmittedAt:"2026-11-01T00:00:00Z"};
  await status(await review(request(approveBody),{firestore:fs,mergeClaims:async()=>{throw new Error("Injected claim failure");}}),503);
  assertEquals((await fs.get("ownerApplications/approve-local"))?.status,"APPROVED");
  await status(await review(request(approveBody)));
  assertEquals((await getCustomClaims("player-local")).appRole,"OWNER");
  assertEquals((await fs.get("venues/approve-local"))?.photoPaths, ["approve-local/venue.jpg"]);
  const publicPhoto = await fetch(`${base}/storage/v1/object/public/venue-photos/approve-local/venue.jpg`);
  assertEquals(publicPhoto.status, 200);
  assertEquals(new Uint8Array(await publicPhoto.arrayBuffer()), new Uint8Array([255, 216, 255, 217]));
  assertEquals((await fs.list("users/player-local/notifications")).length,1);
  await status(await review(request({applicationId:"reject-local",decision:"REJECT",rejectReason:"  Missing evidence  ",expectedSubmittedAt:"2026-11-01T00:00:00Z"})));
  assertEquals((await fs.get("ownerApplications/reject-local"))?.rejectReason,"Missing evidence");
  const race = await Promise.all([
    review(request({applicationId:"race-local",decision:"APPROVE",expectedSubmittedAt:"2026-11-01T00:00:00Z"})),
    review(request({applicationId:"race-local",decision:"REJECT",rejectReason:"Missing",expectedSubmittedAt:"2026-11-01T00:00:00Z"},"admin-second")),
  ]);
  assertEquals(race.map(r=>r.status).sort(),[200,409]);
  for(const r of race) await r.body?.cancel();
  assertEquals((await fs.list("users/race-local/notifications")).length,1);
  const additionId = crypto.randomUUID();
  const originalVenue = await fs.get("venues/approve-local");
  const additional = application("player-local", additionId);
  await storageFixtures(additional.venueDraft.photoPaths);
  await fs.commit([fs.createWrite(`ownerApplications/${additionId}`, {
    ...additional, purpose: "VENUE_ADDITION", venueDraft: { ...additional.venueDraft, name: "Additional demo venue" },
  })]);
  const additionDecision = { ...approveBody, applicationId: additionId };
  const competingApproval = await Promise.all([
    review(request(additionDecision)),
    review(request(additionDecision, "admin-second")),
  ]);
  assertEquals(competingApproval.map((result) => result.status).sort(), [200, 409]);
  await Promise.all(competingApproval.map((result) => result.body?.cancel()));
  const reviewedAddition = await fs.get(`ownerApplications/${additionId}`);
  const reviewingAdmin = String(reviewedAddition?.reviewedBy ?? "");
  assert(["admin-local", "admin-second"].includes(reviewingAdmin));
  assertEquals((await status(await review(request(additionDecision, reviewingAdmin)))).alreadyCommitted, true);
  const applicantView = await status(await ownerApplications(request({
    action: "STATUS", purpose: "VENUE_ADDITION", applicationId: additionId,
  }, "player-local", "OWNER")));
  assertEquals(applicantView.application.uid, "player-local");
  assertEquals(applicantView.application.purpose, "VENUE_ADDITION");
  assertEquals(applicantView.application.status, "APPROVED");
  assertEquals(applicantView.role, "OWNER");
  assertEquals((await getCustomClaims("player-local")).appRole, "OWNER");
  const additionalVenue = await fs.get(`venues/${additionId}`);
  assertEquals(additionalVenue?.ownerId, "player-local");
  assertEquals(additionalVenue?.name, "Additional demo venue");
  assertEquals(additionalVenue?.photoPaths, [`${additionId}/venue.jpg`]);
  assertEquals(await fs.get("venues/approve-local"), originalVenue);
  const notices = (await fs.list("users/player-local/notifications")).filter((notification) =>
    (notification.data as Record<string, unknown> | undefined)?.applicationId === additionId
  );
  assertEquals(notices.length, 1);
  assertEquals(notices[0].type, "OWNER_APPROVED");
  await status(await venue(request({venueId:"approve-local",status:"LOCKED"})));
  await status(await venue(request({venueId:"approve-local",status:"HIDDEN"})));
  await status(await venue(request({venueId:"approve-local",status:"ACTIVE"},"player-local","OWNER")),403);
  await status(await user(request({action:"SET_ACCOUNT_STATUS",uid:"reject-local",accountStatus:"LOCKED"})));
  await status(await user(request({action:"SET_ACCOUNT_STATUS",uid:"reject-local",accountStatus:"ACTIVE"})));
  await status(await revoke(request({uid:"player-local",reason:"Policy",requestId:crypto.randomUUID()})));
  assertEquals((await getCustomClaims("player-local")).appRole,"PLAYER");
  await status(await review(request(approveBody)));
  assertEquals((await getCustomClaims("player-local")).appRole,"PLAYER");
  await status(await review(request({applicationId:"approve-local",action:"RECOVER_CLAIMS"},"admin-second")));
  assertEquals((await getCustomClaims("player-local")).appRole,"PLAYER");
  assertEquals((await fs.get("venues/approve-local"))?.status,"HIDDEN");
  await fs.commit([fs.createWrite("reports/report-local",{status:"OPEN",targetType:"VENUE",targetPath:"venues/approve-local",reason:"Policy"})]);
  await status(await moderate(request({reportId:"report-local",action:"LOCK_VENUE"})));
  assertEquals((await fs.get("reports/report-local"))?.status,"RESOLVED");
  await status(await moderate(request({reportId:"report-local",action:"LOCK_VENUE"})));
  const validVoucher = {action:"CREATE",code:"LOCAL10",type:"FIXED",value:10,maxDiscount:10,minOrderTotal:0,validFrom:"2026-11-01T00:00:00+07:00",validTo:"2026-12-01T00:00:00+07:00",usageLimit:10,perUserLimit:1};
  await status(await voucher(request(validVoucher)));
  await status(await voucher(request({...validVoucher,action:"UPDATE",value:20,maxDiscount:20})));
  assertEquals((await fs.get("systemVouchers/LOCAL10"))?.usedCount,0);
  assertEquals((await fs.get("systemVouchers/LOCAL10"))?.value,20);
  await status(await voucher(request(validVoucher)),409);
  await fs.commit([fs.createWrite("venues/approve-local/vouchers/TAKEN10",{code:"TAKEN10"})]);
  await status(await voucher(request({...validVoucher,code:"TAKEN10"})),409);
  await status(await voucher(request({action:"TOGGLE_ACTIVE",code:"LOCAL10",isActive:false})));
  await fs.commit(Array.from({length:330},(_,i)=>fs.createWrite(`users/recipient-${i}`,{role:"PLAYER",accountStatus:i===329?"LOCKED":"ACTIVE"})));
  const active=(await fs.list("users")).filter(u=>u.accountStatus==="ACTIVE");
  assert(active.length>300);
  const broadcastBody={title:"Local test",body:"Local test only",requestId:crypto.randomUUID()};
  let batches=0;
  const runTransaction: typeof fs.runTransaction = (operation, maxAttempts) => {
    const batch = ++batches;
    return fs.runTransaction(async (tx) => {
      const result = await operation(tx);
      if (batch === 2) throw new fs.FirestoreError("UNKNOWN", 503, "Injected mid-batch failure");
      return result;
    }, maxAttempts);
  };
  await status(await broadcast(request(broadcastBody), { firestore: { list: fs.list, runTransaction } }), 500);
  const interruptedUid = active[100].__documentId;
  assertEquals((await fs.list(`users/${interruptedUid}/notifications`)).length, 0);
  const delivered=(await fs.list("users/recipient-0/notifications"))[0];
  assert(delivered);
  await fs.commit([fs.updateWrite(`users/recipient-0/notifications/${delivered.__documentId}`,{isRead:true})]);
  const sent=await status(await broadcast(request(broadcastBody)));
  assertEquals(sent.count,active.length);
  assertEquals((await fs.list(`users/${interruptedUid}/notifications`)).length, 1);
  await status(await broadcast(request(broadcastBody)));
  assertEquals((await fs.list("users/recipient-0/notifications")).length,1);
  assertEquals((await fs.list("users/recipient-0/notifications"))[0].isRead,true);
  assertEquals((await fs.list("users/recipient-329/notifications")).length,0);
});

Deno.test("R120 voucher global: simultaneous system and venue code has one winner", async () => {
  requireLocal();
  await clearEmulators();
  const adminId = "voucher-admin-local", ownerId = "voucher-owner-local";
  const code=`RACE${Date.now()}`;
  const venueId=`voucher-${Date.now()}`;
  await fs.commit([
    fs.createWrite(`users/${adminId}`, { role: "ADMIN", accountStatus: "ACTIVE" }),
    fs.createWrite(`users/${ownerId}`, { role: "OWNER", ownerStatus: "APPROVED", accountStatus: "ACTIVE" }),
    fs.createWrite(`venues/${venueId}`, { ownerId, status: "ACTIVE" }),
  ]);
  const data={action:"CREATE",code,type:"FIXED",value:10,maxDiscount:10,minOrderTotal:0,validFrom:"2026-11-01T00:00:00Z",validTo:"2026-12-01T00:00:00Z",usageLimit:10,perUserLimit:1};
  let reached=0;
  let release!:()=>void;
  let timeout!: ReturnType<typeof setTimeout>;
  const ready=new Promise<void>((resolve, reject)=>{
    release=resolve;
    timeout=setTimeout(()=>reject(new Error("Both voucher writers must reach the uniqueness query")), 10_000);
  });
  const barrier=async()=>{if(++reached===2){clearTimeout(timeout);release();}await ready;};
  const withBarrier=()=>{
    let initial=true;
    const transaction: typeof fs.runTransaction = async (operation,maxAttempts)=>fs.runTransaction(async tx=>operation({...tx,query:async (...args)=>{
      const result=await tx.query(...args);if(initial){initial=false;await barrier();}return result;
    }}),maxAttempts);
    return {...fs,runTransaction:transaction};
  };
  try {
    const results=await Promise.all([
      voucher(request(data, adminId),{firestore:withBarrier()}),
      ownerVoucher(request({...data,venueId}, ownerId, "OWNER"),{firestore:withBarrier()}),
    ]);
    const statuses=results.map(r=>r.status).sort();
    const bodies=await Promise.all(results.map(r=>r.json()));
    assertEquals(reached, 2, JSON.stringify(bodies));
    assertEquals(statuses,[200,409], JSON.stringify(bodies));
    const stored=await Promise.all([fs.get(`systemVouchers/${code}`),fs.get(`venues/${venueId}/vouchers/${code}`)]);
    assertEquals(stored.filter(Boolean).length, 1);
  } finally {
    clearTimeout(timeout);
  }
});

Deno.test("R120 local Storage: both signed documents, denial, download and expiry", async () => {
  requireLocal();
  await clearEmulators();
  const adminId="storage-admin-local", playerId="storage-player-local", otherId="storage-other-local";
  const id="aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa";
  const paths=[`${playerId}/${id}/one.jpg`,`${playerId}/${id}/two.jpg`];
  await fs.commit([
    fs.createWrite(`users/${adminId}`, { role:"ADMIN", accountStatus:"ACTIVE" }),
    ...[playerId,otherId].map(uid=>fs.createWrite(`users/${uid}`, { role:"PLAYER", accountStatus:"ACTIVE" })),
    fs.createWrite(`ownerApplications/${id}`,{...application(playerId,id),documentPaths:paths}),
  ]);
  const {base,headers}=await storageFixtures(paths);
  for(const path of paths) {
    const signed=await status(await docs(request({action:"SIGN_DOWNLOAD",applicationId:id,path},adminId)));
    assertEquals(signed.expiresInSeconds,300);
    const download=await fetch(signed.signedUrl);assertEquals(download.status,200);await download.body?.cancel();
    await status(await docs(request({action:"SIGN_DOWNLOAD",applicationId:id,path},otherId,"PLAYER")),403);
  }
  const short=await fetch(`${base}/storage/v1/object/sign/owner-docs/${paths[0]}`,{method:"POST",headers,body:JSON.stringify({expiresIn:1})});
  const shortBody=await short.json();assertEquals(short.status,200);
  await new Promise(r=>setTimeout(r,2200));
  const expired=await fetch(`${base}/storage/v1${shortBody.signedURL}`);
  assert(expired.status>=400);await expired.body?.cancel();
  const reissue = () => docs(request({ action: "SIGN_DOWNLOAD", applicationId: id, path: paths[0] }, adminId));
  const renewed = await status(await reissue());
  const reloaded = await fetch(renewed.signedUrl);
  assertEquals(reloaded.status, 200);
  assert((await reloaded.arrayBuffer()).byteLength > 0);
  const self = await status(await docs(request({ action: "SIGN_DOWNLOAD", applicationId: id, path: paths[0] }, playerId, "PLAYER")));
  const selfDownload = await fetch(self.signedUrl);
  assertEquals(selfDownload.status, 200);
  await selfDownload.body?.cancel();
  await fs.commit([fs.updateWrite(`users/${adminId}`, { accountStatus: "INACTIVE" })]);
  const denied = await reissue();
  assertEquals(denied.status, 403);
  await denied.body?.cancel();
});
