# AI Usage Declaration – Nhóm 6 SmashNow (tuần 7)

Phạm vi: tuần 7, từ 18:00 13/11/2026 đến 18:00 20/11/2026 (số liệu chốt lúc 12:10 20/11). Tuần này:
- thành viên 1 làm lại đặc tả, kế hoạch, task và phần nền của spec 050 (thanh toán);
- thành viên 2 hoàn thành tìm kiếm sân (020), tìm bằng AI (022), bản đồ sân (021), rồi rà soát và sửa đặt sân (040) và lịch đặt (060);
- thành viên 3 hoàn thành hàng chờ vãng lai (081), nhóm/CLB (090) và phần server của chat (091, chưa mở PR);
- thành viên 4 rà soát chủ sân (110, 111, 112) trên máy thật, sửa CI, đồng bộ kiểm duyệt với hàng chờ 081.

## 1. Tuyên bố

**Cả 4 thành viên đều có dùng AI trong tuần 7.** AI được dùng để:
- làm rõ và lập lại kế hoạch spec (`/speckit-clarify`, `/speckit-plan`, `/speckit-tasks`);
- cài đặt mã theo `tasks.md`;
- rà soát và sửa lỗi;
- kiểm thử trên máy thật hoặc máy ảo;
- review chéo giữa các model.

Mọi kết quả do AI sinh ra đều được thành viên đọc lại, chạy kiểm thử, chạy thử trên máy, rồi chỉnh sửa hoặc loại bỏ trước khi commit. Quyết định giữ, sửa hay bỏ từng phần được ghi trong chat log ở mục 4.

Nhóm tuân theo mục 13 của proposal và nguyên tắc VII của constitution:
- Không đưa dữ liệu cá nhân thật hoặc khóa bí mật vào prompt. Khóa LLM của spec 022, `CRON_SECRET` và khóa service account đặt trong secret của Supabase hoặc GitHub Actions, không dán vào chat hay repo.
- Spec 022 che thông tin liên hệ trong câu hỏi và trích đánh giá trước khi gửi tới nhà cung cấp LLM.
- Mỗi người phải giải thích được mọi nội dung mình nộp.

Các lần deploy lên project thật do thành viên tự chạy lệnh và ghi lại trong log:
- thành viên 2: Firestore Rules, 4 Edge Function và 3 cron job Supabase;
- thành viên 4: cron `dropin-close` và các Edge Function liên quan.

## 2. Công cụ AI đã sử dụng

| Thành viên | MSSV | Họ tên | Công cụ AI | Số lần dùng tuần 7 | Chat log |
|---|---|---|---|---|---|
| 1 (A) | 24120288 | Nguyễn Thành Dự | Claude Code (model Claude Opus 5.5) + GitHub Spec Kit (`/speckit-*`) | 4 | [`AI_log_1.md`](AI_log_1.md) |
| 2 (B) | 24120184 | Lê Quốc Hưng | Codex (mục 42); Claude Code (Claude Opus 5.5, mục 62 có thêm Claude Haiku 5.5; điều khiển điện thoại qua `adb`) | 21 | [`AI_log_2.md`](AI_log_2.md) |
| 3 (C) | 24120294 | Nguyễn Đức Duy | Claude Code (Claude Opus 5.5 điều phối và review, subagent Claude Sonnet); Gemini CLI (Gemini 4 Neon cài đặt, Gemini 4 Argon review) | 2 phiên | [`AI_log_3.md`](AI_log_3.md) và 2 file riêng (mục 4) |
| 4 (D) | 24120211 | Lê Công Minh Nhựt | Codex (GPT-6) | 5 | [`AI_log_4.md`](AI_log_4.md) |

Ngoài ra, bộ hồ sơ nộp bài này (AI Usage Declaration, Git Commit Log Total, báo cáo tuần) được Claude Code tổng hợp từ các file AI log và lịch sử git của nhóm:
- số liệu commit sinh trực tiếp bằng `git log`;
- số liệu PR và CI lấy bằng `gh pr list`, `gh run list`;
- kết quả lint/test lấy từ lần chạy lại `./gradlew` trên `main`.

## 3. Quá trình sử dụng AI

### 3.1. Quy trình chung

