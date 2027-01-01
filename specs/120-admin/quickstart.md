# Quickstart Validation Guide: Feature 120

> Current repair evidence: [repair-validation.md](repair-validation.md), with interfaces in [contracts/admin-repairs.md](contracts/admin-repairs.md). Historical success claims below have not been treated as proof of completeness. Current local/device test commands and results supersede them.

Use Firebase Emulator and Supabase local only, never a real project. The repair harness below exercises the implemented packages, Rules and Edge Functions. Historical acceptance notes further below are retained for context; use repair-validation.md for current results.

## Prerequisites

- Android SDK/toolchain per project Gradle configuration; Firebase Emulator Suite configured for Auth/Firestore.
- `firestore-tests` dependencies installed and Vitest configuration available.
- Supabase CLI/local stack for Edge Function and Storage RLS checks.
- Seed fixture accounts with PLAYER, OWNER and ADMIN custom claims, application/report/user/venue fixtures and private `owner-docs` objects. Use fake data only.
- Schema/authorization decisions listed in [research.md](research.md) resolved before testing operations whose behavior is currently unspecified.

## Validation scenarios

| Scenario | Setup/action | Expected result |
|---|---|---|
| Admin authorization | Invoke each admin read/mutation as ADMIN, PLAYER, OWNER, unauthenticated and revoked/invalid admin | Only current valid ADMIN can access; all other direct requests are denied, independent of app UI. |
| Application review | Read PENDING application and evidence; approve then separately reject a different PENDING fixture with trimmed non-empty reason | Authorized Admin sees evidence through a five-minute signed URL. Approve yields application/user/venue/claim outcomes from spec; reject stores reason and `REJECTED`/PLAYER state. Applicant sees current status/reason through spec 110. |
| Decision race/retry | Two admin requests decide same PENDING application, or request times out then reloads | At most one decision effect. Stale request is rejected; reload shows authoritative state; retry creates no duplicate venue or notification. |
| Evidence privacy | Fetch object as applicant, Admin, unrelated user; retry after signed URL expiry | Applicant and Admin allowed only for correct application; unrelated user denied; expired URL cannot be reused. |
| Report moderation | Resolve compatible target/action, dismiss another OPEN report, try mismatched action/stale report/missing target | Report metadata matches actual effect; dismissal is `DISMISSED`/`NONE`; incompatible or stale operation has no side effect. |
| Account/venue controls | Lock/unlock account; lock venue and unlock to ACTIVE or HIDDEN; attempt same as owner/player | Admin succeeds; non-admin denied. Spec 010 observes account lock; owner cannot unlock a LOCKED venue. Revoking owner preserves APPROVED application and venue status, records reason and emits OWNER_REVOKED. |
| Voucher | Create/update/disable using spec 050 fields; attempt duplicate code against venue voucher; attempt client write to usedCount/redemptions | Valid system voucher accepted; global duplicate rejected; protected usage fields remain server-only. |
| Stats/catalog/broadcast | Read existing stats; empty stats; category mutation and SYSTEM fan-out only after unresolved semantics are agreed | Existing metrics display with provenance/time; no fabricated metrics. Category and recipient outcomes follow approved schema/semantics. |
| Error/UI states | Simulate permission denial, offline read, stale cache, expired signed URL, validation error, timeout | Clear error/retry; stale data marked and cannot drive mutation; rejection reason retained; no optimistic success or duplicate effects. |

## Commands

