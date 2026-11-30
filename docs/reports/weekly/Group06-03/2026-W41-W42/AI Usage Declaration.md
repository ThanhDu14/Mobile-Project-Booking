# AI Usage Declaration – Nhóm 6 SmashNow (tuần 1–2)

Phạm vi: tuần 1 (05/10–11/10/2026) và tuần 2 (12/10–18/10/2026), tính đến 16/10/2026. Tuần 1–2 là giai đoạn đặc tả, thiết kế UI/UX và CSDL nên nhóm chưa viết mã ứng dụng.

## 1. Tuyên bố

**Cả 4 thành viên đều có dùng AI trong tuần 1–2.** AI được dùng để soạn và rà soát tài liệu (spec, plan, data model, tasks) theo quy trình GitHub Spec Kit, và để vẽ wireframe. Mọi kết quả do AI sinh ra đều được thành viên đọc lại, chỉnh sửa hoặc loại bỏ trước khi commit; quyết định giữ, sửa hay bỏ từng phần được ghi trong chat log ở mục 4.

Nhóm tuân theo mục 13 của proposal và nguyên tắc VII của constitution: không đưa dữ liệu cá nhân thật hoặc khóa bí mật vào prompt, và mỗi người phải giải thích được mọi nội dung mình nộp.

## 2. Công cụ AI đã sử dụng

| Thành viên | MSSV | Họ tên | Công cụ AI | Số lần dùng (tuần 1 / tuần 2) | Chat log |
|---|---|---|---|---|---|
| 1 (A) | 24120288 | Nguyễn Thành Dự | Claude Code (model Claude Opus 5.5) + GitHub Spec Kit (`/speckit-*`); MCP `developerknowledge` của Firebase để tra tài liệu; Claude (claude.ai) để vẽ wireframe và design system | 8 (7 / 1) | [`AI_log_1.md`](AI_log_1.md) |
| 2 (B) | 24120184 | Lê Quốc Hưng | Antigravity + GitHub Spec Kit (`/speckit-*`, cài qua skill Antigravity) | 14 (9 / 5) | [`AI_log_2.md`](AI_log_2.md) |
| 3 (C) | 24120294 | Nguyễn Đức Duy | Claude Code (model Claude Opus 5.5) + GitHub Spec Kit (`/speckit-*`) | 16 (12 / 4) | [`AI_log_3.md`](AI_log_3.md) |
| 4 (D) | 24120211 | Lê Công Minh Nhựt | Codex (GPT-6) + GitHub Spec Kit (skill `$speckit-*`) | 10 (5 / 5) | [`AI_log_4.md`](AI_log_4.md) |

Ngoài ra, bộ hồ sơ nộp bài này (AI Usage Declaration, Git Commit Log Total, báo cáo tuần) được tổng hợp với sự hỗ trợ của Claude Code từ các file AI log và lịch sử git của nhóm; số liệu commit được sinh trực tiếp bằng `git log`.

## 3. Quá trình sử dụng AI

### 3.1. Quy trình chung

Mỗi thành viên làm đặc tả cho nhóm tính năng của mình theo các bước của GitHub Spec Kit. AI sinh bản nháp ở từng bước; thành viên trả lời câu hỏi làm rõ, quyết định phần nào giữ lại và đối chiếu với proposal, constitution và đặc tả CSDL chung.

| Bước | Lệnh | AI làm gì | Thành viên làm gì |
|---|---|---|---|
| 1. Viết đặc tả | `/speckit-specify` | Sinh `spec.md` (user story, kịch bản chấp nhận, yêu cầu chức năng, tiêu chí thành công) từ mô tả ngắn | Viết mô tả phạm vi, đọc lại, bỏ hoặc sửa phần sai phạm vi |
| 2. Làm rõ | `/speckit-clarify` | Đặt tối đa 5 câu hỏi về điểm còn mơ hồ, ghi câu trả lời vào mục *Clarifications* | Chọn phương án trả lời, tự đưa ra quyết định nghiệp vụ |
| 3. Kế hoạch kỹ thuật | `/speckit-plan` | Sinh `plan.md`, `research.md`, `data-model.md`, `contracts/`, `quickstart.md` | Kiểm tra với giới hạn Firebase Spark/Supabase Free và đặc tả CSDL chung |
| 4. Chia task | `/speckit-tasks` | Sinh `tasks.md` theo user story | Rà lại thứ tự và phụ thuộc giữa các task |
| 5. Kiểm tra độ khớp | `/speckit-analyze` | Báo cáo chỗ spec, plan, tasks mâu thuẫn (chỉ đọc) | Quyết định sửa chỗ nào |
| Wireframe | Claude (claude.ai) | Vẽ màn hình theo design system chung trên canvas, nối thành prototype | Duyệt từng màn theo spec, xuất PNG vào `specs/*/ui/` |

