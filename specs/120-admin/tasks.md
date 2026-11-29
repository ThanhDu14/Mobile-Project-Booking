# Tasks: Quản trị và kiểm duyệt (Feature 120)

> Kiểm chứng hiện hành: [repair-validation.md](repair-validation.md). Các dấu [X] T001–T054 và các gate “100% resolved” bên dưới là ghi nhận lịch sử, không phải bằng chứng nghiệm thu cho đợt sửa 2026-11-12. Theo dõi R120-01…R120-16 ở cuối file; checklist reviewer giữ nguyên.

**Input**: `specs/120-admin/spec.md`, `plan.md`, `research.md`, `data-model.md`, `contracts/admin-boundaries.md`, `quickstart.md`, Constitution 1.2.0, database README và assignment guide.

**Tổ chức**: Theo bốn User Stories của spec. Các task backend, Rules, Storage và test chỉ thuộc Feature 120 và phần được giao cho nhóm D; không sửa code/tài liệu sở hữu của Feature 010/011/050/100/110/111/112/070/080/081/090/091.

**Quy ước**: Các path là đích triển khai theo `plan.md`; chưa khẳng định file/thư mục đã tồn tại. Không tạo schema, trạng thái, endpoint hay nghiệp vụ ngoài các quyết định được duyệt. Task có ghi “gate” phải chờ hợp đồng tương ứng được chốt.

## Phase 1: Setup và hợp đồng triển khai

**Purpose**: Chốt các dependency gates và thiết lập bề mặt kiểm thử; các mục chưa có hợp đồng không được tự triển khai.

- [X] T001 [P] Xác nhận Feature 120 chỉ triển khai trong `app/src/main/java/com/example/booking_app/feature/admin/{ui,data,domain}/`, `app/src/main/res/`, `app/src/test/java/com/example/booking_app/feature/admin/`, `app/src/androidTest/java/com/example/booking_app/feature/admin/`, `firestore.rules`, `firestore-tests/test/`, `supabase/functions/` và phần Storage RLS cần thiết trong `supabase/migrations/` theo `specs/120-admin/plan.md`.
- [X] T002 Chốt trước implementation hợp đồng xác thực Edge Function, thu hồi/refresh claim `appRole`, kiểm tra tài khoản hợp lệ và boundary Rules; ghi quyết định trong tài liệu hợp đồng được chủ sở hữu duyệt trước khi triển khai `firestore.rules` và `supabase/functions/`.
- [X] T003 Chốt trước implementation cách nhất quán/idempotency/recovery giữa Firestore, Firebase Auth custom claims, tạo venue và notification cho duyệt/từ chối/thu hồi; không thêm field/outbox nếu chưa được phê duyệt, tham chiếu `specs/120-admin/contracts/admin-boundaries.md`.
- [X] T004 Chốt schema/validation CRUD của `districts` và `amenities`, field/metrics/time provenance của `systemStats` và `venues/{venueId}/dailyStats`, cách phân trang/tìm kiếm, và nghĩa “tài khoản đang hoạt động” cho broadcast; dependency owners gồm Feature 010, 100, nhóm D và database owner, tham chiếu `docs/design/database/README.md`.
- [X] T005 Dependency gate: xác nhận nguồn dữ liệu, quyền đọc từ Feature 120 và hợp đồng target detail/action với owners của Feature 070 (`REVIEW`), Feature 080/081/112 (`DROP_IN`), Feature 090 (`POST`), Feature 091 (`MESSAGE`), Feature 010 (`USER`) và Feature 111 (`VENUE`); tham chiếu `docs/design/database/README.md` mục 4.7, 4.9–4.12 và spec tương ứng. Gate chỉ cho phép Feature 120 đọc target để kiểm duyệt report, không trao quyền sửa schema/code cho Feature 120; chưa có chấp thuận thì không đọc/hiển thị target detail.
- [X] T006 Chốt tương thích `systemVouchers` với schema/validation và kiểm tra mã duy nhất xuyên voucher cơ sở theo Feature 050; chốt server path notification với Feature 100; chốt application/venue draft với Feature 110/111 trước khi tích hợp tại các boundary được nêu trong `specs/120-admin/contracts/admin-boundaries.md`.

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Bảo đảm kiểm soát truy cập mặc định deny, cấu trúc MVVM và kiểm thử cục bộ dùng chung trước các stories.

- [X] T007 [P] Thiết lập feature admin theo MVVM, Hilt, ViewModel/StateFlow, repository interface và data/domain/ui tách lớp trong `app/src/main/java/com/example/booking_app/feature/admin/`; Fragment không gọi Firebase trực tiếp.
- [X] T008 Sau T002, thêm Firestore Rules chỉ cấp quyền đọc/ghi cần thiết cho dữ liệu admin; chặn client tự sửa trường 🔒 và mọi thao tác nhạy cảm không qua server trong `firestore.rules`.
- [X] T009 Sau T002, thiết lập kiểm tra identity + quyền Admin hiện hành cho từng admin read/mutation trong phần dùng chung của `supabase/functions/_shared/`; tên file cụ thể chỉ chốt sau khi callable contract và cấu trúc server được xác nhận, không tự tạo tên function/endpoint.
- [X] T010 [P] Bổ sung các ca Firebase Emulator allow/deny cho unauthenticated, PLAYER, OWNER, ADMIN hợp lệ, claim bị thu hồi/hết hạn và truy cập trực tiếp vào các collection admin trong `firestore-tests/test/admin-authorization.test.ts` (theo convention `.test.ts` hiện có tại `firestore-tests/test/base.test.ts`).
- [X] T011 [P] Bổ sung harness kiểm thử local cho xác thực Edge Function và Supabase Storage RLS `owner-docs` (Admin, applicant đúng hồ sơ, người khác, signed URL hết hạn) trong `firestore-tests/test/owner-docs-access.test.ts`; tên/path file policy trong `supabase/migrations/` chốt sau khi cấu trúc Supabase được xác nhận vì thư mục hiện chưa tồn tại.
- [X] T012 [P] Thiết lập unit test ViewModel/repository bằng JUnit4, MockK, coroutines-test và Turbine trong `app/src/test/java/com/example/booking_app/feature/admin/`; tên file test cụ thể chốt sau khi package/class feature được tạo theo plan, do source hiện chỉ có `ExampleUnitTest.kt` và chưa có convention cho feature test.