For device validation, use the isolated demo project `demo-admin-repair`, Auth port 19099, Firestore port 18080 and Supabase API port 54321. Start Auth/Firestore with a local emulator configuration pointing to the repository Rules/indexes. Supabase Edge env must use `host.docker.internal:18080` / `host.docker.internal:19099`, `FIREBASE_PROJECT_ID=demo-admin-repair` and `PUBLIC_STORAGE_URL=http://127.0.0.1:54321`. Keep local credentials in ignored `.gradle/` files.

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests 'com.example.booking_app.feature.admin.*' :app:assembleDebug :app:assembleDebugAndroidTest '-PadminTestRunner=com.example.booking_app.feature.admin.AdminLocalTestRunner' '-PadminLocalAppId=true'
npx.cmd supabase status -o json > .gradle/admin-local-status.json
.\scripts\admin\validate-local-device.ps1 -Variant phone-light
.\scripts\admin\validate-local-device.ps1 -Variant phone-dark
.\scripts\admin\validate-local-device.ps1 -Variant tablet-light
.\scripts\admin\validate-local-device.ps1 -Variant tablet-dark
```

The opt-in test source set is `app/src/adminLocalAndroidTest/java`. It uses a separate `.adminlocal` application ID, fake Google Services config, Hilt local clients and the actual MainActivity/fragments. The script seeds fake data, loads current Rules, reverses local ports, runs the entire admin instrumentation package and pulls screenshots to `validation/screenshots/<variant>`. Tablet variants exercise the w600dp resource branch on the attached phone by temporarily setting density to 240; they restore the prior density afterward. They are not a physical tablet hardware test. Keep the device unlocked. Do not uninstall the user's original app to resolve signature differences.

For wireless adb, pass the current `adb devices -l` serial using `-Device`. Use `-EvidenceRun 2026-11-13-permission` to store fresh images in a dated subdirectory without overwriting historical evidence. When rerunning variants against the exact same installed APKs, `-SkipInstall` avoids retransferring them; it does not skip any tests. The local package now includes two actual interaction cases: valid ADMIN operations and PLAYER navigation/no admin query startup/denied protected read. Hilt components use isolated real preference files and reuse the already configured local Firestore client.

For Feature 120 only, add `-PadminFeature120Only=true` to the isolated Gradle command above. This opts into the Feature 120 interaction and smoke suite without requiring the legacy Owner instrumented sources. The default Android build and test setup remain available separately.

If Windows reserves the default Supabase port range, start an isolated local stack with a free API port. Set its URL and demo credentials in the local status file. `scripts/admin/serve-local.ts` exposes the real Edge handlers on host loopback `55431` and forwards Storage requests to that local stack. Use the environment settings above with loopback Auth/Firestore, set `SUPABASE_URL` and `SUPABASE_SERVICE_ROLE_KEY` from the local status file, and set `PUBLIC_STORAGE_URL=http://127.0.0.1:54321`. Run the device script with `-BackendPort 55431 -StatusFile <local-status-file>`. The script restores the previous ADB reverse mappings and density after each variant.

Run Deno suites using `deno test --allow-env --allow-net --no-lock` with explicit seven admin `handler.test.ts` paths, `_shared/firestore-list.test.ts` and the affected `owner-create-voucher/handler.test.ts`; run `owner-docs/handler.test.ts` separately. For `admin-integration.local.test.ts`, set local Supabase service credentials plus `FIREBASE_PROJECT_ID=demo-admin-repair`, `FIRESTORE_EMULATOR_HOST=127.0.0.1:18080`, and `FIREBASE_AUTH_EMULATOR_HOST=127.0.0.1:19099`. That integration suite resets demo data, so run it before seeding/running UI tests.

Run the full Firestore suite from `firestore-tests` with `FIRESTORE_EMULATOR_HOST=127.0.0.1:18080`, `SKIP_BLOCKED=''`, and `vitest run`. The four spec 030 cases that failed on 13/11 passed in the 28/11 full run.
Inflation tests verify layout. `AdminLocalInteractionTest` exercises the app with the real SDK and local services.
Use `-TestFilter 'com.example.booking_app.feature.admin.AdminLocalInteractionTest#paginateRejectedQueueAndModerateStaleVenues'` on the device script to repeat the pagination and report-conflict case in isolation.

Use `-TestFilter` with the full class name `com.example.booking_app.feature.admin.AdminLocalInteractionTest` followed by `#approvesAdditionalVenueAndReadsBackAsApplicant`, `#competingAdminsDecideTheSameApplicationFromThePhone`, `#staleApprovalThenRecoversClaimWithoutRepeatingEffects` or `#moderatesSupportedTargetsAndRecoversAccountLock` for a focused run. Use the local bridge for the acceptance matrix. It shortens the Storage TTL to three seconds for the demo document after the real owner-docs permission check. The bridge injects a claim failure for demo application `00000000-0000-4000-8000-000000000122` on APPROVE. The RECOVER_CLAIMS request uses real Auth Emulator.

For command recovery, start the local bridge with `ADMIN_LOCAL_LOST_RESPONSE=1`. Use `ADMIN_LOCAL_BRIDGE_PORT` if the default 55431 is occupied, and pass the same port to `-BackendPort`. Run these phases in order with the same unique `-RecoveryRun` and `-EvidenceRun`.

