# Implementation Plan: DuBai v2 — khôi phục Gemini và mở rộng hội thoại

**Branch** `feature/023-dubai-ai-v2` | **Date** 2026-12-13 | **Spec** [023 v2](spec.md)

## Summary

Ưu tiên tìm nguyên nhân của hai lượt lỗi trên Galaxy A54. Đo từ lúc bấm gửi đến lúc hiển thị, xác minh riêng luồng hướng dẫn và tìm sân qua Gemini. Mốc khả dụng đầu tiên gồm US1 và US2. Chỉ đánh giá cải tiến hội thoại sau khi mốc này đạt. Đã xác định lỗi 403 khi sinh câu trả lời. DuBai dùng hai khóa riêng, giữ ngân sách chung và chỉ chuyển từ lượt mới khi xác nhận hết hạn mức ngày. Kiểm tra trên A54 qua Wi-Fi theo yêu cầu ngày 13/12/2026. Theo dõi các mốc còn mở trong validation.md.

## Technical Context

| Hạng mục | Lựa chọn |
|---|---|
| Nền tảng | Android API 29–37, Kotlin tích hợp AGP 9.4.1, JDK 17, Gradle Wrapper |
| Ứng dụng | MVVM, XML, Navigation, Hilt, Coroutines, StateFlow và các miền nghiệp vụ sẵn có |
| Dịch vụ | Deno TypeScript trong Supabase Edge Function ai-search-parse, Gemini gemini-3.5-flash-lite theo cấu hình được duyệt, Firebase Auth |
| Dữ liệu | Firestore Spark, lịch sử mã hóa trên máy, kho hướng dẫn có phiên bản. Không cần bảng, chỉ mục hay thư viện mới. Secret riêng cho 023 theo FR-004 sau hậu kiểm |
| Kiểm thử | JUnit4, fake, coroutine test, Espresso, Deno, Auth và Firestore Emulator, Supabase local |
| Giới hạn | 10 giây toàn lượt, 20 lượt và 20.000 token/người/ngày VN, giữ trần chung thấp nhất của 023, một lần đếm và tối đa một lần sinh |
| Quy mô nghiệm thu | 4 phản hồi Gemini mới, 21 ca dự phòng, 50 lượt đo thời gian, 150 câu, 20 hội thoại, 15 ca thẻ, 5 người dùng thử |

## Constitution Check

Đối chiếu [Constitution](../../.specify/memory/constitution.md) trước và sau thiết kế. “Đạt” ở đây đánh giá phương án, kiểm chứng triển khai nằm trong [quickstart](quickstart.md).

| Nguyên tắc | Trước | Sau thiết kế |
|---|---|---|
| I. MVVM | Đạt | ViewModel điều phối qua cổng domain, không truy cập SDK hoặc UI của tính năng khác |
| II. Quyền | Đạt | Xác thực server, quản trị tách biệt, khóa chỉ ở secrets, không mở Rules |
| III. Đặt lịch | Đạt | Đọc và điền sẵn, kiểm tra lại toàn bộ trước điều hướng, giữ quy trình xác nhận gốc |
| IV. Kiểm thử | Đạt | Hồi quy trước sửa, fake và emulator. Nghiệm thu Gemini thật dùng backend local cô lập, tuyệt đối tránh dự án Firebase và Supabase thật |
| V. Giao diện | Đạt | Bốn trạng thái, thử lại và lối thủ công. Ma trận điện thoại và w600dp, sáng và tối, resource, TalkBack, 48dp, thời gian tải và số bước theo mục 8 quickstart |
| VI. Riêng tư | Đạt | Dữ liệu giả, không ghi nội dung riêng vào chẩn đoán, hủy ngữ cảnh khi thay đổi phiên |
| VII. Đơn giản | Đạt | Giữ chức năng chung 022, không bổ sung dịch vụ trả phí, ghi AI log và bằng chứng |

## Project Structure

### Documentation (this feature)

- [research.md](research.md) ghi lại chênh lệch hiện trạng và lựa chọn.
- [data-model.md](data-model.md) quy định trạng thái, giới hạn và vòng đời.
- [contracts/gemini.md](contracts/gemini.md) và [contracts/player.md](contracts/player.md) mô tả giao tiếp và hành vi.
- [quickstart.md](quickstart.md) hướng dẫn xác minh. [tasks.md](tasks.md) chia việc theo từng câu chuyện.

### Source Code (repository root)

- `supabase/functions/ai-search-parse/` chứa handler, provider, quản trị và kiểm thử. `supabase/functions/_shared/assistant-*` quản lý ngân sách, phân loại, cache, kho hướng dẫn và chẩn đoán.
- `app/src/main/java/com/example/booking_app/feature/assistant/` chứa domain, data và ui. `core/assistant/` cùng cấp với feature chứa điều hướng. Đích nhận lựa chọn nằm ở feature/booking/ui.
- `app/src/main/assets/assistant/guides.vi.json`, `scripts/testdata/assistant/`, `app/src/test/` và `app/src/androidTest/` chứa dữ liệu công khai và kiểm thử.

## Delivery

1. **US1 P0** — Tái hiện trên bản gốc với dữ liệu giả, đo từng bước trước khi chuẩn hóa lỗi. Đối chiếu 022, sửa đúng nguyên nhân, bảo vệ khóa và chỉ cho mở lại sau kiểm chứng. Nếu chưa tái hiện được, tiếp tục làm US2 nhưng giữ P0 mở.
2. **US2 P0** — Dùng [hạn chờ toàn lượt](contracts/gemini.md#hạn-chờ-và-dự-phòng), dự phòng bảy nhu cầu và đối soát không trùng. Nghiệm thu SC-001–004. Khi gặp lỗi triển khai, tắt riêng AI DuBai bằng quyền vận hành, giữ hỗ trợ trực tiếp và khôi phục bản tương thích trước đó sau khi kiểm tra 022.
3. **US3 và US4 P1** — Nhận diện câu tự nhiên, bảo toàn ngữ cảnh, quyền truy cập và lựa chọn sân. Đối chiếu SC-005–006 với tìm thủ công.
4. **US5 P2** — Cải tiến truy xuất hướng dẫn. Hoàn tất SC-005 và SC-007. Không thay đổi hạn mức để chạy bài thử.

## Complexity Tracking

Không đề xuất ngoại lệ Constitution. Kết nối Gemini thật cần khóa hợp lệ ở môi trường local được cấp phép. Nếu thiếu, ghi rõ chưa xác minh và không thay kết quả bằng phản hồi giả. Kiểm tra local không tự chứng minh trạng thái của môi trường đang phục vụ người dùng.


## Phạm vi nghiệm thu

T020 xác minh kết nối với Gemini từ ứng dụng thử qua backend cô lập. T029 xác minh các câu trực tiếp. T030 là mốc kỹ thuật chung. Mỗi lượt ghi nguồn đã xử lý và kết quả trên màn hình riêng theo [hợp đồng đối chiếu](contracts/gemini.md#đối-chiếu-từng-lượt). Quy trình [đọc bằng chứng vận hành](quickstart.md#4-đối-chiếu-sự-cố-đang-vận-hành) bắt đầu tại T015 và hoàn tất sau phát hành ở T052. Thiếu bằng chứng thì ghi chưa xác nhận, không thử trực tiếp trên hệ thống đang phục vụ người chơi.

Thành viên mới cần [chọn thư mục 121](quickstart.md#0-chọn-đúng-đặc-tả-khi-checkout) để Spec Kit dùng đúng hồ sơ v2. Giữ nguyên số nhánh tính năng 023.
