# AI Usage Declaration – Nhóm 6 SmashNow (tuần 5)

Phạm vi: tuần 5, từ 18:00 30/10/2026 đến 18:00 06/11/2026 (mốc M2). Tuần này cả 4 thành viên đều cài đặt mã ứng dụng: thành viên 1 đóng spec 011 và cài đặt spec 030, thành viên 2 cài đặt spec 041 và tối ưu 040, thành viên 3 cài đặt US1 của spec 070, thành viên 4 hoàn tất spec 110, 112.

## 1. Tuyên bố

**Cả 4 thành viên đều có dùng AI trong tuần 5.** AI được dùng chủ yếu để cài đặt mã theo `tasks.md` bằng `/speckit-implement`, và (với thành viên 1) để cập nhật đặc tả khi đổi thiết kế điều hướng bằng `/speckit-specify`. Mọi kết quả do AI sinh ra đều được thành viên đọc lại, chạy kiểm thử, chạy thử trên máy ảo hoặc máy thật, chỉnh sửa hoặc loại bỏ trước khi commit; quyết định giữ, sửa hay bỏ từng phần được ghi trong chat log ở mục 4.

Nhóm tuân theo mục 13 của proposal và nguyên tắc VII của constitution: không đưa dữ liệu cá nhân thật hoặc khóa bí mật vào prompt (`google-services.json`, `local.properties`, khóa Supabase, khóa service account không được dán vào chat hay repo), và mỗi người phải giải thích được mọi nội dung mình nộp. Khi cần dữ liệu thử, AI chỉ ghi lên Firebase Emulator và Supabase local; tài khoản thử tạo trên Auth Emulator, không tạo trên project thật.

## 2. Công cụ AI đã sử dụng

| Thành viên | MSSV | Họ tên | Công cụ AI | Số lần dùng tuần 5 | Chat log |
|---|---|---|---|---|---|
| 1 (A) | 24120288 | Nguyễn Thành Dự | Claude Code (model Claude Opus 5.5) + GitHub Spec Kit (`/speckit-*`); MCP Firebase để kiểm tra dữ liệu trên project thật (chỉ đọc) | 6 (thêm 7 mục bổ sung của tuần 4) | [`AI_log_1.md`](AI_log_1.md) |
| 2 (B) | 24120184 | Lê Quốc Hưng | Antigravity + GitHub Spec Kit (`/speckit-*`) | 5 | [`AI_log_2.md`](AI_log_2.md) |
| 3 (C) | 24120294 | Nguyễn Đức Duy | Claude Code (model Claude Opus 5.5) | 1 | [`AI_log_3.md`](AI_log_3.md) |
| 4 (D) | 24120211 | Lê Công Minh Nhựt | Codex (GPT-6) và Antigravity (Gemini 3.8 Flash) + GitHub Spec Kit (skill `$speckit-*`, lệnh `/speckit-implement`) | 14 | [`AI_log_4.md`](AI_log_4.md) |

Ngoài ra, bộ hồ sơ nộp bài này (AI Usage Declaration, Git Commit Log Total, báo cáo tuần), các mục 26–38 của `AI_log_1.md` và bộ ảnh chụp app trên emulator được tổng hợp với sự hỗ trợ của Claude Code từ lịch sử phiên làm việc, các file AI log và lịch sử git của nhóm; số liệu commit được sinh trực tiếp bằng `git log`, số liệu PR lấy bằng `gh pr list`.

## 3. Quá trình sử dụng AI

### 3.1. Quy trình chung

| Bước | Lệnh | AI làm gì | Thành viên làm gì |
|---|---|---|---|
| Cập nhật đặc tả | `/speckit-specify` | Sửa `spec.md`, `contracts/` theo thay đổi thiết kế; liệt kê spec của người khác bị ảnh hưởng | Quyết định thiết kế (kể cả khi khác đề xuất của AI), báo người phụ trách spec bị ảnh hưởng |
| Cài đặt | `/speckit-implement` | Viết test trước, chạy thấy fail, rồi viết mã theo từng task trong `tasks.md`; ghi `[BLOCKED: X]` hoặc `SKIPPED` khi phụ thuộc người khác | Viết prompt giới hạn phạm vi và ràng buộc, chạy app trên máy ảo/máy thật, đọc diff trước khi commit, quyết định những chỗ kết quả khác dự đoán |
| Rà soát, tối ưu | (prompt thường) | Đọc logcat, tìm nguyên nhân chậm hoặc lỗi, đề xuất và cài cách sửa | Tái hiện lỗi, đo lại sau khi sửa |