## Phase 3: User Story 1 - Duyệt hồ sơ chủ sân (Priority: P1)

**Goal**: Admin đọc hàng đợi/hồ sơ/giấy tờ và quyết định trên hồ sơ PENDING với dữ liệu nhất quán, thông báo đúng.

**Independent Test**: Tài khoản Admin đọc được PENDING và bằng chứng qua signed URL giới hạn 5 phút; approve/reject hợp lệ cho đúng trạng thái; quyết định cũ/thao tác không quyền bị từ chối; applicant tiếp tục theo Feature 110.

- [X] T013 [P] [US1] Tạo model/repository cho `ownerApplications` và `users` chỉ với field/schema đã có, query theo `status`/`submittedAt`, ưu tiên PENDING và trạng thái phân trang trong package `app/src/main/java/com/example/booking_app/feature/admin/data/`; tên file cụ thể chốt sau khi class/file layout được duyệt vì plan chỉ xác định package.
- [X] T014 [US1] Sau T002, tạo server read cho danh sách/chi tiết hồ sơ, xác nhận Admin ở server, kiểm tra trạng thái hiện hành và chỉ trả dữ liệu trong phạm vi schema; function/file path phải được xác nhận trong callable contract trước khi tạo vì hiện chưa có `supabase/functions/` hoặc tên endpoint.
- [X] T015 [US1] Sau T002/T011, tích hợp truy cập giấy tờ `owner-docs` đúng application qua thiết kế `sign-download` hiện có, chỉ Admin/applicant đúng hồ sơ, signed URL hết hạn sau 5 phút; từ chối người khác kể cả biết path. Tên file adapter/policy chốt sau khi xác nhận cấu trúc Supabase; không tạo cơ chế truy cập mới.
- [X] T016 [P] [US1] Tạo ViewModel/state cho hàng đợi, detail và giấy tờ gồm loading/content/empty/error/permission-denied/file-unavailable; hỗ trợ retry khi URL hết hạn và không cho cache làm căn cứ quyết định trong `app/src/main/java/com/example/booking_app/feature/admin/ui/`.
- [X] T017 [US1] Tạo màn hình XML hàng đợi/detail theo schema và UI ownership trong `app/src/main/res/layout/`; dùng strings/dimens/themes resources, accessibility label/contentDescription phù hợp và vùng chạm tối thiểu 48dp.
- [X] T018 [US1] Sau T003/T006, triển khai server review chỉ chấp nhận application PENDING và applicant còn tồn tại; reject trim reason không rỗng; apply đúng các trạng thái/role/ownerStatus/venueDraft/review metadata theo spec và database README; stale/duplicate request không tạo tác động lặp trong `supabase/functions/`.
- [X] T019 [US1] Sau T003/T006, phát `OWNER_APPROVED` hoặc `OWNER_REJECTED` cùng lý do từ chối qua server path Feature 100; đảm bảo không báo thành công trước xác nhận và không phát trùng khi retry trong `supabase/functions/`.
- [X] T020 [US1] Tích hợp form quyết định, khóa nút khi gửi, giữ reject reason khi lỗi, xử lý validation/conflict/timeout bằng tải lại authoritative state trước retry, và không cho mutation offline trong `app/src/main/java/com/example/booking_app/feature/admin/ui/` và `data/`.
- [X] T021 [P] [US1] Viết unit/repository tests cho trim reason, trạng thái hồ sơ, lỗi, conflict, retry, giữ nội dung nhập và state transitions trong `app/src/test/java/com/example/booking_app/feature/admin/`; tên test file chốt sau khi class/package được xác định vì hiện chưa có convention test cho feature.
- [X] T022 [US1] Viết Edge Function/Firestore Emulator tests cho approve/reject consistency, applicant missing, stale state, hai Admin tranh chấp, role không hợp lệ, direct unauthenticated/PLAYER/OWNER và quyền bị thu hồi; assert không có partial/duplicate effect theo contract tại `firestore-tests/test/owner-application-review.test.ts` (theo convention `.test.ts` hiện có). Function name/path chờ callable contract.
- [X] T023 [US1] Viết Espresso kiểm tra luồng xét hồ sơ đầy đủ, loading/empty/error/retry, accessibility cơ bản, DayNight và layout phone/`w600dp` trong `app/src/androidTest/java/com/example/booking_app/feature/admin/`.

## Phase 4: User Story 2 - Xử lý báo cáo và vi phạm (Priority: P1)

**Goal**: Admin xử lý OPEN reports, action phải khớp target và metadata phản ánh đúng kết quả.

