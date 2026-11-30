# AI Usage Declaration – Nhóm 6 SmashNow (tuần 6)

Phạm vi: tuần 6, từ 18:00 06/11/2026 đến 18:00 13/11/2026. Tuần này cả 4 thành viên đều cài đặt mã ứng dụng: thành viên 1 đóng phần code spec 030 và làm nền + US1 của spec 020, thành viên 2 cài đặt spec 060, thành viên 3 làm nốt spec 070, toàn bộ spec 080 và CI, thành viên 4 cài đặt spec 120 và đồng bộ spec 112 với 080.

## 1. Tuyên bố

**Cả 4 thành viên đều có dùng AI trong tuần 6.** AI được dùng chủ yếu để cài đặt mã theo `tasks.md` bằng `/speckit-implement`, và để dựng CI, rà soát, sửa lỗi phát hiện khi chạy thử. Mọi kết quả do AI sinh ra đều được thành viên đọc lại, chạy kiểm thử, chạy thử trên máy ảo hoặc máy thật, chỉnh sửa hoặc loại bỏ trước khi commit; quyết định giữ, sửa hay bỏ từng phần được ghi trong chat log ở mục 4.

Nhóm tuân theo mục 13 của proposal và nguyên tắc VII của constitution: không đưa dữ liệu cá nhân thật hoặc khóa bí mật vào prompt (`google-services.json`, `local.properties`, khóa Supabase, khóa service account không được dán vào chat hay repo; secret của CI đặt trong GitHub Actions secrets), và mỗi người phải giải thích được mọi nội dung mình nộp. Dữ liệu thử chủ yếu ghi lên Firebase Emulator và Supabase local; các lần deploy lên project thật (Edge Function `register-drop-in`, `cancel-drop-in`, `review` của thành viên 3; index Firestore của thành viên 4) do thành viên tự chạy lệnh và ghi lại trong log.

## 2. Công cụ AI đã sử dụng

| Thành viên | MSSV | Họ tên | Công cụ AI | Số lần dùng tuần 6 | Chat log |
|---|---|---|---|---|---|
| 1 (A) | 24120288 | Nguyễn Thành Dự | Claude Code (model Claude Opus 5.5) + GitHub Spec Kit (`/speckit-*`) | 3 | [`AI_log_1.md`](AI_log_1.md) |
| 2 (B) | 24120184 | Lê Quốc Hưng | OpenCode (có subagent) | 7 | [`AI_log_2.md`](AI_log_2.md) |
| 3 (C) | 24120294 | Nguyễn Đức Duy | Claude Code (model Claude Opus 5.5 điều phối; subagent Claude Sonnet, Claude Haiku ở mục 38) | 9 | [`AI_log_3.md`](AI_log_3.md) |
| 4 (D) | 24120211 | Lê Công Minh Nhựt | Antigravity (Gemini 3.8 Flash, Agent Mode), Claude 3.7 Sonnet, Codex (GPT-6) + GitHub Spec Kit (skill `$speckit-implement`) | 9 | [`AI_log_4.md`](AI_log_4.md) |

Ngoài ra, bộ hồ sơ nộp bài này (AI Usage Declaration, Git Commit Log Total, báo cáo tuần) và mục 41 của `AI_log_1.md` được tổng hợp với sự hỗ trợ của Claude Code từ lịch sử phiên làm việc, các file AI log và lịch sử git của nhóm; số liệu commit được sinh trực tiếp bằng `git log`, số liệu PR và CI lấy bằng `gh pr list`, `gh run list`.

## 3. Quá trình sử dụng AI

### 3.1. Quy trình chung

| Bước | Lệnh | AI làm gì | Thành viên làm gì |
|---|---|---|---|
| Cài đặt | `/speckit-implement` (`$speckit-implement`) | Viết test trước, chạy thấy fail, rồi viết mã theo từng task trong `tasks.md`; ghi `[BLOCKED: X]` hoặc `[CHỜ NGƯỜI CHẠY]` khi phụ thuộc người khác hoặc cần chạy tay | Viết prompt giới hạn phạm vi theo đợt (ví dụ 020 chia đợt 1 Foundational, đợt 2 2C + US1), chạy app trên máy ảo/máy thật, đọc diff trước khi commit |
| Dựng CI, sửa lỗi chung | (prompt thường) | Viết workflow GitHub Actions, sửa các lỗi có sẵn trên `main` làm CI đỏ | Thêm secret, kiểm tra CI xanh trên PR trước khi merge |
| Rà soát, sửa lỗi | (prompt thường) | Đọc log, tìm nguyên nhân, đề xuất và cài cách sửa; khôi phục repo sau sự cố máy (C, mục 31) | Tái hiện lỗi, chạy lại kịch bản kiểm thử sau khi sửa |

### 3.2. Nhật ký từng thành viên

#### Thành viên 1 (A) – Nguyễn Thành Dự

Công cụ: Claude Code (model Claude Opus 5.5) + GitHub Spec Kit (`/speckit-*`).

