# Đối chiếu 38 task Tìm bằng AI · 27/12/2026

Từ 97 lên 128/135 ô đóng. Trong 38 mục đã rà soát, 30 mục hoàn thành theo kiến trúc hiện tại, T012 được thay thế và 7 mục còn mở. Kiểm tra mã trên nhánh PR #98 sau 5330fd0d. DuBai V2.3 và Tìm bằng AI dùng chung đường dẫn Edge Function nhưng tách action, dữ liệu, hạn mức và kiểm thử. Bằng chứng SC-004 trên Wi-Fi của DuBai không thay được phép đo 022.

## Phạm vi và bằng chứng

| Task | Kiểm tra và khác biệt với thiết kế ban đầu |
|---|---|
| T008 | firestore-search.test.ts kiểm tra commit, đọc có và không có dữ liệu đúng thứ tự qua tx.get, rollback, lọc quận, tạo/cập nhật, xóa và hai luồng tăng đồng thời 10 lần. firestore-transaction.test.ts kiểm tra thử lại ABORTED. Không thêm API batchGet riêng. |
| T010, T015, T038 | 32 mẫu dùng chung từ scripts/testdata/ai/pii-vectors.json, gồm 0084, dãy dài, email, số bàn và ca âm tính ngày, giờ, giá. Giữ ký hiệu [phone] của app để tương thích lịch sử. Che trước khi gọi API và kiểm tra lại trên server. |
| T011, T012 | Ma trận AI-1…8 theo kiến trúc hiện tại. Kỳ vọng cũ cho AI-1 và AI-7 được thay thế. Không mở quyền cho cả chủ tài khoản lẫn admin app xem tài liệu thô. USAGE dùng UID từ phiên đã xác thực. |
| T013, T019 | search-validation.test.ts kiểm tra giới hạn code point, sha256, cache NFC, ngày Việt Nam, ý định lạ, ngày, quận, giá, trường không thuộc schema và FAQ. Dùng INVALID_DATE chung cho quá khứ và ngoài 30 ngày, UNKNOWN_FIELD không lưu tên khóa tùy ý từ model. Phân biệt key cache có dấu với từ điển tìm kiếm bỏ dấu. Bản cục bộ court-search-rag-5 nhận ra “bt sang cn”. |
| T036 | export-metrics.mjs đọc theo ngày bao gồm hai đầu, dùng firebase-admin của scripts/seed. Chọn trường thống kê, thiếu dữ liệu ghi N/A. export-metrics.test.mjs kiểm tra CSV, Markdown, mốc ngày và loại trường riêng tư. |
| T037 | Đồng bộ 020 T030, T051, T052, T065, T088 và contracts/search-criteria.md theo applyAi và variantPrices. |
| T043, T045, T087, T088 | Action USAGE thay listener Firestore và lần gọi làm nóng riêng. Dùng giờ Việt Nam, tải lại khi mở màn hình, sang ngày hoặc hết khóa. Đếm remaining theo trần chặt hơn. API thực trả result/usage/cached hoặc HTTP lỗi. FunctionErrorsTest kiểm tra lỗi 403. |
| T050–T053 | CourtAiFlowTest và SearchHistoryViewModelTest kiểm tra nộp một lần, lọc và ghi lịch sử, địa điểm, chuyển vãng lai 22:30, bỏ điều kiện không hỗ trợ, giữ nháp cùng phiên và loại phản hồi muộn. Áp tại chỗ thay sự kiện chuyển giữa hai màn hình. |
| T064, T065 | Chọn ngày hoặc buổi không phát sinh lần gọi thứ hai. Giữ giới hạn đặt sân của 040 là 60–240 phút. Tự chọn mở bảng lọc. Nếu schema hỏng chỉ cho chọn thủ công. |
| T071–T073 | FAQ theo chủ đề, danh sách bốn chủ đề, phản hồi lạc đề, khóa và đếm ngược. Chính sách dựa trên payment-calc.ts và player-cancel-booking/handler.ts. Kiểm tra thêm chuỗi lạc đề qua nửa đêm và 10 lần gửi trên Emulator. |
| T103, T104 | Dữ liệu 022 dùng expiresAt riêng. Các tác vụ của #94 chỉ dọn dữ liệu 023. Xem cấu hình bên dưới. |
| T105, T106 | Sửa tài liệu CSDL, quyền, secrets và privacy_vi.html. Giải thích nguồn đánh giá không gửi cho LLM. |
| T110 | AiSearchFlowTest thay CourtAiModule qua Hilt. Gói .adminlocal, fake provider, Firebase Auth và Firestore Emulator. Không dùng phiên production. |

