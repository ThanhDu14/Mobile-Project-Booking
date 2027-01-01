# Báo cáo tuần 9 (27/11 – 04/12/2026) – Nhóm 6 SmashNow

Tuần 9 theo [team contract](https://github.com/ThanhDu14/Mobile-Project-Booking/blob/main/docs/team-contract.md#4-kế-hoạch-10-tuần), mốc **M4: Bản beta**, họp 04/12. Tuần 8 (mốc M3, demo lần 1 ngày 27/11) không có báo cáo riêng, nên kế hoạch tuần lấy theo bảng tuần 9 của team contract. Số liệu tính từ 18:00 27/11 đến 18:00 04/12/2026, chốt lúc 21:30 thứ Sáu 04/12 (`main` ở `dfe9817`). Từ 18:00 đến lúc chốt không có commit hay PR mới.

**Video demo tuần này:** [SmashNow – Đồ án môn học Mobile Development HCMUS](https://youtu.be/EBG9L0RGt8I) (YouTube, kênh của Nguyễn Đức Duy). Xem mục 7.

| Thành viên | MSSV | Họ tên | GitHub | Nhóm tính năng |
|---|---|---|---|---|
| 1 (A) | 24120288 | Nguyễn Thành Dự | ThanhDu14 | 01 Tài khoản · 02 Tìm kiếm sân · 03 Chi tiết sân |
| 2 (B) | 24120184 | Lê Quốc Hưng | LqHung06 | 04 Đặt sân · 05 Thanh toán và khuyến mãi · 06 Quản lý lịch đặt |
| 3 (C) | 24120294 | Nguyễn Đức Duy | DucDuyNguyen15-IT | 07 Đánh giá và yêu thích · 08 Đặt lịch vãng lai · 09 Cộng đồng và chat |
| 4 (D) | 24120211 | Lê Công Minh Nhựt | lecongminhnhut | 10 Thông báo · 11 Quản lý sân (chủ sân) · 12 Quản trị (admin) |

Như tuần 7, A vẫn giữ thanh toán (050) của nhóm 05, B giữ tìm kiếm sân (020, 021, 022) của nhóm 02.

## 1. Công việc đã hoàn thành

### 1.1. Việc của từng thành viên

| Thành viên | Công việc | Minh chứng |
|---|---|---|
| 1 – Nguyễn Thành Dự | **Sửa lỗi sau demo lần 1 ở màn chủ sân** (PR #77):<br>• hết crash khi mở tab Lịch/Đơn đặt/Sân của chủ sân từ tab Tin nhắn;<br>• cho giờ đóng cửa 24:00 (kiểm tra dữ liệu và sinh slot 30 phút);<br>• làm lại danh sách sân, thẻ sân, bảng giá, khóa slot, thống kê (có bố cục `w600dp`);<br>• thêm test Rules: người chơi khác không giữ lại được slot đã BOOKED.<br>**Tài khoản nhận tiền và thanh toán giả lập (050)** (PR #78), vì nhóm vẫn chưa có tài khoản SePay:<br>• chủ sân nhập ngân hàng, số tài khoản, tên chủ tài khoản ở màn Thông tin cơ sở;<br>• Edge Function `booking-payment-simulate` chạy đúng lõi chốt đơn của `sepay-webhook`, chỉ bật khi có `PAYMENT_SIMULATOR_ENABLED=true`, bấm lại trả DUPLICATE;<br>• màn VietQR có nút "Giả lập đã chuyển khoản" (chỉ bản debug).<br>**Đồng bộ giao diện chủ sân và admin** (PR #80):<br>• header, bố cục `w600dp` của các màn chủ sân/admin;<br>• cơ sở mới duyệt ở trạng thái `SETUP`, chủ sân tạo đủ số sân đã khai rồi mới mở được.<br>**Deploy** toàn bộ 52 Edge Function lên Supabase cloud (30/11) để APK demo dùng cloud, không cần cáp.<br>Review và merge PR #84, #85, #86 (C); mở PR #87 đưa nội dung #85, #86 vào `main` | PR #77, #78 (merge 28/11), #80 (merge 30/11), #87 (merge 02/12); commit `370958f`, `fac438a`, `dd6405b`, `692d35a`, `436aeed` |
| 2 – Lê Quốc Hưng | Không có commit trong tuần. Review, approve và merge 6 PR của người khác: #79, #83 (D), #80, #87 (A), #81, #82 (C) | Lịch sử review trên GitHub |
| 3 – Nguyễn Đức Duy | **Hoàn tất các task còn lại của 080, 081, 090, 091** (PR #81):<br>• chạy đủ test tự động: lint, 1777 unit test, deno 684/684, Rules 351/351, pgTAP 27/27;<br>• Espresso trên máy ảo: 080 T020, T061; 081 T049; 090 T070 (test mới `CreateGroupAndEventFlowTest`); 091 T024, T054;<br>• sửa 3 lỗi tìm được: lọc giá vãng lai luôn báo `INVALID_ARGUMENT` (thêm `orderBy` và 4 composite index), crash khi bấm "Đánh giá buổi chơi" (đổi sang deep link), seed 090 dùng id bài không phải UUID;<br>• kiểm thử thủ công 4 spec, không còn kịch bản "Không đạt".<br>**Kiểm thử giao diện nhóm 07–09 và sửa 20 lỗi** (PR #82): 1 lỗi Cao, 5 Trung bình, 14 Thấp; ép ngôn ngữ app vi-VN (kể cả Android 13+).<br>**Đồng bộ UX toàn app** (PR #84, #85, #86, vào `main` qua #87):<br>• đợt 1: chuyển màn, style nút/ô nhập, 17 nút lên vùng chạm 48dp;<br>• đợt 2: skeleton khi tải, dấu tích khi thanh toán xong, màn trống, nhập SĐT có dấu cách/chấm;<br>• đợt 3: `docs/design/ux-guidelines.md` và bảng 81 màn đạt/chưa.<br>**Quay và đăng video demo** (mục 7) | PR #81, #82 (merge 30/11), #84, #85, #86 (merge 01/12); commit `7c4dad1` … `dc9700b`; báo cáo `docs/validation/ui-review-07-08-09-2026-11-30.md` |
| 4 – Lê Công Minh Nhựt | **Feature 120 (admin) sửa và kiểm thử hồi quy trên vivo** (PR #79):<br>• thống kê cơ sở theo ngày từ đơn đặt, kiểm tra và ngừng mục danh mục, quản lý tài khoản/cơ sở;<br>• thu hồi phiên admin cũ, quyền gửi thông báo SYSTEM, hồ sơ chủ sân có ngày nộp dạng cũ, mã voucher không trùng;<br>• thử ngắt mạng, bấm lặp, mở lại sau khi dừng app; hai admin duyệt cùng lúc (một 200, một 409);<br>• chạy đủ ma trận thiết bị, đóng R120-31: 48/48 ca trên vivo V2247 (sáng/tối, phone/`w600dp`).<br>**Chat và check-in** (PR #79, #83):<br>• giữ lịch sử tin nhắn khi phân trang và kết nối lại;<br>• mã đặt sân và vé vãng lai dạng ngắn (`SN2812`, `DI7K3QXZ9M`) tra được ở server; deploy `checkin-booking` lên cloud;<br>• giảm listener trùng ở hàng chờ admin (4 → 1), sửa biểu mẫu ngày giờ admin/chủ sân.<br>**Feature 100 (thông báo) nghiệm thu FCM thật, đóng T056** (PR #88, đang mở):<br>• tìm ra cron `notification-delivery` và `booking-reminders` trên cloud chưa chạy, bật lại với mốc cutover (64 job cũ chuyển `SKIPPED`, không gửi lại thông báo cũ);<br>• thử lại đăng ký token FCM khi ghi Firestore lỗi; giữ stack OWNER khi mở thông báo;<br>• hiện nội dung push khi mở khóa, ẩn trên màn hình khóa bảo mật;<br>• sửa Trung tâm thông báo không tải được khi có mục ngày ISO cũ;<br>• FCM thật đạt ở foreground, background và cold-start trên vivo.<br>Review và merge PR #77, #78 (A) | PR #79 (merge 30/11), #83 (merge 30/11), #88 (mở 04/12, CI xanh, chưa review); commit `0c024bd` … `dade21d` |

**Việc chung tuần 9 (theo team contract):**

- Sửa lỗi sau đóng băng tính năng: đạt. Các PR trong tuần đều là sửa lỗi, kiểm thử, giao diện; phần "thanh toán giả lập" (#78) là cách chạy thử 050 khi chưa có SePay, không thêm tính năng mới cho người dùng thật.
- Kiểm tra 4 trạng thái màn hình, chế độ tối, màn hình `w600dp`: làm một phần.
  - D chạy admin ở cả 4 cấu hình (sáng/tối × phone/`w600dp`).
  - C quét 81 layout: 14/30 màn danh sách đạt cả trạng thái tải lẫn màn trống; chưa đạt chủ yếu ở màn chủ sân và admin.
  - C sửa 20 lỗi giao diện nhóm 07–09 nhưng chưa kiểm `w600dp`, offline, Android 12 trở xuống.
- Kiểm thử chéo nhóm của người khác: chưa thấy ghi nhận. A sửa màn chủ sân/admin (nhóm của D) nhưng là sửa lỗi demo, không có báo cáo kiểm thử chéo nhóm B. C kiểm thử nhóm của chính mình (07–09). B, D không có kiểm thử chéo.
- Merge `develop` → `main` làm bản beta: repo không dùng nhánh `develop`, mọi PR vào thẳng `main`. Chưa gắn tag bản beta.
- Mọi PR phải xanh CI và có ít nhất 1 approve trước khi merge: đạt. Cả 11 PR merge trong tuần đều có approve của thành viên khác, và các lần merge vào `main` đều xanh CI. Riêng #78, #85, #86 merge vào nhánh trung gian thay vì `main` (mục 3).
- Mỗi người review ít nhất 1 PR của người khác: A, B, D đạt; C không review PR nào (tuần thứ hai liên tiếp).

**So với kế hoạch tuần 9 (team contract):**

| Thành viên | Việc theo kế hoạch | Kết quả |
|---|---|---|
| 1 – Nguyễn Thành Dự | Kiểm thử chéo nhóm của B; Espresso cho luồng đăng nhập | **Chưa làm** cả hai. Thay vào đó sửa lỗi demo màn chủ sân (#77), thanh toán giả lập (#78), đồng bộ giao diện chủ sân/admin (#80) và deploy Edge Function lên cloud |
| 2 – Lê Quốc Hưng | Kiểm thử chéo nhóm của C; test Emulator cho đặt lịch | **Chưa làm**. Chỉ review và merge 6 PR. 0 commit, dưới cam kết 5 commit/tuần |
| 3 – Nguyễn Đức Duy | Kiểm thử chéo nhóm của D; Espresso cho đăng ký vãng lai | Espresso đăng ký vãng lai: **đạt** (080 T020, T061; `RegisterDropInFlowTest`, `WaitlistFlowTest`). Kiểm thử chéo nhóm D: chưa có; đợt UX có sửa layout chủ sân (đơn đặt, đăng ký chủ sân). **Làm thêm**: sửa 20 lỗi giao diện, đồng bộ UX toàn app, video demo |
| 4 – Lê Công Minh Nhựt | Kiểm thử chéo nhóm của A; Espresso cho duyệt chủ sân | Espresso duyệt chủ sân: **đạt** (ma trận 48/48 ca trên vivo, gồm duyệt hồ sơ và kiểm duyệt). Kiểm thử chéo nhóm A: chưa có. **Làm thêm**: nghiệm thu FCM thật và đóng T056 của spec 100 |

### 1.2. Trạng thái spec

✅ có · — chưa có. Số task lấy theo dòng `- [x]` trong `tasks.md` trên `main` (`dfe9817`), hoặc trên nhánh nếu ghi rõ. Cột "Đầu tuần" là số task trên `main` lúc 18:00 27/11.

| Spec | plan.md | tasks.md | Đầu tuần | Cuối tuần | Ghi chú tuần 9 |
|---|---|---|---|---|---|
| `010-account-auth` | ✅ | ✅ | 81/83 | 81/83 | |
| `011-account-profile` | ✅ | ✅ | 105/114 | 105/114 | Còn kiểm thử tay; nhập SĐT có dấu cách/chấm (#85) |
| `020-court-search` | ✅ | ✅ | 76/114 | 76/114 | Skeleton kết quả tìm kiếm (#85) |
| `021-court-map` | ✅ | ✅ | 47/84 | 47/84 | |
| `022-ai-court-search` | ✅ | ✅ | 97/135 | 97/135 | |
| `030-court-detail` | ✅ | ✅ | 71/78 | 71/78 | |
| `040-booking-slot-grid` | ✅ | ✅ | 46/48 | 46/48 | Giờ đóng cửa 24:00, test slot BOOKED (#77) |
| `041-weekly-recurring-booking` | ✅ | ✅ | 43/44 | 43/44 | |
| `050-payment-voucher` | ✅ | ✅ | 57/69 | 57/69 | Tài khoản nhận tiền, thanh toán giả lập (#78); biên nhận có dấu tích (#85) |
| `060-my-bookings` | ✅ | ✅ | 42/48 | 42/48 | Skeleton, màn trống (#85) |
| `070-review-favorite` | ✅ | ✅ | 68/78 | 68/78 | Sửa lỗi giao diện đánh giá (#82) |
| `080-drop-in-session` | ✅ | ✅ | 69/72 | 69/72 | Espresso T020, T061 chạy lại; sửa lọc giá, crash đánh giá (#81). C chưa tick vì còn mục cần người/máy thật |
| `081-drop-in-waitlist` | ✅ | ✅ | 51/54 | 51/54 | Kiểm thử thủ công 7/8 đạt (M5 chưa kiểm) |
| `090-community-group` | ✅ | ✅ | 71/75 | 71/75 | Thêm Espresso T070, sửa seed (#81) |
| `091-chat` | ✅ | ✅ | 56/59 | 56/59 | Giữ lịch sử khi phân trang/kết nối lại (#79) |
| `100-notification` | ✅ | ✅ | 55/56 | 55/56 | **56/56 trên nhánh PR #88** (đóng T056) |
| `110-owner-onboarding` | ✅ | ✅ | 38/38 | 38/38 | Cơ sở mới ở trạng thái `SETUP` (#80) |
| `111-owner-venue-setup` | ✅ | ✅ | 52/52 | 52/52 | Tài khoản nhận tiền (#78) |
| `112-owner-operations` | ✅ | ✅ | 73/73 | 76/77 | Thêm 4 task check-in mã ngắn, xong 3 (#83) |
| `120-admin` | ✅ | ✅ | 75/75 | 90/90 | Thêm 15 task sửa và nghiệm thu, xong cả 15 (#79) |

Cả 20 spec đều có mã trên `main`. Tuần 9 không có spec mới có mã (050, 091, 100 đã lên `main` trong tuần 8).

### 1.3. Kết quả kiểm thử

| Kiểm thử | Kết quả |
|---|---|
| `./gradlew lint testDebugUnitTest assembleDebug` trên `main` (`dfe9817`, chạy lại lúc chốt số liệu) | Unit test **1812/1812** đạt, 0 bỏ qua; **Lint 0 lỗi Error** (923 cảnh báo); `assembleDebug` build được. Lệnh gộp `BUILD SUCCESSFUL` (tuần 7: 1536 test, 812 cảnh báo) |
| CI GitHub Actions trên `main` | 7/8 lần chạy xanh cả 3 job (Android, Edge Functions, Firestore Rules). Lần còn lại (merge #82, `4301af6`) bị hủy vì merge #83 ngay sau đó, không phải đỏ. PR #88 đang mở cũng xanh cả 3 job |
| Spec 080, 081, 090, 091 (C), PR #81 | lintDebug 0 Error; 1777 unit test; deno 684/684; Firestore Rules 351/351; pgTAP 27/27. Espresso trên máy ảo: 080 T020 (12 ca), T061; 081 T049; 090 T070; 091 T024, T054. Thủ công: 080 8 đạt, 3 một phần, 4 chưa kiểm; 081 7/8 đạt; 090 9 đạt, 5 một phần, 1 chưa kiểm; 091 Q5–Q7 đạt |
| Giao diện nhóm 07–09 (C), PR #82 | 20 lỗi được tái hiện và kiểm lại trên máy ảo Pixel_9_Pro (API 37), có ảnh trước/sau; 1780 unit test, lint 0 Error |
| Đồng bộ UX (C), PR #84–#87 | CI xanh; Espresso `MyBookingsScreensUiTest`, `OwnerBookingsLayoutTest` xanh; ảnh trước/sau trong `docs/validation/ux-sync-phase1-2026-11-30`, `ux-sync-phase2-2026-11-30` |
| Spec 120, 112 (D), PR #79, #83 | Rules 353 ca, Edge 79 ca, tích hợp 36 ca; ma trận vivo V2247 48/48 ca, 108 ảnh; check-in mã ngắn: quét QR bằng camera thật trên Samsung A54, nhập tay trên vivo, 43 ca JVM và 109 ca Deno/Emulator |
| Spec 100 (D), PR #88 | 1.818 ca JVM (62 ca thông báo), lint 0 lỗi; 69 ca fake FCM, Rules 48/48, tích hợp Auth/Firestore Emulator 20/20; FCM thật đạt foreground/background/cold-start trên vivo, receipt `SENT` |
| Spec 050, owner (A), PR #77, #78 | `deno test` `booking-payment-simulate` và `sepay-webhook`: 18 test đạt; unit test `*owner*`, `*payment*` đạt (thêm `OwnerPayoutAccountTest`) |

## 2. Thống kê commit

Commit nội dung (không tính merge commit), lấy từ mọi nhánh trên `origin`, từ 18:00 27/11 đến 18:00 04/12/2026. Chi tiết ở [Git Commit Log Total](Git%20Commit%20Log%20Total.md).

```bash
git fetch --all
git shortlog -sne --no-merges --remotes --since="2026-11-27 18:00" --until="2026-12-04 18:00"
```

| Thành viên | Commit nội dung | PR đã mở | PR đã merge | Merge PR của người khác | Review PR của người khác |
|---|---|---|---|---|---|
| 1 – Nguyễn Thành Dự | 5 | 4 (#77, #78, #80, #87) | 4 | #84, #85, #86 | #84, #85, #86 |
| 2 – Lê Quốc Hưng | 0 | 0 | 0 | #79, #80, #81, #82, #83, #87 | #79, #80, #81, #82, #83, #87 |
| 3 – Nguyễn Đức Duy | 15 | 5 (#81, #82, #84, #85, #86) | 5 | — | — |
| 4 – Lê Công Minh Nhựt | 45 | 3 (#79, #83, #88) | 2 (#88 đang mở) | #77, #78 | #77, #78 |

- **Dự**: 5 commit, vừa đủ cam kết. Commit `dd6405b` có tiêu đề "hihi" nhưng nội dung là sửa `admin-review-application` (cơ sở mới ở trạng thái `SETUP`, ghi số sân đã khai); nên đặt tiêu đề mô tả đúng.
- **Hưng**: 0 commit, chỉ review và merge. Chưa đủ 5 commit/tuần (mức 1 theo mục 6 team contract). Tuần 8 Hưng có 7 commit.
- **Duy**: 15 commit, tất cả trong 30/11–01/12. Tuần 8 Duy không có commit, nhưng 25 commit app spec 091 commit ngày 20/11 được push sau lúc chốt tuần 7 (Git Commit Log Total tính vào tuần 7).
- **Nhựt**: 45 commit, chia thành nhiều đợt cùng giờ commit (10 commit lúc 21:00 29/11, 7 lúc 01:45 30/11, 6 lúc 19:05 03/12...). Mỗi đợt là một lần commit theo nhóm thay đổi, không phải viết lại lịch sử: thời điểm tác giả và thời điểm commit trùng nhau.
- Dự, Duy, Nhựt đủ 5 commit/tuần. Hưng chưa đủ.

## 3. Vấn đề gặp phải và cách giải quyết

- **PR xếp chồng bị merge vào nhánh trung gian thay vì `main` (đã giải quyết, xảy ra 2 lần).**
  - #78 (base là nhánh của #77) được merge sau khi #77 đã vào `main`, nên nội dung vào nhánh `fix/owner-ui-demo1-polish` chứ không vào `main`. Nội dung #78 chỉ lên `main` khi #80 được merge (30/11).
  - #85, #86 (base là nhánh của #84, #85) cũng vậy: đổi base không thành công. A mở #87 đưa cùng nội dung vào `main`, cây code giống hệt nhánh đợt 3, CI xanh, B approve.
  - Cách tránh: merge PR xếp chồng theo thứ tự và kiểm base là `main` trước khi bấm merge; hoặc gộp thành một PR.
- **Giải xung đột làm mất thay đổi của `main` (đã giải quyết).** Khi gộp `main` vào nhánh #80, A chọn "giữ code của nhánh" (`3cc80d9`), làm mất phần của #79 (D): thống kê cơ sở theo ngày, kiểm tra danh mục, chặn khóa cơ sở `LOCKED` trong Rules. A phát hiện qua CI và khôi phục trong `436aeed` ("fix(ci): restore main changes lost in merge") trước khi merge. Cách tránh: không chọn cả file một phía khi giải xung đột Rules và repository dùng chung.
- **Thông báo đẩy không đến máy trên cloud (đã giải quyết, chờ merge PR #88).** Inbox và delivery job ghi đúng, nhưng cron `notification-delivery` và `booking-reminders` trên Supabase chưa bật nên job nằm chờ. Bật thẳng sẽ gửi lại backlog thông báo cũ cho người dùng. D bật lại với mốc cutover: 64 job cũ chuyển `SKIPPED`, 0 yêu cầu gửi FCM. Sau đó nghiệm thu FCM thật trên vivo và đóng T056.
- **Dữ liệu thời gian lưu dạng chuỗi ISO vẫn gây lỗi (đã sửa từng chỗ).** Hồ sơ chủ sân cũ có `submittedAt` dạng chuỗi làm app dừng ở màn Tài khoản admin; 2/30 mục inbox có `createdAt` dạng chuỗi làm Trung tâm thông báo không tải được. D cho app đọc được cả hai dạng. Vẫn nên chạy script chuẩn hóa dữ liệu cũ một lần, như B đã làm với đơn đặt sân ở tuần 7.
- **Chưa có tài khoản SePay (đã có cách thay thế).** Không thể chuyển khoản thử thật. A thêm thanh toán giả lập dùng đúng lõi chốt đơn của webhook, chỉ bật bằng biến môi trường và chỉ hiện trên bản debug.
- **APK demo không cáp cần backend cloud (đã giải quyết).** Nhiều Edge Function trên cloud cũ hơn code trong repo, thiếu `booking-payment-transfer`, `owner-manage-court`. A deploy lại toàn bộ 52 function ngày 30/11 và đặt `PAYMENT_SIMULATOR_ENABLED=true`; D deploy riêng `checkin-booking` (v10).
- **Lọc giá vãng lai và đánh giá buổi chơi lỗi trên bản đã merge (đã giải quyết).** Truy vấn có hai trường bất đẳng thức thiếu `orderBy`, và action điều hướng trỏ vào graph lồng khác. C phát hiện khi chạy Espresso và kiểm thử thủ công, sửa trong #81.
- **Chưa kiểm thử chéo theo team contract.** Kế hoạch tuần 9 giao mỗi người kiểm thử nhóm của một bạn khác (A→B, B→C, C→D, D→A). Tuần này mỗi người vẫn kiểm thử phần mình làm. Cần làm trong tuần 10 trước bản nộp cuối.
- **PR #88 chưa có review.** Mở 04/12 với 17 commit, CI xanh. Cần một người review trước khi merge.
- **Mô tả PR và commit chưa đúng quy ước.** Mô tả PR #77, #78, #87 có dòng ghi công công cụ AI; commit `dd6405b` có tiêu đề không mô tả nội dung.

## 4. Kế hoạch tuần 10 (07/12 – 13/12)

Việc tuần 9 theo kế hoạch còn dở:

- Thành viên 1: kiểm thử chéo nhóm của B (04, 05, 06); Espresso cho luồng đăng nhập; kiểm thử tay 011, 030.
- Thành viên 2: kiểm thử chéo nhóm của C (07, 08, 09); test Emulator cho đặt lịch; 060 hủy theo chuỗi và T042; review PR #88.
- Thành viên 3: kiểm thử chéo nhóm của D (10, 11, 12); tick các task đã đủ bằng chứng của 080, 081, 090, 091; kiểm `w600dp`, offline cho 20 lỗi giao diện đã sửa.
- Thành viên 4: kiểm thử chéo nhóm của A (01, 02, 03); merge PR #88 sau khi có review; script chuẩn hóa các mốc thời gian còn lưu dạng chuỗi.
- Việc chung: hoàn thiện trạng thái tải và màn trống cho 16 màn danh sách chưa đạt (chủ yếu chủ sân, admin) theo bảng đợt 3 của C.

Việc tuần 10 theo team contract (mốc **M5: Bản nộp cuối**):

- Thành viên 1: báo cáo kỹ thuật phần kiến trúc, nhóm 01–03.
- Thành viên 2: báo cáo kỹ thuật phần chống trùng lịch và kết quả kiểm thử.
- Thành viên 3: hướng dẫn cài đặt; báo cáo nhóm 07–09.
- Thành viên 4: kịch bản và video demo 5–7 phút (3 vai trò). Video tuần này (mục 7) có thể dùng làm bản nháp.
- Việc chung:
  - sửa lỗi cuối, gắn tag `v1.0`, tập dượt bảo vệ;
  - mọi PR phải xanh CI và có ít nhất 1 approve trước khi merge; kiểm base là `main` trước khi merge;
  - mỗi người review ít nhất 1 PR của người khác;
  - push commit trước 18:00 thứ Sáu để được tính vào tuần.

## 5. Log AI trong tuần

Xem [AI Usage Declaration](AI%20Usage%20Declaration.md) và chat log trong thư mục này:

- [AI_log_1](AI_log_1.md) – A: không có mục mới. File chỉ ghi các lần chạy `/speckit-*`; việc tuần 9 của A (PR #77, #78, #80, #87, deploy) làm bằng Claude Code với prompt thường, khai ở AI Usage Declaration
- [AI_log_2](AI_log_2.md) – B: không có mục mới
- [2026-11-30_C_08-09_finish-080-091](2026-11-30_C_08-09_finish-080-091.md), [2026-11-30_C_07-09_ui-review-fix](2026-11-30_C_07-09_ui-review-fix.md), [2026-11-30_C_06_ux-sync-phase1](2026-11-30_C_06_ux-sync-phase1.md), [phase2](2026-11-30_C_06_ux-sync-phase2.md), [phase3](2026-11-30_C_06_ux-sync-phase3.md) – C: hoàn tất 080–091, sửa 20 lỗi giao diện, đồng bộ UX 3 đợt (`AI_log_3.md` không có mục mới)
- [AI_log_4](AI_log_4.md) – D: mục 66–78 (admin 120, check-in, thông báo 100). Mục 71–78 lấy từ nhánh PR #88, chưa có trên `main`

## 6. Minh chứng

- Video demo: <https://youtu.be/EBG9L0RGt8I> (mục 7).
- CI: lịch sử chạy GitHub Actions của `main` và từng PR ở tab Actions của repo.
- Spec 080, 081, 090, 091: báo cáo `manual-test-2026-11-30.md` và ảnh trong `specs/{080,081,090,091}/evidence/` (PR #81).
- Giao diện nhóm 07–09: `docs/validation/ui-review-07-08-09-2026-11-30.md`, ảnh trong `specs/{070,080,090,091}/evidence/2026-11-30/ui-review/` (PR #82).
- Đồng bộ UX: `docs/design/ux-guidelines.md`; ảnh trong `docs/validation/ux-sync-phase1-2026-11-30/`, `ux-sync-phase2-2026-11-30/`.
- Spec 120: ma trận thiết bị và log trong `specs/120-admin/validation/results/` (PR #79).
- Check-in mã ngắn: `docs/validation/owner-checkin-short-code-2026-11-30/`, `compact-public-codes-2026-11-30/` (PR #83).
- Spec 100: ma trận T056 trong `specs/100-notification/validation/t056-2026-12-03/` (nhánh PR #88).

## 7. Video demo

Tuần này nhóm có video demo: **[THỨ DÂN CHƠI CẦU LÔNG KHÔNG THỂ THIẾU | SmashNow | Đồ Án Môn Học Mobile Development HCMUS](https://youtu.be/EBG9L0RGt8I)**, đăng trên YouTube (kênh Duy Nguyễn).

Theo team contract, tuần 10 nhóm cần bản video 5–7 phút đi qua 3 vai trò (người chơi, chủ sân, admin); video này có thể dùng làm cơ sở cho bản đó.