| # | Ngày | Nội dung | Nhóm |
|---|---|---|---|
| 39 | 2026-11-11 | Cài đặt US5, US6 và Polish spec 030 bằng `/speckit-implement` | 03 |
| 40 | 2026-11-11 | Cài đặt spec 020 đợt 1 (Foundational: `core/text`, Rules lịch sử tìm kiếm, 13 index, bộ seed) bằng `/speckit-implement` | 02 |
| 41 | 2026-11-11 | Cài đặt spec 020 đợt 2 (Phase 2C và US1 tìm theo tên/quận) bằng `/speckit-implement` | 02 |

#### Thành viên 2 (B) – Lê Quốc Hưng

Công cụ: OpenCode (có subagent đọc và đối chiếu tài liệu/mã nguồn).

| # | Ngày | Nội dung | Nhóm |
|---|---|---|---|
| 35 | 2026-11-07 | Khảo sát context, làm rõ yêu cầu và cập nhật tài liệu chuẩn bị triển khai spec 060 | 06 |
| 36 | 2026-11-07 | Đối soát tài liệu và bắt đầu triển khai spec 060; ghi rõ phần còn chặn | 06 |
| 37 | 2026-11-07 | Kiểm tra và sửa thông báo đăng nhập khi đặt sân từ chi tiết sân | 04 |
| 38 | 2026-11-07 | Nối tab Lịch đặt đến màn placeholder 060 và kiểm tra trên thiết bị | 06 |
| 39 | 2026-11-08 | Khởi động spec 060: baseline, phụ thuộc, domain và use case | 06 |
| 40 | 2026-11-08 | Hoàn thiện spec 060: data layer, Rules, server, giao diện 4 mockup, unit test và đối chiếu nghiệm thu | 06 |
| 41 | 2026-11-10 | Theo dõi hủy booking và dọn HOLD hết hạn | 06 |

Mục 41 có trong thân file nhưng chưa có trong bảng mục lục.

#### Thành viên 3 (C) – Nguyễn Đức Duy

Công cụ: Claude Code (model Claude Opus 5.5; mục 32, 35, 38 có dùng subagent).

| # | Ngày | Nội dung | Nhóm |
|---|---|---|---|
| 30 | 2026-11-06 | Triển khai US2, US4, US5, US6 của spec 070 (ảnh, chủ sân phản hồi, sửa/xóa, danh sách đánh giá) bằng `/speckit-implement` | 07 |
| 31 | 2026-11-11 | Khôi phục repo sau sự cố màn hình xanh; dựng CI GitHub Actions và sửa các lỗi có sẵn trên `main` | chung |
| 32 | 2026-11-11 | Spec 080 US1 (danh sách/chi tiết buổi), US2 (đăng ký và vé QR); sửa lỗi tranh chấp khi nhiều người đăng ký cùng lúc | 08 |
| 33 | 2026-11-11 | Sửa T012 (quyền đọc đơn của chủ sân) và VD-6 (khách xem đánh giá) theo nhờ của B và A | 07, 11 |
| 34 | 2026-11-11 | Deploy lên project thật, test spec 080 trên máy ảo và sửa lỗi phát hiện khi test | 08 |
| 35 | 2026-11-12 | Sửa CI PR #59, hoàn tất "Thêm người" và US3 "Lượt vãng lai của tôi", deploy và test trên máy ảo | 08 |
| 36 | 2026-11-12 | Khôi phục AI log, làm US4 "Hủy đăng ký" spec 080, mở PR #61 và deploy `cancel-drop-in` | 08 |
| 37 | 2026-11-12 | Kịch bản test US4 và sửa lỗi danh sách vãng lai không cập nhật số chỗ | 08 |
| 38 | 2026-11-12 | US5 "Đánh giá buổi chơi" và Polish spec 080, deploy Edge Function `review` | 08 |

Các mục 31–38 có trong thân file nhưng bảng mục lục mới đến mục 30.

#### Thành viên 4 (D) – Lê Công Minh Nhựt

Công cụ: Antigravity (Gemini 3.8 Flash, Agent Mode), Claude 3.7 Sonnet, Codex (GPT-6) + GitHub Spec Kit.