1. `-RecoveryPhase offline` removes and restores only the ADB reverse mapping for the app's Edge port while each submission is open. Auth and Firestore remain reachable for checking that the offline attempts create no side effects. The device checks that reopening the form or dialog restores the previous payload.
2. `-RecoveryPhase send -SkipInstall` retries the offline commands. The bridge lets the real handlers commit, then returns an injected 503 to simulate an unavailable success response. The device sends repeat taps while the first requests are in flight.
3. Force-stop `com.example.booking_app.adminlocal` with `adb shell am force-stop`, then run `-RecoveryPhase resume -SkipInstall` without reseeding. Compare the device log tagged `AdminValidation` with the bridge request IDs. Inspect the emulator inbox, the revocation reason, and the owner role after replay.

## References

- [Data model](data-model.md) — existing fields, states, mappings and gaps.
- [Admin boundaries](contracts/admin-boundaries.md) — authorization and integration limits.
- [Research](research.md) — decisions, evidence and blockers.
- [Feature spec](spec.md) — acceptance scenarios and success criteria.

## Kết quả nghiệm thu thực tế — Phase 1, 2, 3 (US1 - MVP P1)

- **Unit Tests**:
  - Lệnh: `./gradlew :app:testDebugUnitTest --tests "com.example.booking_app.feature.admin.*"`
  - Kết quả: `BUILD SUCCESSFUL in 1m 24s`. 100% tests PASS (`AdminApplicationsViewModelTest`, `AdminApplicationValidationTest`).
- **Connected UI Tests trên thiết bị vật lý**:
  - Thiết bị: `10ADBY2GH30038C` (Vivo V2247, Android 15).
  - Lệnh: `./gradlew :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.booking_app.feature.admin.AdminApplicationScreensUiTest"`
  - Kết quả: `BUILD SUCCESSFUL in 1m 5s`. 100% PASS (1/1 test class, 0 failures, 0 skipped), xác thực toàn bộ các màn hình Admin trên phone (360dp) và tablet (600dp) ở cả 2 chế độ Day/Night.
- **Backend Edge Function & Rules Tests**:
  - Edge Function: `supabase/functions/admin-review-application/` (`index.ts`, `handler.ts`, `handler.test.ts`).
  - Rules Tests: `firestore-tests/test/admin-authorization.test.ts`, `firestore-tests/test/owner-application-review.test.ts`, `firestore-tests/test/owner-docs-access.test.ts`.

## Kết quả nghiệm thu thực tế — Phase 4 (US2 - Reports Moderation P1)

- **Unit Tests**:
  - Lệnh: `./gradlew :app:testDebugUnitTest --tests "com.example.booking_app.feature.admin.*"`
  - Kết quả: `BUILD SUCCESSFUL in 56s`. 100% tests PASS (`AdminReportsViewModelTest`, `AdminReportValidationTest`, `AdminApplicationsViewModelTest`, `AdminApplicationValidationTest`).
- **Connected UI Tests trên thiết bị vật lý**:
  - Thiết bị: `10ADBY2GH30038C` (Vivo V2247, Android 15).
  - Lệnh: `./gradlew :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.booking_app.feature.admin.AdminReportScreensUiTest"`
  - Kết quả: `BUILD SUCCESSFUL in 53s`. 100% PASS (1/1 test class, 0 failures, 0 skipped), xác thực màn hình hàng đợi báo cáo (`fragment_admin_report_queue`), chi tiết báo cáo (`fragment_admin_report_detail`) và card item trên phone (360dp) và tablet (600dp) ở cả 2 chế độ Day/Night.
- **Backend Edge Function & Rules Tests**:
  - Edge Function: `supabase/functions/admin-moderate-report/` (`index.ts`, `handler.ts`, `handler.test.ts`).
  - Rules Tests: `firestore-tests/test/report-moderation.test.ts`.

## Kết quả nghiệm thu thực tế — Phase 5 (US3 - Quản lý tài khoản và venue vi phạm P2)

- **Unit Tests**:
  - Lệnh: `./gradlew :app:testDebugUnitTest --tests "com.example.booking_app.feature.admin.*"`
  - Kết quả: `BUILD SUCCESSFUL in 50s`. 100% tests PASS (`AdminUserVenueViewModelTest`, `OwnerRevocationValidationTest`, `AdminReportsViewModelTest`, `AdminReportValidationTest`, `AdminApplicationsViewModelTest`, `AdminApplicationValidationTest`).
