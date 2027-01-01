# Owner application API boundary

This API contract implements the approved decisions in `owner-onboarding-boundaries.md`. Android sends the Firebase ID token as `Authorization: Bearer <token>` to Supabase Edge Functions. The function independently verifies the token, derives UID from `sub`, reads current Firestore state using the service account, and never trusts client `role`, `ownerStatus`, `status`, `rejectReason`, or review metadata.

All functions accept `POST` JSON and return JSON. Errors use the shared shape `{ "error": { "code": "...", "message": "..." } }`. Supabase gateway JWT verification remains disabled for these functions because Firebase tokens are verified by shared `_shared/auth.ts`; function handlers must call the verifier themselves. No privileged Supabase/Firebase secret is shipped in the app.

Decision confirmed by the user on 2026-11-21: the positive declared `venueDraft.courtCount` stays in the application. Approval creates a venue with derived `courtCount=0`, because no actual courts have been configured yet. Feature 111's `owner-manage-court` transaction maintains the count of active courts thereafter, allowing zero; clients cannot write this aggregate.

## `owner-applications`

### Read current state

Request:

```json
{ "action": "STATUS" }
```

Response is based on authoritative `users/{uid}.ownerStatus` and, when applicable, the latest OWNER_ONBOARDING application (including legacy missing purpose) for that UID ordered by `submittedAt DESC`; VENUE_ADDITION is excluded:

```json
{
  "ownerStatus": "NONE | PENDING | APPROVED | REJECTED",
  "role": "PLAYER | OWNER",
  "application": {
    "applicationId": "...",
    "venueDraft": {},
    "representativeName": "...",
    "representativePhone": "...",
    "documentPaths": [],
    "status": "PENDING | APPROVED | REJECTED",
    "rejectReason": null,
    "submittedAt": "ISO-8601"
  }
}
```

`application` is null when no application exists. The handler rejects missing user records, inconsistent user/application states, and inconsistent role/status pairs (`OWNER` only with `APPROVED`; `PLAYER` with `NONE`, `PENDING` or `REJECTED`) rather than infer a role from client state.

### Submit or resubmit

Request:

```json
{
  "action": "SUBMIT",
  "applicationId": "client-generated UUID retained for this lifecycle",
  "venueDraft": {
    "name": "...", "address": "...", "districtId": "...",
    "location": { "latitude": 10.77, "longitude": 106.66 },
    "phone": "...", "courtCount": 5, "openTime": "0530", "closeTime": "2230",
    "photoPaths": ["uid/applicationId/filename.webp"]
  },
  "representativeName": "...",
  "representativePhone": "...",
  "documentPaths": ["uid/applicationId/filename.jpg"]
}
```

The function validates all applicant-owned fields and verifies every object path starts with the authenticated UID and supplied application ID. `NONE` requires the application document not to exist, then atomically creates `ownerApplications/{applicationId}` and changes `users.ownerStatus` to `PENDING`; `users.role` remains unchanged. `REJECTED` requires the same existing application ID/document owned by the UID, then atomically updates applicant fields, sets application status `PENDING`, refreshes `submittedAt`, clears `rejectReason`, and sets user status `PENDING`. Account `PENDING` and `APPROVED` reject competing OWNER_ONBOARDING submissions; additional venue submissions follow the separate contract below. A retry of the exact committed payload/application ID returns the already-committed current state. A different payload or lifecycle race returns HTTP 409 `APPLICATION_CONFLICT`; callers refresh status and retain their draft.

Application IDs are generated once per new lifecycle and persisted with the local draft. Rejected resubmission reuses its document ID. After owner revocation, a new lifecycle receives a new ID. The server verifies ID format and lifecycle preconditions; document identity is not an authorization credential.

## `owner-docs` action `SIGN_UPLOAD`

Request:

```json
{
  "action": "SIGN_UPLOAD",
  "applicationId": "...",
  "fileName": "business-license.jpg",
  "contentType": "image/jpeg",
  "sizeBytes": 12345
}
```

