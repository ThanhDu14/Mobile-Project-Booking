# AI Usage Declaration – Nhóm 6 SmashNow (tuần 9)

Phạm vi: tuần 9, từ 18:00 27/11/2026 đến 18:00 04/12/2026 (số liệu chốt lúc 21:30 04/12). Tuần này:
- thành viên 1 sửa lỗi màn chủ sân sau demo lần 1, thêm tài khoản nhận tiền và thanh toán giả lập (050), đồng bộ giao diện chủ sân/admin, deploy Edge Function lên cloud;
- thành viên 2 review và merge PR của các bạn, không có commit và không có mục AI log mới;
- thành viên 3 hoàn tất kiểm thử 080, 081, 090, 091, sửa 20 lỗi giao diện nhóm 07–09, đồng bộ UX toàn app 3 đợt;
- thành viên 4 sửa và nghiệm thu admin (120) trên vivo, sửa check-in mã ngắn, nghiệm thu FCM thật của thông báo (100).

## 1. Tuyên bố

**Thành viên 1, 3, 4 có dùng AI trong tuần 9. Thành viên 2 không có commit và không có mục AI log mới trong tuần.** AI được dùng để:
- sinh mã và viết test theo task (`/speckit-implement` hoặc prompt theo task);
- kiểm thử giao diện và luồng trên máy ảo, máy thật;
- tìm nguyên nhân lỗi (thông báo đẩy, lọc giá, crash điều hướng);
- review chéo giữa các model;
- chuẩn bị lệnh deploy và kiểm tra sau deploy.

Mọi kết quả do AI sinh ra đều được thành viên đọc lại, chạy kiểm thử, chạy thử trên máy, rồi chỉnh sửa hoặc loại bỏ trước khi commit. Quyết định giữ, sửa hay bỏ từng phần được ghi trong chat log ở mục 4.

Nhóm tuân theo mục 13 của proposal và nguyên tắc VII của constitution:
- Không đưa dữ liệu cá nhân thật hoặc khóa bí mật vào prompt. Khóa service account, `CRON_SECRET`, `PAYMENT_SIMULATOR_ENABLED` đặt trong secret của Supabase hoặc Vault, không dán vào chat hay repo.
- Log nghiệm thu thông báo (thành viên 4) đối chiếu bằng ID đã băm; ảnh khay thông báo có nội dung ngoài phạm vi chỉ lưu cục bộ.
- Mỗi người phải giải thích được mọi nội dung mình nộp.

Các lần deploy lên project thật do thành viên cho phép và tự kiểm tra lại:
- thành viên 1: toàn bộ 52 Edge Function lên Supabase cloud (30/11); thành viên tự đặt secret `PAYMENT_SIMULATOR_ENABLED`;
- thành viên 4: `checkin-booking` (v10), bật lại 2 cron `notification-delivery` và `booking-reminders` với mốc cutover, index Firestore cho fan-out thông báo.

## 2. Công cụ AI đã sử dụng