## Dọn dữ liệu và xuất số liệu

- Cache hết hạn lúc 00:00 hôm sau. Lượt dùng hết hạn 00:00 ngày D+8 theo giờ Việt Nam. Metrics hết hạn sau 90 ngày. Chỉ xóa timestamp nhỏ hơn thời điểm bắt đầu. Mỗi collection xử lý tối đa 10 lô × 300 document mỗi lần. Đọc và xóa cùng transaction. Giữ bản ghi không thuộc users/{uid}/aiUsage/{day} và dữ liệu 023.
- Khi phát hành cần triển khai index collection group aiUsage.expiresAt, cấu hình CRON_SECRET và Vault project_url, cron_secret, deploy ai-cache-cleanup rồi áp migration 20261227003000_ai_cache_cleanup_cron.sql. Lịch 17:30 UTC tương ứng 00:30 Việt Nam. Cần kiểm tra trạng thái job, HTTP, số bản ghi trước và sau. Chưa thực hiện trên production.
- Thử export bằng `node scripts/ai-eval/export-metrics.mjs --emulator --from=20261001 --to=20261031 --out=/tmp/metrics-022` với FIRESTORE_EMULATOR_HOST trên 127.0.0.1.

## Kết quả Android và backend

- Android debug và AndroidTest build được với JDK 21, SEARCH_INDEXED, gói adminlocal và NotificationTestRunner. Lần đầu đạt 2.039 ca. Sau khi thêm test API và chuyển tài khoản, tiến trình Gradle bị ngắt sau bước tạo APK. Chạy riêng testDebugUnitTest đạt 2.042/2.042 ca, gồm 100 ca feature.search.
- Galaxy A54 Android 14, qua USB, app cô lập, Firebase Emulator và Hilt giả lập phản hồi AI. AiSearchFlowTest đạt 1/1 ca liên hoàn với 10 lần gọi API giả. K9 chọn Tối mai không gọi lại AI. K10 có hai ngày và Tự chọn. K11 mở bộ lọc giữ Q10. K12 bỏ quận ảo, giữ khung giờ và cảnh báo. K14 mở đúng nội dung cho cả bốn chủ đề. K21 giả lập Network mở bộ lọc và còn câu sau khi đóng. Không đo Gemini thật.
- Rules AI-1…8 và assistant-security đạt 12/12. Probe HTTP qua Deno và Firebase Emulator đạt warmup, khách bị chặn, tìm sân, cache không trừ lượt và lạc đề. Xuất CSV và Markdown qua Emulator đạt 1/1. Không đọc dữ liệu người dùng trên cloud.
- Trên Supabase tạm riêng, migration đăng ký được job ai-cache-cleanup, lịch 30 17 * * *, active. Trên Firebase Emulator, kiểm tra secret, mốc hết hạn, xóa 301 cache và dữ liệu usage, metrics, chạy lần hai không xóa thêm. Không kích hoạt cron hoặc xóa dữ liệu production.

- Deno tổng hợp 944/944 ca từ 115 tệp, không có ca bỏ qua. Lần chạy toàn dự án bị ngắt trong register-drop-in/index.test.ts. Chạy lại từ tệp đó và các nhóm liên quan 022, 023 đạt 289/289. Ba lỗi cần Storage được chạy lại trong admin-integration.local.test.ts trên Supabase tạm, đạt 5/5. Đối chiếu số ca công bố và số dòng thành công từng tệp theo lần chạy cuối, không đếm trùng. Không phải một lượt liên tục. Đã tắt môi trường Supabase và Firebase tạm.