The server permits only JPEG/PNG/WebP and sizes from 1 through 2,097,152 bytes. For `ownerStatus=NONE`, no application with this ID may already exist. For `REJECTED`, the ID must identify the applicant's current rejected document. It generates an opaque object name under `{uid}/{applicationId}/` and returns `{ "path": "...", "signedUrl": "...", "token": "..." }`. The signed upload is single-use/non-upsert. The app stores only `path`; an uploaded file is considered attached only after upload succeeds.

Private `owner-docs` staging contains both evidence and venue photos before review. Feature 120 promotes venue photos to `venue-photos` during approval. The Edge Function does not allow uploads for `PENDING` or `APPROVED` applications.

## `owner-docs` action `SIGN_DOWNLOAD`

Request:

```json
{ "applicationId": "...", "path": "uid/applicationId/file.jpg" }
```

The server loads the application and verifies that the requested path is in `documentPaths`. It returns a private signed URL with at most 300 seconds lifetime to the applicant or a caller whose verified Firebase `appRole` is `ADMIN`. It never signs venue photo paths or arbitrary object paths. On URL expiry, the app requests a fresh URL.

## Cleanup boundary

The app may request deletion for its own unreferenced staging paths after cancellation or replacement. The daily `owner-docs-sweeper` job removes objects older than 30 days after checking application documents, draft photos and legacy venue photo references. A submission may reuse previously referenced files of any age. Newly referenced files need at least five minutes before the cleanup cutoff to accommodate the Firestore transaction. Feature 011's retryable `deleteOwnerData` step removes the UID's applications and `owner-docs/{uid}/` prefix. Approval and rejection retain private evidence.

## Approval integration

Feature 120 remains the only reviewer and only owner-role grantor. Its approval path promotes venue photos first, then atomically creates `venues/{applicationId}` and updates application/user Firestore documents, then updates the Firebase custom claim and sends the Feature 100 notification. Each post-transaction operation must be retry-safe. Feature 110 does not call approval or create a venue. Feature 111 only opens after a server refresh confirms `APPROVED`/`OWNER`.

## Storage configuration

`owner-docs` is private with allowed MIME types JPEG/PNG/WebP and 2 MiB object limit. Download signed URLs expire after five minutes. Upload tokens are single-use/non-upsert and their lifetime follows the configured Supabase Storage signed-upload behavior. No new collection, index or Android dependency is needed; the backwards-compatible purpose discriminator distinguishes application lifecycles. Bucket object paths and all request fields are validated server-side.


## Additional venue request contract

SUBMIT and owner-docs SIGN_UPLOAD include purpose: VENUE_ADDITION; omitted purpose defaults to OWNER_ONBOARDING. Require OWNER claim plus active current OWNER/APPROVED profile. Recheck applicant ownership, immutable purpose and rights inside submission/review transactions. New UUID creates a PENDING application; REJECTED reuses the same ID and clears previous reason/review metadata. Exact repeated requests are idempotent. Pending/approved applications cannot be edited.
STATUS with purpose VENUE_ADDITION and optional applicationId returns global ownerStatus/role plus only the requested owned application, or null for an unused draft ID. LIST with purpose VENUE_ADDITION returns all owned additions newest first, without an invented count limit. Missing purpose in legacy data means OWNER_ONBOARDING.
Additional approval creates venues/{applicationId} once and updates application/notification only; rejection updates application/reason/notification only. Neither changes user profile nor merges claims. RECOVER_CLAIMS on an addition is a no-op. Revoked applicant rights deny pending addition approval.


## Feature 100 — quyết định đã duyệt 23/11/2026

D2-W1: kết quả duyệt/từ chối enqueue job cạnh UUID inbox trong source transaction theo applicationId/submittedAt/decision. Không đổi API/status hoặc claim recovery. Chỉ dùng approved current-recipient gate; OWNER_REVOKED identity và purpose-aware Android result routing còn chờ contract riêng.

Nguồn: [backend decision package](../../100-notification/backend-decision-package.md). Chưa deploy hoặc migration dữ liệu thật.
