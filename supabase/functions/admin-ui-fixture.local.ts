import { assert } from "jsr:@std/assert@1.0.19";
import * as fs from "./_shared/firestore.ts";
import { createUser } from "./_shared/testing.ts";
import { mergeClaims } from "./_shared/identity.ts";
import { handleDailyStats } from "./daily-stats/handler.ts";

assert(fs.projectId()==="demo-admin-repair");
assert(Deno.env.get("FIRESTORE_EMULATOR_HOST")==="127.0.0.1:18080");
assert(Deno.env.get("FIREBASE_AUTH_EMULATOR_HOST")==="127.0.0.1:19099");
for(const uid of ["ui-player","ui-reject","ui-addition","ui-claim","ui-race","admin-competitor","admin-local","admin-expiring"]) {
  try { await createUser({localId:uid,email:`${uid}@example.test`,password:"Test123456",emailVerified:true}); } catch (error) {
    if (!String(error).includes("EMAIL_EXISTS") && !String(error).includes("LOCAL_ID_EXISTS") && !String(error).includes("DUPLICATE_LOCAL_ID")) throw error;
  }
}
await mergeClaims("admin-local",{appRole:"ADMIN",role:"authenticated"});
await mergeClaims("ui-player",{appRole:"PLAYER",role:"authenticated"});
await mergeClaims("ui-reject",{appRole:"PLAYER",role:"authenticated"});
await mergeClaims("ui-addition",{appRole:"OWNER",role:"authenticated"});
await mergeClaims("ui-claim",{appRole:"PLAYER",role:"authenticated"});
await mergeClaims("ui-race",{appRole:"PLAYER",role:"authenticated"});
await mergeClaims("admin-competitor",{appRole:"ADMIN",role:"authenticated"});
await mergeClaims("admin-expiring",{appRole:"ADMIN",role:"authenticated"});
try { await createUser({localId:"ui-role-check",email:"eganvenven@gmail.com",password:"Test123456",emailVerified:true}); } catch(error) {
  if (!/EMAIL_EXISTS|LOCAL_ID_EXISTS|DUPLICATE_LOCAL_ID/.test(String(error))) throw error;
}
await mergeClaims("ui-role-check",{appRole:"PLAYER",role:"authenticated"});
await fs.commit([{update:{name:fs.documentName("users/ui-role-check"),fields:fs.encodeFields({role:"PLAYER",accountStatus:"ACTIVE",ownerStatus:"NONE"})}}]);
const previousAdded=await fs.query("amenities",[{field:"name",op:"EQUAL",value:"UI Added Amenity"}]);
if(previousAdded.length) await fs.commit(previousAdded.map(doc=>({delete:fs.documentName(doc.path)})));
const documents=["ui-player/ui-application/one.jpg","ui-player/ui-application/two.jpg"];
const venuePhoto = "ui-player/ui-application/venue.jpg";
const rejectedDocument = "ui-reject/00000000-0000-4000-8000-000000000120/one.jpg";
const rejectedVenuePhoto = "ui-reject/00000000-0000-4000-8000-000000000120/venue.jpg";
const additionId = "00000000-0000-4000-8000-000000000121";
const additionPhoto = `ui-addition/${additionId}/venue.jpg`;
const additionDocument = `ui-addition/${additionId}/license.jpg`;
const claimId = "00000000-0000-4000-8000-000000000122";
const claimPhoto = `ui-claim/${claimId}/venue.jpg`;
const claimDocument = `ui-claim/${claimId}/license.jpg`;
const upsert = (path: string, fields: Record<string, unknown>) => ({
  update: { name: fs.documentName(path), fields: fs.encodeFields(fields) },
});
const storage=Deno.env.get("SUPABASE_URL") ?? "";
assert(/^http:\/\/127\.0\.0\.1:\d+$/.test(storage));
const storageKey=Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
assert(storageKey);
const now = new Date();
const localDay = new Intl.DateTimeFormat("en-CA", {
  timeZone: "Asia/Ho_Chi_Minh", year: "numeric", month: "2-digit", day: "2-digit",
}).format(now).replaceAll("-", "");
const pageStart = Date.UTC(2026, 0, 1);
const pagedApplications = Array.from({ length: 31 }, (_, index) => {
  const number = index + 1;
  return {
    update: {
      name: fs.documentName(`ownerApplications/ui-page-${number}`),
      fields: fs.encodeFields({
        uid: "ui-reject", status: "REJECTED", rejectReason: "Dữ liệu demo",
        submittedAt: new Date(pageStart - index * 86_400_000).toISOString(),
        venueDraft: { name: `UI Page Venue ${number}` },
      }),
    },
  };
});
const moderationReports = [
  { id: "resolve", venueId: "ui-report-venue", reason: "UI Resolve Venue Report" },
  { id: "missing", venueId: "ui-missing-venue", reason: "UI Missing Venue Report" },
  { id: "changed", venueId: "ui-deleted-venue", reason: "UI Deleted Venue Report" },
].map(({ id, venueId, reason }) => ({
  update: {
    name: fs.documentName(`reports/ui-report-${id}`),
    fields: fs.encodeFields({
      reporterId: "ui-player", targetType: "VENUE", targetPath: `venues/${venueId}`,
      reason, detail: "Demo moderation", status: "OPEN", action: "NONE", createdAt: now.toISOString(),
    }),
  },
}));
for(const path of [...documents, venuePhoto, rejectedDocument, rejectedVenuePhoto, additionPhoto, additionDocument, claimPhoto, claimDocument]) {
  const upload=await fetch(`${storage}/storage/v1/object/owner-docs/${path}`,{method:"POST",headers:{Authorization:`Bearer ${storageKey}`,apikey:storageKey,"Content-Type":"image/jpeg","x-upsert":"true"},body:new Uint8Array([255,216,255,217])});
  assert(upload.ok,await upload.text());
}
await fs.commit([
  ...pagedApplications,
  ...moderationReports,
  upsert("users/admin-competitor", { role: "ADMIN", ownerStatus: "NONE", accountStatus: "ACTIVE",
    email: "admin-competitor@example.test", displayName: "Demo Competing Admin" }),
  upsert("users/ui-race", { role: "PLAYER", ownerStatus: "PENDING", accountStatus: "ACTIVE",
    email: "ui-race@example.test", displayName: "Demo Race Applicant" }),
  {delete:fs.documentName("venues/00000000-0000-4000-8000-000000000123")},
  upsert("ownerApplications/00000000-0000-4000-8000-000000000123", {
    uid: "ui-race", purpose: "OWNER_ONBOARDING", status: "PENDING", submittedAt: now.toISOString(),
    representativeName: "Demo Race Applicant", representativePhone: "0900000004",
    venueDraft: { name: "UI Race Venue", address: "Local test address", districtId: "ui-district",
      location: { latitude: 10.7, longitude: 106.6 }, phone: "0900000004", courtCount: 2,
      openTime: "0600", closeTime: "2200" },
  }),
  upsert("users/ui-claim", { role: "PLAYER", ownerStatus: "PENDING", accountStatus: "ACTIVE",
    email: "ui-claim@example.test", displayName: "Demo Claim Applicant" }),
  {delete:fs.documentName("venues/00000000-0000-4000-8000-000000000122")},
  upsert(`ownerApplications/${claimId}`, {
    uid: "ui-claim", purpose: "OWNER_ONBOARDING", status: "PENDING", submittedAt: now.toISOString(),
    representativeName: "Demo Claim Applicant", representativePhone: "0900000003", documentPaths: [claimDocument],
    venueDraft: { name: "UI Claim Venue", address: "Local test address", districtId: "ui-district",
      location: { latitude: 10.7, longitude: 106.6 }, phone: "0900000003", courtCount: 2,
      openTime: "0600", closeTime: "2200", photoPaths: [claimPhoto] },
  }),
  upsert("users/ui-addition", { role: "OWNER", ownerStatus: "APPROVED", accountStatus: "ACTIVE",
    email: "ui-addition@example.test", displayName: "Demo Venue Owner" }),
  upsert("venues/ui-existing-venue", { ownerId: "ui-addition", name: "UI Existing Venue", status: "ACTIVE" }),
  {delete:fs.documentName(`venues/${additionId}`)},
  upsert(`ownerApplications/${additionId}`, {
    uid: "ui-addition", purpose: "VENUE_ADDITION", status: "PENDING", submittedAt: now.toISOString(),
    representativeName: "Demo Venue Owner", representativePhone: "0900000002", documentPaths: [additionDocument],
    venueDraft: { name: "UI Additional Venue", address: "Local test address", districtId: "ui-district",
      location: { latitude: 10.7, longitude: 106.6 }, phone: "0900000002", courtCount: 2,
      openTime: "0600", closeTime: "2200", photoPaths: [additionPhoto] },
  }),
  {update:{name:fs.documentName("venues/ui-report-venue"),fields:fs.encodeFields({name:"UI Report Target",address:"Địa chỉ demo",status:"ACTIVE"})}},
  {update:{name:fs.documentName("venues/ui-missing-venue"),fields:fs.encodeFields({name:"UI Missing Target",status:"ACTIVE"})}},
  {update:{name:fs.documentName("venues/ui-deleted-venue"),fields:fs.encodeFields({name:"UI Deleted Target",status:"ACTIVE"})}},
  {update:{name:fs.documentName("users/admin-local"),fields:fs.encodeFields({role:"ADMIN",accountStatus:"ACTIVE",email:"admin-local@example.test",displayName:"Local Admin",ownerStatus:"NONE"})}},
  {update:{name:fs.documentName("users/admin-expiring"),fields:fs.encodeFields({role:"ADMIN",accountStatus:"ACTIVE",email:"admin-expiring@example.test",displayName:"Expiring Admin",ownerStatus:"NONE"})}},
  {update:{name:fs.documentName("users/ui-player"),fields:fs.encodeFields({role:"PLAYER",ownerStatus:"PENDING",accountStatus:"ACTIVE",email:"ui-player@example.test",displayName:"UI Applicant",phone:"0900000000"})}},
  {update:{name:fs.documentName("users/ui-reject"),fields:fs.encodeFields({role:"PLAYER",ownerStatus:"PENDING",accountStatus:"ACTIVE",email:"ui-reject@example.test",displayName:"Reject Applicant",phone:"0900000001"})}},
  {delete:fs.documentName("venues/ui-application")},
  {update:{name:fs.documentName("bookings/ui-stats-paid"),fields:fs.encodeFields({venueId:"ui-application",date:localDay,status:"COMPLETED",paymentStatus:"PAID",total:120000})}},
  {update:{name:fs.documentName("bookings/ui-stats-deposit"),fields:fs.encodeFields({venueId:"ui-application",date:localDay,status:"CONFIRMED",paymentStatus:"DEPOSITED",total:50000})}},
  {update:{name:fs.documentName("ownerApplications/ui-application"),fields:fs.encodeFields({uid:"ui-player",status:"PENDING",submittedAt:new Date().toISOString(),representativeName:"UI Applicant",representativePhone:"0900000000",documentPaths:documents,venueDraft:{name:"UI Local Venue",address:"Local test address",districtId:"ui-district",location:{latitude:10.7,longitude:106.6},phone:"0900000000",courtCount:2,openTime:"0600",closeTime:"2200",photoPaths:[venuePhoto]}})}},
  {update:{name:fs.documentName("ownerApplications/00000000-0000-4000-8000-000000000120"),fields:fs.encodeFields({uid:"ui-reject",purpose:"OWNER_ONBOARDING",status:"PENDING",submittedAt:now.toISOString(),representativeName:"Reject Applicant",representativePhone:"0900000001",documentPaths:[rejectedDocument],venueDraft:{name:"UI Reject Venue",address:"Local test address",districtId:"ui-district",location:{latitude:10.7,longitude:106.6},phone:"0900000001",courtCount:2,openTime:"0600",closeTime:"2200",photoPaths:[rejectedVenuePhoto]}})}},
  {update:{name:fs.documentName("districts/ui-district"),fields:fs.encodeFields({name:"UI Local District",sortOrder:1,isActive:true,cityName:"TP. Hồ Chí Minh"})}},
  {update:{name:fs.documentName("amenities/ui-amenity"),fields:fs.encodeFields({name:"UI Local Amenity",sortOrder:1,isActive:true})}},
  {update:{name:fs.documentName("reports/ui-report"),fields:fs.encodeFields({reporterId:"ui-player",targetType:"VENUE",targetPath:"venues/ui-application",reason:"UI Local Report",detail:"Local report details",status:"OPEN",action:"NONE",createdAt:new Date().toISOString()})}},
  {update:{name:fs.documentName(`systemStats/${new Intl.DateTimeFormat("en-CA",{timeZone:"Asia/Ho_Chi_Minh",year:"numeric",month:"2-digit",day:"2-digit"}).format(new Date()).replaceAll("-","")}`),fields:fs.encodeFields({totalUsers:5,totalVenues:2,totalBookings:12,totalRevenue:300000,updatedAt:new Date().toISOString()})}},
]);
const statsResponse = await handleDailyStats(new Request("http://127.0.0.1/daily-stats", {
  method: "POST", headers: { "x-cron-secret": "ui-demo-only" },
}), { now: new Date(now.getTime() + 86_400_000), cronSecret: "ui-demo-only" });
assert(statsResponse.ok, await statsResponse.text());
console.log("Local admin UI fixtures ready (demo-admin-repair only)");