| Bước | Lệnh | AI làm gì | Thành viên làm gì |
|---|---|---|---|
| Làm rõ, lập lại kế hoạch | `/speckit-clarify`, `/speckit-plan`, `/speckit-tasks` | Đặt câu hỏi, đề xuất phương án và cập nhật spec, plan, tasks | Chọn phương án (ví dụ thành viên 1 bỏ ví giả lập ở spec 050), duyệt lại tài liệu |
| Cài đặt | `/speckit-implement` hoặc prompt theo task | Viết test trước, chạy thấy đỏ, rồi viết mã theo từng task | Giới hạn phạm vi theo đợt, đọc diff, chạy test trước khi commit |
| Review chéo giữa các model | (prompt thường) | Model này review code do model kia viết (Opus ↔ Sonnet, Gemini Neon → Argon → Opus) | Thành viên 3 đặt quy tắc review chéo, chỉ commit khi review và test đều xanh |
| Rà soát, kiểm thử trên máy | (prompt thường) | Đọc code và dữ liệu, tìm lỗi, điều khiển điện thoại qua `adb`, ghi bằng chứng | Chọn thứ tự sửa, quyết định khi có lựa chọn (ví dụ thành viên 2 chọn "chặn tạm" lỗi tiền ảo trong ví) |
| Deploy | (prompt thường) | Chuẩn bị lệnh deploy, kiểm tra kết quả sau deploy | Cho phép deploy và tự chạy lệnh; kiểm tra lại trên project thật |

### 3.2. Nhật ký từng thành viên

#### Thành viên 1 (A) – Nguyễn Thành Dự

Công cụ: Claude Code (model Claude Opus 5.5) + GitHub Spec Kit (`/speckit-*`).

| # | Ngày | Nội dung | Nhóm |
|---|---|---|---|
| 42 | 2026-11-16 | Làm rõ lại spec 050 (bỏ ví giả lập, chuyển khoản trực tiếp cho chủ sân qua SePay sandbox) bằng `/speckit-clarify` | 05 |
| 43 | 2026-11-16 | Lập lại kế hoạch kỹ thuật spec 050 bằng `/speckit-plan` | 05 |
| 44 | 2026-11-16 | Chia lại task spec 050 bằng `/speckit-tasks` | 05 |
| 45 | 2026-11-16 | Cài đặt spec 050 đợt 1 (Setup + Foundational, T001–T017) bằng `/speckit-implement` | 05 |

Mục 42–45 có trong `AI_log_1.md` trên máy, chưa commit lên repo. Code của mục 45 nằm ở nhánh `feature/050-payment-voucher`, chưa push.

#### Thành viên 2 (B) – Lê Quốc Hưng

Công cụ: Codex (mục 42), Claude Code (Claude Opus 5.5) từ mục 43.

| # | Ngày | Nội dung | Nhóm |
|---|---|---|---|
| 42 | 2026-11-12 (bổ sung 13/11) | Đặc tả và triển khai ban đầu đề xuất sân theo đánh giá (RAG) cho tìm kiếm 020/022 | 02 |
| 43 | 2026-11-14 | Rà soát RAG so với spec, sửa lỗi và đồng bộ tài liệu 020/021/022 với code | 02 |
| 44 | 2026-11-15 | Kiểm thử AI search trên máy thật, sửa lỗi, cải thiện giao diện, deploy, commit và push | 02 |
| 45 | 2026-11-15 | Sửa CI đỏ của PR #65 (test sinh slot phụ thuộc múi giờ và thứ trong tuần) | 04, 02 |
| 46 | 2026-11-17 | Bộ đánh giá Tìm bằng AI (42 câu), quy tắc đọc ngày/quận/giờ trong câu, dự phòng khi quá thời gian | 02 |
| 47 | 2026-11-18 | Lịch sử tìm kiếm (020 US4), nhập bằng giọng nói (022 US4), deploy Rules, kiểm thử trên máy, mở PR và sửa CI | 02, 04 |
| 48 | 2026-11-18 | Gợi ý nới điều kiện khi tìm không ra sân (022 US6) | 02 |
| 49 | 2026-11-18 | Kiểm thử gợi ý nới điều kiện (022 US6) trên máy thật | 02 |
| 50 | 2026-11-18 | Lưới đặt sân theo bề ngang màn hình: chia đều cột, hé cột, ghim tên sân (040) | 04 |
| 51 | 2026-11-18 | Rà soát và sửa lỗi đặt sân (040) và lịch đặt (060): Rules slot/đơn, tiền ảo trong ví, tab Đã hủy, job phía server, giao diện đơn | 04 |
| 52 | 2026-11-18 | Deploy Firestore Rules, sửa 28 mốc thời gian lưu sai kiểu, sửa lỗi phân trang lặp ở Lịch đặt | 04 |
| 53 | 2026-11-18 | Supabase: deploy 4 Edge Function, tìm nguyên nhân job định kỳ không chạy, chuẩn bị bật cron | 04 |
| 54 | 2026-11-18 | Lưới 040 dùng giờ server; Lịch đặt chỉ tải lại khi có đơn đổi; đánh dấu T102 (022) | 04, 02 |
| 55 | 2026-11-18 | Đồng bộ tasks 020 và 022 với code thực tế | 02 |
| 56 | 2026-11-18 | Sửa 3 điểm phát hiện khi đối chiếu: chú thích Rules, giá lưới 040 dùng chung `SlotPricing`, test tìm kiếm | 02, 04 |
| 57 | 2026-11-18 | Bản đồ sân và sân gần bạn (021 US1–US4) | 02 |
| 58 | 2026-11-18 | Thử bản đồ sân (021) trên máy thật và sửa 5 lỗi | 02 |
| 59 | 2026-11-18 | Bố cục máy tính bảng cho tìm sân và bản đồ (021 T074) | 02 |
| 60 | 2026-11-19 | Bật 3 cron job trên Supabase sau khi có `CRON_SECRET` | 04, 06 |
| 61 | 2026-11-19 | Sửa 7 lỗi tìm thấy khi rà soát 020, 021, 022 | 02 |
| 62 | 2026-11-19 | Duyệt lại các luồng 020, 021, 022, 040, 060 trên máy | 02, 04, 06 |