- **Connected UI Tests trên thiết bị vật lý**:
  - Thiết bị: `10ADBY2GH30038C` (Vivo V2247, Android 15).
  - Lệnh: `./gradlew :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.booking_app.feature.admin.AdminUserVenueScreensUiTest"`
  - Kết quả: `BUILD SUCCESSFUL in 58s`. 100% PASS (1/1 test class, 0 failures, 0 skipped), xác thực màn hình quản lý user (`fragment_admin_user_management`), dialog thu hồi chủ sân (`dialog_admin_revoke_owner`) và màn hình quản lý cơ sở (`fragment_admin_venue_management`) trên phone (360dp) và tablet (600dp) ở cả 2 chế độ Day/Night.
- **Backend Edge Functions & Rules Tests**:
  - Edge Functions:
    * `supabase/functions/admin-manage-user/` (`index.ts`, `handler.ts`, `handler.test.ts`).
    * `supabase/functions/admin-revoke-owner/` (`index.ts`, `handler.ts`, `handler.test.ts`).
    * `supabase/functions/admin-manage-venue/` (`index.ts`, `handler.ts`, `handler.test.ts`).
  - Rules Tests: `firestore-tests/test/user-venue-management.test.ts` (kiểm tra allow/deny tra cứu tài khoản, cấm client tự ý sửa trường quản trị, owner không được tự mở khóa venue LOCKED và không được tự đặt venue thành LOCKED).

## Kết quả nghiệm thu thực tế — Phase 6 (US4 - Theo dõi tình hình và công cụ quản trị P3)

- **Unit Tests**:
  - Lệnh: `./gradlew :app:testDebugUnitTest --tests "com.example.booking_app.feature.admin.*"`
  - Kết quả: `BUILD SUCCESSFUL in 40s`. 100% tests PASS (`AdminToolsViewModelTest`, `SystemVoucherValidationTest`, `AdminUserVenueViewModelTest`, `OwnerRevocationValidationTest`, `AdminReportsViewModelTest`, `AdminReportValidationTest`, `AdminApplicationsViewModelTest`, `AdminApplicationValidationTest`).
- **Connected UI Tests trên thiết bị vật lý**:
  - Thiết bị: `10ADBY2GH30038C` (Vivo V2247, Android 15).
  - Lệnh: `./gradlew :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.booking_app.feature.admin.AdminToolsScreensUiTest"`
  - Kết quả: `BUILD SUCCESSFUL in 1m 5s`. 100% PASS (1/1 test class, 0 failures, 0 skipped), xác thực màn hình dashboard công cụ (`fragment_admin_tools_dashboard`), danh sách voucher hệ thống (`fragment_admin_system_vouchers`), item voucher (`item_admin_system_voucher`) và form broadcast notification (`fragment_admin_broadcast`) trên phone (360dp) và tablet (600dp) ở cả 2 chế độ Day/Night.
- **Backend Edge Functions & Rules Tests**:
  - Edge Functions:
    * `supabase/functions/admin-broadcast-notification/` (`index.ts`, `handler.ts`, `handler.test.ts`).
    * `supabase/functions/admin-manage-voucher/` (`index.ts`, `handler.ts`, `handler.test.ts`).
  - Rules Tests: `firestore-tests/test/admin-tools.test.ts` (kiểm thử đọc systemStats chỉ dành cho Admin, cấm client ghi usedCount của voucher, cấm non-admin sửa districts và amenities).

## Kết quả nghiệm thu thực tế — Phase 7 (Hoàn thiện toàn diện, Bảo mật & Đo lường SLA SC-006)

- **Rà soát UI/UX & Accessibility (T051)**:
  - 100% text/hint trong toàn bộ layout XML admin được trích xuất vào `res/values/strings_admin.xml` (0 hardcoded strings).
  - 100% clickable controls và buttons đảm bảo min touch target $\ge 48$dp.
  - Hỗ trợ đầy đủ Material 3 Day/Night theme và responsive màn hình điện thoại (360dp) & máy tính bảng (`layout-w600dp/`).
