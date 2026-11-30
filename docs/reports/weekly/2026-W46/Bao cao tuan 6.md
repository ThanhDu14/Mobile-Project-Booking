# Báo cáo tuần 6 (06/11 – 13/11/2026) – Nhóm 6 SmashNow

Tuần 6 theo [team contract](https://github.com/ThanhDu14/Mobile-Project-Booking/blob/main/docs/team-contract.md#4-kế-hoạch-10-tuần), họp 13/11, không có mốc. Kế hoạch tuần lấy từ mục 4 của Báo cáo tuần 5. Số liệu tính từ 18:00 06/11 đến 18:00 13/11/2026, chốt lúc 14:35 thứ Sáu 13/11 (`main` ở `aea3e66`); commit và PR sau thời điểm này chưa có trong báo cáo.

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
| 1 – Nguyễn Thành Dự | **Đóng phần code spec 030** (chi tiết sân): US5 khách được mời đăng nhập, thao tác chờ tự chạy lại sau khi đăng nhập, trái tim yêu thích (dùng `FavoriteRepository` của 070), nút chat; US6 cơ sở tạm ngừng hoặc không còn tồn tại; Polish: giao diện máy tính bảng hai cột, rà TalkBack, Espresso `CourtDetailFlowTest`, README nhóm 03. Sửa lỗi gộp `MainActivity` sau merge 120 làm `main` không biên dịch được. **Spec 020 đợt 1** (nền): chuẩn hóa tên tiếng Việt và sinh `nameKeywords` (Kotlin và TS dùng chung file vector), Rules `users/{uid}/searchHistory`, mở đọc `districts`/`amenities` cho khách, 13 index, bộ seed `search-demo` 30 cơ sở. **Spec 020 đợt 2**: domain tìm kiếm (2C) và **US1 tìm sân theo tên hoặc quận** trên tab Tìm kiếm (gợi ý quận khi gõ, bộ lọc quận). Cấp quyền `datastore.indexAdmin` cho service account để tạo được index trên project thật. Thống nhất với B dùng SePay Test mode cho nạp ví 050. Review và merge PR #61 (C), #64 (D); review #59 (C) | PR #51 (merge 07/11), #56 (merge 11/11); commit `9d0ad8f` … `c290bbe`. Spec 020: 8 commit `ec7ea52` … `44c1470` trên nhánh `feature/020-court-search-impl`, **chưa push** lúc chốt số liệu |
| 2 – Lê Quốc Hưng | **Cài đặt spec 060** (lịch đặt của tôi): danh sách 5 tab có đếm số realtime, chi tiết đơn (tiền, chính sách hủy, vé QR), màn hủy có báo giá hoàn tiền và Edge Function `player-cancel-booking`, sinh `qrToken` khi chủ sân duyệt, Edge Function `complete-bookings` chuyển đơn sang COMPLETED/NO_SHOW, hiển thị đơn nhiều khối giờ. Thêm lát cắt tạm của 040: nút "Xác nhận đặt sân" tạo đơn PENDING thật để thử 060 khi chưa có 050. Sửa thông báo đăng nhập khi đặt sân từ chi tiết sân; nối tab Lịch đặt. Nhánh `feature/booking-upcoming-reader` (đọc lịch sắp tới, chưa có PR). Review và merge PR #51 (A), #54 (D), #62, #63 (C) | PR #55 (merge 10/11); commit `630b8e3` … `bbbc717`, `6758a94` |
| 3 – Nguyễn Đức Duy | **Đóng phần code spec 070**: US2 ảnh đánh giá (bucket `review-photos`), US4 chủ sân phản hồi, US5 sửa/xóa, US6 danh sách đánh giá của sân. **Dựng CI GitHub Actions** (Android lint + unit test + build, Edge Functions `deno check` + `deno test` trên Emulator, Firestore Rules) và job giữ Supabase hoạt động; sửa các lỗi có sẵn trên `main` làm CI đỏ (Lint `DiffUtilEquals` của 040, test ghi cứng ngày của 112, lỗi TypeScript ở `_shared/firestore.ts`). **Cài đặt spec 080** (vãng lai) US1–US5: danh sách, bộ lọc, chi tiết buổi; đăng ký 1–4 người, vé QR, thêm người; Lượt vãng lai của tôi; hủy đăng ký (`cancel-drop-in`); đánh giá buổi chơi; Espresso luồng đăng ký. Sửa theo nhờ của A và B: khách xem được đánh giá `VISIBLE` (VD-6), chủ sân chỉ đọc đơn của cơ sở mình (T012). Deploy `register-drop-in`, `cancel-drop-in`, `review` lên project thật. Review và merge PR #56 (A) | PR #57, #58, #59, #61, #62, #63 (đã merge), #60 (đóng, gộp vào #59); commit `84f2662` … `0e7d0cb` |
| 4 – Lê Công Minh Nhựt | **Cài đặt spec 120** (quản trị): duyệt hồ sơ chủ sân (`admin-review-application`), kiểm duyệt báo cáo vi phạm (`admin-moderate-report`), quản lý người dùng (khóa/mở khóa, thu hồi quyền chủ sân, cơ sở vi phạm), thống kê, voucher hệ thống, broadcast thông báo, danh mục; giao diện theo 12 wireframe với BottomNav 5 tab admin. Rà soát lại 120 (PR #64): mở giấy tờ bằng signed URL, sửa truy vấn và phân trang, bỏ override ADMIN theo email, tạo index trên Firebase. **Đồng bộ spec 112 với 080**: `owner-update-session`, hoàn tiền khi chủ sân hủy buổi, check-in bằng QR hoặc mã vé. Review và merge PR #55 (B), #57, #58 (C) | PR #54 (merge 10/11), #64 (merge 13/11); commit `dd97b37` … `5b02336` |

**Việc chung tuần 6:**

- CI GitHub Actions: **đã có trên `main`** từ 11/11 (PR #58, C làm). Cả 5 lần chạy CI trên `main` từ 11/11 đều xanh.
- Merge PR #51 (luồng M2 Trang chủ → chi tiết sân → đặt sân): đã merge 07/11.
- Mỗi người review ít nhất 1 PR của người khác: đạt (A: #59, #61, #64; B: #51, #54, #62, #63; C: #56; D: #55, #57, #58).
- Deploy Rules và index lên `mobile-22e6c`: C deploy Edge Function và index cho 080; D tạo index cho 120 sau khi A cấp quyền `datastore.indexAdmin` (13/11). Chưa thấy ghi nhận deploy toàn bộ `firestore.rules` mới.
- Thống nhất project ID cho Firebase Emulator: chưa có quyết định chung; CI và test Edge Function của C dùng `demo-smashnow`.
- Chốt M20 (từ tuần 3), cập nhật spec 060, 080, 090, 112 theo thanh dưới 5 tab: chưa thấy ghi nhận trong repo.

**So với kế hoạch tuần 6:**

| Thành viên | Việc theo kế hoạch | Kết quả |
|---|---|---|
| 1 – Nguyễn Thành Dự | 02: tab Tìm kiếm (tìm theo tên/quận, bộ lọc, sắp xếp, lịch sử); sửa 2 lỗi HIGH của spec 022; spec 030 US5–US6 và Polish. Tồn tuần 5: CI, kiểm thử tay 011 (T100, T103, T114) và 030 (Q9, Q10) | 030 US5, US6, Polish xong (PR #56); còn 7 task kiểm thử. 020: phần nền và US1 tìm theo tên/quận xong nhưng chưa push; bộ lọc chỉ có quận. **Chưa làm**: bộ lọc giá/giờ/tiện ích, sắp xếp, lịch sử tìm kiếm; 2 lỗi HIGH của 022; kiểm thử tay 011, 030. CI do C làm |
| 2 – Lê Quốc Hưng | 05: thanh toán giả lập, đặt cọc, voucher; helper xóa tài khoản phần đơn đặt sân; header dùng chung cho tab Lịch đặt. Tồn tuần 5: test 2 người đặt cùng slot, sửa Lint `DiffUtilEquals` | **Làm thêm**: spec 060 (42/48 task, lịch tuần 7 theo team contract). **Chưa làm**: 050 (0/42 task); chưa có kết quả test 2 người đặt cùng slot trong log. Lint `DiffUtilEquals` đã được C sửa trong PR #58 |
| 3 – Nguyễn Đức Duy | 08: danh sách, chi tiết buổi vãng lai, đăng ký; Rules cho khách đọc đánh giá `VISIBLE`, deep link `smashnow://review/venue/{venueId}` và `smashnow://dropin/list`. Tồn tuần 5: báo cáo đánh giá (070), Supabase local | Spec 080 xong US1–US5 (69/72 task), vượt kế hoạch (US3 vé, US4 hủy là việc tuần 7). Rules đánh giá cho khách xong (VD-6). 070 còn 10 task (T038, T041 cần Docker cho Supabase local). Supabase local chạy được trong CI |
| 4 – Lê Công Minh Nhựt | Chuyển sang spec 120; Rules đọc `amenities`, `districts` | Spec 120 xong (75/75 task, PR #54, #64). Rules `amenities`, `districts` trên `main` vẫn yêu cầu đã đăng nhập (`isInitialized()`), khách chưa đọc được; A đã sửa thành đọc công khai trong nhánh 020 (T207), chưa push. Rules `venues` cho chi tiết sân (VD-1b, VD-3, VD-4, VD-10) vẫn `[BLOCKED: D]` |

### 1.2. Trạng thái spec

✅ có · — chưa có. Số task lấy theo dòng `- [x]` trong `tasks.md` trên `main` (`aea3e66`), hoặc trên nhánh nếu ghi rõ.

| Spec | plan.md | tasks.md | Mã ứng dụng |
|---|---|---|---|
| `010-account-auth` | ✅ | ✅ | Đã merge (81/83 task) |
| `011-account-profile` | ✅ | ✅ | Đã merge, có US8 avatar (PR #51, tuần này; 105/114 task, còn kiểm thử tay) |
| `020-court-search` | ✅ | ✅ | Trang chủ (US5) đã merge (PR #51). Phần nền, 2C và US1 trên nhánh `feature/020-court-search-impl` chưa push (38/121 task đã tick; T040–T055 của US1 có code nhưng chưa tick). Trên `main`: 4/111 |
| `021-court-map` | ✅ | ✅ | — |
| `022-ai-court-search` | ✅ | ✅ | — |
| `030-court-detail` | ✅ | ✅ | Đã merge US1–US6 và Polish (PR #51, #56, tuần này; 71/78 task, còn 7 task kiểm thử) |
| `040-booking-slot-grid` | ✅ | ✅ | Đã merge (41/43 task); thêm lát cắt tạo đơn PENDING (PR #55) |
| `041-weekly-recurring-booking` | ✅ | ✅ | Đã merge (43/44 task) |
| `050-payment-voucher` | ✅ | ✅ | — (đã chọn SePay Test mode cho nạp ví, đang làm) |
| `060-my-bookings` | ✅ | ✅ | Đã merge (PR #55, tuần này; 42/48 task, còn hủy theo chuỗi và test tích hợp) |
| `070-review-favorite` | ✅ | ✅ | Đã merge US1–US6 (PR #57, tuần này; 68/78 task) |
| `080-drop-in-session` | ✅ | ✅ | Đã merge US1–US5 và Polish (PR #59, #61, #62, #63, tuần này; 69/72 task) |
| `081`, `090`, `091`, `100` | ✅ | ✅ | — |
| `110-owner-onboarding` | ✅ | ✅ | Đã merge (35/35 task) |
| `111-owner-venue-setup` | ✅ | ✅ | Đã merge (39/39 task) |
| `112-owner-operations` | ✅ | ✅ | Đã merge (58/58 task); đồng bộ phần vãng lai với 080 (tuần này) |
| `120-admin` | ✅ | ✅ | Đã merge (PR #54, #64, tuần này; 75/75 task) |

Có mã trên `main`: 13 spec (010, 011, 020 phần Trang chủ, 030, 040, 041, 060, 070, 080, 110, 111, 112, 120), tăng từ 8 spec ở tuần 5. Còn 7 spec chưa có mã: 021, 022, 050, 081, 090, 091, 100.

### 1.3. Kết quả kiểm thử

| Kiểm thử | Kết quả |
|---|---|
| `./gradlew lint testDebugUnitTest assembleDebug` trên `main` (`aea3e66`, chạy lại lúc chốt số liệu) | Unit test **1183/1183** đạt; **Lint 0 lỗi Error** (793 cảnh báo); `assembleDebug` build được. Lệnh gộp `BUILD SUCCESSFUL` (tuần 5: Lint 1 Error, 618 test) |
| CI GitHub Actions trên `main` (từ 11/11) | 5/5 lần chạy xanh cả 3 job (Android, Edge Functions, Firestore Rules) |
| Nhánh `feature/020-court-search-impl` (A) sau khi merge `main` mới nhất: unit test, build | 1260/1260 (gói `feature.search` 67 test); `assembleDebug` đạt |
| Spec 030 (A), PR #56 | Unit test 939/940 (32 test mới của 030 xanh; test đỏ của 112 đã được sửa sau đó); `firestore-tests` 191/198 (VD-1b, VD-3, VD-4, VD-10 `[BLOCKED: D]`, VD-6 `[BLOCKED: C]` nay đã sửa) |
| Spec 060 (B), PR #55 | Unit test cho bộ tính khối giờ, `BookingConfirmSliceTest` (4), `RefundPolicyTest`, repository, ViewModel; test handler `complete-bookings`, `owner-approve-booking`; 7 test Rules PENDING. Mục "kết quả lint/test trước khi merge" trong PR còn để TODO; CI lúc đó chưa có |
| Spec 070 (C), PR #57 | Unit test 965/966; Deno `review/` 65/65. Test SQL bucket ảnh chưa chạy (cần Docker) |
| Spec 080 (C), PR #59, #62, #63 | Deno 102/102 (review, register/cancel-drop-in, `_shared/dropin`) trên Emulator; 20 người đăng ký cùng lúc 10/10 lần đúng sức chứa; lint + 1163 unit test + build xanh; `firestore-tests` 220/224 (4 ca `[BLOCKED: D]`); thử trên máy ảo: Q8, Q9, tab Sắp tới, chế độ tối |
| Spec 120 (D), PR #64 | JVM 129 test đạt (2 bỏ qua trên Windows); 7 bộ test Edge admin 40 đạt; tích hợp Emulator/Supabase local 3 đạt; **instrumentation trên máy thật Vivo 24/24**; Firestore Rules 223 đạt, 4 ca đỏ là VD-* của 030 (mục 3) |

## 2. Thống kê commit

Commit nội dung (không tính merge commit), lấy từ mọi nhánh trên `origin`, từ 18:00 06/11 đến 18:00 13/11/2026. Chi tiết ở [Git Commit Log Total](Git%20Commit%20Log%20Total.md).

```bash
git fetch --all
git shortlog -sne --no-merges --remotes --since="2026-11-06 18:00" --until="2026-11-13 18:00"
```

| Thành viên | Commit nội dung | PR đã mở | PR đã merge | Merge PR của người khác | Review PR của người khác |
|---|---|---|---|---|---|
| 1 – Nguyễn Thành Dự | 5 (thêm 8 chưa push) | 1 (#56) | 2 (#51, #56) | #61, #64 | #59, #61, #64 |
| 2 – Lê Quốc Hưng | 24 (`git shortlog` ra 43, xem ghi chú) | 1 (#55) | 1 (#55) | #51, #54, #62, #63 | #51, #54, #62, #63 |
| 3 – Nguyễn Đức Duy | 40 | 7 (#57–#63) | 6 (#57, #58, #59, #61, #62, #63) | #56 | #56 |
| 4 – Lê Công Minh Nhựt | 6 | 2 (#54, #64) | 2 (#54, #64) | #55, #57, #58 | #55, #57, #58 |

- **Hưng**: `git shortlog` đếm 43, nhưng 19 trong số đó là bản sao của commit cũ (của cả 4 người, từ 19/10 đến 06/11), được tạo lại dưới tên Hưng lúc 00:19 08/11 khi viết lại lịch sử nhánh `060-my-bookings`, rồi vào `main` qua PR #55. Báo cáo không tính 19 bản sao này (mục 3).
- **Dự**: 5 commit trên `origin` là spec 030 (PR #56). 8 commit spec 020 (nền, 2C, US1) và tab Cơ sở của chủ sân ở trên máy, chưa push lúc chốt; push trước 18:00 thì được tính 13.
- 3 commit đầu của Nhựt (18:14–22:01 06/11) làm sau mốc chốt tuần 5, tính vào tuần này. PR #54 mở 19:35 06/11, merge 10/11.
- PR #59 được GitHub đánh dấu đã merge khi merge PR #61 (nhánh của #61 tách từ #59), nên không có người bấm merge; A đã approve cả hai.
- Cả 4 người đều đủ 5 commit/tuần theo team contract (Dự vừa đủ 5 tính trên `origin`).

## 3. Vấn đề gặp phải và cách giải quyết

- **Lịch sử nhánh `060-my-bookings` bị viết lại, tạo bản sao commit của người khác trên `main` (chưa giải quyết).** Lúc 00:19 08/11, 25 commit được tạo lại với tác giả là Hưng, cùng ngày giờ mới; 19 commit là bản sao của commit cũ (ví dụ `4e06716` là bản sao của `d2017c8` của Dự, `0cf4c29` của `d6c2875` của Duy, `fd04f99` của `ea73618` của Nhựt). PR #55 merge nhánh này nên `main` có cả bản gốc lẫn bản sao, làm `git log`, `git blame` và số liệu commit bị nhiễu. Không mất code. Cách giải quyết: không rebase hoặc đổi tác giả trên nhánh đã push; cập nhật nhánh bằng `git merge origin/main`. Đề xuất không sửa lịch sử `main` (force push ảnh hưởng cả 4 người), chỉ ghi chú trong Git Commit Log; cần chốt trong buổi họp.
- **Rules tạm cho người chơi tự tạo đơn PENDING (PR #55).** Để thử 060 với dữ liệu thật khi chưa có 050, Rules `bookings` cho phép chủ đơn tự tạo đơn PENDING từ app. Đây là lỗ hổng nếu để lâu (tự đặt giá, bỏ qua giữ chỗ). Cách giải quyết: B gỡ quy tắc này ngay khi 050 xác nhận đơn ở server. Ngoài ra còn 23 document HOLD cũ của 041 trên project thật chưa dọn (chờ quyết định T045).
- **Rules `venues` làm 4 test chi tiết sân vẫn đỏ (chưa giải quyết).** VD-1b, VD-3, VD-4, VD-10 `[BLOCKED: D]`: khách mở cơ sở không tồn tại thấy "Sân tạm ngừng hoạt động" thay vì "Sân không còn tồn tại", người đã đăng nhập mở cơ sở `HIDDEN` thấy lỗi chung. CI bỏ qua các ca `[BLOCKED: X]` qua biến `SKIP_BLOCKED` nên vẫn xanh. D cần sửa Rules `venues` theo research R10 của spec 030. VD-6 (khách đọc đánh giá) C đã sửa (`635b246`).
- **Khách chưa đọc được `districts`, `amenities` trên `main`.** Rules dùng `isInitialized()` (phải có vai trò trong token), nên khách thấy lỗi ở tên quận, tiện ích và bộ lọc khu vực. A đổi thành `allow read: if true` (T207 spec 020) và sửa `districts.test.ts`; có trong nhánh 020, chưa push.
- **Xung đột khi gộp `MainActivity.kt` và `firestore.indexes.json` lặp lại.** Merge 120 admin (`8499389`) gộp sai `MainActivity.kt` (còn `tab_account` cũ, `when` thiếu nhánh) làm `main` không biên dịch được; A sửa trong `9d0ad8f` (PR #56). Ngày 13/11, khi gộp `main` vào nhánh 020 lại xung đột: `tab_search` (A) với `tab_drop_in` (C), và index `venues` (A) với `dropInSessions` (C). Cách giải quyết: giữ cả hai bên, chạy lại unit test và build (1260/1260). Nên merge `main` vào nhánh thường xuyên và để CI chặn PR không biên dịch được (CI giờ đã có).
- **Lỗi có sẵn trên `main` làm CI đỏ ngay từ đầu.** Lint `DiffUtilEquals` ở `SlotMatrixRowAdapter.kt` (040), `OwnerBookingsViewModelTest` ghi cứng ngày 06/11 (112), 4 lỗi TypeScript ở `_shared/firestore.ts`. Cách giải quyết: C sửa trong cùng PR #58 dựng CI; `main` giờ Lint 0 lỗi Error, 1183/1183 test đạt.
- **Dữ liệu cơ sở mới tạo làm sai kết quả tìm kiếm (chưa giải quyết).** Khi xem lại để làm 020, A phát hiện Edge Function duyệt đơn ghi `minPricePerHour: 0` thay vì `null`, nên cơ sở mới hiện "từ 0 đ/giờ" và đứng đầu khi sắp theo giá; màn sửa cơ sở của chủ sân không ghi lại `nameKeywords` khi đổi tên, nên cơ sở đổi tên không tìm được (T212). Cần D sửa (đưa vào kế hoạch tuần 7).
- **Nhiều người đăng ký vãng lai cùng lúc bị `503 BUSY` trên Emulator.** Các transaction cùng đọc một buổi kẹt nhau tới "Transaction lock timeout". Cách giải quyết: C xếp hàng request theo từng buổi trong `register-drop-in`, thử lại 8 lần khi `ABORTED`; 20 người đăng ký cùng lúc 10/10 lần đúng sức chứa.
- **Không tạo được index trên project thật.** Service account `firebase-adminsdk` thiếu quyền tạo index. Cách giải quyết: A (owner project) cấp vai trò `roles/datastore.indexAdmin` ngày 13/11.
- **Máy của Duy gặp sự cố màn hình xanh (11/11).** Repo trên máy hỏng; C khôi phục repo và AI log (mục 31, 36 của `AI_log_3.md`) trước khi làm tiếp.
- **Bảng mục lục của AI log chưa khớp thân file.** `AI_log_2.md` thiếu dòng mục 41; `AI_log_3.md` bảng mới đến mục 30 trong khi thân file đến mục 38. B, C cần bổ sung.

## 4. Kế hoạch tuần 7 (16/11 – 22/11)

Việc tuần 6 theo kế hoạch còn dở:

- Thành viên 1: push nhánh 020 và mở PR (nền, 2C, US1); 020 US2 (lọc giá, giờ trống, tiện ích), US3 (sắp xếp, khoảng cách), US4 (lịch sử tìm kiếm); sửa 2 lỗi HIGH của spec 022; kiểm thử tay 011 và 030 (T070–T072, T076 trên Emulator).
- Thành viên 2: nhóm 05 (050): thanh toán giả lập, đặt cọc, voucher, rồi gỡ Rules tạm tạo đơn PENDING; **test 2 người đặt cùng slot**; helper xóa tài khoản phần đơn đặt sân.
- Thành viên 3: 070 còn T009, T025, T038, T041, T073–T078; 080 còn T020, T065 (các kịch bản Q còn lại, ảnh minh chứng).
- Thành viên 4: Rules `venues` cho VD-1b, VD-3, VD-4, VD-10; `minPricePerHour = null` khi duyệt cơ sở mới; ghi `nameKeywords` khi đổi tên cơ sở (T212 của 020).
- Việc chung: chốt project ID cho Firebase Emulator; deploy `firestore.rules` mới lên `mobile-22e6c`; chốt M20; cập nhật spec 060, 090, 112 theo thanh dưới 5 tab.

Việc tuần 7 theo team contract:

- Thành viên 1: nhóm 02: bản đồ marker, gợi ý sân gần (spec 021). Nhóm 03 (thư viện ảnh, bảng giá) đã xong ở spec 030. Hỗ trợ B phần nạp ví qua SePay Test mode (Edge Function `wallet-topup-create`, `sepay-webhook`) theo đã thống nhất ngày 13/11.
- Thành viên 2: nhóm 06 phần lớn đã xong ở 060 tuần này; làm nốt hủy theo chuỗi (T021, T028, T037) và test tích hợp transaction (T042), dọn HOLD cũ của 041.
- Thành viên 3: nhóm 08: hàng chờ (spec 081). Hủy và vé QR đã xong ở 080.
- Thành viên 4: nhóm 10: FCM, thông báo đặt/hủy/nhắc lịch (spec 100).
- Việc chung: không rebase hoặc đổi tác giả trên nhánh đã push; mọi PR phải xanh CI và có ít nhất 1 approve trước khi merge; mỗi người review ít nhất 1 PR của người khác.

## 5. Log AI trong tuần

Xem [AI Usage Declaration](AI%20Usage%20Declaration.md) và chat log trong thư mục này:

- [AI_log_1](AI_log_1.md) – A: mục 39–41 (spec 030 US5, US6, Polish; spec 020 đợt 1 và đợt 2)
- [AI_log_2](AI_log_2.md) – B: mục 35–41 (spec 060)
- [AI_log_3](AI_log_3.md) – C: mục 30–38 (spec 070 US2–US6, CI, spec 080)
- [AI_log_4](AI_log_4.md) – D: mục 39–47 (spec 120, đồng bộ 112 với 080)

## 6. Minh chứng

Tuần này không đóng gói bộ ảnh chụp app. Minh chứng chạy thử nằm trong repo và PR:

- CI: lịch sử chạy GitHub Actions của `main` và từng PR ở tab Actions của repo.
- Spec 030: kết quả kiểm thử và checklist ở mục 5 của `specs/030-court-detail/quickstart.md` (PR #56).
- Spec 080: kết quả thử trên máy ảo trong mô tả PR #61, #63 và mục 34–38 của `AI_log_3.md`.
- Spec 120: kết quả instrumentation trên máy thật trong mô tả PR #64 và mục 47 của `AI_log_4.md`.

## 7. Video demo

Chưa quay video tuần này. Các luồng có thể demo trên emulator: chi tiết sân (yêu thích, sân tạm ngừng), tab Tìm kiếm theo tên/quận (nhánh 020), Lịch đặt của tôi và hủy đơn, đăng ký vãng lai và vé QR, các màn quản trị.