### 3.2. Nhật ký từng thành viên

#### Thành viên 1 (A) – Nguyễn Thành Dự

Công cụ: Claude Code (model Claude Opus 5.5) + GitHub Spec Kit (`/speckit-*`); MCP `developerknowledge` của Firebase để tra tài liệu; Claude (claude.ai) để vẽ wireframe và design system.

| # | Ngày | Tuần | Nội dung | Nhóm |
|---|---|---|---|---|
| 1 | 2026-10-05 | 1 | Viết spec 010 (đăng ký, đăng nhập) bằng `/speckit-specify` + `/speckit-clarify` | 01 |
| 2 | 2026-10-05 | 1 | Viết spec 011 (hồ sơ, quản lý tài khoản) bằng `/speckit-specify` | 01 |
| 3 | 2026-10-05 | 1 | Đối chiếu spec 010 với proposal bằng `/speckit-analyze` | 01 |
| 4 | 2026-10-05 | 1 | Viết spec 020 (tìm kiếm sân) bằng `/speckit-specify` | 02 |
| 5 | 2026-10-05 | 1 | Viết spec 022 (tìm sân thông minh – AI Assistant) bằng `/speckit-specify` | 02 |
| 6 | 2026-10-06 | 1 | Viết spec 021 (bản đồ sân, sân gần bạn) bằng `/speckit-specify` | 02 |
| 7 | 2026-10-06 | 1 | Viết spec 030 (chi tiết sân) bằng `/speckit-specify` | 03 |
| 8 | 2026-10-15 | 2 | Lập kế hoạch kỹ thuật spec 010 bằng `/speckit-plan` | 01 |

#### Thành viên 2 (B) – Lê Quốc Hưng

Công cụ: Antigravity + GitHub Spec Kit (`/speckit-*`, cài qua skill Antigravity).

| # | Ngày | Tuần | Nội dung | Nhóm |
|---|---|---|---|---|
| 1 | 2026-10-06 | 1 | Viết spec 040 (lưới khung giờ đặt sân và giữ chỗ) bằng `/speckit-specify` | 04 |
| 2 | 2026-10-06 | 1 | Làm rõ spec 040 bằng `/speckit-clarify` (3 câu hỏi) | 04 |
| 3 | 2026-10-06 | 1 | Viết spec 041 (đặt sân cố định theo tuần) bằng `/speckit-specify` | 04 |
| 4 | 2026-10-06 | 1 | Làm rõ spec 041 bằng `/speckit-clarify` (3 câu hỏi) | 04 |
| 5 | 2026-10-06 | 1 | Viết spec 050 (thanh toán và khuyến mãi giả lập) bằng `/speckit-specify` | 05 |
| 6 | 2026-10-06 | 1 | Làm rõ spec 050 bằng `/speckit-clarify` (3 câu hỏi) | 05 |
| 7 | 2026-10-06 | 1 | Viết spec 060 (quản lý lịch đặt của tôi) bằng `/speckit-specify` | 06 |
| 8 | 2026-10-06 | 1 | Làm rõ spec 060 bằng `/speckit-clarify` (3 câu hỏi) | 06 |
| 9 | 2026-10-10 | 1 | Rà soát điểm giao thoa liên thành viên & Cập nhật slot 30 phút cho spec 040, 041 | 04, 05, 06 |
| 10 | 2026-10-12 | 2 | Thống nhất liên thành viên (D: 1A, 2A, 3B; C: 4A, 5A; A: 6A) và hoàn thiện các spec | 04, 05, 06 |
| 11 | 2026-10-15 | 2 | Lập kế hoạch kỹ thuật spec 040 (lưới ca 30 phút) bằng `/speckit-plan` | 04 |
| 12 | 2026-10-15 | 2 | Lập kế hoạch kỹ thuật spec 041 (đặt cố định theo tuần) bằng `/speckit-plan` | 04 |
| 13 | 2026-10-15 | 2 | Lập kế hoạch kỹ thuật spec 050 (thanh toán và voucher giả lập) bằng `/speckit-plan` | 05 |
| 14 | 2026-10-15 | 2 | Lập kế hoạch kỹ thuật spec 060 (quản lý lịch đặt của tôi) bằng `/speckit-plan` | 06 |

