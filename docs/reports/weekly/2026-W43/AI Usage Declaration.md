# AI Usage Declaration – Nhóm 6 SmashNow (tuần 3)

Phạm vi: tuần 3, từ sau mốc chốt số liệu của báo cáo tuần 1–2 (16/10/2026) đến 23/10/2026. Tuần này nhóm hoàn tất phần chia task còn lại của M1 và bắt đầu viết mã ứng dụng (spec 010).

## 1. Tuyên bố

**Cả 4 thành viên đều có dùng AI trong tuần 3.** AI được dùng để chia task, kiểm tra độ khớp giữa spec, plan và tasks theo quy trình GitHub Spec Kit, và (với thành viên 1) để cài đặt mã cho spec 010 bằng `/speckit-implement`. Mọi kết quả do AI sinh ra đều được thành viên đọc lại, chạy kiểm thử, chỉnh sửa hoặc loại bỏ trước khi commit; quyết định giữ, sửa hay bỏ từng phần được ghi trong chat log ở mục 4.

Nhóm tuân theo mục 13 của proposal và nguyên tắc VII của constitution: không đưa dữ liệu cá nhân thật hoặc khóa bí mật vào prompt (số điện thoại thử nghiệm, `google-services.json`, khóa service account không được dán vào chat hay repo), và mỗi người phải giải thích được mọi nội dung mình nộp.

## 2. Công cụ AI đã sử dụng

| Thành viên | MSSV | Họ tên | Công cụ AI | Số lần dùng tuần 3 | Chat log |
|---|---|---|---|---|---|
| 1 (A) | 24120288 | Nguyễn Thành Dự | Claude Code (model Claude Opus 5.5) + GitHub Spec Kit (`/speckit-*`); MCP Firebase và Supabase để tra tài liệu, kiểm tra cấu hình project | 7 | [`AI_log_1.md`](AI_log_1.md) |
| 2 (B) | 24120184 | Lê Quốc Hưng | Antigravity + GitHub Spec Kit (`/speckit-*`) | 8 | [`AI_log_2.md`](AI_log_2.md) |
| 3 (C) | 24120294 | Nguyễn Đức Duy | Claude Code (model Claude Opus 5.5) + GitHub Spec Kit (`/speckit-*`) | 9 | [`AI_log_3.md`](AI_log_3.md) |
| 4 (D) | 24120211 | Lê Công Minh Nhựt | Codex (GPT-6) + GitHub Spec Kit (skill `$speckit-*`) | 8 | [`AI_log_4.md`](AI_log_4.md) |

Ngoài ra, bộ hồ sơ nộp bài này (AI Usage Declaration, Git Commit Log Total, báo cáo tuần) và bộ ảnh chụp app trên emulator được tổng hợp với sự hỗ trợ của Claude Code từ các file AI log và lịch sử git của nhóm; số liệu commit được sinh trực tiếp bằng `git log`.

## 3. Quá trình sử dụng AI

### 3.1. Quy trình chung

Các bước đặc tả giữ như tuần 1–2. Tuần này có thêm bước cài đặt:

| Bước | Lệnh | AI làm gì | Thành viên làm gì |
|---|---|---|---|
| Chia task | `/speckit-tasks` | Sinh `tasks.md` theo user story | Rà lại thứ tự và phụ thuộc giữa các task |
| Kiểm tra độ khớp | `/speckit-analyze` | Báo cáo chỗ spec, plan, tasks mâu thuẫn (chỉ đọc) | Quyết định sửa chỗ nào, sửa và chạy analyze lại |
| Cài đặt | `/speckit-implement` | Viết test trước, chạy thấy fail, rồi viết mã theo từng task trong `tasks.md` | Chạy app trên máy thật/emulator, chạy kịch bản thủ công trên project Firebase thật, sửa lỗi phát sinh, quyết định những chỗ kết quả khác dự đoán |

### 3.2. Nhật ký từng thành viên

#### Thành viên 1 (A) – Nguyễn Thành Dự

Công cụ: Claude Code (model Claude Opus 5.5) + GitHub Spec Kit (`/speckit-*`); MCP Firebase và Supabase.