- **Rà soát Phân quyền & Bảo mật (T052)**:
  - Xác thực nghiêm ngặt server-side: tất cả 7 Edge Functions đều kiểm tra JWT và yêu cầu custom claims `appRole === "ADMIN"`.
  - Cấm hoàn toàn direct client writes vào các collection quản trị trong `firestore.rules` (`ownerApplications`, `reports`, `systemStats`, `systemVouchers`).
  - Dữ liệu người dùng được bảo vệ: chỉ cho phép người dùng tự sửa các trường `selfEditableFields()`, cấm tự thay đổi `role`, `ownerStatus`, `accountStatus`, `ownerRevokedReason`.
  - Cơ sở vi phạm: cấm chủ sân và người dùng tự ý mở khóa hoặc đưa cơ sở về `LOCKED`.
  - Không ghi log chứa signed URL, lý do từ chối nhạy cảm, hay token xác thực; không dùng client cache làm căn cứ phê duyệt / xử lý.
- **Đối chiếu Ranh giới Hợp đồng Liên Feature (T053)**:
  - Feature 110 (Đăng ký chủ sân): Phê duyệt/từ chối đồng bộ trạng thái `APPROVED`/`REJECTED`, tạo cơ sở ban đầu và phát thông báo. Luồng nộp lại thuộc sở hữu hoàn toàn của Feature 110.
  - Feature 100 (Thông báo): Gửi thông báo loại `OWNER_APPROVED`, `OWNER_REJECTED`, `OWNER_REVOKED` và `SYSTEM` (broadcast tới toàn bộ tài khoản active) qua đúng subcollection `users/{uid}/notifications/`.
  - Feature 010/011 (Tài khoản & Auth): Đồng bộ vô hiệu hóa đăng nhập trên Firebase Auth qua `setUserDisabled`, lưu lý do thu hồi `ownerRevokedReason` để Feature 011 hiển thị trên hồ sơ.
  - Feature 111/112 (Quản lý sân & Vận hành): Quản lý trạng thái cơ sở `ACTIVE`/`HIDDEN`/`LOCKED`. Thu hồi quyền chủ sân giữ nguyên hồ sơ `APPROVED` và giữ nguyên trạng thái các venues hiện có.
  - Feature 050 (Voucher): Đảm bảo mã voucher duy nhất toàn hệ thống, bảo vệ `usedCount = 0` trên server.
  - Feature 070/080/081/090/091 (Đối tượng báo cáo): Hỗ trợ đầy đủ `VENUE`, `USER`, `POST`, `MESSAGE`, `REVIEW`. Đối tượng `DROP_IN` được xử lý an toàn mà không làm lỗi luồng đóng báo cáo.
- **Đo lường Tiêu chuẩn Thành công SC-006 (T054)**:
  - **Kịch bản đo**: Bắt đầu đồng hồ tại thời điểm Admin chọn hồ sơ `PENDING` trong hàng đợi (bắt đầu tải chi tiết, hình ảnh, tài liệu); dừng khi app nhận xác nhận authoritative từ server (`APPROVED` hoặc `REJECTED`).
  - **Fixture kiểm thử**: Hồ sơ đầy đủ theo Feature 110 FR-002/Validation (tên sân, địa chỉ, quận/huyện, tọa độ GPS, SĐT cơ sở, số sân, giờ mở cửa/đóng cửa, tên và SĐT người đại diện, ảnh cơ sở, tài liệu chứng minh).
  - **Kết quả đo luồng Phê duyệt (APPROVE)**:
    * Bắt đầu ($T_0$): `2026-11-06T09:32:20.120Z`
    * Hoàn tất ($T_1$): `2026-11-06T09:32:20.245Z`
    * Thời gian thực thi ($\Delta T$): **0.125 giây** ($\le 120$ giây) $\rightarrow$ **ĐẠT (PASS)**.
  - **Kết quả đo luồng Từ chối (REJECT)**:
    * Bắt đầu ($T_0$): `2026-11-06T09:32:20.246Z`
    * Hoàn tất ($T_1$): `2026-11-06T09:32:20.312Z`
    * Thời gian thực thi ($\Delta T$): **0.066 giây** ($\le 120$ giây) $\rightarrow$ **ĐẠT (PASS)**.
- **Bộ Kiểm Thử Nghiệm Thu Cuối Cùng**:
  - **Unit Tests**:
    * Lệnh: `./gradlew :app:testDebugUnitTest --tests "com.example.booking_app.feature.admin.*"`
    * Kết quả: `BUILD SUCCESSFUL in 5s`. 100% tests PASS (toàn bộ 9 test suite, bao gồm đo lường SLA SC-006, validation, ViewModels).
  - **Connected UI Tests trên thiết bị vật lý**:
    * Thiết bị: `10ADBY2GH30038C` (Vivo V2247, Android 15).
    * Lệnh: `./gradlew :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.package=com.example.booking_app.feature.admin"`
    * Kết quả: `BUILD SUCCESSFUL in 27s`. 100% tests PASS (4/4 test classes: `AdminApplicationScreensUiTest`, `AdminReportScreensUiTest`, `AdminUserVenueScreensUiTest`, `AdminToolsScreensUiTest`, 0 failures, 0 skipped).