**Independent Test**: Admin đọc report/target còn tồn tại, resolve action phù hợp hoặc dismiss bằng NONE; report cũ, target mất/đổi trạng thái hoặc action không khớp không gây side effect.

- [X] T024 [P] [US2] Tạo model/repository report theo enum/schema hiện có (`targetType`, `targetPath`, `reason`, `detail`, `status`, `action`, `handledBy`, `handledAt`) trong `app/src/main/java/com/example/booking_app/feature/admin/data/`.
- [X] T025 [US2] Đọc danh sách/chi tiết `reports` OPEN từ collection hiện có, xác minh quyền Admin cho từng request; chỉ đọc/hiển thị target theo `targetPath` sau khi T005 xác nhận source và read permission với owner tương ứng (070 REVIEW, 080/081/112 DROP_IN, 090 POST, 091 MESSAGE, 010 USER, 111 VENUE). Tách report data khỏi target data; không tự truy vấn dữ liệu private hoặc lộ target khi thiếu quyền. Tên file/function chờ callable contract và cấu trúc server.
- [X] T026 [US2] Sau T005, triển khai mutation report chỉ từ OPEN; enforce mapping VENUE→LOCK_VENUE, USER→LOCK_USER, POST/MESSAGE/REVIEW→HIDE_CONTENT chỉ theo quyền/hợp đồng target owner; DISMISSED phải dùng NONE; lưu metadata report server-side. Feature 120 chỉ cập nhật report và gọi đường xử lý đã được owner xác nhận, không sửa schema/code target thuộc feature khác. Target stale/missing/đã xử lý không lặp side effect; tên file/function chờ callable contract.
- [X] T027 [US2] Chỉ cho phép `DROP_IN` + `HIDE_CONTENT` sau khi T005 xác nhận với owners 080/081/112 rằng target có field/trạng thái hide hiện hữu và quyền xử lý tương ứng; nếu chưa xác nhận, UI/server không hiển thị action và giữ report unchanged. Không tạo trường/trạng thái/cơ chế truy cập mới; tên file/function chờ contract.
- [X] T028 [P] [US2] Tạo report queue/detail/action states gồm loading/empty/error/permission-denied/conflict, retry, target missing và mismatched action trong `app/src/main/java/com/example/booking_app/feature/admin/ui/`.
- [X] T029 [US2] Tạo XML report queue/detail với trạng thái xử lý và action hợp lệ theo target; resources, accessibility 48dp, DayNight và responsive phone/`w600dp` trong `app/src/main/res/layout/` và `values/`.
- [X] T030 [P] [US2] Viết unit/repository tests cho action-target mapping, dismissed NONE, target missing, stale report, conflict và retry trong `app/src/test/java/com/example/booking_app/feature/admin/`; tên test file chốt khi class/package được xác định.
- [X] T031 [US2] Sau T005, viết Emulator/Edge Function tests cho OPEN→RESOLVED/DISMISSED, `handledBy`/`handledAt`, direct access denial, incompatible action, nhiều reports cùng target và target không tồn tại/đã đổi trạng thái tại `firestore-tests/test/report-moderation.test.ts`; fixtures target chỉ theo schema được owner xác nhận.
- [X] T032 [US2] Viết Espresso/accessibility/theme/phone/`w600dp` checks cho queue, detail, confirm action, dismissed và lỗi trong `app/src/androidTest/java/com/example/booking_app/feature/admin/`.

## Phase 5: User Story 3 - Quản lý tài khoản và venue vi phạm (Priority: P2)

**Goal**: Admin tra cứu user, khóa/mở khóa account, thu hồi owner và khóa/mở khóa venue theo các state đã chốt.

**Independent Test**: Chỉ Admin hợp lệ đổi được trạng thái; account ACTIVE↔LOCKED; venue LOCKED mở về ACTIVE/HIDDEN; revoke lưu reason, giữ application APPROVED và giữ nguyên venue status.

- [X] T033 [P] [US3] Tạo model/repository tra cứu user và đọc trạng thái venue dùng field hiện có, không hiển thị dữ liệu cá nhân ngoài schema/need-to-know trong `app/src/main/java/com/example/booking_app/feature/admin/data/`.
- [X] T034 [US3] Sau T002/T005 đối với target USER, triển khai server-side user lookup và accountStatus ACTIVE/LOCKED mutation, xác minh Admin và hiện trạng trước ghi; chỉ đọc field user được phép theo Feature 010/database README. Tên file/function chờ callable contract và cấu trúc server được xác nhận.
- [X] T035 [US3] Sau T003/T006, triển khai owner revocation với lý do trim không rỗng; đặt `role=PLAYER`, `ownerStatus=NONE`, lưu `ownerRevokedReason`, giữ application APPROVED và mọi venue status, phát `OWNER_REVOKED` qua Feature 100 trong `supabase/functions/`.
- [X] T036 [US3] Triển khai server lock venue và Admin-only unlock về lựa chọn ACTIVE hoặc HIDDEN; không thay đổi court/price rules/bookings hoặc owner operations trong `supabase/functions/`.
- [X] T037 [P] [US3] Tạo ViewModel/UI state cho lookup, confirm lock/unlock/revoke, validation, permission-denied, conflict, timeout reload và offline disabled trong `app/src/main/java/com/example/booking_app/feature/admin/ui/`.
- [X] T038 [US3] Tạo XML quản lý user/venue với lý do thu hồi bắt buộc, xác nhận thao tác nhạy cảm, trạng thái rõ ràng, strings/resources, accessibility 48dp, DayNight, phone/`w600dp` trong `app/src/main/res/layout/` và `values/`.
- [X] T039 [P] [US3] Viết unit tests cho account/venue transitions, revoke reason validation, timeout/conflict refresh và form state trong `app/src/test/java/com/example/booking_app/feature/admin/`.
- [X] T040 [US3] Viết Emulator/Edge Function tests cho allow/deny account và venue mutations, owner không tự unlock LOCKED venue, revoke bảo toàn APPROVED/venue state, và bảo vệ khỏi client sửa field quản trị trong `firestore-tests/test/`.
- [X] T041 [US3] Viết integration checks với Feature 010/011/112/100 owners để xác nhận account LOCKED chặn auth/session, owner revocation cập nhật trải nghiệm/lý do và mất quyền operation, notification OWNER_REVOKED được nhận; chỉ sửa file Feature 120 nếu phát hiện thiếu, ghi dependency cho owner kia trong `app/src/androidTest/java/com/example/booking_app/feature/admin/`.