Mục 42 ghi ngày 12/11 nhưng chưa có trong báo cáo tuần 6, nên tính vào tuần này. Mục 61, 62 có trong thân file nhưng bảng mục lục mới đến mục 60.

#### Thành viên 3 (C) – Nguyễn Đức Duy

Công cụ: Claude Code (Claude Opus 5.5 điều phối và review; subagent Claude Sonnet cài đặt, viết test, kiểm thử trên máy ảo); Gemini CLI `agy` (Gemini 4 Neon cài đặt app 090 US3–US6, Gemini 4 Argon review).

Tuần này C ghi log ở 2 file riêng thay vì thêm mục vào `AI_log_3.md`, vì có 2 phiên AI chạy song song trên 2 nhánh (081 và 090) và cả hai có thể cùng ghi vào cuối `AI_log_3.md`.

| File | Ngày | Nội dung | Nhóm |
|---|---|---|---|
| [`2026-11-13_C_09-community_spec090.md`](2026-11-13_C_09-community_spec090.md) | 2026-11-13 | Cài đặt spec 090: Setup, Foundational, server US1–US6, app US1–US2 (Opus điều phối, Sonnet cài đặt) | 09 |
| [`2026-11-20_C_08-09_spec081-090-091.md`](2026-11-20_C_08-09_spec081-090-091.md) | 2026-11-19 → 20 | Cập nhật đặc tả CSDL cho 081/090/091 sau khi D đồng ý; gộp `main` mới vào các nhánh; kiểm thử thủ công 081 trên máy ảo (M1–M8); tài liệu bàn giao cho A và D; server spec 091; app 090 US3–US6 (Gemini Neon viết, Argon review, Opus duyệt cuối) | 08, 09 |

Phiên 13/11 làm lúc 02:56–03:57, trước mốc chốt tuần 6. Đến 19/11 mới push nên chưa có trong báo cáo tuần 6.

#### Thành viên 4 (D) – Lê Công Minh Nhựt

Công cụ: Codex (GPT-6).

| # | Ngày | Nội dung | Nhóm |
|---|---|---|---|
| 48 | 2026-11-15 | Rà soát và sửa spec 110, 111, 112 trên máy Android thật: thay dữ liệu mẫu bằng Firebase/Supabase, deploy backend, kiểm thử vòng duyệt hồ sơ và vận hành chủ sân | 11, 12 |
| 49 | 2026-11-20 | Sửa kiểm duyệt và tích hợp hàng chờ theo bàn giao của C; chạy đủ ba job CI ở máy; deploy và bật cron `dropin-close` | 08, 09, 11, 12 |
| 50 | 2026-11-20 | Kiểm thử kiểm duyệt và hàng chờ trên máy vivo V2247 với backend local | 08, 09, 11, 12 |
| 51 | 2026-11-20 | Bổ sung Rules cho admin đọc nội dung bị báo cáo, sửa xem trước bài/tin nhắn, kiểm thử lại trên vivo V2247 | 09, 12 |
| 52 | 2026-11-20 | Giải xung đột khi gộp `main`, giữ luồng hàng chờ 081 và tích hợp owner/admin; chạy lại ba job CI | 08, 11, 12 |

### 3.3. Cách kiểm chứng kết quả AI