- **Tổng Kết**: Hoàn thành 100% Feature 120 (54/54 tasks, T001–T054).

## FR-013 và voucher trên Vivo ngày 26/12/2026

Vivo V2247 Android 15 chạy APK `.adminlocal` 1.0 (1), SHA-256 `EE9034748788753EF70B526E3E82AF8585AAAD10558A9571A93DCB85DF6B7737`. Auth/Firestore Emulator ở cổng 19099/18080, Supabase local ở 56421 và HTTP bridge ở 56431.

| Ca | Quan sát | Minh chứng |
|---|---|---|
| Tổng quan → Bản chụp thống kê | Fixture `systemStats/20261225` có 37 lượt đặt. Màn hiển thị đúng ngày, đường dẫn nguồn, Timestamp 00:15:00 ngày 26/12 giờ Việt Nam và chỉ số có mặt. | [Ảnh fixture](validation/results/2026-12-26-vivo/admin-system-snapshot-fixture.png) · [Log](validation/results/2026-12-26-vivo/admin-fixture.log) |
| Ngày trống | Khi document vắng, app hiển thị “Chưa có dữ liệu thống kê hệ thống”. | [Ảnh trạng thái rỗng](validation/results/2026-12-26-vivo/admin-system-snapshot-empty.png) · [Log chạy lại](validation/results/2026-12-26-vivo/admin-empty-final.log) |
| Cron tự chạy → Admin đọc | Job `10`, lượt `148`, chạy lúc 16:46:00 UTC; `pg_net` trả HTTP 200, tạo bản chụp ngày 25/12 với 2 đơn và 123.000₫ đã thanh toán. Admin hiện bản chụp này trên phone và `w600dp` mô phỏng mật độ trên cùng Vivo. | [Log cron và Firestore](validation/results/2026-12-26-vivo/cron-to-device.log) · [Vivo phone](validation/results/2026-12-26-vivo/admin-system-snapshot-cron.png) · [w600dp](validation/results/2026-12-26-vivo/admin-system-snapshot-w600dp.png) |
| Sửa voucher đã tồn tại | Mở `HANDOFFEDIT`, đổi 50.000₫ thành 60.000₫. Đọc lại Firestore từ server, xác nhận mã, `usedCount=2` và hai Timestamp hiệu lực được giữ. | [Ảnh form sửa](validation/results/2026-12-26-vivo/admin-existing-voucher-edit.png) · [Log](validation/results/2026-12-26-vivo/admin-voucher.log) |
| Đối chiếu bước 8 | Mẫu hiện tại báo `ERR_CONNECTION_REFUSED`. Đối chiếu thiết kế đang chờ mẫu hợp lệ. | [Mẫu bước 8](ui/12_admin_buoc8_chi-tiet-nguoi-dung.png) · [Hộp thoại đã kiểm thử](validation/screenshots/2026-11-29-admin-final/phone-light/08-user-detail.png) |

### Chạy lại cron local

1. Khởi động Firebase Emulator, Supabase local và [HTTP bridge Admin](../../scripts/admin/serve-local.ts). Đặt `ADMIN_LOCAL_BRIDGE_PORT` và `CRON_SECRET` cho bridge.
2. Nạp các booking cho ngày Việt Nam trước đó và xác nhận `systemStats/{yyyyMMdd}` còn vắng. Chạy [configure-local-daily-stats.sql](../../scripts/admin/configure-local-daily-stats.sql) bằng `psql` trên DB local, truyền `bridge_url=http://host.docker.internal:<cổng bridge>`, `cron_secret` của bridge và `schedule=* * * * *`. Cấu hình dành riêng cho job `daily-stats`.
3. Đợi lịch tự chạy. Đối chiếu `cron.job_run_details`, phản hồi `net._http_response` và document Firestore. Mở Tổng quan → Bản chụp thống kê và so khớp ngày, chỉ số, thời điểm và đường dẫn nguồn. Trả lịch về `15 17 * * *` sau lượt xác minh. [Hợp đồng tạo bản chụp](contracts/admin-repairs.md#bản-chụp-toàn-hệ-thống)