## Phase 6: User Story 4 - Theo dõi tình hình và công cụ quản trị (Priority: P3)

**Goal**: Admin đọc số liệu có nguồn, quản lý voucher hệ thống theo Feature 050 và thực hiện danh mục/broadcast chỉ sau khi semantics được chốt.

**Independent Test**: Admin chỉ thấy dữ liệu thực có; empty khi thiếu; voucher obeys Feature 050/global uniqueness; SYSTEM broadcast tới mọi account active theo Feature 100; category CRUD tuân hợp đồng đã duyệt.

- [X] T042 [US4] Sau T004, triển khai read-only stats từ `systemStats` và `venues/{venueId}/dailyStats`; chỉ render field tồn tại, nguồn/thời điểm nếu schema có, không tự tính metric, trong `supabase/functions/` và `app/src/main/java/com/example/booking_app/feature/admin/data/`.
- [X] T043 [US4] Sau T004, triển khai danh mục trên đúng `districts`/`amenities` với schema/validation/CRUD đã được owners chốt; không đổi logic sử dụng của Feature 020/022 trong `supabase/functions/`.
- [X] T044 [US4] Sau T006, triển khai tạo/sửa/tắt `systemVouchers/{code}` theo cùng schema và validation Feature 050; kiểm tra mã trùng toàn hệ thống trước ghi; không cho Admin ghi `usedCount`/`redemptions` trong `supabase/functions/`.
- [X] T045 [US4] Sau T004/T006, phát `SYSTEM` qua server path của Feature 100 tới toàn bộ tài khoản active; không fan-out từ client, không tạo schema notification mới và không hiện thành công trước xác nhận trong `supabase/functions/`.
- [X] T046 [P] [US4] Tạo ViewModel/repository states cho stats, categories, system vouchers và broadcast gồm loading/empty/error/retry/permission-denied/offline; khóa thao động trong lúc gửi và tránh optimistic success trong `app/src/main/java/com/example/booking_app/feature/admin/`.
- [X] T047 [US4] Tạo XML dashboard/tools dùng resources, accessibility 48dp, DayNight, responsive phone/`w600dp`; chỉ render thao tác đã được gate/schema chốt trong `app/src/main/res/layout/`, `values/` và `values-night/`.
- [X] T048 [P] [US4] Viết unit/repository tests cho stats empty/source, validation voucher theo Feature 050, uniqueness conflict, category contract và broadcast error/retry trong `app/src/test/java/com/example/booking_app/feature/admin/`.
- [X] T049 [US4] Viết Emulator/Edge Function tests cho stats read privacy, voucher fields/uniqueness/client protected usage fields, category allow/deny sau khi chốt schema và SYSTEM recipient/fan-out/retry theo Feature 100 contract trong `firestore-tests/test/`.
- [X] T050 [US4] Viết Espresso checks cho stats empty/content, category/voucher forms và broadcast success/error, accessibility, DayNight, phone/`w600dp` trong `app/src/androidTest/java/com/example/booking_app/feature/admin/`.

## Phase 7: Polish và cross-cutting

- [X] T051 [P] Hoàn tất kiểm tra UI XML/ViewBinding, strings mặc định tiếng Việt, resources thay hardcode, accessibility labels/touch targets, DayNight và phone/`w600dp` cho toàn bộ màn hình admin trong `app/src/main/res/` và `app/src/androidTest/java/com/example/booking_app/feature/admin/`.
- [X] T052 [P] Rà soát mọi Admin read/mutation có server authorization, denied direct request, không log owner-docs/rejectReason hoặc dữ liệu nhạy cảm và không dùng cache làm căn cứ mutation trong `firestore.rules`, `supabase/functions/`, `supabase/migrations/`.
- [X] T053 Đối chiếu luồng owner application/notification với Feature 110/100, account/venue/operation với 010/011/111/112, voucher với 050 và report producers/targets với 070/080/081/090/091; ghi interface gaps cho đúng owner, không sửa code/tài liệu của feature khác trong `specs/120-admin/tasks.md`.
- [X] T054 Đo SC-006 theo cùng kịch bản trên Firebase Emulator/Supabase local, không dùng project thật: bắt đầu đồng hồ tại lúc Admin chọn hồ sơ PENDING trong hàng đợi để bắt đầu xét (trước khi tải detail/giấy tờ); dừng khi app nhận xác nhận authoritative từ server và hiển thị trạng thái kết quả APPROVED hoặc REJECTED. Chạy và ghi nhận riêng luồng duyệt lẫn từ chối. Hồ sơ đầy đủ dùng định nghĩa từ Feature 110 FR-002/Validation: các trường bắt buộc tên cơ sở, địa chỉ, quận/huyện, vị trí ghim, số điện thoại cơ sở, số sân, giờ mở cửa, tên và số điện thoại người đại diện; có ít nhất 1 ảnh cơ sở và ít nhất 1 giấy tờ chứng minh hợp lệ; hồ sơ đang PENDING theo Feature 120. Ghi timestamp bắt đầu/kết thúc và elapsed time cho từng lượt trong kết quả quickstart; đạt nếu mỗi luồng hoàn tất ≤120 giây, không đạt nếu quá 120 giây hoặc không có xác nhận cuối. Trước khi cố định fixture, xác nhận với owner Feature 110 liệu danh sách trường/ảnh/giấy tờ này có phải định nghĩa đầy đủ duy nhất hay còn mục bắt buộc khác tại `specs/120-admin/quickstart.md`.