#### Thành viên 3 (C) – Nguyễn Đức Duy

Công cụ: Claude Code (model Claude Opus 5.5) + GitHub Spec Kit (`/speckit-*`).

| # | Ngày | Tuần | Nội dung | Nhóm |
|---|---|---|---|---|
| 1 | 2026-10-05 | 1 | Viết spec 070 (đánh giá sân, sân yêu thích) bằng `/speckit-specify` | 07 |
| 2 | 2026-10-05 | 1 | Làm rõ spec 070 bằng `/speckit-clarify` (5 câu hỏi) | 07 |
| 3 | 2026-10-05 | 1 | Lập kế hoạch kỹ thuật spec 070 bằng `/speckit-plan` | 07 |
| 4 | 2026-10-05 | 1 | Chia task triển khai spec 070 bằng `/speckit-tasks` | 07 |
| 5 | 2026-10-06 | 1 | Viết spec 080 (đặt lịch chơi vãng lai theo lượt) bằng `/speckit-specify` | 08 |
| 6 | 2026-10-06 | 1 | Làm rõ spec 080 bằng `/speckit-clarify` (5 câu hỏi) | 08 |
| 7 | 2026-10-06 | 1 | Viết spec 081 (hàng chờ buổi vãng lai) bằng `/speckit-specify` | 08 |
| 8 | 2026-10-06 | 1 | Làm rõ spec 081 bằng `/speckit-clarify` (5 câu hỏi) | 08 |
| 9 | 2026-10-06 | 1 | Viết spec 090 (nhóm/CLB và bảng tin cộng đồng) bằng `/speckit-specify` | 09 |
| 10 | 2026-10-06 | 1 | Làm rõ spec 090 bằng `/speckit-clarify` (5 câu hỏi) | 09 |
| 11 | 2026-10-06 | 1 | Viết spec 091 (chat nhóm và chat với chủ sân) bằng `/speckit-specify` | 09 |
| 12 | 2026-10-06 | 1 | Làm rõ spec 091 bằng `/speckit-clarify` (5 câu hỏi) | 09 |
| 13 | 2026-10-15 | 2 | Lập kế hoạch kỹ thuật spec 080 bằng `/speckit-plan` | 08 |
| 14 | 2026-10-15 | 2 | Chia task triển khai spec 080 bằng `/speckit-tasks` | 08 |
| 15 | 2026-10-15 | 2 | Kiểm tra độ khớp spec/plan/tasks của spec 080 bằng `/speckit-analyze` | 08 |
| 16 | 2026-10-15 | 2 | Lập kế hoạch kỹ thuật spec 081 bằng `/speckit-plan` | 08 |

#### Thành viên 4 (D) – Lê Công Minh Nhựt

Công cụ: Codex (GPT-6) + GitHub Spec Kit (skill `$speckit-*`).

