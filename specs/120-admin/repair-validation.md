# Feature 120 repair validation — 28–29/11/2026

## Đối chiếu trước khi sửa — 28/11/2026

Baseline ở `3e511162`. Các dấu [X] cũ được đối chiếu với mã và bằng chứng 12–13/11; các điểm chịu ảnh hưởng sau merge được theo dõi ở R120-22–29.

| Yêu cầu, scenario, tiêu chí | Mã và bằng chứng có trước | Việc kiểm tra trên bản hiện tại |
|---|---|---|
| FR-001/016, SC-004, R120-16/19–21 | MainActivity, FirebaseSessionManager, admin-authorization, Rules; thiết bị 13/11 xác nhận PLAYER | Mất quyền trong khi đang ở Admin, cache/profile thiếu và gỡ listener |
| FR-002/003, US1.1, SC-003, R120-01/03/10 | AdminApplicationRepositoryImpl, owner-docs, JVM/Edge và thiết bị với hai tài liệu | Phân trang, hồ sơ bổ sung, đúng người nộp/ADMIN, tải và hết hạn signed URL |
| FR-004/005/006/007/015, US1.2–5, SC-001/002/006, R120-04/05/11 | admin-review-application, Feature 110 submit, integration trước merge | Nhánh onboarding/VENUE_ADDITION, từ chối/nộp lại, race, claim recovery, inbox/job Feature 100 và SLA bằng thao tác |
| FR-008/009, US3.1–5, R120-08/12/18 | admin-manage-user/venue/revoke-owner, tìm theo email trên điện thoại | Chi tiết có nhãn, lock/unlock Auth, UUID ở DTO Android, replay và bảo toàn hồ sơ/venue |
| FR-010/011/012, US2.1–4, SC-005, R120-03/10 | AdminReportRepositoryImpl, admin-moderate-report; các nguồn group-post/chat-action/refund-report | Kiểu và path, đối tượng mất/đã đổi, resolve/dismiss và Auth sau LOCK_USER |
| FR-013, US4.1, R120-09 | AdminToolsRepositoryImpl đọc systemStats theo ngày từ server; dailyStats chưa có Rules hoặc màn đọc | Hợp đồng đã duyệt, đọc snapshot có thật, loading/empty/retry, quyền đọc |
| FR-014, US4.2, R120-02/17 | Hai collection và UI add/edit, kiểm thử đổi tab ngày 13/11 | Validation, ngừng sử dụng/bật lại giữ ID và không làm mất tham chiếu |
| FR-014, US4.3, R120-07 | Broadcast mới dùng notification-enqueue, thử thiết bị trước migration Feature 100 | ACTIVE/LOCKED/deleting, requestId, partial failure, inbox/job và trạng thái đọc |
| FR-014a, R120-06/15 | admin-manage-voucher và voucher-uniqueness, test edit/race cũ | Feature 050 lưu Timestamp, Android đọc cả kiểu cũ và mới, phạm vi và protected counters |
| R120-13/14/17/18/20 | 11 ảnh UI hợp lệ và ảnh lỗi bước 8 đã mở trực tiếp; ảnh thiết bị 12–13/11 | Chạy lại phone/w600dp sáng/tối với cấu hình thiết bị được khôi phục |

### Các lỗi được tái hiện và sửa