### 3.2. Nhật ký từng thành viên

#### Thành viên 1 (A) – Nguyễn Thành Dự

Công cụ: Claude Code (model Claude Opus 5.5) + GitHub Spec Kit (`/speckit-*`); MCP Firebase.

| # | Ngày | Nội dung | Nhóm |
|---|---|---|---|
| 33 | 2026-11-04 | Cài đặt US6, US7 và Polish spec 011 bằng `/speckit-implement` | 01 |
| 34 | 2026-11-04 | Cài đặt Setup, Foundational, US1, US2 spec 030 bằng `/speckit-implement` | 03 |
| 35 | 2026-11-06 | Cài đặt US3 spec 030 bằng `/speckit-implement` | 03 |
| 36 | 2026-11-06 | Cài đặt US4 spec 030 bằng `/speckit-implement` | 03 |
| 37 | 2026-11-06 | Cập nhật spec 020 (tách Trang chủ và Tìm kiếm) bằng `/speckit-specify` | 02 |
| 38 | 2026-11-06 | Cập nhật spec 011 (avatar thay tab Tài khoản) bằng `/speckit-specify` | 01 |

Mục 26–32 (2026-10-25 đến 2026-10-29: cài đặt spec 011 US3–US5; plan, tasks spec 021, 022; analyze spec 022) thuộc tuần 4 nhưng chưa có trong log nộp tuần 4, nay được bổ sung vào `AI_log_1.md`. Prompt các mục này lấy nguyên văn từ lịch sử phiên Claude Code.

#### Thành viên 2 (B) – Lê Quốc Hưng

Công cụ: Antigravity + GitHub Spec Kit (`/speckit-*`).

| # | Ngày | Nội dung | Nhóm |
|---|---|---|---|
| "13." | 2026-11-02 | Triển khai toàn diện Feature 041 (đặt sân cố định theo tuần), T001–T044 theo TDD | 04 |
| 31 | 2026-11-04 | Tối ưu load 040/041, chống đụng độ và xử lý lỗi (P0-1 đến P0-7) | 04 |
| 32 | 2026-11-04 | Kích hoạt đồng bộ offset giờ server P0-7, kiểm tra đụng độ và đếm ngược | 04 |
| 33 | 2026-11-04 | Tối ưu UI phản hồi chậm ở lưới 040 (P1-2, P1-3, P1-1) | 04 |
| 34 | 2026-11-04 | Tối ưu độ trễ chuyển cảnh Trang chủ ↔ Đặt sân theo giờ (View Cache và Pre-warm) | 04 |

Mục 041 trong file đánh số "13." (trùng số với mục cũ) và chưa có trong bảng mục lục; các mục 31–33 trong thân file đánh số "14.", "15.", "16.". Cần thành viên 2 sửa lại số mục cho khớp bảng mục lục.

#### Thành viên 3 (C) – Nguyễn Đức Duy

Công cụ: Claude Code (model Claude Opus 5.5).

| # | Ngày | Nội dung | Nhóm |
|---|---|---|---|
| 29 | 2026-11-06 | Triển khai US1 viết đánh giá sân của spec 070 (Edge Function `review` + màn hình Android) | 07 |

#### Thành viên 4 (D) – Lê Công Minh Nhựt

Công cụ: Codex (GPT-6), Antigravity (Gemini 3.8 Flash) + GitHub Spec Kit.