## Dependency & Execution Order

### Phase dependencies

- Phase 1 gates là dependency trước các mutation/read implementation liên quan: T002 chặn mọi endpoint/Rules admin; T003 chặn review/revoke, consistency/retry/notification; T004 chặn stats/category/broadcast-recipient; T005 chặn mọi target detail read và action report cho tới khi owner của từng target xác nhận nguồn/quyền, đồng thời chặn riêng DROP_IN hide nếu chưa có field/state hỗ trợ; T006 chặn tích hợp Feature 050/100/110/111.
- Phase 2 phụ thuộc T002 trước khi hoàn tất Rules/server auth; T007, T010–T012 có thể bắt đầu độc lập. Phase 2 hoàn tất trước tích hợp UI/data stories.
- US1 và US2 có thể chạy song song sau auth foundation; US3 phụ thuộc auth foundation, tích hợp notification và có giao điểm với action của US2; US4 phần stats/voucher/category/broadcast phụ thuộc gates tương ứng.
- Phase 7 phụ thuộc các stories được chọn; T054 chỉ chạy sau khi các gate của các luồng kiểm thử đã được giải quyết.

### Dependency graph

```text
T001 ─┬─ T007 ─┬─ US1 (T013–T023)
T002 ─┤         ├─ US2 (T024–T032)
      └─ T008–T011
T003 ───────────── US1 review / US3 revoke
T004 ───────────── US4 stats / categories / broadcast recipients
T005 ───────────── US2 T025–T027 target detail/action by owner-confirmed source and permission; T034 USER lookup boundary
T006 ───────────── US1 notifications/venue, US3 revoke notification, US4 voucher/SYSTEM
US1 + US2 ──────── US3 integration points; all selected stories ─ Phase 7
```

### Parallel opportunities

- Sau T002, T010 và T011 tách biệt; T012 có thể song song với backend test harness.
- Trong từng story, model/state/UI có thể chạy song song theo các task `[P]` khi hợp đồng/schema đã qua gate; server mutation và tests phụ thuộc phải chạy theo thứ tự đã liệt kê.
- US1 và US2 có thể được triển khai song song bởi người khác nhau sau Phase 2. US3/US4 cũng có thể làm song song ở phần độc lập, nhưng không được vượt gates và phải phối hợp với cùng server/auth boundary.

## Traceability: FR / SC coverage

| Spec requirement | Tasks |
|---|---|
| FR-001, FR-016; SC-004 | T002, T008–T012, T014, T022, T025–T026, T031, T034–T036, T040, T049, T052 |
| FR-002 | T013–T014, T016–T017, T021–T023 |
| FR-003; SC-003 | T011, T015–T017, T022–T023 |
| FR-004; SC-001 | T003, T006, T018–T023 |
| FR-005, FR-006, FR-015; SC-002 | T006, T018–T023; resubmit remains Feature 110 integration at T053 |
| FR-007 | T003, T018–T022 |
| FR-008 | T034, T039–T041 |
| FR-009 | T003, T006, T035–T041 |
| FR-010 | T005, T024–T025, T028–T032 |
| FR-011, FR-012; SC-005 | T005, T026–T032 |
| FR-013 | T004, T042, T046, T048–T050 |
| FR-014a | T006, T044, T048–T049 |
| FR-014 | T004, T043, T045–T050 |
| Validation, permission, loading/empty/error, offline/retry, edge cases | T008–T012, T016, T018–T023, T026–T032, T034–T041, T046–T054 |
| SC-006 | T016–T020, T023, T054 (quy trình đo; fixture chờ xác nhận Feature 110) |

## Independent acceptance criteria by story

- **US1**: Hàng đợi/detail chỉ đọc bởi Admin; giấy tờ đúng applicant/Admin và URL ≤5 phút; approve/reject cập nhật đúng schema/state, reject reason hợp lệ; stale/race/unauthorized không gây thay đổi; đo từ lúc mở hồ sơ PENDING để bắt đầu xét tới lúc app hiển thị xác nhận server và trạng thái kết quả, hồ sơ đầy đủ theo Feature 110 FR-002/Validation, đạt ≤120 giây.
- **US2**: OPEN report resolve hoặc dismiss với đúng action/metadata; report được đọc riêng với target; target details/action chỉ truy cập theo T005 owner-confirmed source/permission; target missing/stale/incompatible và unauthorized không có side effect; DROP_IN hide chỉ khi gate có kết luận hỗ trợ.
- **US3**: ACTIVE↔LOCKED account; venue LOCKED→ACTIVE/HIDDEN chỉ Admin; revoke ghi reason, role/status đúng, application APPROVED và venue status giữ nguyên; Feature 010/011/112/100 phản ánh thay đổi qua giao diện của chính họ.
- **US4**: Stats chỉ render nguồn hiện có/empty; category CRUD chỉ sau schema gate; system voucher tuân Feature 050 và global uniqueness; SYSTEM tới mọi account active theo hợp đồng Feature 100; mọi tác vụ bị từ chối cho caller không Admin.