| Ca lỗi | Nguyên nhân | Bản sửa và kiểm thử |
|---|---|---|
| Chỉnh voucher giữ ngày dạng chuỗi | Handler lưu nguyên dữ liệu từ JSON, còn Feature 050 đọc thời gian Firestore | Ghi Timestamp, Android đọc cả Timestamp và chuỗi cũ. Bộ ca hồi quy đỏ/xanh và tranh mã với voucher cơ sở dùng chung kiểm tra trong transaction. |
| Báo cáo thứ hai ghi lại lên nội dung đã ẩn, hoặc ghi LOCKED lên nhóm đã xóa | Handler xác nhận document tồn tại rồi ghi trạng thái dù target đã kết thúc | Bỏ qua tác động đã áp dụng, từ chối target đã xóa và cho đóng bằng NONE. Ghi handledAt kiểu Timestamp. LOCK_USER đồng bộ lại Auth từ hồ sơ hiện tại khi replay. |
| Sao chép lại ảnh sau duyệt dở trả 503 trên Vivo | Storage local trả HTTP 400 với `statusCode=409` và `KeyAlreadyExists` cho cùng khóa đích | Nhận diện đúng phản hồi trùng khóa bên cạnh HTTP 409. Các lỗi Storage khác vẫn trả 503. Ca unit tái hiện dạng phản hồi thật và bài duyệt qua app kiểm tra lại đường gọi. |
| Thiết bị chờ RecyclerView sau khi hồ sơ cuối rời tab, hoặc chọn trùng hàng lúc đổi trạng thái | Espresso chờ vùng danh sách đang ẩn và dùng text trùng trong animation RecyclerView | Chờ màn hình hàng đợi và định vị hàng theo vai trò hiển thị. Kiểm tra trạng thái Firestore thay cho việc suy ra thành công từ thao tác bấm. |
| Claim ADMIN còn trong token sau khi profile không hợp lệ | Phiên vốn chỉ nạp lại token hoặc bỏ qua profile rỗng | Đăng xuất ADMIN khi profile mất, đổi vai trò, bị khóa hoặc đang xóa. Chờ snapshot xác nhận khi cache rỗng. Có regression ở session JVM và kịch bản gỡ profile khi dashboard đang chạy. |
| Báo cáo giữ nguyên bản xem trước sau khi máy chủ từ chối thao tác | ViewModel chỉ hiển thị lỗi, không tải lại dữ liệu đọc từ server | Khi báo cáo đã đóng hoặc đối tượng đã mất, tải lại báo cáo và đối tượng. Màn hình giữ cảnh báo và chỉ còn thao tác bỏ qua nếu đối tượng đã mất mà báo cáo vẫn mở. |
| Vivo dừng khi người nộp mở Tài khoản để xem lý do từ chối | Feature 011 ép `submittedAt` về Timestamp. Hồ sơ cũ lưu chuỗi ISO và thứ tự Firestore theo kiểu dữ liệu có thể ưu tiên hồ sơ cũ hơn | Giải mã cả hai kiểu và chọn theo thời điểm. Ca JVM có cả bản cũ dạng chuỗi và bản mới Timestamp, cùng hồ sơ thêm cơ sở để kiểm tra lọc loại. [Log tái hiện](validation/results/2026-11-29-admin-extended/device-phone-light-legacy-date-red.txt) |

### Cổng kiểm thử tự động

- Firebase Rules: 33 tệp, 353/353 đạt, gồm truy cập dailyStats, validation danh mục và khóa/mở khóa venue chỉ qua server. [Log Rules](validation/results/2026-11-28-admin/rules.txt)
- Deno Edge: 79/79 đạt. Các ca kiểm tra logic dùng store giả khi suite định nghĩa fixture giả. [Log Edge](validation/results/2026-11-28-admin/edge.txt)
- Bộ tích hợp/phụ thuộc ngày 29/11 đạt 36/36. Bao gồm Firestore/Auth Emulator, Supabase Storage local, projection dailyStats, tranh mã voucher, quyền và TTL giấy tờ. Người nộp đọc đúng lý do, sửa hồ sơ rồi nộp lại với tệp đã tải lên. Giao dịch giữ vai trò PLAYER, xóa lý do quyết định cũ và từ chối quyết định theo phiên nộp trước bằng HTTP 409. Suite delivery kiểm tra job/inbox qua Emulator và tiêm lỗi gửi bằng transport giả. [Log tích hợp](validation/results/2026-11-29-admin/integration-and-dependencies.txt)
- Android JVM chọn lọc ngày 28/11 có 69 ca Admin và 16 ca session đạt. Lượt cuối chạy `lint testDebugUnitTest assembleDebug` thành công với 1.778/1.780 ca đạt. Hai ca DataStore bỏ qua theo điều kiện Windows. Lint có 0 lỗi và 864 cảnh báo. Hai ca hồi quy mới kiểm tra chọn hồ sơ ngày ISO/Timestamp và tải trạng thái mới khi report đã đóng. [Log cuối](validation/results/2026-11-29-admin-final/android-default-build-lint.txt), [tóm tắt](validation/results/2026-11-29-admin-final/android-default-summary.json) và [lượt giữa](validation/results/2026-11-29-admin/android-default-summary.json)
- Build APK cô lập và APK instrumentation trên bốn cấu hình thành công. Gradle dùng thư mục đầu ra riêng và giới hạn worker sau khi hai phiên build/lint chạy trùng làm Windows hết bộ nhớ native. [Log build cô lập](validation/results/2026-11-29-admin/android-isolated-build.txt) và [SHA-256 APK](validation/results/2026-11-29-admin/apk-sha256.txt)