- **Đọc diff trước khi commit.** Prompt yêu cầu AI không tự push, không tự mở PR, không tự deploy khi chưa được cho phép (mục 45 của thành viên 1; prompt 1 của C; mục 51 của B: "khoan hẵn push và PR").
- **CI GitHub Actions.** Mỗi PR và mỗi lần push vào `main` đều chạy 3 job: Android lint/test/build, Edge Functions trên Emulator, Firestore Rules. Trong tuần, 5/6 lần chạy CI trên `main` xanh. Lần còn lại bị hủy vì có lần push mới hơn ngay sau đó, không phải đỏ. Cả 6 PR merge trong tuần đều xanh CI trước khi merge.
- **Review chéo giữa các model** (thành viên 3). Code do Sonnet viết thì Opus review, và ngược lại. Code do Gemini Neon viết thì Gemini Argon review, sau đó Opus duyệt lần cuối. Argon review 2 vòng; các lỗi mức Cao và Vừa đều được sửa trước khi mở PR #69.
- **Bộ đánh giá cho AI trong app** (thành viên 2). 42 câu hỏi mẫu cho Tìm bằng AI (spec 022), chạy với nhà cung cấp LLM thật. Kết quả cuối: đúng ý định 96,2%, đúng bộ lọc 96,2%, ca biên 100%, không có vi phạm thông tin cá nhân. Báo cáo ở `docs/reports/ai-eval/`.
- **Chạy thử trên máy thật hoặc máy ảo:**
  - thành viên 2: Galaxy A54 (020, 021, 022, 040, 060);
  - thành viên 3: máy ảo Android 17 (081 M1–M8, 38 ảnh trong `specs/081-drop-in-waitlist/evidence/`);
  - thành viên 4: vivo V2247 (110–112, kiểm duyệt, hàng chờ).
- **AI sai thì ghi lại.** Ví dụ ở mục 51 của thành viên 2: commit `7ab6def` làm hỏng một unit test của 041 vì lúc đó AI chỉ chạy test Rules; lỗi được phát hiện ở bước sau và sửa ở `a61ad72`.
- **Không để AI tự sửa phần của người khác.** Thành viên 3 viết tài liệu bàn giao (`specs/081-drop-in-waitlist/handoffs/`, `specs/091-chat/handoffs/`) để A và D tự làm phần của mình. Thành viên 4 sửa kiểm duyệt theo bàn giao đó.
- **Rà chéo qua Pull Request.** Cả 6 PR merge trong tuần đều có approve của thành viên khác (mục 2 Báo cáo tuần 7).

## 4. Chat log với AI

Chat log đầy đủ nằm trong các file dưới đây, đặt cùng thư mục này. Đây là bản sao từ `docs/ai-log/`, lấy bản mới nhất trên `main` lúc xuất; riêng `AI_log_1.md` lấy bản trên máy của thành viên 1, đã có mục 42–45.

Mỗi mục ghi: ngày, người thực hiện, công cụ, mục đích, nhánh git, **prompt đã dùng (nguyên văn)**, tóm tắt phản hồi của AI, bảng phần đã dùng/sửa/bỏ và cách kiểm chứng.

- Thành viên 1 – Nguyễn Thành Dự: [`AI_log_1.md`](AI_log_1.md) (mục 1–45, tuần 7: mục 42–45)
- Thành viên 2 – Lê Quốc Hưng: [`AI_log_2.md`](AI_log_2.md) (đến mục 62, tuần 7: mục 42–62)
- Thành viên 3 – Nguyễn Đức Duy: [`AI_log_3.md`](AI_log_3.md) (đến mục 38, không có mục mới), [`2026-11-13_C_09-community_spec090.md`](2026-11-13_C_09-community_spec090.md) và [`2026-11-20_C_08-09_spec081-090-091.md`](2026-11-20_C_08-09_spec081-090-091.md) (tuần 7)
- Thành viên 4 – Lê Công Minh Nhựt: [`AI_log_4.md`](AI_log_4.md) (đến mục 52, tuần 7: mục 48–52)

Bản HTML của file này chèn nguyên văn các chat log ở phần Phụ lục.

## 5. Xác nhận

| Thành viên | MSSV | Họ tên | Xác nhận |
|---|---|---|---|
| 1 | 24120288 | Nguyễn Thành Dự | Có dùng AI, nội dung khai báo đúng |
| 2 | 24120184 | Lê Quốc Hưng | Có dùng AI, nội dung khai báo đúng |
| 3 | 24120294 | Nguyễn Đức Duy | Có dùng AI, nội dung khai báo đúng |
| 4 | 24120211 | Lê Công Minh Nhựt | Có dùng AI, nội dung khai báo đúng |