## Kiểm tra bổ sung sau đợt đầu

- T032 chạy lại toàn thư mục functions trên Firebase Auth, Firestore Emulator và Supabase tạm có Storage. `deno check --no-lock .` đạt. Một lượt `deno test --no-lock --no-check --allow-env --allow-net --allow-read` đạt 944/944 trong 5 phút 29 giây, 115 tệp, không bỏ qua ca nào. Sau khi Firebase trả mã 0, tiến trình bao ngoài bị ngắt lúc dọn môi trường. Đã dừng riêng project tạm và kiểm tra lại container.
- Chuẩn hóa hai thư mục ai-search-parse và _shared bằng Deno 2.9.6. Lint đạt 119 tệp, fmt --check đạt 121 tệp. Hai module asserts.ts và jose.ts dùng phiên bản đã khóa, không thay đổi cơ chế xác thực. Xóa hàm rollbackTransaction không được gọi, giữ rollback đang dùng. Test SC-005 chạy từ gốc repo đạt 4/4 với mạng bị chặn.
- S07 và S08 giữ mốc 05–11 và 13–18 của parser, trong khi một lần đặt sân chỉ có thể dài 60–240 phút. Nếu khung giờ vượt 240 phút, app đề xuất 4 giờ đầu để chọn lại trước khi lưu. Ví dụ khung 05–11 của ngày mai mở hộp thoại 05–09 đúng ngày mai. Không đổi giờ của buổi vãng lai.