### Phạm vi đã chạy trên Vivo

App kết nối Firebase Auth/Firestore Emulator bằng SDK Android và gọi handler thật qua HTTP loopback. Đối tượng trong Supabase Storage local là dữ liệu demo. Espresso chặn Intent trình duyệt và xác nhận tải byte từ hai signed URL qua HTTP. Lượt tích hợp Storage riêng xác nhận quyền và URL hết hạn.

Các hành trình ghi trên thiết bị gồm duyệt và từ chối hồ sơ, bỏ qua report, tìm và xem chi tiết người dùng, khóa/mở khóa tài khoản, thu hồi quyền chủ sân, khóa/mở khóa cơ sở, thêm tiện ích, gửi SYSTEM và tạo voucher theo phần trăm. Kiểm thử đọc lại dữ liệu ghi, quyền OWNER/PLAYER, inbox và trạng thái điều hướng sau khi profile ADMIN bị gỡ. Thống kê cơ sở lấy từ booking demo do job tính. Test đẩy đồng hồ của job sang ngày hôm sau để tạo snapshot cho ngày được chọn trong UI.

### Lượt chạy lại ngày 29/11/2026

- Phone tối và w600dp sáng ngày 28/11 cùng ghi nhận `AmbiguousViewMatcherException` lúc đổi trạng thái khóa. Hàng trước và sau khi đổi trạng thái cùng mang tên người dùng trong lúc RecyclerView chạy animation. Test ngày 29/11 chọn theo email và badge trạng thái ở cùng hàng. [Log phone tối](validation/results/2026-11-28-admin/device-previous-phone-dark.txt), [log w600dp sáng](validation/results/2026-11-28-admin/device-previous-tablet-light.txt)
- Form voucher đưa ví dụ ISO ra một khối hướng dẫn riêng với nhãn ngắn, nên ví dụ đọc được trên màn hẹp. Danh mục có thông báo khi chưa có mục, nút tải lại khi lỗi và hàng bấm rộng. AAPT phát hiện style chưa khai báo của nút tải lại, sau đó build thành công khi dùng style viền hiện có của theme. [Ảnh voucher](validation/screenshots/2026-11-29-admin/phone-light/12-voucher-validation-fields.png), [log lỗi resource](validation/results/2026-11-29-admin/android-resource-red.txt), [build APK cuối](validation/results/2026-11-29-admin/android-isolated-build.txt)
- Bài thiết bị đọc lại Firestore khi ngừng sử dụng và bật lại tiện ích. Màn thống kê hiển thị số liệu ngày có snapshot và hiện thông báo khi chọn ngày trống. [Thống kê có dữ liệu](validation/screenshots/2026-11-29-admin/phone-light/09-venue-stats.png), [thống kê rỗng](validation/screenshots/2026-11-29-admin/phone-light/09-venue-stats-empty.png)
- Vivo V2247 chạy đạt 7/7 ca ở từng cấu hình phone sáng, phone tối, w600dp sáng và w600dp tối. Tổng cộng 28 ca gồm 12 lượt thao tác dùng SDK thật và 16 ca kiểm tra layout, với 76 ảnh. Các cấu hình w600dp dùng density 240 trên cùng điện thoại. Sau kiểm thử, thiết bị về density 440, giao diện hệ thống sáng và không còn USB reverse thử nghiệm. [Manifest ảnh](validation/screenshots/2026-11-29-admin/manifest.json), [log thiết bị](validation/results/2026-11-29-admin/) và [thiết lập sau kiểm thử](validation/results/2026-11-29-admin/device-settings-after.json)
- Mỗi ca duyệt hoặc từ chối kiểm tra thời gian từ lúc chọn hồ sơ đến khi app hiện hàng đợi sau xác nhận. Các mốc lưu được khoảng 16,5 giây cho duyệt và 2,1–2,3 giây cho từ chối, trong giới hạn 120 giây của SC-006. Kiểm tra cuối qua Emulator xác nhận hồ sơ, claim, inbox, nguồn thống kê, report và kiểu Timestamp của voucher. [Mốc thời gian](validation/results/2026-11-29-admin/review-timing.txt) và [dữ liệu demo sau thao tác](validation/results/2026-11-29-admin/demo-database-after.json)
- Bài Vivo riêng xác nhận hàng đợi tải tiếp sau hồ sơ thứ 30. App xử lý báo cáo cơ sở hợp lệ bằng `LOCK_VENUE`. Khi cơ sở bị xóa hoặc chuyển `DELETED` sau khi đã mở báo cáo, server từ chối với 404/409, hiển thị lại trạng thái hiện hành và cho bỏ qua. Test đọc lại `status`, `action`, `handledBy` và `handledAt` Firestore. [Log](validation/results/2026-11-29-admin-extended/device-phone-light-focused.txt), [ảnh hàng đợi](validation/screenshots/2026-11-29-admin-extended/phone-light/13-queue-second-page.png) và [ảnh báo cáo](validation/screenshots/2026-11-29-admin-extended/phone-light/14-moderation-conflicts-completed.png)
- Vivo chạy lại ca người nộp sau khi sửa lỗi kiểu ngày. Người nộp thấy cùng lý do trong Tài khoản và inbox, sửa tên cơ sở, gửi lại và thấy trạng thái chờ duyệt. Firestore trả `PENDING`, lý do cũ đã xóa và claim vẫn `PLAYER`. Lượt giữa bị dừng vì Espresso tìm text cũ sau khi đổi giá trị trường. Chuyển thao tác sửa sang bộ chọn ID đã kiểm tra trước đó. [Log ca đạt](validation/results/2026-11-29-admin-final/device-resubmit-focused.txt), [ảnh nộp lại](validation/screenshots/2026-11-29-admin-final/phone-light/15-applicant-resubmitted.png) và [log bộ chọn lỗi](validation/results/2026-11-29-admin-extended/device-phone-light-venue-input-red.txt)
- APK cuối trên Vivo đạt 8/8 ca ở mỗi cấu hình sáng/tối và phone/w600dp. 32 lượt gồm 16 lượt thao tác với SDK thật và 16 ca kiểm tra layout. Lưu 88 ảnh với SHA-256, log thao tác và dữ liệu demo đọc lại sau lượt cuối. Thiết bị trở về density 440, giao diện hệ thống sáng và không còn USB reverse thử nghiệm. [Ảnh và manifest](validation/screenshots/2026-11-29-admin-final/manifest.json), [log](validation/results/2026-11-29-admin-final/), [dữ liệu demo](validation/results/2026-11-29-admin-final/demo-database-after.json) và [thiết lập thiết bị](validation/results/2026-11-29-admin-final/device-settings-after.json)

