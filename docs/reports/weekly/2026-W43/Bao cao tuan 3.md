# Báo cáo tuần 3 (16/10 – 23/10/2026) – Nhóm 6 SmashNow

Tuần đầu triển khai theo [team contract](https://github.com/ThanhDu14/Mobile-Project-Booking/blob/main/docs/team-contract.md#4-kế-hoạch-10-tuần): chốt nốt phần đặc tả còn thiếu của M1 và bắt đầu viết mã ứng dụng. Số liệu tính từ sau báo cáo tuần 1–2 (sáng 16/10) đến 23/10/2026.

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
| 1 – Nguyễn Thành Dự | Nộp hồ sơ tuần 1–2. Thêm chế độ khách vào spec 010, 011. Plan, research, data-model, contracts, tasks spec 020. Khung app: Hilt, phiên đăng nhập, Navigation, chế độ khách, theme SmashNow. **Cài đặt spec 010**: đăng ký/đăng nhập email, Google (Credential Manager), số điện thoại + OTP, quên mật khẩu, bước Hoàn tất tài khoản, liên kết tài khoản, banner xác minh email; Edge Function `on-signup`, Firestore Rules cho `users`; test Espresso trên Firebase Emulator. Cấu hình Firebase Auth trên project `mobile-22e6c` và chạy kịch bản thủ công M1, M12, M17, M18, M20 | PR #33, #34, #35, #38 (đã merge), #39 (đang mở); commit `2feffcc`, `9cc0d36` … `f4091d8` |
| 2 – Lê Quốc Hưng | `/speckit-tasks` và `/speckit-analyze` cho spec 040, 041, 050, 060; thống nhất Safe Args và `HoldToPaymentArgs` giữa 050 và 060 | PR #36 |
| 3 – Nguyễn Đức Duy | Tasks + analyze spec 081; đồng bộ tasks 070, 080 với spec 010 và cấu hình Firebase/Supabase trên `main`; plan (research, data-model, contracts, quickstart) + tasks + analyze spec 090, 091 | PR #32; commit `b68dae4` … `9fd6479` |
| 4 – Lê Công Minh Nhựt | Tasks cho spec 100, 110, 111, 112, 120 (sửa 111 sau analyze); sửa ma trận truy vết yêu cầu của spec 120 | PR #37 |

### 1.2. Trạng thái spec trên `main`

✅ có · — chưa có.

| Spec | plan.md | tasks.md | Mã ứng dụng |
|---|---|---|---|
| `010-account-auth` | ✅ | ✅ | Đã cài đặt, PR #39 chờ review |
| `011-account-profile` | ✅ | ✅ | — |
| `020-court-search` | ✅ (tuần này) | ✅ (tuần này) | — |
| `021-court-map` | — | — | — |
| `022-ai-court-search` | — | — | — (chưa có wireframe) |
| `030-court-detail` | — | — | — |
| `040`, `041`, `050`, `060` | ✅ | ✅ (tuần này) | — |
| `070`, `080` | ✅ | ✅ | — |
| `081-drop-in-waitlist` | ✅ | ✅ (tuần này) | — |
| `090`, `091` | ✅ (tuần này) | ✅ (tuần này) | — |
| `100`, `110`, `111`, `112`, `120` | ✅ | ✅ (tuần này) | — |

`tasks.md` tăng từ 4/20 lên **17/20** spec. Còn thiếu plan và tasks ở spec 021, 022, 030, và wireframe spec 022.

### 1.3. Kết quả kiểm thử spec 010

| Kiểm thử | Kết quả |
|---|---|
| `./gradlew lint testDebugUnitTest assembleDebug` | Build xanh, Lint 0 Error, 171 unit test qua |
| `deno test -A on-signup/ _shared/` | 35/35 |
| `firestore-tests` (Security Rules) | 27/27 |
| Espresso `RegisterAndLoginFlowTest` (Firebase Emulator) | Qua 3 lần liên tiếp |
| Thủ công trên project thật | M1, M12, M17, M18 đạt; M20 khác FR-011 (mục 3) |

## 2. Thống kê commit

Commit nội dung (không tính merge commit), lấy từ mọi nhánh trên `origin`, từ sau mốc dữ liệu của báo cáo tuần 1–2 (16/10, 09:00) đến 23/10. Chi tiết ở [Git Commit Log Total](Git%20Commit%20Log%20Total.md).

| Thành viên | Commit nội dung | PR đã mở | PR đã merge | Merge PR của người khác |
|---|---|---|---|---|
| 1 – Nguyễn Thành Dự | 17 | 5 | 4 (#33, #34, #35, #38) | #36, #37 |
| 2 – Lê Quốc Hưng | 8 | 1 | 1 (#36) | #32, #33, #34 |
| 3 – Nguyễn Đức Duy | 10 | 1 | 1 (#32) | #38 |
| 4 – Lê Công Minh Nhựt | 6 | 1 | 1 (#37) | — |

- 10 commit của Duy làm vào trưa 16/10, sau khi chốt số liệu báo cáo tuần 1–2, nên được tính ở tuần này.
- 3 commit plan của Nhựt lúc 0–1 giờ 16/10 (`98c8d0b`, `2cb0533`, `945fbc9`) và PR #27–#31 đã tính ở tuần 1–2.
- Nếu tính đúng khung của team contract (17/10 18:00 – 23/10 18:00) thì Duy có 0 commit; nhóm cần chốt trong buổi họp cách tính cho trường hợp này.

## 3. Vấn đề gặp phải và cách giải quyết

- **Đăng nhập Google lỗi trên máy chưa có tài khoản Google**: đổi từ `GetGoogleIdOption` sang `GetSignInWithGoogleOption` để Credential Manager tự mở luồng thêm tài khoản (`6e8c8ea`).
- **Test Espresso không thấy view sau khi bấm Đăng ký**: hộp thoại "Lưu mật khẩu" của dịch vụ autofill che app. Test tắt autofill trong lúc chạy và trả lại cài đặt cũ khi xong (`f4091d8`).
- **Máy ảo không gọi được Firebase Emulator và Supabase local qua HTTP**: thêm `network_security_config` chỉ cho bản debug, chỉ mở `10.0.2.2` và `localhost` (`f4091d8`).
- **Gói Spark không gửi SMS thật**: kiểm thử OTP bằng số thử nghiệm khai trên Firebase Console (không ghi số vào repo).
- **Firebase không cho sửa nội dung email template**: dùng bản tiếng Việt có sẵn bằng cách đặt ngôn ngữ mặc định `vi`.
- **M20 lộ email bị khóa (chưa giải quyết)**: tài khoản bị tắt nhập sai mật khẩu vẫn nhận `USER_DISABLED`, nên ai biết email có thể dò ra email đó tồn tại và đang bị khóa, trái FR-011. Firebase không cho đổi hành vi này. **Cần nhóm quyết định** giữ thông báo "Tài khoản bị khóa" (FR-014) hay gộp vào thông báo sai thông tin (chi tiết ở `specs/010-account-auth/research.md`, R9).
- **Dòng điều khoản ở màn Tạo tài khoản bị che (chưa sửa)**: khi chụp ảnh trên emulator (mục 6), chữ "(phiên bản học tập)." bị nút Đăng ký che mất nửa dưới. Cần sửa layout `fragment_auth_register.xml` (khoảng cách giữa ô điều khoản và nút).
- **Tham số chuyển màn hình giữa các spec không khớp** (giữ chỗ → thanh toán): Hưng chuẩn hóa `HoldToPaymentArgs` dùng chung cho 050 và 060 và thống nhất Safe Args (`86fc56e`, `9e7c055`).
- **Tasks của spec viết trước khi có hạ tầng chung**: Duy đồng bộ lại tasks 070, 080 theo spec 010 và cấu hình Firebase/Supabase đã lên `main` (`f2bf108`).

## 4. Kế hoạch tuần 4 (26/10 – 01/11)

Việc tuần 3 theo kế hoạch còn dở:

- Thành viên 2: Firebase Emulator, Supabase local, Security Rules nền đã có từ spec 010; còn `_shared/firestore.ts` dùng cho đặt sân và thử nghiệm transaction giữ slot.
- Thành viên 3: design system trong code (component dùng chung), script dữ liệu mẫu.
- Thành viên 4: bucket ảnh, `sign-upload`; nhóm 11: tạo cơ sở/sân, ảnh sân.
- Việc chung: CI GitHub Actions (`lint testDebugUnitTest assembleDebug`) chưa có trên `main`.

Việc tuần 4:

- Thành viên 1: review và merge PR #39; chạy M7, M9, M10 (cần một Gmail chưa đăng ký); kiểm tra tay T077 (chế độ tối, TalkBack, `w600dp`, mất mạng); bắt đầu spec 011 (hồ sơ, chuyển chế độ); plan + tasks spec 021, 022, 030 và wireframe spec 022.
- Thành viên 2: nhóm 04: chọn ngày, lưới khung giờ.
- Thành viên 3: nhóm 07: yêu thích, danh sách sân yêu thích.
- Thành viên 4: nhóm 11: bảng giá theo khung giờ, khóa giờ.
- Việc chung: chốt cách xử lý M20; nhập dữ liệu mẫu lên Firebase; mỗi người review ít nhất 1 PR của người khác.

## 5. Log AI trong tuần

Xem [AI Usage Declaration](AI%20Usage%20Declaration.md) và chat log [AI_log_1](AI_log_1.md), [AI_log_2](AI_log_2.md), [AI_log_3](AI_log_3.md), [AI_log_4](AI_log_4.md) trong thư mục này.

## 6. Minh chứng: ảnh chụp app chạy trên emulator

Chụp ngày 23/10/2026 trên Android Emulator (màn hình 1080×2400), bản debug của nhánh `feature/01-account-auth-domain` (PR #39), kết nối project Firebase thật `mobile-22e6c`. Tài khoản dùng để chụp là tài khoản thử `demo.w43.10230844@example.com`, không phải dữ liệu thật. Bản HTML của báo cáo này có ảnh thu nhỏ của từng màn; gói [`smashnow-app-2026-10-23.zip`](smashnow-app-2026-10-23.zip) (11 ảnh PNG kích thước gốc, chia thư mục theo chức năng) đặt cùng thư mục báo cáo này.

### Đăng ký tài khoản bằng email

| Bước | Ảnh | Mô tả |
|---|---|---|
| 1 | `dang-ky/01_account_buoc1_dang-ky.png` | Màn Tạo tài khoản; nút Đăng ký khóa cho tới khi đồng ý điều khoản |
| 2 | `dang-ky/01_account_buoc2_dang-ky-mat-khau-chua-du-manh.png` | Mật khẩu `abcdefgh` không có chữ số bị báo lỗi ngay dưới ô |
| 3 | `dang-ky/01_account_buoc3_dang-ky-dien-du-thong-tin.png` | Điền đủ thông tin hợp lệ, đã đồng ý điều khoản, nút Đăng ký bật |
| 4 | `dang-ky/01_account_buoc4_dang-ky-dang-xu-ly.png` | Đang tạo tài khoản: nút hiện vòng xoay, không bấm lại được |
| 5 | `dang-ky/01_account_buoc5_dang-ky-xong-vao-trang-chu.png` | Tạo xong vào trang chủ người chơi, có banner nhắc xác minh email |

### Đăng nhập bằng email

| Bước | Ảnh | Mô tả |
|---|---|---|
| 1 | `dang-nhap/01_account_buoc1_man-chao.png` | Màn chào khi mở app lần đầu: Tạo tài khoản, Đăng nhập, hoặc xem sân trước |
| 2 | `dang-nhap/01_account_buoc2_dang-nhap.png` | Màn Đăng nhập: email/mật khẩu, quên mật khẩu, Google, số điện thoại |
| 3 | `dang-nhap/01_account_buoc3_dang-nhap-bo-trong.png` | Bấm Đăng nhập khi để trống: báo lỗi từng ô |
| 4 | `dang-nhap/01_account_buoc4_dang-nhap-sai-thong-tin.png` | Email chưa đăng ký: "Email hoặc mật khẩu không đúng", không lộ email có tồn tại hay không (FR-011) |
| 5 | `dang-nhap/01_account_buoc5_dang-nhap-dien-thong-tin.png` | Đăng nhập lại bằng tài khoản vừa tạo |
| 6 | `dang-nhap/01_account_buoc6_dang-nhap-xong-vao-trang-chu.png` | Đăng nhập thành công vào trang chủ người chơi |

Ảnh chụp các kịch bản kiểm thử thủ công M1, M12, M18 (số điện thoại + OTP, tài khoản bị khóa) chụp ngày 20/10 nằm ở `docs/features/01-account/screenshots/` trong PR #39.

## 7. Video demo

Chưa quay video tuần này. Trong buổi họp 23/10 demo trực tiếp trên emulator theo đúng thứ tự ảnh ở mục 6: đăng ký email → trang chủ, đăng nhập sai → đăng nhập đúng; kèm đăng nhập số điện thoại + OTP và tài khoản bị khóa.