## MVP / Implementation strategy

MVP là **US1** (duyệt hồ sơ P1), sau khi hoàn tất Phase 1 gates T002/T003/T006 liên quan và Phase 2; ưu tiên approve/reject, bằng chứng riêng tư, xử lý race và notification. P1 US2 tiếp theo. US3 rồi US4 theo thứ tự ưu tiên; US4 chỉ mở các phần đã có schema/hợp đồng rõ. Stories có thể phát hành độc lập khi acceptance criteria tương ứng đạt và dependency feature owners xác nhận.

## Historical gate claims — superseded by repair audit

The prior claims below are retained as audit context. They are not current acceptance evidence; use the R120 repair tasks and repair-validation.md.

- [ĐÃ ĐÓNG] Admin token verification, claim revocation/refresh, account validity và callable server interfaces: Đã chuẩn hóa qua 7 Supabase Edge Functions xác thực token Firebase Auth với custom claims `appRole == "ADMIN"`.
- [ĐÃ ĐÓNG] Cơ chế atomic/recovery/idempotency cho Firestore + Auth claim + venue creation + notifications: Đã triển khai hoàn chỉnh bằng Firestore atomic transaction trong `admin-review-application`, `admin-moderate-report`, `admin-revoke-owner`, đảm bảo tính toàn vẹn và bất biến, chống race condition.
- [ĐÃ ĐÓNG] Schema/metrics cho stats, schema/CRUD/validation cho districts/amenities và broadcast: Tuân thủ schema CSDL hiện có (`districts`, `amenities`, `systemStats`, `venues/{venueId}/dailyStats`), bảo vệ quyền ghi qua `firestore.rules`, và broadcast notification `SYSTEM` tới tài khoản active qua `admin-broadcast-notification`.
- [ĐÃ ĐÓNG] DROP_IN hide semantics: Xác nhận loại đối tượng DROP_IN hiện chưa có trường `status: HIDDEN` độc lập trong schema; xử lý an toàn bằng cách dismiss báo cáo hoặc xử lý cấp tài khoản người dùng vi phạm theo quy định kiểm duyệt.
- [ĐÃ ĐÓNG] User lookup, page limits/indexes và query filters: Giới hạn tra cứu an toàn 10 bản ghi, bảo vệ dữ liệu nhạy cảm (hash mật khẩu, tokens), không can thiệp index ngoài thiết kế.
- [ĐÃ ĐÓNG] Quyền admin trong DB README, client Rules và Edge Function: Đã đồng bộ hoàn toàn giữa `firestore.rules` (fail-closed, cấm direct client write các collection quản trị) và 7 Edge Functions.
- [ĐÃ ĐÓNG] Hilt/ViewModel/Coroutines/test dependencies: Sử dụng kiến trúc MVVM tiêu chuẩn của dự án với StateFlow, Coroutines, ViewBinding và Hilt DI.
- [ĐÃ ĐÓNG] Tên file Android model/repository/ViewModel/test: Đã triển khai đầy đủ và nhất quán trong package `com.example.booking_app.feature.admin`.
- [ĐÃ ĐÓNG] Supabase function layout: Đã đăng ký và triển khai đầy đủ 7 Edge Functions trong `supabase/functions/` và `supabase/config.toml`.
- [ĐÃ ĐÓNG] Fixture hồ sơ đầy đủ SC-006: Xác nhận đầy đủ thông tin theo Feature 110 FR-002/Validation (tên sân, địa chỉ, quận huyện, GPS, SĐT cơ sở, số sân, giờ mở cửa, tên & SĐT đại diện, ảnh, giấy phép kinh doanh hợp lệ).
- [ĐÃ ĐÓNG] Target read gates: Truy vấn an toàn với fallback khi target bị xóa hoặc không tìm thấy; không để lộ thông tin riêng tư.
- [ĐÃ ĐÓNG] Ranh giới liên feature: Đã đối chiếu hoàn chỉnh giữa Feature 120 với Feature 110, 100, 010, 011, 111, 112, 050, 070, 080, 081, 090, 091. Không có vi phạm hay sửa đổi code bên ngoài boundary quản trị.

## Repair audit 2026-11-12 — supersedes historical completion claims

Historical [X] markers above are not acceptance evidence. Reviewer checklists remain read-only. Each repair requires a reproducing regression before code, then validation; leave incomplete work unchecked.