### Phần còn thiếu bằng chứng

- Nhánh hồ sơ thêm cơ sở, nhánh mở khóa cơ sở về HIDDEN và kiểm tra signed URL hết hạn đã có ca tích hợp. Chưa có thao tác tương ứng trên điện thoại.
- Bài trên điện thoại kiểm tra resolve, dismiss và target cũ của báo cáo VENUE. Quyền và thao tác trên từng nguồn report còn lại cần thêm hành trình thiết bị.
- R120-30 theo dõi offline, timeout, bấm lặp và phục hồi sau khi tiến trình bị hủy. Broadcast và thu hồi owner giữ requestId trong ViewModel khi thử lại cùng dữ liệu. Bằng chứng backend bao phủ cạnh tranh giao dịch, replay, đồng bộ claim và lỗi từng lô. Push FCM dùng transport giả trong kiểm thử delivery.
- Thiếu artboard hợp lệ cho bước 8. Hộp thoại chi tiết dùng thành phần Material của dự án. [Ảnh chi tiết người dùng](validation/screenshots/2026-11-29-admin/phone-light/08-user-detail.png)
- Supabase local có lịch `daily-stats` lúc 00:15 theo giờ Việt Nam. Bộ tích hợp gọi worker và đọc lại projection. Chưa theo dõi một lần lịch tự kích hoạt theo đồng hồ. [Lịch local](validation/results/2026-11-29-admin/daily-stats-local-cron.txt)