| # | Ngày | Nội dung | Nhóm |
|---|---|---|---|
| 14 | 2026-10-19 | Lập kế hoạch kỹ thuật spec 020 bằng `/speckit-plan` | 02 |
| 15 | 2026-10-19 | Chia task spec 020 bằng `/speckit-tasks` | 02 |
| 16 | 2026-10-19 | Kiểm tra spec/plan/tasks spec 020 bằng `/speckit-analyze` (kèm thêm chế độ khách cho spec 010, 011) | 02 |
| 17 | 2026-10-19 | Cài đặt Phase 1, 2A, 2D (và 2C) spec 010 bằng `/speckit-implement` (khung app `core/`, theme SmashNow) | 01 |
| 18 | 2026-10-19 | Cài đặt Phase 2B (Edge Function `on-signup`, Rules `users`) spec 010 bằng `/speckit-implement` | 01 |
| 19 | 2026-10-19 | Cài đặt US2 (đăng nhập email), US4 (Google) spec 010 bằng `/speckit-implement` | 01 |
| 20 | 2026-10-20 | Cài đặt US1, US3, US5 và Polish spec 010 bằng `/speckit-implement` | 01 |

Mục 9–13 (2026-10-15: tasks và analyze spec 010; plan, tasks và analyze spec 011) thuộc tuần 2 nhưng chưa có trong log nộp tuần 1–2, nay được bổ sung vào `AI_log_1.md`.

#### Thành viên 2 (B) – Lê Quốc Hưng

Công cụ: Antigravity + GitHub Spec Kit (`/speckit-*`).

| # | Ngày | Nội dung | Nhóm |
|---|---|---|---|
| 15 | 2026-10-19 | Lập danh sách công việc spec 040 (lưới khung giờ đặt sân) bằng `/speckit-tasks` | 04 |
| 16 | 2026-10-19 | Phân tích đối soát chất lượng bằng `/speckit-analyze` và tinh chỉnh spec 040 | 04 |
| 17 | 2026-10-19 | Lập danh sách công việc spec 041 (đặt cố định theo tuần) bằng `/speckit-tasks` | 04 |
| 18 | 2026-10-19 | Phân tích đối soát chất lượng bằng `/speckit-analyze` và tinh chỉnh spec 041 | 04 |
| 19 | 2026-10-19 | Lập danh sách công việc spec 050 (thanh toán và voucher giả lập) bằng `/speckit-tasks` | 05 |
| 20 | 2026-10-19 | Phân tích đối soát chất lượng bằng `/speckit-analyze` và tinh chỉnh spec 050 | 05 |
| 21 | 2026-10-19 | Lập danh sách công việc spec 060 (quản lý lịch đặt của tôi) bằng `/speckit-tasks` | 06 |
| 22 | 2026-10-19 | Phân tích đối soát chất lượng bằng `/speckit-analyze` và tinh chỉnh spec 060 | 06 |

#### Thành viên 3 (C) – Nguyễn Đức Duy

Công cụ: Claude Code (model Claude Opus 5.5) + GitHub Spec Kit (`/speckit-*`).

| # | Ngày | Nội dung | Nhóm |
|---|---|---|---|
| 17 | 2026-10-16 | Chia task triển khai spec 081 bằng `/speckit-tasks` | 08 |
| 18 | 2026-10-16 | Kiểm tra độ khớp spec/plan/tasks của spec 081 bằng `/speckit-analyze` | 08 |
| 19 | 2026-10-16 | Đồng bộ tasks 070/080 với spec 010 và cấu hình trên `main` | 07, 08 |
| 20 | 2026-10-16 | Lập kế hoạch kỹ thuật spec 090 bằng `/speckit-plan` | 09 |
| 21 | 2026-10-16 | Chia task triển khai spec 090 bằng `/speckit-tasks` | 09 |
| 22 | 2026-10-16 | Kiểm tra độ khớp spec/plan/tasks của spec 090 bằng `/speckit-analyze` | 09 |
| 23 | 2026-10-16 | Lập kế hoạch kỹ thuật spec 091 bằng `/speckit-plan` | 09 |
| 24 | 2026-10-16 | Chia task triển khai spec 091 bằng `/speckit-tasks` | 09 |
| 25 | 2026-10-16 | Kiểm tra độ khớp spec/plan/tasks của spec 091 bằng `/speckit-analyze` | 09 |

