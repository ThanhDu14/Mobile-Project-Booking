# Báo cáo tuần 1–2 (05/10 – 18/10/2026) – Nhóm 6 SmashNow

Mốc M1 của [team contract](https://github.com/ThanhDu14/Mobile-Project-Booking/blob/main/docs/team-contract.md#4-kế-hoạch-10-tuần): đặc tả, UI/UX và CSDL. Số liệu tính đến 16/10/2026. Tuần 1–2 chưa viết mã ứng dụng theo kế hoạch.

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
| 1 – Nguyễn Thành Dự | Dựng repo và Spec Kit; phân công tuần 1–2 và đặc tả CSDL chung; chuyển sang Firebase Spark + Supabase; spec 010, 011, 020, 021, 022, 030; plan + tasks spec 010, 011; đồng bộ 20 spec sau khi chốt slot 30 phút; design system và 80 wireframe; cấu hình Firebase (Gradle, Rules nền, test Emulator) và Supabase local | PR #1, #2, #4, #5, #9, #10, #11, #20, #21, #22, #23, #27 |
| 2 – Lê Quốc Hưng | Spec 040, 041, 050, 060 (specify + clarify); rà soát điểm giao thoa giữa các thành viên, chuẩn hóa slot 30 phút; plan spec 040, 041, 050, 060 | PR #3, #14, #19, #26 |
| 3 – Nguyễn Đức Duy | Cập nhật Spec Kit 1.1.1.dev0; spec 070, 080, 081, 090, 091 (specify + clarify); plan + tasks spec 070, 080; analyze spec 080; plan spec 081 | PR #6, #12, #13, #24 |
| 4 – Lê Công Minh Nhựt | Cài skill Spec Kit cho Codex; spec 100, 110, 111, 112, 120 (specify + clarify, checklist); plan spec 100, 110, 111, 112, 120 | PR #8, #15, #16, #17, #18, #25, #28, #29, #30, #31 |

### 1.2. Trạng thái 20 spec

✅ có · — chưa có. Cột *UI* là số wireframe PNG trong `specs/<spec>/ui/`.

**Thành viên 1 – Nguyễn Thành Dự**

| Spec | Tên | spec.md | Clarify | UI | plan.md | data-model.md | tasks.md |
|---|---|---|---|---|---|---|---|
| `010-account-auth` | Đăng ký và đăng nhập tài khoản | ✅ | ✅ | 8 | ✅ | ✅ | ✅ |
| `011-account-profile` | Hồ sơ và quản lý tài khoản | ✅ | ✅ | 6 | ✅ | ✅ | ✅ |
| `020-court-search` | Tìm kiếm sân | ✅ | ✅ | 4 | — | — | — |
| `021-court-map` | Bản đồ sân và sân gần bạn | ✅ | ✅ | 2 | — | — | — |
| `022-ai-court-search` | Tìm sân thông minh (AI Assistant) | ✅ | ✅ | — | — | — | — |
| `030-court-detail` | Chi tiết sân | ✅ | ✅ | 2 | — | — | — |

**Thành viên 2 – Lê Quốc Hưng**

| Spec | Tên | spec.md | Clarify | UI | plan.md | data-model.md | tasks.md |
|---|---|---|---|---|---|---|---|
| `040-booking-slot-grid` | Lưới khung giờ đặt sân và giữ chỗ | ✅ | ✅ | 2 | ✅ | ✅ | — |
| `041-weekly-recurring-booking` | Đặt sân cố định theo tuần | ✅ | ✅ | 1 | ✅ | ✅ | — |
| `050-payment-voucher` | Thanh toán và Khuyến mãi (Giả lập) | ✅ | ✅ | 2 | ✅ | ✅ | — |
| `060-my-bookings` | Quản lý lịch đặt của tôi | ✅ | ✅ | 4 | ✅ | ✅ | — |

**Thành viên 3 – Nguyễn Đức Duy**

| Spec | Tên | spec.md | Clarify | UI | plan.md | data-model.md | tasks.md |
|---|---|---|---|---|---|---|---|
| `070-review-favorite` | Đánh giá sân và sân yêu thích | ✅ | ✅ | 3 | ✅ | ✅ | ✅ |
| `080-drop-in-session` | Đặt lịch chơi vãng lai theo lượt | ✅ | ✅ | 5 | ✅ | ✅ | ✅ |
| `081-drop-in-waitlist` | Hàng chờ buổi vãng lai | ✅ | ✅ | 1 | ✅ | ✅ | — |
| `090-community-group` | Nhóm/CLB và bảng tin cộng đồng | ✅ | ✅ | 3 | — | — | — |
| `091-chat` | Chat nhóm và chat với chủ sân | ✅ | ✅ | 5 | — | — | — |

**Thành viên 4 – Lê Công Minh Nhựt**

| Spec | Tên | spec.md | Clarify | UI | plan.md | data-model.md | tasks.md |
|---|---|---|---|---|---|---|---|
| `100-notification` | Thông báo | ✅ | ✅ | 2 | ✅ | ✅ | — |
| `110-owner-onboarding` | Đăng ký làm chủ sân | ✅ | ✅ | 3 | ✅ | ✅ | — |
| `111-owner-venue-setup` | Quản lý cơ sở và cấu hình sân | ✅ | ✅ | 5 | ✅ | ✅ | — |
| `112-owner-operations` | Vận hành cơ sở của chủ sân | ✅ | ✅ | 10 | ✅ | ✅ | — |
| `120-admin` | Quản trị và kiểm duyệt | ✅ | ✅ | 12 | ✅ | ✅ | — |

Tiêu chí M1 còn thiếu: `tasks.md` mới có ở 4/20 spec (010, 011, 070, 080); `plan.md` chưa có ở spec 020, 021, 022, 030, 090, 091; spec 022 (AI Assistant) chưa có wireframe.

## 2. Thống kê commit

Commit nội dung (không tính merge commit), lấy từ mọi nhánh. Chi tiết ở [Git Commit Log Total](Git%20Commit%20Log%20Total.md).

| Thành viên | Tuần 1 (03/10–11/10) | Tuần 2 (12/10–16/10) | Tổng | PR đã merge |
|---|---|---|---|---|
| 1 – Nguyễn Thành Dự | 10 | 12 | 22 | 12 |
| 2 – Lê Quốc Hưng | 8 | 5 | 13 | 4 |
| 3 – Nguyễn Đức Duy | 9 | 5 | 14 | 4 |
| 4 – Lê Công Minh Nhựt | 8 | 5 | 13 | 10 |

## 3. Vấn đề gặp phải và cách giải quyết

- **Thời lượng slot không thống nhất giữa các spec** (đặt sân, vãng lai, chủ sân): thành viên 2 rà điểm giao thoa, cả nhóm chốt slot 30 phút (PR #19), sau đó đồng bộ lại 20 spec và đặc tả CSDL (commit `0c56d5c`, PR #20).
- **Mỗi người dùng một công cụ AI khác nhau** (Claude Code, Antigravity, Codex): cài skill Spec Kit riêng cho Antigravity (`cd35b30`) và Codex (`c868d62`), cập nhật Spec Kit lên 1.1.1.dev0 (`c896df2`) để cả nhóm sinh tài liệu cùng định dạng.
- **Gói Firebase miễn phí (Spark) không có Cloud Functions**: chuyển phần xử lý phía máy chủ sang Supabase Edge Functions, dùng Third-party Auth Firebase (PR #2, #23).
- **File cấu hình Firebase chứa khóa của project** (`google-services.json`): đưa vào `.gitignore` (`7d83302`) trước khi thêm plugin Firebase, theo quy tắc bảo mật ở team contract.

## 4. Kế hoạch tuần 3 (19/10 – 25/10)

- Hoàn tất tiêu chí M1: chạy `/speckit-plan` cho spec 020, 021, 022, 030, 090, 091; `/speckit-tasks` và `/speckit-analyze` cho các spec còn thiếu; vẽ wireframe spec 022.
- Thành viên 1: khung app `core/`, Hilt, Navigation, theme; điều hướng theo vai trò.
- Thành viên 2: Firebase Emulator, Supabase local, Security Rules nền; `_shared/firestore.ts`, thử nghiệm transaction giữ slot.
- Thành viên 3: design system trong code (`themes.xml`, `colors.xml`, component dùng chung); script dữ liệu mẫu.
- Thành viên 4: nối Firebase Auth với Supabase, bucket ảnh, `sign-upload`; nhóm 11: tạo cơ sở/sân, ảnh sân.
- Việc chung: CI GitHub Actions (`lint testDebugUnitTest assembleDebug`).

## 5. Log AI trong tuần

Xem [AI Usage Declaration](AI%20Usage%20Declaration.md) và chat log [AI_log_1](AI_log_1.md), [AI_log_2](AI_log_2.md), [AI_log_3](AI_log_3.md), [AI_log_4](AI_log_4.md) trong thư mục này.

## 6. Minh chứng: wireframe ứng dụng

Toàn bộ màn hình được thiết kế trên canvas [SmashNow Screens](https://claude.ai/artifact/9v89i3NEiUfw7mACk3zgq3) (có prototype bấm được, bản sáng/tối), dùng design system [SmashNow](https://claude.ai/artifact/6E4H2MNewaNvMPe18vwnB3). Ảnh xuất ngày 13/10/2026; bản HTML của báo cáo này có ảnh thu nhỏ của từng màn, và gói [`smashnow-wireframes-2026-10-13.zip`](smashnow-wireframes-2026-10-13.zip) (80 ảnh PNG kích thước gốc, chia thư mục theo spec) đặt cùng thư mục báo cáo này.

### Thành viên 1 – Nguyễn Thành Dự

#### `010-account-auth` – Đăng ký và đăng nhập tài khoản

Ảnh trong file zip wireframe:

- `010-account-auth/01_account_buoc1_man-chao.png`
- `010-account-auth/01_account_buoc2_dang-nhap-che-do-toi.png`
- `010-account-auth/01_account_buoc2_dang-nhap.png`
- `010-account-auth/01_account_buoc3_dang-ky-email.png`
- `010-account-auth/01_account_buoc4_dang-nhap-so-dien-thoai.png`
- `010-account-auth/01_account_buoc5_nhap-otp-sai-ma.png`
- `010-account-auth/01_account_buoc6_hoan-tat-tai-khoan.png`
- `010-account-auth/01_account_buoc7_quen-mat-khau.png`

#### `011-account-profile` – Hồ sơ và quản lý tài khoản

Ảnh trong file zip wireframe:

- `011-account-profile/01_account_buoc1_tai-khoan-bi-thu-hoi-quyen.png`
- `011-account-profile/01_account_buoc1_tai-khoan.png`
- `011-account-profile/01_account_buoc2_sua-ho-so.png`
- `011-account-profile/01_account_buoc3_chu-san-kiem-nguoi-choi.png`
- `011-account-profile/01_account_buoc4_ho-so-chu-san-bi-tu-choi.png`
- `011-account-profile/01_account_buoc5_xoa-tai-khoan.png`

#### `020-court-search` – Tìm kiếm sân

Ảnh trong file zip wireframe:

- `020-court-search/02_court-search_buoc1_trang-chu.png`
- `020-court-search/02_court-search_buoc2_ket-qua-co-bo-loc.png`
- `020-court-search/02_court-search_buoc3_bo-loc.png`
- `020-court-search/02_court-search_buoc4_lich-su-tim-kiem.png`

#### `021-court-map` – Bản đồ sân và sân gần bạn

Ảnh trong file zip wireframe:

- `021-court-map/02_court-search_buoc1_ban-do-dang-chon-san.png`
- `021-court-map/02_court-search_buoc2_ban-do-chua-co-vi-tri.png`

#### `030-court-detail` – Chi tiết sân

Ảnh trong file zip wireframe:

- `030-court-detail/03_court-detail_buoc1_chi-tiet-san-che-do-toi.png`
- `030-court-detail/03_court-detail_buoc1_chi-tiet-san.png`

### Thành viên 2 – Lê Quốc Hưng

#### `040-booking-slot-grid` – Lưới khung giờ đặt sân và giữ chỗ

Ảnh trong file zip wireframe:

- `040-booking-slot-grid/04_booking_buoc1_chon-khung-gio.png`
- `040-booking-slot-grid/04_booking_buoc2_xac-nhan-giu-cho.png`

#### `041-weekly-recurring-booking` – Đặt sân cố định theo tuần

Ảnh trong file zip wireframe:

- `041-weekly-recurring-booking/04_booking_buoc1_dat-co-dinh-theo-tuan.png`

#### `050-payment-voucher` – Thanh toán và Khuyến mãi (Giả lập)

Ảnh trong file zip wireframe:

- `050-payment-voucher/05_payment-promotion_buoc1_nap-vi-gia-lap.png`
- `050-payment-voucher/05_payment-promotion_buoc2_hoa-don-dien-tu.png`

#### `060-my-bookings` – Quản lý lịch đặt của tôi

Ảnh trong file zip wireframe:

- `060-my-bookings/06_booking-management_buoc1_lich-dat-cua-toi.png`
- `060-my-bookings/06_booking-management_buoc2_chi-tiet-don-da-check-in.png`
- `060-my-bookings/06_booking-management_buoc2_chi-tiet-don.png`
- `060-my-bookings/06_booking-management_buoc3_huy-dat-san.png`

### Thành viên 3 – Nguyễn Đức Duy

#### `070-review-favorite` – Đánh giá sân và sân yêu thích

Ảnh trong file zip wireframe:

- `070-review-favorite/07_review-favorite_buoc1_viet-danh-gia.png`
- `070-review-favorite/07_review-favorite_buoc2_tat-ca-danh-gia.png`
- `070-review-favorite/07_review-favorite_buoc3_san-yeu-thich.png`

#### `080-drop-in-session` – Đặt lịch chơi vãng lai theo lượt

Ảnh trong file zip wireframe:

- `080-drop-in-session/08_drop-in_buoc1_danh-sach-buoi.png`
- `080-drop-in-session/08_drop-in_buoc2_chi-tiet-buoi.png`
- `080-drop-in-session/08_drop-in_buoc3_xac-nhan-dang-ky.png`
- `080-drop-in-session/08_drop-in_buoc4_ve-qr.png`
- `080-drop-in-session/08_drop-in_buoc5_luot-vang-lai-cua-toi.png`

#### `081-drop-in-waitlist` – Hàng chờ buổi vãng lai

Ảnh trong file zip wireframe:

- `081-drop-in-waitlist/08_drop-in_buoc1_hang-cho.png`

#### `090-community-group` – Nhóm/CLB và bảng tin cộng đồng

Ảnh trong file zip wireframe:

- `090-community-group/09_community-chat_buoc1_nhom.png`
- `090-community-group/09_community-chat_buoc2_bang-tin-nhom.png`
- `090-community-group/09_community-chat_buoc3_bao-cao-bai-dang.png`

#### `091-chat` – Chat nhóm và chat với chủ sân

Ảnh trong file zip wireframe:

- `091-chat/09_community-chat_buoc1_tin-nhan.png`
- `091-chat/09_community-chat_buoc2_chat-nhom.png`
- `091-chat/09_community-chat_buoc3_chat-voi-chu-san.png`
- `091-chat/09_community-chat_buoc4_chu-san-tin-nhan-khach.png`
- `091-chat/09_community-chat_buoc5_chu-san-tro-chuyen-voi-khach.png`

### Thành viên 4 – Lê Công Minh Nhựt

#### `100-notification` – Thông báo

Ảnh trong file zip wireframe:

- `100-notification/10_notification_buoc1_trung-tam-thong-bao.png`
- `100-notification/10_notification_buoc2_cai-dat-thong-bao.png`

#### `110-owner-onboarding` – Đăng ký làm chủ sân

Ảnh trong file zip wireframe:

- `110-owner-onboarding/11_court-owner_buoc1_bieu-mau-dang-ky.png`
- `110-owner-onboarding/11_court-owner_buoc2_xem-lai-va-nop.png`
- `110-owner-onboarding/11_court-owner_buoc3_cho-duyet.png`

#### `111-owner-venue-setup` – Quản lý cơ sở và cấu hình sân

Ảnh trong file zip wireframe:

- `111-owner-venue-setup/11_court-owner_buoc1_co-so-cua-toi.png`
- `111-owner-venue-setup/11_court-owner_buoc2_sua-co-so.png`
- `111-owner-venue-setup/11_court-owner_buoc3_danh-sach-san.png`
- `111-owner-venue-setup/11_court-owner_buoc4_bang-gia.png`
- `111-owner-venue-setup/11_court-owner_buoc5_khoa-gio.png`

#### `112-owner-operations` – Vận hành cơ sở của chủ sân

Ảnh trong file zip wireframe:

- `112-owner-operations/11_court-owner_buoc1_hom-nay.png`
- `112-owner-operations/11_court-owner_buoc2_don-cho-duyet.png`
- `112-owner-operations/11_court-owner_buoc3_lich-san.png`
- `112-owner-operations/11_court-owner_buoc4_check-in-qr.png`
- `112-owner-operations/11_court-owner_buoc5_thong-ke.png`
- `112-owner-operations/11_court-owner_buoc6_buoi-vang-lai.png`
- `112-owner-operations/11_court-owner_buoc7_mo-buoi-vang-lai.png`
- `112-owner-operations/11_court-owner_buoc8_danh-sach-dang-ky-buoi.png`
- `112-owner-operations/11_court-owner_buoc9_voucher.png`
- `112-owner-operations/11_court-owner_buoc10_tao-voucher.png`

#### `120-admin` – Quản trị và kiểm duyệt

Ảnh trong file zip wireframe:

- `120-admin/12_admin_buoc1_tong-quan.png`
- `120-admin/12_admin_buoc2_hang-doi-ho-so.png`
- `120-admin/12_admin_buoc3_chi-tiet-ho-so.png`
- `120-admin/12_admin_buoc4_tu-choi-ho-so.png`
- `120-admin/12_admin_buoc5_bao-cao-dang-mo.png`
- `120-admin/12_admin_buoc6_xu-ly-bao-cao.png`
- `120-admin/12_admin_buoc7_nguoi-dung.png`
- `120-admin/12_admin_buoc8_chi-tiet-nguoi-dung.png`
- `120-admin/12_admin_buoc9_mo-khoa-co-so.png`
- `120-admin/12_admin_buoc10_cong-cu-va-danh-muc.png`
- `120-admin/12_admin_buoc11_gui-thong-bao-he-thong.png`
- `120-admin/12_admin_buoc12_voucher-toan-he-thong.png`

## 7. Video demo

Tuần 1–2 chưa có mã ứng dụng (theo kế hoạch M1), nên chưa có video chạy app trên máy thật/emulator. Phần demo của buổi họp là trình bày spec, wireframe và sơ đồ CSDL; luồng màn hình có thể xem trực tiếp trên prototype tại [SmashNow Screens](https://claude.ai/artifact/9v89i3NEiUfw7mACk3zgq3).