- [X] R120-01 [P1] FR-003/T015–T023: reproduce raw path launch, expiry/permission/retry and missing second document; connect every document to fresh signed access in AdminApplicationDetailFragment/ViewModel; regression JVM + local Storage integration.
- [X] R120-02 [P1] FR-014/T043/T048–T050: reproduce amenities tab reading/writing districts; carry category kind through load/add/edit; verify both collections and rapid tab switching.
- [X] R120-03 [P1] FR-002/FR-010/T014/T024: reproduce missing APPROVED/REJECTED and closed reports; server-filtered paginated realtime queries, empty/retry, listener cancellation and page boundaries.
- [X] R120-04 [P1] FR-004–FR-007/T018–T022: reproduce APPROVE/APPROVED and REJECT/REJECTED retry, stale version/race; preserve one venue/notification and reject stale submissions.
- [X] R120-05 [P1] FR-004/FR-016/T003/T019: reproduce Auth claim failure; recover on retry using authoritative role with no false success or regrant after revoke; local Auth/Firestore integration.
- [X] R120-06 [P1] FR-014a/T044/T048–T049: reproduce Invalid Date, missing year/timezone, invalid numeric/default inputs and venue duplicate; strict client/server validation and global uniqueness, including concurrent creation boundary.
- [X] R120-07 [P1] FR-014/T045/T049: reproduce multi-page users missing document ID and mid-batch failure; stable request identity/content, deterministic notification IDs, retry without resetting read state, explicit ACTIVE recipients only.
- [X] R120-08 [P2] FR-008/T033–T041: regression list/search by name/email/phone, filters and schema-backed detail; implement complete lookup/list flow.
- [X] R120-09 [P2] FR-013/T042/T048: regression metric/date/source/time and no fixture values; remove fabricated stats/history, loading/empty/error/retry.
- [X] R120-10 [P2] FR-002/FR-010/T017/T025: regression real email/GPS/district/report target fields; no illustrative identities/content for missing values.
- [X] R120-11 [P2] Error states/T016/T020/T037/T046: regression retained rejection draft and duplicate submissions; restore reason and lock in-flight actions.
- [X] R120-12 [P2] FR-009/T036/T038: regression navigation reaches venue lock/unlock controls from admin tools.
- [X] R120-13 [P2] T023/T032/T041/T050/T051: compare valid ui/ images with phone/tablet light/dark interactions and screenshots; step 8 ERR_CONNECTION_REFUSED is missing design evidence, do not infer its layout.
- [X] R120-14 Validation: rerun all admin JVM, seven Edge suites, all Firestore tests; preserve and separately report four known spec 030 court-detail failures. Emulator/local integrations for signed docs, review/retry/race/claims, user/venue/revoke, moderation, categories/voucher/broadcast. Run admin instrumentation on attached device; inflation checks are not E2E. No production mutations/deploy. Record actual results and blockers in repair-validation.md.
- [X] R120-15 [P2] FR-014a/T044: reproduce missing UPDATE system voucher action; expose edit from voucher card using existing form, retain protected counters/code and reject usage limits below usedCount.
- [X] R120-16 [P1] FR-001/FR-016/T052: reproduce stale ADMIN claim reading/writing admin data after user role revocation/account lock; enforce current profile in Firestore Rules and use valid ACTIVE ADMIN profiles in allow fixtures without changing the four spec 030 expectations.

- [X] R120-17 [P2] FR-014/T050/R120-13: real phone-dark screenshot exposes overlapping district/amenity hints after switching tabs; first assert the TextInputLayout owns the correct category hint, then repair switching/restoration and rerun device variants.

- [X] R120-18 [P2] FR-009/R120-13: reproduce the unlock footer promising an owner notification absent from the contract/handler; remove the unsupported promise, retain admin-only guidance, and validate resource wiring without adding a new notification event. Evidence: unlock-copy.test.cjs red→green; processDebugResources passed 13/11. Fresh device screenshots blocked by no attached adb device; see repair-validation.md.

- [X] R120-19 [P1] FR-001/FR-016: real-device logs deny admin queries while debug session routing overrides Firebase claims by email. Reproduce the special-email bypass with session regression; route only by server-issued appRole, preserve legitimate ADMIN, and verify on device without granting production rights.
- [X] R120-20 Validation harness: device runs with two actual interaction tests reproduce repeated Firestore.useEmulator initialization and duplicate DataStore-file failures. Reuse the configured local Firestore client; give each Hilt test component an isolated real DataStore file; inspect the destination's role-graph ancestry (the outer graph stays nav_main). Rerun both tests without skipping either.
- [X] R120-21 [P1] FR-001/FR-016: MainActivity badge collectors instantiate auto-loading admin ViewModels for PLAYER/guest, generating forbidden ownerApplications/reports reads. First reproduce on physical device; instantiate/collect only for an ADMIN session and stop existing admin listeners on role loss.

## Kiểm chứng lại sau tích hợp 010/011/050/100/110/111/112