## Bằng chứng lịch sử 12–13/11/2026

Latest investigation and fresh physical-device results (13/11): [PERMISSION_DENIED report](permission-denied-2026-11-13.md), covering R120-19–R120-21. JVM: 129 pass / 2 existing Windows skips; Edge: 40 pass; local integration: 3 pass; Firestore: 223 pass / 4 unchanged spec 030 failures; device: 24/24 pass, 60 new screenshots. Original production-account rights/active hosted Rules are not verified or changed.

Status: repair implementation and requested local validation recorded. The full Firestore suite still has the four pre-existing spec 030 failures; step 8 design acceptance is blocked by its invalid reference. This report supersedes historical claims of 100% completion in quickstart/tasks; reviewer checklist markers are unchanged.

## Observed regression failures before repairs

- JVM: duplicate decision submission; rejection draft/signed URL state leaking between selected applications; invalid voucher dates/negative amounts (3 failures in 60 tests).
- JVM category regression: requesting amenities called `districts` (MockK verification failure).
- JVM queue regression: selected status/page window never reached the repository.
- Edge: approve retry returned success despite Auth failure; REJECT retry compared REJECT with REJECTED; Invalid Date accepted; list stopped after one page (4 failures).
- Edge: partial broadcast retry included users without ACTIVE status and repeated effects; revoked ADMIN claim reached application lookup; email lookup lost user identity/email; PERCENT contract rejected; missing submission version still decided a PENDING application; reopening a completed application had no claim recovery action; voucher UPDATE unsupported.
- Emulator voucher race with a barrier: both system and venue creation returned 200 for the same code before shared transaction; after repair the same test returns one 200 and one 409.
- First real device run: signed downloads/approval/moderation executed against local services; Espresso failed at the clipped “Đã đóng” button (less than 90% visible). Four inflation tests passed despite this failure. Device screenshots also exposed the remaining sample “2 days”/“00:15” text and empty sample-history section; these were removed and the report header/filter layout corrected before rerun.
- R120-17: device assertion failed before the hint repair: expected “Thêm tiện ích mới”, actual TextInputLayout hint “Thêm khu vực mới”. Original overlap screenshot and the red run are retained in validation/regressions and validation/results/admin-hint-red-device.txt. The hint now belongs to TextInputLayout and is restored from the selected category.

## Repair trace