| # | Ngày | Nội dung | Nhóm |
|---|---|---|---|
| 25 | 2026-11-05 | Rà soát và chỉnh UI Android Feature 111 theo 5 ảnh mẫu, cải thiện bố cục responsive và accessibility | 11 |
| 26 | 2026-11-05 | Khảo sát và triển khai phần validator độc lập của Feature 110; lập traceability mapping | 11 |
| 27 | 2026-11-05 | Ghi nhận quyết định bổ sung Feature 110 về venue identity, recovery, cleanup | 11 |
| 28 | 2026-11-05 | Triển khai Feature 110 theo quyết định T001–T005: Android onboarding, Edge Functions, Firestore Rules | 11 |
| 29 | 2026-11-05 | Hoàn thiện Feature 110: upload/retry, signed-document flow, kiểm thử lifecycle/idempotency | 11 |
| 30 | 2026-11-05 | Hoàn thiện và xác minh các phần còn mở Feature 110: Storage thật, tải tài liệu signed URL | 11 |
| 31 | 2026-11-05 | Audit và triển khai Feature 112: drop-in validation, test, ghi nhận contract blockers | 11 |
| 32 | 2026-11-05 | Feature 112: dashboard, lịch ngày/tuần realtime, kiểm thử Android/Firestore Rules | 11 |
| 33 | 2026-11-05 | Feature 112: hàng chờ/chi tiết đơn, QR check-in UI, adapter fail-closed | 11 |
| 34 | 2026-11-06 | Tinh chỉnh toàn bộ giao diện Feature 112 theo 10 wireframe, hỗ trợ `w600dp`, dark mode | 11 |
| 35 | 2026-11-06 | Business logic, ViewModel, repository adapter và unit test Feature 112 | 11 |
| 36 | 2026-11-06 | Đóng 5 contract gate, Edge Functions và repository adapter thật cho Feature 112 | 11 |
| 37 | 2026-11-06 | Chạy connected UI test trên máy thật, hoàn tất 58/58 task Feature 112 | 11 |
| 38 | 2026-11-06 | Sửa layout XML, chạy connected UI test, hoàn tất 35/35 task Feature 110 | 11 |

### 3.3. Cách kiểm chứng kết quả AI

- Đọc diff trước khi commit; prompt yêu cầu AI không tự commit hoặc không tự push ở các bước quan trọng (ví dụ mục 35, 36 của thành viên 1), và không thêm dòng ghi tên AI vào commit.
- Chạy `./gradlew lint testDebugUnitTest assembleDebug`, `firestore-tests`, `deno test` cho Edge Functions, pgTAP cho Storage; kết quả từng người ở mục 1.3 của Báo cáo tuần 5.
- Chạy thử trên máy ảo hoặc máy thật: thành viên 1 chạy Q8, Q11, Q12 của spec 030 và phát hiện lỗi bản đồ "403 Access blocked" mà unit test không bắt được; thành viên 4 chạy connected UI test trên máy thật.
- Khi kết quả khác đề xuất của AI, thành viên quyết định: ví dụ thành viên 1 vẫn tách tab Tìm kiếm dù AI khuyên giữ 4 tab (mục 37); AI không tự sửa Rules hay helper thuộc người khác mà ghi `[BLOCKED: X]`/`SKIPPED` để báo nhóm.
- Rà chéo qua Pull Request: 9 PR merge trong tuần đều có approve của thành viên khác (mục 2 Báo cáo tuần 5).

## 4. Chat log với AI

Chat log đầy đủ nằm trong 4 file dưới đây (bản sao từ `docs/ai-log/`, lấy bản mới nhất trên `main`; riêng `AI_log_1.md` lấy bản đã bổ sung mục 26–38, đặt cùng thư mục này). Mỗi mục ghi: ngày, người thực hiện, công cụ, mục đích, nhánh git, **prompt đã dùng (nguyên văn)**, tóm tắt phản hồi của AI, bảng phần đã dùng/sửa/bỏ và cách kiểm chứng. Các mục của tuần 5 là những mục có số thứ tự ghi ở mục 3.2.

- Thành viên 1 – Nguyễn Thành Dự: [`AI_log_1.md`](AI_log_1.md) (38 mục, tuần 5: mục 33–38; bổ sung tuần 4: mục 26–32)
- Thành viên 2 – Lê Quốc Hưng: [`AI_log_2.md`](AI_log_2.md) (34 mục trong bảng mục lục, tuần 5: mục "13." về Feature 041 và mục 31–34)
- Thành viên 3 – Nguyễn Đức Duy: [`AI_log_3.md`](AI_log_3.md) (29 mục, tuần 5: mục 29)
- Thành viên 4 – Lê Công Minh Nhựt: [`AI_log_4.md`](AI_log_4.md) (38 mục, tuần 5: mục 25–38)

Bản HTML của file này chèn nguyên văn 4 chat log ở phần Phụ lục.

## 5. Xác nhận

| Thành viên | MSSV | Họ tên | Xác nhận |
|---|---|---|---|
| 1 | 24120288 | Nguyễn Thành Dự | Có dùng AI, nội dung khai báo đúng |
| 2 | 24120184 | Lê Quốc Hưng | Có dùng AI, nội dung khai báo đúng |
| 3 | 24120294 | Nguyễn Đức Duy | Có dùng AI, nội dung khai báo đúng |
| 4 | 24120211 | Lê Công Minh Nhựt | Có dùng AI, nội dung khai báo đúng |