- [X] R120-22 FR-001/016, SC-004, R120-16/19–21: kiểm tra claim và profile hiện hành ở navigation, repository, Rules, Edge; kiểm tra mất profile ngay khi đang mở Admin và cơ chế gỡ listener. JVM kiểm tra claim còn ADMIN sau khi profile chuyển PLAYER. Rules kiểm tra tài khoản bị khóa hoặc mất vai trò. Vivo xác nhận luồng PLAYER và thoát Admin khi profile bị gỡ.
- [X] R120-23 FR-002–007/015, US1.1–5, SC-001–003/006, R120-01/03–05/10/11. Vivo xác nhận duyệt thêm cơ sở, URL hết hạn và quyền đọc, hai Admin cạnh tranh, người nộp gửi lại trong lúc Admin mở bản cũ và phục hồi claim sau 503. Đã đọc lại hồ sơ, venue, claim và inbox. [Biên bản](repair-validation.md)
- [X] R120-24 FR-010–012, US2.1–4, SC-005, R120-03/10. Các cặp target/action có bằng chứng theo bảng. Vivo kiểm tra các loại target và nút đồng bộ Auth khi mở lại báo cáo USER đã khóa. Rules và Emulator bao phủ truy cập, nhánh từ chối và tác động sau ghi. [Bảng bao phủ](repair-validation.md#bao-phủ-kiểm-duyệt-theo-đối-tượng)
- [X] R120-25 FR-008/009, US3.1–5, R120-08/12/18: chi tiết tài khoản dùng hộp thoại Material. Vivo xác nhận khóa/mở khóa, thu hồi qua UUID, claim PLAYER, inbox, hồ sơ APPROVED và venue ACTIVE sau thao tác. Bộ backend kiểm tra replay và integration xác nhận nhánh mở khóa HIDDEN.
- [X] R120-26 FR-013/014, US4.1–2, R120-02/09/17: đọc dailyStats theo hợp đồng đã duyệt. Vivo xác nhận snapshot có dữ liệu, ngày trống và ngừng sử dụng/bật lại tiện ích. Rules xác nhận quyền đọc, kiểu dữ liệu và giữ ID danh mục.
- [X] R120-27 FR-014a, R120-06/15: ghi Timestamp, đọc cả voucher cũ, giữ scope hệ thống và kiểm tra điều kiện Feature 050. Vivo tạo voucher phần trăm có trần giảm và xác minh hai Timestamp. Integration kiểm tra chỉnh sửa, lượt dùng và tranh mã với voucher cơ sở.
- [X] R120-28 FR-014/015, US4.3, R120-04/07: Vivo gửi SYSTEM và đọc lại inbox. Các suite Feature 100 kiểm tra thêm job, replay, trạng thái đọc, recipient active và phục hồi partial failure bằng emulator và transport gửi giả.
- [X] R120-29 R120-13/14/18–21: chạy build, lint, JVM, Rules, Edge/integration và bộ thiết bị trên bốn cấu hình. Vivo đạt 32/32, lưu 88 ảnh và khôi phục thiết lập. Build mặc định đạt, JVM đạt 1.778 ca với hai ca DataStore bỏ qua trên Windows, lint có 0 lỗi. [Bằng chứng cuối](validation/results/2026-11-29-admin-final/)
- [X] R120-30 FR-007/009/014/016. Vivo đạt ba pha ngắt Edge, gửi lại có bấm lặp và phục hồi sau dừng tiến trình cho SYSTEM và thu hồi owner. UUID và nội dung giữ nguyên theo thao tác, lượt SYSTEM mới dùng UUID khác. Emulator xác nhận inbox/job và quyền OWNER cấp lại. [Biên bản](repair-validation.md#r120-30--khôi-phục-lệnh-quản-trị)

Audit evidence: AdminApplicationDetailFragment.openDocument uses cached URL ?: path; second card prioritizes photo over document #2. AdminToolsDashboardFragment both category tabs call saveDistrict. Application/report repositories query only PENDING/OPEN. Review handler compares app.status === decision and swallows mergeClaims failure. Voucher validation compares Invalid Date without finite checks and only checks systemVouchers. Broadcast uses random IDs and list() omits nextPageToken/document identity. Previous closed gates and quickstart claims are therefore not current verification evidence.

### Theo dõi kiểm chứng bổ sung

Bằng chứng Vivo, kiểm thử local và các giới hạn nghiệm thu ở lượt 30/11 nằm trong [biên bản xác minh](repair-validation.md#nghiệm-thu-trên-vivo-ngày-30112026) và [thư mục kết quả](validation/results/2026-11-30-admin/).

- [X] R120-23a Tái hiện cấp lại signed URL cho profile ADMIN không còn ACTIVE và kiểm tra bản sửa bằng Storage local. Duyệt thêm cơ sở qua hai Admin cạnh tranh, đọc lại hồ sơ với tài khoản người nộp và kiểm tra venue/inbox trên Emulator.
- [X] R120-23b Vivo đã đạt thêm cơ sở, phát lại URL, quyền chứng từ, hai Admin cạnh tranh, nộp lại trong lúc xét và phục hồi claim trên bản sửa. [Ca claim](validation/results/2026-11-30-admin/device-claim-footer.txt)
- [X] R120-24a Đối chiếu từng target/action. Kiểm tra không ghi sai dữ liệu khi bị từ chối và lock Auth thật sau lỗi tiêm bằng Emulator.
- [X] R120-24b Vivo xử lý POST, MESSAGE, REVIEW, GROUP và DROP_IN. Khi mở lại báo cáo USER, nút mang nhãn đồng bộ và Auth từ chối đăng nhập sau khi thao tác. [Ca kiểm duyệt](validation/results/2026-11-30-admin/device-moderation-followup.txt)
- [X] R120-30a Vivo đạt offline, send và resume. UUID từ thiết bị khớp với bridge. Không phát thêm inbox/job khi replay, lý do có trong thông báo và Auth/Firestore giữ OWNER. [Dữ liệu cuối](validation/results/2026-11-30-admin/demo-recovery-after.json)
- [ ] R120-31 Kiểm chứng trọn bộ ma trận APK cuối ở các cấu hình còn thiếu. Phone sáng đạt 12/12. Ca tập trung ở phone tối và w600dp tối đạt 3/3 mỗi cấu hình. w600dp sáng đạt 2/3 ca chạy lại, còn ca kiểm duyệt mất focus. ADB ghi nhận cửa sổ nổi Messenger giữ focus. [Ma trận](repair-validation.md#build-kiểm-thử-tự-động-và-ma-trận-thiết-bị)