- T032 đạt thêm 5/5 ca qua `supabase functions serve` và curl. Đăng nhập Auth Emulator với PLAYER, xác thực bằng handler, đọc và ghi Firestore Emulator. Đóng gói 71 module, thay phản hồi mạng của Gemini trong bản sao tạm. Warmup 204, khách 401, tìm sân tối mai dưới 100k trả 200, gửi lại trúng cache và vẫn dùng 1 lượt, lạc đề trả off_topic. Đã tắt các dịch vụ thử. Xem [quickstart §0](quickstart.md#0-chuẩn-bị).

### Galaxy A54 · Chạy lại qua handler 022

- T070 và T080 đạt trong phạm vi quickstart trên SM-A546E, Android 14. Ba lượt instrumentation trên gói adminlocal lần lượt mất 16,239 s, 8,583 s và 3,773 s. Đây là thời gian chạy bộ test, không dùng làm độ trễ Gemini. Hilt dùng HTTP qua ADB reverse, Auth và Firestore Emulator, handler thật với phản hồi mô hình cố định. Không dùng kết quả này để kết luận độ chính xác của mô hình trên cloud.
- K9–K12. Tìm Quận 10 → Tối mai áp 18–22 đúng ngày, số lượt và số lần thử giữ ở 1. Cuối tuần Q3 hiển thị hai ngày cuối tuần theo lịch Việt Nam. Gửi lại câu Quận 10 trúng cache, mở bộ lọc Tự chọn giữ nguyên quận và cả hai bộ đếm vẫn ở 2. Quận 99 bị loại, ngày mai còn và có cảnh báo, bộ đếm lên 3. Câu “sáng mai Quận 10” đề xuất 05–09. Người dùng xác nhận, có giờ bắt đầu 05:00 và bộ đếm lên 4.
- K13–K14. Đọc câu trả lời hủy sân, mở điều khoản mặc định của 010 qua deep link, quay lại, mở lần lượt bốn chủ đề. Nội dung từ resource của app. Hai bộ đếm kết thúc ở 6, kể cả sau lỗi Network giả. Tài liệu 010 là điều khoản chung. Chưa có trang chính sách chi tiết riêng của 050/060.
- K15–K19. Tài khoản thứ hai nhận thông báo cố định và chip ví dụ. Bấm chip điền câu, không gọi lại. Hai câu lạc đề gồm một yêu cầu xem prompt, tiếp theo là câu vừa tìm sân vừa lạc đề, rồi hai câu cũ trúng cache. Tìm sân thành công đặt lại chuỗi lạc đề. Không khóa sau hai lần lạc đề kế tiếp. Câu lạc đề thứ ba kích hoạt khóa tối đa 300 giây. Sáu câu gửi, bốn lượt và bốn lần thử. Bộ lọc thủ công vẫn mở. Chạy instrumentation mới đăng nhập lại cùng UID, USAGE trả khóa, nút gửi bị chặn và không gọi PARSE.
- Lượt đầu dừng do phiên Auth demo cũ, đã dùng ID Firebase thử riêng. Lượt sau Espresso không lấy được focus hộp thoại tại K13, đã dùng matcher isDialog. Lần cuối đạt 3/3 trên thiết bị và đã gỡ chuyển tiếp các cổng 18744, 18745 và 18747.

- Gradle chạy lại riêng trên mã cuối với CPU rảnh 57%, RAM khả dụng 4.395 MiB lúc bắt đầu. Kết quả 101/101 ca feature.search trong 21 lớp, không bỏ qua ca nào. Bao gồm xác nhận khoảng 05–09, 13–17 và 07–11 đúng ngày, giữ quận, ghi lịch sử sau xác nhận và không tăng lượt. Chạy toàn bộ testDebugUnitTest trên mã cuối khi CPU rảnh 70% và RAM khả dụng 4.877 MiB. Đạt 2043/2043 kiểm thử trong 330 lớp, không có ca bị bỏ qua, thời gian build 1 phút 41 giây.

<a id="t092"></a>

## T092 · Android Emulator API 34 · 27/12/2026

[Chạy lại](quickstart.md) với 10 cơ sở mẫu, Auth và Firestore Emulator, handler 022 trên Deno và model giả. Tám lượt instrumentation đạt trên AVD 480×960 mdpi, sáng. Các tài khoản demo tách biệt, trừ policy và resume cùng UID để kiểm tra khóa qua lần khởi động mới. Không gọi Gemini thật.

| Ca | Bằng chứng |
|---|---|
| K21 | Đọc hạn mức qua 10.0.2.2 trước khi ngắt mạng. Bật chế độ máy bay, tắt Wi-Fi, xác nhận không còn mạng mặc định. Có lỗi I/O khi gửi, bảng lọc mở trong 10 giây, thông báo và câu còn nguyên. Kết nối lại, used và attempts đều vẫn 0. |
| K22 | Dừng tiến trình HTTP local trước khi gửi và xác nhận cổng ngừng phản hồi. Cùng kiểm tra lỗi, thời hạn, bộ lọc và câu nháp như K21. Đọc trực tiếp Firestore sau ca thử, tài khoản không có tài liệu aiUsage. |
| K23 | Câu trống, chỉ khoảng trắng và hai biến thể dài 201 ký tự đều không gọi PARSE. Bộ đếm 201/200 dùng màu lỗi của giao diện. |
| K24–K25 | Kích hoạt nút gửi 5 lần trong cùng khung xử lý, chỉ một lần PARSE và một lượt. Thêm chín câu riêng biệt, xác nhận used = attempts = 10, khóa gửi và mở được Dùng bộ lọc. |
| K26 | Khách mở Trang chủ rồi Tìm sân. Nhập Minh, mở bộ lọc, bấm lời mời đăng nhập, đăng nhập bằng form với Auth Emulator. Host debug áp dụng PopAuth của SessionRouter. Từ khóa còn nguyên và mở được AI, chưa trừ lượt. Không chạy các observer của MainActivity. |
| K29 | Xoay ngang khi đang soạn, gửi với phản hồi trễ 2,5 giây rồi xoay dọc. Giữ nguyên câu và nhận bộ lọc Quận 10, một lần PARSE, một lượt. |

Lần đầu gặp hộp thoại System UI trên AVD và chưa có đường mạng đến máy chủ ở K21. Dùng AVD mới, khởi tạo lại kết nối di động ảo và kiểm tra HTTP 204 trước khi đo. Đã đưa bước kiểm tra đường mạng vào script. Kết quả cũng bao gồm các luồng hỏi lại, chính sách, lạc đề và kiểm tra khóa sau khi mở lại. [Sáu ảnh T111](../../docs/features/02-court-search/README.md) chụp trên hai AVD cùng kích thước. Dùng ảnh K26 trước khi tải ảnh đại diện sân để tránh đưa số liên hệ vào báo cáo.

Kiểm tra CPU trước các lượt Gradle. Build debug bắt đầu khi CPU rảnh 62%, RAM khả dụng 4.129 MiB. Sửa tham chiếu màu lỗi của test sang AppCompat và build lại AndroidTest khi CPU rảnh 56%, RAM 4.188 MiB. Lượt testDebugUnitTest bắt đầu với CPU rảnh 83%, RAM 5.437 MiB. Đạt 2.043/2.043 ca, gồm 101 ca tìm sân. Không bỏ qua ca nào.

### T108 và K30 · Tablet ở chế độ tối

AVD 800×1280 mdpi, Android 14. Kiểm tra cấu hình sw800dp, night. Chạy lại với script tự thiết lập đường mạng, đạt 8/8 lượt instrumentation. Tổng cộng 16/16 lượt trên hai cấu hình cuối. Khi tắt AVD, trình giả lập ghi cảnh báo ColorBuffer sau khi Firebase CLI đã trả mã 0 và xuất đủ ảnh. Ở K9, bốn chip hỏi lại xuống hai hàng trong cột tìm kiếm. [K18](../../docs/features/02-court-search/screenshots/022-tablet-dark-K18.png) hiện đếm ngược và Dùng bộ lọc bên cạnh bản đồ. Gợi ý ví dụ trong ô bị rút gọn bằng dấu ba chấm trên cột hẹp. Chưa xác nhận TalkBack hoặc toàn bộ kích thước vùng chạm.

### T111 · K27 trên HTTP local

[Probe HTTP](../../scripts/qa/search-ai-local.ts) đạt với số thử có khoảng trắng. Phản hồi model giả chỉ được trả khi đầu vào có [phone] và không còn số gốc. Đổi cách viết số, viết hoa và thêm khoảng trắng vẫn trúng cache, used giữ ở 1. Đọc lại ba tài liệu aiMetrics của chính lượt chạy, theo thứ tự PARSED, CACHED, PARSED. Có piiDetected cho câu đầu. Không có số thử, UID hoặc trường query trong ba tài liệu. Kiểm tra cả stdout và stderr của probe không thấy số thử. Đây là bằng chứng backend local, chưa xác minh log vận hành production.

## 7 mục còn mở

| Task | Điều kiện còn thiếu |
|---|---|
| T049 | OwnerValidation yêu cầu giá giờ dương, chia hết cho 2.000. DropInValidation cho phép giá từ 0. Chưa có trần chung được D xác nhận. Giữ ngưỡng phân tích 2.000.000 và lọc isActive. |
| T103 | Đã kiểm chứng lịch và phạm vi trên local. Cần xác nhận vận hành trên môi trường nhóm, cấu hình Vault và lần chạy thực tế. |
| T107 | Chưa có nguồn canvas thiết kế SmashNow để cập nhật và xuất bộ ảnh sáng, tối. |
| T108 | Đã kiểm tra trên tablet ở chế độ tối. Vẫn cần nghe TalkBack, kiểm tra đủ vùng chạm 48 dp và đối chiếu thiết kế. Màn tích hợp 020 dùng hai cột thay cho dialog rộng 560 dp. |
| T111 | Có đủ sáu ảnh. Chưa kiểm tra đủ K1–K30 và V1–V5 trên Emulator, gồm nhập giọng nói, quyền micro và các ca tìm kiếm ngoài bộ hiện tại. |
| T112, T113 | Cần đo 20 lượt 4G và 3 lần khởi động nguội, thử với năm người ngoài nhóm. [Biểu mẫu nghiệm thu](../../docs/reports/ai-eval/022-nghiem-thu.md). |
