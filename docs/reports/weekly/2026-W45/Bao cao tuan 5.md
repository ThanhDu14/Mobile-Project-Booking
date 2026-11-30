# Báo cáo tuần 5 (30/10 – 06/11/2026) – Nhóm 6 SmashNow

Tuần 5 theo [team contract](https://github.com/ThanhDu14/Mobile-Project-Booking/blob/main/docs/team-contract.md#4-kế-hoạch-10-tuần), mốc **M2: Đăng nhập + dữ liệu sân + đặt sân cơ bản**, họp và demo 06/11. Kế hoạch tuần lấy từ mục 4 của Báo cáo tuần 4. Số liệu tính từ 18:00 30/10 đến 18:00 06/11/2026, chốt lúc 15:30 thứ Sáu 06/11; commit và PR sau thời điểm này chưa có trong báo cáo.

| Thành viên | MSSV | Họ tên | GitHub | Nhóm tính năng |
|---|---|---|---|---|
| 1 (A) | 24120288 | Nguyễn Thành Dự | ThanhDu14 | 01 Tài khoản · 02 Tìm kiếm sân · 03 Chi tiết sân |
| 2 (B) | 24120184 | Lê Quốc Hưng | LqHung06 | 04 Đặt sân · 05 Thanh toán và khuyến mãi · 06 Quản lý lịch đặt |
| 3 (C) | 24120294 | Nguyễn Đức Duy | DucDuyNguyen15-IT | 07 Đánh giá và yêu thích · 08 Đặt lịch vãng lai · 09 Cộng đồng và chat |
| 4 (D) | 24120211 | Lê Công Minh Nhựt | lecongminhnhut | 10 Thông báo · 11 Quản lý sân (chủ sân) · 12 Quản trị (admin) |

## 1. Công việc đã hoàn thành

### 1.1. Việc của từng thành viên

| Thành viên | Công việc | Minh chứng |
|---|---|---|
| 1 – Nguyễn Thành Dự | **Thanh điều hướng**: BottomNav người chơi, OwnerNav chủ sân, chuyển chế độ; mục "Sân yêu thích" trên trang Tài khoản. **Đóng spec 011**: đổi email (US7), xóa tài khoản (US6, Edge Function `delete-account` và `delete-account-sweeper`), README CSDL, checklist Q1–Q28. **Cài đặt spec 030** (chi tiết sân) US1–US4: thông tin, ảnh, sân con, tiện ích, nút Đặt sân; bảng giá; bản đồ osmdroid, số điện thoại, khoảng cách, chỉ đường; điểm và 3 đánh giá mới nhất. **Đổi thiết kế điều hướng** (06/11): thanh dưới 5 tab, bỏ tab Tài khoản thay bằng avatar ở header dùng chung (spec 011 US8); Trang chủ hiện danh sách sân, bấm thẻ → chi tiết sân → Đặt sân (spec 020 US5). Plan + tasks spec 021, 022 lên `main`. Sửa Rules để chủ sân đọc được danh sách cơ sở (spec 111). Review PR #46 (C), #53 (D) | PR #47, #49, #52 (đã merge), #51 (đang mở, đã được B và D approve); commit `d2017c8` … `5847b9b` |
| 2 – Lê Quốc Hưng | **Cài đặt spec 041** (đặt sân cố định theo tuần): domain, data, giao diện tóm tắt buổi, xử lý trùng lịch, chế độ tối; Rules + test cho `recurringGroups`, `bookings`. Spec 040: chọn nhiều khối slot, hộp thoại xử lý khoảng trống 1 slot; xử lý slot `HELD` hết hạn, chặn giới hạn 500 lượt ghi trong một transaction; đồng bộ giờ server; tối ưu tải và độ trễ lưới (cache dữ liệu, cache view, pre-warm). Review và merge PR #47, #49, #50, #52 (A, C); review #51 (A) | PR #48 (đã merge 04/11); commit `f8495cb` … `5723829` |
| 3 – Nguyễn Đức Duy | **Cài đặt spec 070 US1** (viết đánh giá sân): Edge Function `review` (action `create`), `_shared/reviews.ts`, màn hình viết đánh giá, deep link `smashnow://review/write/{bookingId}` cho spec 060; sửa Rules `reviews` cho phép `get` đánh giá chưa tồn tại. Màn loading SmashNow lúc khởi động; sửa lỗi sân tạm ngừng bị ẩn khỏi danh sách yêu thích. Review PR #45 (D) | PR #44, #46, #50 (đã merge); commit `d6c2875`, `65c31a9`, `bb9fda1`, `48664b4` |
| 4 – Lê Công Minh Nhựt | **Hoàn tất spec 110** (đăng ký chủ sân, 35/35 task): kiểm tra hồ sơ nháp, upload và theo dõi hồ sơ, tải tài liệu bằng signed URL. **Hoàn tất spec 112** (vận hành chủ sân, 58/58 task): dashboard, lịch ngày/tuần realtime, hàng chờ và chi tiết đơn, check-in, buổi vãng lai, voucher, thống kê; Edge Functions và repository thật. Chỉnh giao diện spec 111, 112 theo wireframe; chạy connected UI test trên máy thật. Review PR #44 (C), #48 (B), #51 (A) | PR #45, #53 (đã merge); commit `2848b1a` … `82bc386` |

**Việc chung tuần 5:**

- Demo M2 (đăng nhập → xem sân → đặt sân): luồng chạy được trên nhánh của PR #51 (Trang chủ danh sách sân → chi tiết sân → Đặt sân → lưới khung giờ 040). PR #51 đã có 2 approve nhưng **chưa merge** lúc chốt số liệu.
- Deploy Rules sau khi PR #44 merge: chưa thấy ghi nhận.
- Thống nhất project ID cho Firebase Emulator: chưa thống nhất; script seed vẫn ghi vào `demo-smashnow`.
- CI GitHub Actions: vẫn chưa có trên `main`.
- Chốt cách xử lý M20 (từ tuần 3): chưa thấy ghi nhận quyết định trong repo.

**So với kế hoạch tuần 5:**

| Thành viên | Việc theo kế hoạch | Kết quả |
|---|---|---|
| 1 – Nguyễn Thành Dự | 01: OTP, hồ sơ, chuyển chế độ, trạng thái hồ sơ chủ sân. Tồn tuần 4: spec 011 (sửa hồ sơ, đăng xuất, mục "Sân yêu thích"), plan/tasks 021, 022; CI | Spec 011 xong phần code (US1–US7 đã merge, US8 trong PR #51); còn kiểm thử tay. Plan/tasks 021, 022 đã merge. **Làm thêm**: spec 030 US1–US4, Trang chủ danh sách sân. **Chưa làm**: CI |
| 2 – Lê Quốc Hưng | 04: chọn nhiều slot, giữ chỗ 5 phút, xác nhận; **test 2 người đặt cùng slot**; review PR #44, kiểm tra Rules trước khi deploy | Chọn nhiều slot, xử lý slot giữ chỗ hết hạn và chống đụng độ khi ghi: xong. **Làm thêm**: toàn bộ spec 041. Chưa có kết quả test 2 người đặt cùng slot trong log. PR #44 do D review |
| 3 – Nguyễn Đức Duy | 07: đánh giá sân sau khi đã chơi (US1), báo cáo đánh giá. Tồn tuần 4: cài WSL2, chạy Supabase local; review PR của D | US1 xong (PR #50). Đã review PR #45 của D. **Chưa làm**: báo cáo đánh giá. Chưa có ghi nhận về Supabase local |
| 4 – Lê Công Minh Nhựt | 12: duyệt hồ sơ chủ sân, quản lý người dùng. Tồn tuần 4: mở PR spec 110, 111 | Đã mở và merge PR spec 110, 111 (#45, #53). **Làm thêm**: toàn bộ spec 112. **Chưa làm**: spec 120 (nhánh `feature/120-admin-implement` mới có 1 commit sửa lỗi) |

### 1.2. Trạng thái spec

✅ có · — chưa có. Số task lấy theo dòng `- [x]` trong `tasks.md` trên `main`, hoặc trên nhánh PR nếu ghi rõ.

| Spec | plan.md | tasks.md | Mã ứng dụng |
|---|---|---|---|
| `010-account-auth` | ✅ | ✅ | Đã merge (81/83 task) |
| `011-account-profile` | ✅ | ✅ | US1–US7 đã merge (PR #47, #49, tuần này); US8 avatar trong PR #51. 105/114 task trên nhánh PR |
| `020-court-search` | ✅ | ✅ | Trang chủ danh sách sân (US5) trong PR #51; tab Tìm kiếm chưa làm. Spec đổi thiết kế 06/11, cần chạy lại plan/tasks |
| `021-court-map` | ✅ (tuần này) | ✅ (tuần này) | — |
| `022-ai-court-search` | ✅ (tuần này) | ✅ (tuần này) | — (chưa có wireframe màn AI) |
| `030-court-detail` | ✅ | ✅ | US1–US4 trong PR #51 (58/78 task trên nhánh PR) |
| `040-booking-slot-grid` | ✅ | ✅ | Đã merge; thêm chọn nhiều slot, tối ưu (PR #48, tuần này) |
| `041-weekly-recurring-booking` | ✅ | ✅ | Đã merge (PR #48, tuần này; 43/44 task) |
| `050`, `060` | ✅ | ✅ | — |
| `070-review-favorite` | ✅ | ✅ | US3 + US1 đã merge (PR #44, #50, tuần này; 38/78 task) |
| `080`, `081`, `090`, `091`, `100` | ✅ | ✅ | — |
| `110-owner-onboarding` | ✅ | ✅ | Đã merge (PR #53, tuần này; 35/35 task) |
| `111-owner-venue-setup` | ✅ | ✅ | Đã merge (PR #45, tuần này; 39/39 task) |
| `112-owner-operations` | ✅ | ✅ | Đã merge (PR #53, tuần này; 58/58 task) |
| `120-admin` | ✅ | ✅ | — |

`tasks.md` tăng từ 18/20 lên **20/20** spec. Có mã trên `main`: 8 spec (010, 011, 040, 041, 070, 110, 111, 112), tăng từ 2 spec ở tuần 4; thêm 020 và 030 đang chờ PR #51.

### 1.3. Kết quả kiểm thử

| Kiểm thử | Kết quả |
|---|---|
| `./gradlew lint testDebugUnitTest assembleDebug` trên `main` (`75d2463`, chạy lại lúc chốt số liệu) | Unit test **618/618** đạt; `assembleDebug` build được; **Lint 1 Error** (`DiffUtilEquals` ở `SlotMatrixRowAdapter.kt:203`, mục 3) nên lệnh gộp trả `BUILD FAILED` |
| Spec 011 (A): `firestore-tests`, pgTAP, Deno (`delete-account`, sweeper, `sync-account-email`, `_shared`), `test:flaky` | 106/106, 8/8, 56/56, 20/20 |
| Spec 030 + Trang chủ (A), nhánh PR #51: unit test | 589/590 (99/99 test `courtdetail`); 1 test hỏng là `OwnerSlotBlockViewModelTest` (mục 3) |
| Spec 030 (A), thủ công trên máy ảo | Q8 (Chỉ đường), Q11 (đánh giá, đã đăng nhập), Q12 (sân chưa có đánh giá): đạt. Q11 khi là khách: mục Đánh giá báo lỗi vì Rules (mục 3) |
| Spec 041 + 040 (B): unit test `feature.booking` | 77/77 (26 test của 041, 51 test của 040) |
| Spec 070 US1 (C): Deno `review/`, `firestore-tests` | 22/22 (có SC-005: 10 lời gọi song song), 145/145 |
| Spec 110, 112 (D): connected UI test trên máy thật (Vivo V2247, Android 15) | `OwnerBookingsLayoutTest`, `OwnerCalendarLayoutTest`, `OwnerDropInLayoutTest`, `OwnerApplicationScreensUiTest`: đạt |

## 2. Thống kê commit

Commit nội dung (không tính merge commit), lấy từ mọi nhánh trên `origin`, từ 18:00 30/10 đến 18:00 06/11/2026. Chi tiết ở [Git Commit Log Total](Git%20Commit%20Log%20Total.md).

```bash
git fetch --all
git shortlog -sne --no-merges --remotes --since="2026-10-30 18:00" --until="2026-11-06 18:00"
```

| Thành viên | Commit nội dung | PR đã mở | PR đã merge | Merge PR của người khác | Review PR của người khác |
|---|---|---|---|---|---|
| 1 – Nguyễn Thành Dự | 21 | 4 (#47, #49, #51, #52) | 3 (#47, #49, #52) | #46, #53 | #46, #53 |
| 2 – Lê Quốc Hưng | 14 | 1 (#48) | 1 (#48) | #47, #49, #50, #52 | #47, #49, #50, #51, #52 |
| 3 – Nguyễn Đức Duy | 4 | 2 (#46, #50) | 3 (#44, #46, #50) | — | #45 |
| 4 – Lê Công Minh Nhựt | 13 | 2 (#45, #53) | 2 (#45, #53) | — | #44, #48, #51 |

- Duy có 4 commit, chưa đủ 5 commit/tuần theo team contract. PR #44 mở ở tuần 4 (30/10, 10:41) nhưng merge lúc 19:35 30/10, nên được tính PR đã merge ở tuần này.
- 7 commit của Dự làm từ 25/10 đến 29/10 (spec 011 US1–US5 và plan/tasks 021, 022, ví dụ `6c65d5c`, `c2b7a94`, `92e0a00`, `3b24769`) chỉ được push sau 16:50 30/10, nên không có trong số liệu tuần 4, và theo ngày commit cũng không thuộc tuần 5. Các commit này nằm trong PR #47, #52 merge ở tuần này.
- 4 commit spec 111 của Nhựt (29–30/10) đã đếm trong số liệu tuần 4 nhưng ghi "chưa được tính" vì chưa có PR; PR #45 mở và merge lúc 19:33–19:37 30/10, sau mốc tuần 4.
- PR #44, #45, #48 do chính người mở bấm merge, sau khi đã có approve của thành viên khác.

## 3. Vấn đề gặp phải và cách giải quyết

- **Lint báo 1 lỗi mức Error trên `main` (chưa giải quyết).** `SlotMatrixRowAdapter.kt:203` (`95647d1`, tối ưu lưới 040) dùng `oldItem === newItem` trong `areContentsTheSame`, Lint báo `DiffUtilEquals`. Unit test và build vẫn qua, nhưng `./gradlew lint` thất bại, nên khi có CI thì mọi PR sẽ đỏ. Cách giải quyết: B đổi thành so sánh `==` (hoặc chỉ giữ phép so sánh identity ở `areItemsTheSame`).
- **Test `OwnerSlotBlockViewModelTest` hỏng từ 31/10.** Test cố định ngày `20261030`, còn ViewModel lấy ngày hôm nay, nên từ khi qua ngày 30/10 mọi người chạy `testDebugUnitTest` đều thấy 1 test đỏ (A, C ghi nhận lại trong log). Đã hết lỗi trên `main` sau khi merge PR #53 (lần chạy lúc chốt số liệu: 618/618 test đạt). Nhánh nào chưa merge `main` mới nhất vẫn sẽ thấy test này đỏ.
- **Bản đồ chi tiết sân hiện "403 Access blocked".** Máy chủ tile OpenStreetMap chặn user agent `com.example.booking_app`; máy chủ vẫn trả mã 200 kèm ảnh báo chặn nên code dò tile lỗi không nhận ra. Cách giải quyết: đặt user agent `SmashNow/{versionName} (Android; +link repo)` trong `VenueMapController.kt`, sửa T050 và research R7 của spec 030 (`2af80a1`).
- **Rules chặn khách xem một phần chi tiết sân (chưa giải quyết).** `firestore.rules` trên `main` chưa có khối `match /amenities` nên không ai đọc được tiện ích; `districts` và `reviews` chỉ cho người đã đăng nhập đọc, nên khách thấy "Không tải được mục này" ở mục Tiện ích, tên quận và Đánh giá. A không tự sửa Rules của người khác: D thêm quyền đọc công khai cho `amenities`, `districts`; C cho khách đọc đánh giá `VISIBLE` (research R10 của spec 030).
- **Xóa tài khoản còn thiếu helper của nhóm khác (chưa giải quyết).** Spec 011 US6 gọi các hàm dọn dữ liệu của B (`cancelBookingInTx`, `computeBookingRefund`, `anonymizeBookings`), C (`anonymizeReviews`, `cancelRegistrationInTx`, `leaveWaitlistInTx`…) và D (`sendNotification`, `deleteOwnerApplications`, `hideVenueForOwnerDeletionInTx`…). Chưa có thì bước đó ghi `SKIPPED`; người có đơn đặt sân sắp tới, lượt vãng lai, hoặc chủ sân có cơ sở sẽ bị trả lỗi 500 ở bước chốt. Khi có helper thì chạy `scripts/admin/rerun-deletion-step.ts`.
- **Supabase CLI đọc cả dòng `import` nằm trong comment**, nên `supabase start` báo thiếu `_shared/notifications.ts`. Cách giải quyết: bỏ các dòng `import` mẫu trong comment của `account-deletion-helpers.ts` (`87f7b2e`). Nếu không sửa thì deploy cũng hỏng.
- **Firestore Emulator treo khi gọi `GET ?transaction=`** qua REST. Cách giải quyết: dùng `batchGet` trong transaction; `_shared/firestore.ts` có thêm `query`, `runTransaction` (B, D cần chú ý khi merge).
- **Đăng nhập Google không vào được dù chọn tài khoản xong.** `local.properties` để `USE_EMULATOR=true` mà Firebase Emulator không chạy, nên bước gửi token lên Firebase không ai nhận. Cách giải quyết: đổi `USE_EMULATOR=false` rồi build và cài lại app (cờ đọc lúc build). Cần thống nhất cấu hình mặc định khi demo.
- **Rules `reviews` chặn `get` đánh giá chưa tồn tại** (Rules đọc `resource.data` khi `resource == null`), nên nút "Đánh giá" bên spec 060 sẽ không hiện được. Cách giải quyết: C tách `get`/`list` và cho `get` khi `resource == null`, thêm test R3 (PR #50).
- **Lưới đặt sân trễ 1–2 giây khi mở từ Trang chủ.** Màn 040 phải inflate khoảng 380 ô lưới trên main thread mỗi lần mở. Cách giải quyết: B giữ cache view giữa các lần mở, pre-warm màn lưới, cache dữ liệu sân, lọc slot bận, cập nhật delta (`95647d1`, `5723829`).
- **Đổi thiết kế điều hướng ảnh hưởng spec của người khác.** Thanh dưới mới 5 tab Trang chủ · Tìm kiếm · Lịch đặt · Vãng lai · Cộng đồng, trang Tài khoản mở từ avatar. Spec 060 (B), 080 và 090 (C), 112 (D) còn mô tả theo thanh dưới cũ; danh sách chỗ cần sửa ở `specs/011-account-profile/contracts/ui-screens.md` §6.2. A báo từng người trong buổi họp.
- **Phân tích spec 022 có 2 lỗi HIGH chưa sửa**: cache kết quả AI theo giờ lúc gọi đầu tiên ("tối nay" gửi lại sau 18:00 sẽ mất khung giờ) và thông báo lỗi chưa có nút "Thử lại". Plan/tasks đã merge nguyên trạng; A sửa trước khi code 022.

## 4. Kế hoạch tuần 6 (09/11 – 15/11)

Việc tuần 5 theo kế hoạch còn dở:

- Thành viên 1: CI GitHub Actions; kiểm thử tay spec 011 (T100, T103, T114) và spec 030 (Q9, Q10).
- Thành viên 2: **test 2 người đặt cùng slot** và ghi kết quả; sửa lỗi Lint `DiffUtilEquals`.
- Thành viên 3: báo cáo đánh giá (070); Supabase local.
- Thành viên 4: nhóm 12: duyệt hồ sơ chủ sân, quản lý người dùng (spec 120).
- Việc chung: merge PR #51; thống nhất project ID cho Firebase Emulator; deploy Rules và index mới lên `mobile-22e6c`; chốt M20.

Việc tuần 6:

- Thành viên 1: nhóm 02: chạy lại `/speckit-plan`, `/speckit-tasks` spec 020 theo thiết kế mới, rồi làm tab Tìm kiếm (tìm theo tên/quận, bộ lọc, sắp xếp, lịch sử tìm kiếm); sửa 2 lỗi HIGH của spec 022; spec 030 US5–US6 và Polish.
- Thành viên 2: nhóm 05: phương thức thanh toán giả lập, đặt cọc, voucher; helper xóa tài khoản phần đơn đặt sân; header dùng chung cho tab Lịch đặt (060).
- Thành viên 3: nhóm 08: danh sách và chi tiết buổi vãng lai, đăng ký; Rules cho khách đọc đánh giá `VISIBLE`, deep link `smashnow://review/venue/{venueId}` và `smashnow://dropin/list`.
- Thành viên 4: nhóm 11 theo team contract (duyệt đơn, lịch tổng hợp) đã xong ở spec 112, nên chuyển sang spec 120; Rules đọc `amenities`, `districts`.
- Việc chung: mỗi người review ít nhất 1 PR của người khác; cập nhật spec 060, 080, 090, 112 theo thanh dưới 5 tab.

## 5. Log AI trong tuần

Xem [AI Usage Declaration](AI%20Usage%20Declaration.md) và chat log trong thư mục này:

- [AI_log_1](AI_log_1.md) – A: mục 33–38 (spec 011 US6–US7, spec 030 US1–US4, cập nhật spec 020 và 011); bổ sung mục 26–32 của tuần 4 (spec 011 US3–US5, plan/tasks/analyze spec 021, 022) chưa có trong log nộp tuần 4
- [AI_log_2](AI_log_2.md) – B: mục "13. Triển khai Toàn diện Feature 041" (02/11, chưa có số trong bảng mục lục) và mục 31–34 (tối ưu 040/041)
- [AI_log_3](AI_log_3.md) – C: mục 29 (spec 070 US1)
- [AI_log_4](AI_log_4.md) – D: mục 25–38 (spec 111 giao diện, spec 110, spec 112)

## 6. Minh chứng

Tuần này không đóng gói bộ ảnh chụp app. Minh chứng chạy thử nằm trong repo và PR:

- Spec 011: ảnh Q13, Q15, Q16 (mục chủ sân, chuyển chế độ) ở `docs/features/01-account/screenshots/`; kết quả Q13–Q17 ở `specs/011-account-profile/quickstart.md`.
- Spec 030: kết quả Q8, Q11, Q12 trên máy ảo ghi ở mục 5 của `specs/030-court-detail/quickstart.md` (PR #51).
- Spec 110, 112: kết quả connected UI test trên máy thật ở `specs/112-owner-operations/quickstart.md` và mục 37, 38 của `AI_log_4.md`.

## 7. Video demo

Chưa quay video tuần này. Trong buổi họp 06/11 demo trực tiếp luồng M2 trên emulator: Trang chủ danh sách sân → chi tiết sân (bảng giá, bản đồ, đánh giá) → Đặt sân → lưới khung giờ; kèm avatar mở trang Tài khoản, và các màn chủ sân của D.