| # | Ngày | Tuần | Nội dung | Nhóm |
|---|---|---|---|---|
| 1 | 2026-10-06 | 1 | Viết và làm rõ spec 100 (thông báo) bằng AI và `$speckit-clarify` | 10 |
| 2 | 2026-10-07 | 1 | Viết spec 110 (đăng ký chủ sân) bằng `$speckit-specify` và làm rõ bằng `$speckit-clarify` | 11 |
| 3 | 2026-10-08 | 1 | Viết và làm rõ spec 111 (quản lý cơ sở, sân con, bảng giá và khóa giờ) bằng AI, `$speckit-clarify` và `$speckit-checklist` | 11 |
| 4 | 2026-10-08 | 1 | Viết và làm rõ spec 112 (vận hành cơ sở chủ sân) bằng AI và `$speckit-clarify` | 11 |
| 5 | 2026-10-08 | 1 | Viết và làm rõ spec 120 (quản trị, hồ sơ chủ sân và báo cáo) bằng `$speckit-specify` và `$speckit-clarify` | 12 |
| 6 | 2026-10-15 | 2 | Lập implementation plan cho Feature 100 (thông báo) bằng `$speckit-plan` | 10 |
| 7 | 2026-10-15 | 2 | Lập implementation plan cho Feature 110 (đăng ký chủ sân) bằng `$speckit-plan` và viết lại tài liệu bằng tiếng Việt | 11 |
| 8 | 2026-10-16 | 2 | Lập implementation plan cho Feature 111 (thiết lập cơ sở chủ sân) bằng `$speckit-plan` | 11 |
| 9 | 2026-10-16 | 2 | Lập implementation plan cho Feature 112 (vận hành chủ sân) bằng `$speckit-plan` | 11 |
| 10 | 2026-10-16 | 2 | Lập implementation plan cho Feature 120 (quản trị và kiểm duyệt) bằng `$speckit-plan` | 12 |

Thành viên 1 còn dùng Claude để vẽ toàn bộ wireframe trên canvas [SmashNow Screens](https://claude.ai/artifact/9v89i3NEiUfw7mACk3zgq3) theo design system [SmashNow](https://claude.ai/artifact/6E4H2MNewaNvMPe18vwnB3) (09/10–13/10/2026), xuất 80 ảnh PNG ngày 13/10/2026. Phần này không có lệnh Spec Kit nên không nằm trong `AI_log_1.md`; kết quả ở `docs/design/wireframes/` và `specs/*/ui/`.

### 3.3. Cách kiểm chứng kết quả AI

- Đọc lại toàn bộ file AI sinh ra, đối chiếu với proposal, `docs/features/NN-*/README.md`, constitution và `docs/design/database/README.md`.
- Chạy checklist chất lượng của Spec Kit (`checklists/requirements.md`) cho từng spec, đảm bảo không còn `[NEEDS CLARIFICATION]`.
- Dùng `/speckit-analyze` để tìm mâu thuẫn giữa spec, plan và tasks.
- Rà chéo giữa các thành viên qua Pull Request; các điểm giao thoa (ví dụ thời lượng slot 30 phút) được thống nhất rồi đồng bộ lại cho cả 20 spec.

## 4. Chat log với AI

Chat log đầy đủ nằm trong 4 file dưới đây (bản sao từ `docs/ai-log/`, đặt cùng thư mục này). Mỗi mục ghi: ngày, người thực hiện, công cụ, mục đích, nhánh git, **prompt đã dùng (nguyên văn)**, tóm tắt phản hồi của AI, bảng phần đã dùng/sửa/bỏ và cách kiểm chứng.

- Thành viên 1 – Nguyễn Thành Dự: [`AI_log_1.md`](AI_log_1.md) (8 mục)
- Thành viên 2 – Lê Quốc Hưng: [`AI_log_2.md`](AI_log_2.md) (14 mục)
- Thành viên 3 – Nguyễn Đức Duy: [`AI_log_3.md`](AI_log_3.md) (16 mục)
- Thành viên 4 – Lê Công Minh Nhựt: [`AI_log_4.md`](AI_log_4.md) (10 mục)

Bản HTML của file này chèn nguyên văn 4 chat log ở phần Phụ lục.

## 5. Xác nhận

| Thành viên | MSSV | Họ tên | Xác nhận |
|---|---|---|---|
| 1 | 24120288 | Nguyễn Thành Dự | Có dùng AI, nội dung khai báo đúng |
| 2 | 24120184 | Lê Quốc Hưng | Có dùng AI, nội dung khai báo đúng |
| 3 | 24120294 | Nguyễn Đức Duy | Có dùng AI, nội dung khai báo đúng |
| 4 | 24120211 | Lê Công Minh Nhựt | Có dùng AI, nội dung khai báo đúng |