| Tasks | Regression / integration evidence |
|---|---|
| R120-01, 04, 05, 10, 11 | AdminApplicationsViewModelTest; admin-review-application/handler.test.ts; owner-docs/handler.test.ts; admin-integration.local.test.ts; actual signed-download/review device flow. |
| R120-02, 03 | AdminCategoryRoutingTest, AdminQueueRepositoryTest, category/status tests in AdminApplicationsViewModelTest and AdminToolsViewModelTest; local category edits and live APPROVED/closed queues. |
| R120-06, 15 | AdminVoucherRepairTest, SystemVoucherValidationTest; admin-manage-voucher/handler.test.ts; owner-create-voucher/handler.test.ts; local shared-transaction barrier race. |
| R120-07 | _shared/firestore-list.test.ts; admin-broadcast-notification/handler.test.ts; local >300 recipients, injected second-batch failure, repeat delivery and preserved read state. |
| R120-08 | admin-manage-user/handler.test.ts: name/email/phone, filters/cursors/sanitization and exact email beyond scan window; real device email search. |
| R120-09 | AdminStatsRepositoryTest, AdminToolsViewModelTest; current-date systemStats fixture and source/time screenshots. |
| R120-12, 13, 17 | AdminLocalInteractionTest; regression screenshots; comparison notes in validation/README.md. |
| R120-16 | admin-current-profile.test.ts; stale-profile Edge regression in admin-review-application/handler.test.ts. |

Tests live under app/src/test/java/com/example/booking_app/feature/admin, app/src/adminLocalAndroidTest/java/com/example/booking_app/feature/admin, supabase/functions and firestore-tests/test. R120-14 records the full run results below. Markers in tasks.md summarize this evidence; they are not a substitute for it.

## Recorded runs

| Validation | Result / evidence |
|---|---|
| Reviewer checklist | requirements.md: 16 checked, 0 unchecked. Read-only. |
| Seven admin Edge suites plus shared list and affected owner-create-voucher | Latest completed run: 39 passed, 0 failed: 36 admin, 1 shared list, 2 owner-create-voucher (`.gradle/admin-edge-final.log`). |
| owner-docs endpoint | 1 passed, covering applicant/current admin/privacy/TTL and client-facing Storage URL (`.gradle/admin-owner-docs-test.log`). |
| Full Firestore suite | 223 passed, 4 failed, 26 files / 227 tests (`.gradle/admin-firestore-final.log`). New regression: stale ADMIN claims rejected after role revocation/lock/deletion. Four failures are unchanged spec 030 court-detail: VD-1b, VD-3, VD-4, VD-10. No skips or expectation changes. Existing allow fixtures now seed real ACTIVE ADMIN profiles. |
| Local Firebase + Supabase Storage | 3 integration tests passed (`.gradle/admin-integration-all.log`): decisions/claims/retry/race, user/venue/revoke/moderation/voucher/broadcast; simultaneous voucher writers; both signed documents/download/privacy/expiry/retry. |
| Real HTTP local Edge to Emulator | Passed (`.gradle/admin-http-smoke.mjs`), using demo-admin-repair only. |
| Full admin JVM + APK/instrumentation build | 68 JVM tests passed across 12 suites; APK/test APK build passed (`.gradle/admin-isolated-final-build.log`). Pre-fix red runs are separate and not reported as acceptance passes. |
| Default build configuration | compileDebugAndroidTestKotlin and all 68 admin JVM tests passed with the normal runner and without local opt-in flags (`validation/results/admin-default-build.txt`). |
| Attached device | Vivo V2247, serial 10ADBY2GH30038C, Android 15. Final phone-light, phone-dark, tablet-light and tablet-dark: 5/5 each, 0 failures/skips. Across the four runs: 4 actual interaction tests and 16 inflation smoke tests. All 56 screenshots were pulled. Hilt test application and Firebase/Supabase DI use local services only. |

Captured test/build output is retained in [validation/results](validation/results); JVM suite totals are in [admin-jvm-suites.json](validation/results/admin-jvm-suites.json). Device runs: [phone light](validation/results/admin-device-phone-light.txt), [phone dark](validation/results/admin-device-phone-dark.txt), [tablet light](validation/results/admin-device-tablet-light.txt), [tablet dark](validation/results/admin-device-tablet-dark.txt).