| # | Ngày | Nội dung | Nhóm |
|---|---|---|---|
| 39 | 2026-11-06 | Spec 120 Phase 1–3 (US1 duyệt hồ sơ chủ sân): MVVM, Edge Function `admin-review-application`, Security Rules, giao diện và test | 12 |
| 40 | 2026-11-06 | Spec 120 Phase 4 (US2 kiểm duyệt báo cáo vi phạm): Edge Function `admin-moderate-report`, giao diện và test | 12 |
| 41 | 2026-11-06 | Spec 120 Phase 5 (US3 quản lý người dùng, khóa/mở khóa, thu hồi quyền chủ sân, cơ sở vi phạm) | 12 |
| 42 | 2026-11-06 | Spec 120 Phase 6 (US4 thống kê, voucher hệ thống, broadcast thông báo, danh mục) | 12 |
| 43 | 2026-11-06 | Spec 120 Phase 7 (T051–T054): bảo mật, đối chiếu ranh giới hợp đồng, đo SLA SC-006 | 12 |
| 44 | 2026-11-06 | Làm lại giao diện admin theo 12 wireframe, 5 tab BottomNav, bỏ dữ liệu giả, nối Firestore và Supabase | 12 |
| 45 | 2026-11-06 | Kiểm thử và sửa lỗi spec 110, 111, 112, 120; nộp hồ sơ chủ sân thật trên thiết bị; chuẩn hóa màn "Đang chờ duyệt" | 11, 12 |
| 46 | 2026-11-12 | Đồng bộ phần vãng lai của spec 112 với schema và helper spec 080 theo bàn giao của C; thêm `owner-update-session`, hoàn tiền khi hủy, phân giải QR/mã vé để check-in | 11 |
| 47 | 2026-11-13 | Rà soát và sửa spec 120 theo spec/contract/wireframe; kiểm thử Emulator, local và máy thật; sửa lệch quyền ADMIN và tạo index Firebase | 12 |

Các mục 39–45 ghi ngày 06/11 nhưng làm sau mốc chốt tuần 5 (commit `dd97b37`, `e36c235`, `86b002d` lúc 18:14–22:01 06/11), nên tính vào tuần 6.

### 3.3. Cách kiểm chứng kết quả AI

- Đọc diff trước khi commit; prompt yêu cầu AI không tự push, không tự tạo PR ở các bước quan trọng (ví dụ mục 39–41 của thành viên 1), và không thêm dòng ghi tên AI vào commit.
- **CI GitHub Actions** (thành viên 3 dựng, PR #58, merge 11/11): mỗi PR và mỗi lần push vào `main` đều chạy `./gradlew lint testDebugUnitTest assembleDebug`, `deno check` + `deno test` trên Emulator, và `npm test` cho Firestore Rules. Từ 11/11, cả 5 lần chạy CI trên `main` đều xanh; PR #64 có 1 lần đỏ, sửa xong mới merge.
- Chạy thử trên máy ảo hoặc máy thật: thành viên 3 chạy các kịch bản Q của spec 080 trên máy ảo và phát hiện lỗi danh sách không cập nhật số chỗ, buổi đang diễn ra nằm sai tab; thành viên 4 chạy 24/24 test instrumentation trên máy thật (Vivo) cho spec 120.
- Khi kết quả khác đề xuất của AI, thành viên quyết định: ví dụ AI của thành viên 1 không tự xóa index `slots` của thành viên 2 mà chỉ thêm index mới và báo lại (mục 40); thành viên 3 sửa Rules `reviews` cho khách và quyền đọc đơn của chủ sân theo đề nghị của A và B (mục 33), không để AI tự sửa phần của người khác.
- Rà chéo qua Pull Request: 11 PR merge trong tuần đều có approve của thành viên khác (mục 2 Báo cáo tuần 6).

## 4. Chat log với AI

Chat log đầy đủ nằm trong 4 file dưới đây (bản sao từ `docs/ai-log/`, lấy bản mới nhất trên `main` lúc xuất; riêng `AI_log_1.md` lấy bản đã bổ sung mục 41, đặt cùng thư mục này). Mỗi mục ghi: ngày, người thực hiện, công cụ, mục đích, nhánh git, **prompt đã dùng (nguyên văn)**, tóm tắt phản hồi của AI, bảng phần đã dùng/sửa/bỏ và cách kiểm chứng. Các mục của tuần 6 là những mục có số thứ tự ghi ở mục 3.2.

- Thành viên 1 – Nguyễn Thành Dự: [`AI_log_1.md`](AI_log_1.md) (41 mục, tuần 6: mục 39–41)
- Thành viên 2 – Lê Quốc Hưng: [`AI_log_2.md`](AI_log_2.md) (41 mục, tuần 6: mục 35–41)
- Thành viên 3 – Nguyễn Đức Duy: [`AI_log_3.md`](AI_log_3.md) (38 mục, tuần 6: mục 30–38)
- Thành viên 4 – Lê Công Minh Nhựt: [`AI_log_4.md`](AI_log_4.md) (47 mục, tuần 6: mục 39–47)

Bản HTML của file này chèn nguyên văn 4 chat log ở phần Phụ lục.

## 5. Xác nhận

| Thành viên | MSSV | Họ tên | Xác nhận |
|---|---|---|---|
| 1 | 24120288 | Nguyễn Thành Dự | Có dùng AI, nội dung khai báo đúng |
| 2 | 24120184 | Lê Quốc Hưng | Có dùng AI, nội dung khai báo đúng |
| 3 | 24120294 | Nguyễn Đức Duy | Có dùng AI, nội dung khai báo đúng |
| 4 | 24120211 | Lê Công Minh Nhựt | Có dùng AI, nội dung khai báo đúng |