#### Thành viên 4 (D) – Lê Công Minh Nhựt

Công cụ: Codex (GPT-6) + GitHub Spec Kit (skill `$speckit-*`).

| # | Ngày | Nội dung | Nhóm |
|---|---|---|---|
| 11 | 2026-10-19 | Tạo và cập nhật tasks Feature 100 (thông báo) | 10 |
| 12 | 2026-10-19 | Tạo và cập nhật tasks Feature 110 (đăng ký chủ sân) | 11 |
| 13 | 2026-10-19 | Tạo và cập nhật tasks Feature 111 (thiết lập cơ sở chủ sân) | 11 |
| 14 | 2026-10-19 | Tạo, phân tích và cập nhật tasks Feature 112 (vận hành chủ sân) | 11 |
| 15 | 2026-10-19 | Tạo, phân tích và cập nhật tasks Feature 120 (quản trị) | 12 |
| 16 | 2026-10-20 | Analyze cuối cho Features 100, 110, 111, 112 và 120 | 10, 11, 12 |
| 17 | 2026-10-20 | Sửa Traceability Matrix của Feature 120 | 12 |
| 18 | 2026-10-20 | Analyze lại Feature 120 sau khi sửa ma trận | 12 |

### 3.3. Cách kiểm chứng kết quả AI

- Đọc lại toàn bộ file AI sinh ra, đối chiếu với proposal, constitution, đặc tả CSDL chung và spec của thành viên khác ở các điểm giao thoa (ví dụ `HoldToPaymentArgs` giữa spec 050 và 060).
- Dùng `/speckit-analyze` sau mỗi lần sinh tasks; sửa và chạy analyze lại tới khi không còn lỗi mức CRITICAL/HIGH.
- Với mã của spec 010: chạy `./gradlew lint testDebugUnitTest assembleDebug` (171 unit test), `deno test` cho Edge Function `on-signup` (35/35), test Security Rules (27/27), Espresso trên Firebase Emulator (qua 3 lần liên tiếp), và kịch bản thủ công trên project Firebase thật. Kết quả khác dự đoán của AI (M20) được ghi lại trong `research.md` và đưa ra nhóm quyết định, không để AI tự chọn.
- Rà chéo giữa các thành viên qua Pull Request (PR #32–#38 được thành viên khác merge).

## 4. Chat log với AI

Chat log đầy đủ nằm trong 4 file dưới đây (bản sao từ `docs/ai-log/`, lấy bản mới nhất trên các nhánh, đặt cùng thư mục này). Mỗi mục ghi: ngày, người thực hiện, công cụ, mục đích, nhánh git, **prompt đã dùng (nguyên văn)**, tóm tắt phản hồi của AI, bảng phần đã dùng/sửa/bỏ và cách kiểm chứng. Các mục của tuần 3 là những mục có số thứ tự ghi ở mục 3.2.

- Thành viên 1 – Nguyễn Thành Dự: [`AI_log_1.md`](AI_log_1.md) (20 mục, tuần 3: mục 14–20; bổ sung tuần 2: mục 9–13)
- Thành viên 2 – Lê Quốc Hưng: [`AI_log_2.md`](AI_log_2.md) (22 mục, tuần 3: mục 15–22)
- Thành viên 3 – Nguyễn Đức Duy: [`AI_log_3.md`](AI_log_3.md) (25 mục, tuần 3: mục 17–25)
- Thành viên 4 – Lê Công Minh Nhựt: [`AI_log_4.md`](AI_log_4.md) (18 mục, tuần 3: mục 11–18)

Bản HTML của file này chèn nguyên văn 4 chat log ở phần Phụ lục.

## 5. Xác nhận

| Thành viên | MSSV | Họ tên | Xác nhận |
|---|---|---|---|
| 1 | 24120288 | Nguyễn Thành Dự | Có dùng AI, nội dung khai báo đúng |
| 2 | 24120184 | Lê Quốc Hưng | Có dùng AI, nội dung khai báo đúng |
| 3 | 24120294 | Nguyễn Đức Duy | Có dùng AI, nội dung khai báo đúng |
| 4 | 24120211 | Lê Công Minh Nhựt | Có dùng AI, nội dung khai báo đúng |