| Thành viên | MSSV | Họ tên | Công cụ AI | Số lần dùng tuần 9 | Chat log |
|---|---|---|---|---|---|
| 1 (A) | 24120288 | Nguyễn Thành Dự | Claude Code (model Claude Opus 5.5) | Nhiều phiên prompt thường (PR #77, #78, #80, #87, deploy); không có lần chạy `/speckit-*` | [`AI_log_1.md`](AI_log_1.md) (không có mục mới) |
| 2 (B) | 24120184 | Lê Quốc Hưng | — | 0 mục log | [`AI_log_2.md`](AI_log_2.md) (không có mục mới) |
| 3 (C) | 24120294 | Nguyễn Đức Duy | Claude Code (Claude Opus 5.5 điều phối, sửa code, kiểm thử máy ảo; subagent Claude Sonnet sửa lỗi song song, viết Espresso, review); skill ui-ux-pro-max làm checklist | 5 phiên | 5 file riêng (mục 4) |
| 4 (D) | 24120211 | Lê Công Minh Nhựt | Codex (GPT-6), `$speckit-implement`, `$humanizer:humanizer` | 13 (mục 66–78) | [`AI_log_4.md`](AI_log_4.md) |

Ngoài ra, bộ hồ sơ nộp bài này (AI Usage Declaration, Git Commit Log Total, báo cáo tuần) được Claude Code tổng hợp từ các file AI log và lịch sử git của nhóm:
- số liệu commit sinh trực tiếp bằng `git log`;
- số liệu PR và CI lấy bằng `gh pr list`, `gh run list`;
- kết quả lint/test lấy từ lần chạy lại `./gradlew` trên `main`.

## 3. Quá trình sử dụng AI

### 3.1. Quy trình chung

| Bước | Lệnh | AI làm gì | Thành viên làm gì |
|---|---|---|---|
| Cài đặt, sửa lỗi | `/speckit-implement`, `$speckit-implement` hoặc prompt theo task | Viết test, sửa mã, chạy lint/test/build | Giới hạn phạm vi, đọc diff, chạy test trước khi commit |
| Kiểm thử trên máy | (prompt thường) | Điều khiển máy ảo/máy thật qua `adb`, chạy Espresso, chụp ảnh, ghi báo cáo | Chạm tay các bước tự động hóa không làm được (khay thông báo), xác nhận kết quả |
| Review chéo giữa các model | (prompt thường) | Opus review code Sonnet viết và ngược lại | Thành viên 3 đặt quy tắc review chéo, chỉ commit khi review và test đều xanh |
| Tìm nguyên nhân lỗi | (prompt thường) | Lần theo từng chặng (nguồn → inbox → job → cron → FCM → máy) | Chọn cách sửa (ví dụ thành viên 4 bật cron với mốc cutover để không gửi lại thông báo cũ) |
| Deploy | (prompt thường) | Chuẩn bị lệnh deploy, đối chiếu phiên bản function trên cloud với repo | Cho phép deploy, tự đặt secret, kiểm tra lại trên project thật |

### 3.2. Nhật ký từng thành viên

#### Thành viên 1 (A) – Nguyễn Thành Dự

Công cụ: Claude Code (model Claude Opus 5.5).

`AI_log_1.md` chỉ ghi các lần chạy `/speckit-*`. Tuần 9 không có lần chạy `/speckit-*` nào nên file không có mục mới (vẫn đến mục 51). Các việc dùng Claude Code với prompt thường trong tuần:

| Ngày | Nội dung | Nhóm | Kết quả |
|---|---|---|---|
| 2026-11-28 | Sửa lỗi màn chủ sân sau demo lần 1 (crash từ tab Tin nhắn, giờ đóng cửa 24:00, giao diện danh sách sân, bảng giá, khóa slot, thống kê) | 11, 04 | PR #77 |
| 2026-11-28 | Tài khoản nhận tiền của chủ sân và thanh toán giả lập (`booking-payment-simulate`) | 05, 11 | PR #78 |
| 2026-11-30 | Deploy 52 Edge Function lên Supabase cloud cho APK demo không cáp | — | Đối chiếu phiên bản trên cloud sau deploy |
| 2026-11-30 | Đồng bộ giao diện chủ sân/admin, cơ sở mới ở trạng thái `SETUP`; khôi phục phần của `main` bị mất khi giải xung đột | 11, 12 | PR #80 |
| 2026-12-01 | Đưa nội dung #85, #86 (merge nhầm vào nhánh trung gian) vào `main` | — | PR #87 |

Mô tả PR #77, #78, #87 do AI soạn còn dòng ghi công công cụ AI; nhóm không dùng dòng này trong PR.

#### Thành viên 2 (B) – Lê Quốc Hưng

Không có mục mới trong `AI_log_2.md` (vẫn đến mục 62) và không có commit trong tuần. Mục AI log gần nhất của B là file `docs/ai-log/2026-11-27_codex_02-04_search-map-regressions.md` (27/11, trước mốc tuần 9, thuộc tuần 8).

#### Thành viên 3 (C) – Nguyễn Đức Duy

Công cụ: Claude Code (Claude Opus 5.5 điều phối, sửa phần dùng chung, kiểm thử trên máy ảo Pixel_9_Pro; subagent Claude Sonnet sửa lỗi song song theo nhóm tính năng, viết Espresso, review code Opus viết). Không dùng Gemini trong tuần.

Như tuần 7, C ghi log ở file riêng cho từng phiên.

| File | Ngày | Nội dung | Nhóm |
|---|---|---|---|
| [`2026-11-30_C_08-09_finish-080-091.md`](2026-11-30_C_08-09_finish-080-091.md) | 2026-11-30 | Chạy đủ test tự động và Espresso còn thiếu của 080, 081, 090, 091; sửa lọc giá vãng lai, crash "Đánh giá buổi chơi", seed 090; kiểm thử thủ công 4 spec (PR #81) | 08, 09 |
| [`2026-11-30_C_07-09_ui-review-fix.md`](2026-11-30_C_07-09_ui-review-fix.md) | 2026-11-30 | Kiểm thử giao diện nhóm 07–09 trên máy ảo, sửa 20 lỗi bằng 4 subagent song song, kiểm lại trên máy ảo (PR #82) | 07, 08, 09 |
| [`2026-11-30_C_06_ux-sync-phase1.md`](2026-11-30_C_06_ux-sync-phase1.md) | 2026-11-30 | Đồng bộ UX đợt 1: chuyển màn, style nút/ô nhập, vùng chạm 48dp (PR #84) | Toàn app |
| [`2026-11-30_C_06_ux-sync-phase2.md`](2026-11-30_C_06_ux-sync-phase2.md) | 2026-11-30 | Đồng bộ UX đợt 2: skeleton, phản hồi thành công, màn trống, nhập SĐT dễ dãi (PR #85) | 01, 02, 05, 06, 11 |
| [`2026-11-30_C_06_ux-sync-phase3.md`](2026-11-30_C_06_ux-sync-phase3.md) | 2026-11-30 | Đồng bộ UX đợt 3: hướng dẫn UX chung, bảng 81 màn đạt/chưa (PR #86) | Toàn app |

#### Thành viên 4 (D) – Lê Công Minh Nhựt

Công cụ: Codex (GPT-6), kèm skill `$speckit-implement` và `$humanizer:humanizer`.

| # | Ngày | Nội dung | Nhóm |
|---|---|---|---|
| 66 | 2026-11-28 | Sửa và kiểm thử hồi quy Feature 120 trên vivo | 12 |
| 67 | 2026-11-30 | Kiểm thử duyệt hồ sơ, kiểm duyệt và phục hồi thao tác Admin trên vivo | 11, 12 |
| 68 | 2026-11-30 | Chạy đủ ma trận thiết bị (48/48 ca) và đóng R120-31 của Feature 120 | 12 |
| 69 | 2026-11-30 | Giảm listener trùng và sửa biểu mẫu ADMIN, OWNER | 11, 12 |
| 70 | 2026-11-30 | Sửa mã check-in dạng ngắn và deploy `checkin-booking` | 11, 08 |
| 71 | 2026-12-03 | Tìm lỗi thông báo đẩy và khôi phục cron Feature 100 | 10 |
| 72 | 2026-12-03 | Kiểm tra thao tác chạm từ khay và trạng thái T056 | 10 |
| 73 | 2026-12-03 | Chuẩn bị AVD gửi DIRECT cho T056 | 10 |
| 74 | 2026-12-03 | Sửa đăng ký token và kiểm tra thông báo OWNER | 10 |
| 75 | 2026-12-04 | Nghiệm thu FCM thật trên vivo và đóng T056 | 10 |
| 76 | 2026-12-04 | Hiển thị bản xem trước thông báo khi mở khóa | 10 |
| 77 | 2026-12-04 | Kiểm chứng bản xem trước DIRECT trên vivo | 10 |
| 78 | 2026-12-04 | Sửa lỗi tải Trung tâm thông báo | 10 |

Mục 66–70 có trên `main`. Mục 71–78 nằm trên nhánh `fix-feat/100-notification` (PR #88, chưa merge); bản `AI_log_4.md` trong thư mục này lấy từ nhánh đó.

### 3.3. Cách kiểm chứng kết quả AI

- **Đọc diff trước khi commit.** Prompt của C yêu cầu "chỉ commit các file của bản sửa này, không push"; prompt 4 của C: cho xem trước AI log rồi mới ghi.
- **CI GitHub Actions.** Mỗi PR và mỗi lần push vào `main` chạy 3 job: Android lint/test/build, Edge Functions trên Emulator, Firestore Rules. Trong tuần, 7/8 lần chạy CI trên `main` xanh; lần còn lại bị hủy vì có lần merge mới ngay sau đó.
- **Review chéo giữa các model** (thành viên 3). Code do Sonnet viết thì Opus review, và ngược lại. Ở đợt UX 2, Sonnet tìm ra 3 lỗi mức Cao trong code Opus viết; cả 3 được sửa trước khi mở PR.
- **Kiểm lại trên máy, không chỉ dựa vào test.** Thành viên 3 cài lại bản debug và đi lại đúng bước tái hiện của cả 20 lỗi giao diện, tìm thêm 4 chỗ chưa đạt (ép ngôn ngữ không có tác dụng trên Android 13+, nút Material picker chưa dịch, chip bị cắt chữ, ô giá thiếu gợi ý) rồi sửa tiếp.
- **Bỏ phần AI làm sai.** Ví dụ: C bỏ ảnh minh họa 16:9 làm background ô 48dp vì ảnh bị méo; bỏ cách gán lại hint dễ làm hint nhân đôi; bỏ đề xuất seed lại dữ liệu chat vì yêu cầu không seed lại.
- **Không giả kết quả.** D giữ T056 mở qua các mục 71–74 khi chưa có tin DIRECT mới để đối chiếu FCM thật; chỉ đóng ở mục 75 khi có receipt `SENT` và người dùng chạm tay từ khay. C không tick T050, T053, T071, T055 khi báo cáo còn mục chưa kiểm được.
- **Chạy thử trên máy thật hoặc máy ảo:**
  - thành viên 3: máy ảo Pixel_9_Pro (API 37), Firebase Emulator và Supabase local;
  - thành viên 4: vivo V2247 (Android 15), Samsung A54 (quét QR bằng camera), AVD.
- **Rà chéo qua Pull Request.** Cả 11 PR merge trong tuần đều có approve của thành viên khác (mục 2 Báo cáo tuần 9).

## 4. Chat log với AI

Chat log đầy đủ nằm trong các file dưới đây, đặt cùng thư mục này. Đây là bản sao từ `docs/ai-log/` trên `main` lúc xuất; riêng `AI_log_4.md` lấy từ nhánh `fix-feat/100-notification` (PR #88) vì đã có mục 71–78.

Mỗi mục ghi: ngày, người thực hiện, công cụ, mục đích, nhánh git, **prompt đã dùng (nguyên văn)**, tóm tắt phản hồi của AI, bảng phần đã dùng/sửa/bỏ và cách kiểm chứng.

- Thành viên 1 – Nguyễn Thành Dự: [`AI_log_1.md`](AI_log_1.md) (mục 1–51, tuần 9 không có mục mới)
- Thành viên 2 – Lê Quốc Hưng: [`AI_log_2.md`](AI_log_2.md) (đến mục 62, tuần 9 không có mục mới)
- Thành viên 3 – Nguyễn Đức Duy: [`AI_log_3.md`](AI_log_3.md) (đến mục 38, không có mục mới) và 5 file riêng của tuần 9: [`2026-11-30_C_08-09_finish-080-091.md`](2026-11-30_C_08-09_finish-080-091.md), [`2026-11-30_C_07-09_ui-review-fix.md`](2026-11-30_C_07-09_ui-review-fix.md), [`2026-11-30_C_06_ux-sync-phase1.md`](2026-11-30_C_06_ux-sync-phase1.md), [`2026-11-30_C_06_ux-sync-phase2.md`](2026-11-30_C_06_ux-sync-phase2.md), [`2026-11-30_C_06_ux-sync-phase3.md`](2026-11-30_C_06_ux-sync-phase3.md)
- Thành viên 4 – Lê Công Minh Nhựt: [`AI_log_4.md`](AI_log_4.md) (đến mục 78, tuần 9: mục 66–78)

Bản HTML của file này chèn nguyên văn các chat log ở phần Phụ lục.

## 5. Xác nhận

| Thành viên | MSSV | Họ tên | Xác nhận |
|---|---|---|---|
| 1 | 24120288 | Nguyễn Thành Dự | Có dùng AI, nội dung khai báo đúng |
| 2 | 24120184 | Lê Quốc Hưng | Không có mục AI log mới trong tuần, nội dung khai báo đúng |
| 3 | 24120294 | Nguyễn Đức Duy | Có dùng AI, nội dung khai báo đúng |
| 4 | 24120211 | Lê Công Minh Nhựt | Có dùng AI, nội dung khai báo đúng |