## UI evidence and known differences

- Valid wireframes 1–7 and 9–12 are the comparison sources. Step 8 is missing design evidence (connection error).
- Added required full date/timezone and usage-limit inputs to voucher form; wireframe 12 omits them.
- Added a reachable venue-management action to tools and an explicit claim-recovery action on decided application details.
- Stats totals are labelled according to stored fields; the wireframe's new-user/active-venue/drop-in metrics cannot be inferred from totals. Sample recent history is removed because there is no authoritative source contract for it.
- Category venue counts are omitted when no count source exists; sortOrder is not a count.
- Instrumentation inflation classes are smoke checks only. They do not establish an end-to-end pass. The separate actual interaction tests passed against local services.
- Comparison notes and remaining typography/icon/spacing differences are documented in [validation/README.md](validation/README.md). The unsupported unlock-notification sentence was removed in R120-18 on 13/11; prior screenshots still show the old copy. No unlock notification is claimed as implemented; FR-009 defines no such event. A dedicated user-detail artboard is still missing.
- Screenshots: [phone light](validation/screenshots/phone-light), [phone dark](validation/screenshots/phone-dark), [tablet light](validation/screenshots/tablet-light), [tablet dark](validation/screenshots/tablet-dark). [Manifest](validation/screenshots-manifest.json) records dimensions/checksums. Tablet variants exercise w600dp at 720 dp on the same physical phone using a temporary density override, not physical tablet hardware. No independent dark/tablet canvas PNG baselines are supplied; comparison uses the valid source structure and responsive rendering, not pixel-equivalence claims.

## Environment notes

- All mutation tests use demo Firebase Emulator and Supabase local. No deployment or hosted-project mutation.
- Supabase analytics/logflare was unhealthy. Local stack ran with logflare, vector, studio, realtime and imgproxy excluded; Auth/API/Storage/Edge services needed by these tests are running.
- Windows Bash/SDK sandbox restrictions required approved execution outside the sandbox. Git Bash prerequisite resolved the explicitly selected specs/120-admin; no feature-state/checklist rewrite.
- No before/after implementation extension hooks are registered (`.specify/extensions.yml` absent).
- Existing Vivo app signing differs from the validation APK. It is preserved. Device validation uses a separate `.adminlocal` application ID, fake demo Google Services configuration, and Hilt test DI. No uninstall/replacement of the existing app is authorized or performed.
- Final device check confirmed physical density 440 with no override and the original package still installed. Only the isolated `.adminlocal` application was force-stopped after collecting evidence; its APKs remain available for reruns.
- A first redirected final phone-light command reported adb's successful pull progress as a PowerShell native error after 5/5 tests had passed and all images had transferred. The script now captures progress as text and checks the actual adb exit code. The final phone-light rerun and the other final variants completed with exit code 0. Gradle's JVM sharing warning is printed on stderr; BUILD SUCCESSFUL and the 68-test XML results determine test status, and the default build command also completed with exit code 0.

## Follow-up 2026-11-13 — R120-18

Removed the unlock footer's unsupported owner-notification promise; retained the admin-only restriction. No backend notification behavior was added. `node --test scripts/admin/unlock-copy.test.cjs` first failed against the old resource (1 failure), then passed after correction (1 pass, no skips). It checks the wording and the unlock dialog's resource reference. Red/green output is retained under validation/results/admin-unlock-copy-*.txt.

Android `:app:processDebugResources` passed (39 seconds); output is retained in validation/results/admin-unlock-copy-resources.txt.

At the time of the text-only follow-up, no adb device was attached; the earlier 56 screenshots were preserved as historical evidence. That device blocker was later resolved by the physical-device investigation linked above, which produced 60 fresh screenshots and rechecked the corrected footer. Step 8 remains missing a valid design; reviewer checklists and court-detail.test.ts remain unchanged.
