# Phase 0 — Cơ sở quyết định DuBai v2

Đối chiếu main 988d3462 và [năm quyết định](spec.md#clarifications). Các đường dẫn sau tính từ gốc repo.

## 1. Khoanh vùng trước khi sửa (US1)

- Dấu hiệu trên máy là 19/20 lượt cá nhân và hai câu báo AI chưa khả dụng. Con số này không cho biết ngân sách chung, trạng thái khóa hay việc yêu cầu đã tới Gemini.
- Trong supabase/functions/ai-search-parse/, assistant-provider.ts đổi lỗi HTTP thành MODEL_HTTP_*, assistant-handler.ts gom thành MODEL_UNAVAILABLE ở safeError. AssistantViewModel.errorText còn gộp lỗi đó với SERVICE_BUDGET_LIMIT và MODEL_CAPABILITY_CHANGED. Nhật ký hiện có không đủ để kết luận khóa sai.
- Quyết định: ghi nhận giai đoạn, loại lỗi đã lọc và mã đối chiếu trước khi gộp. Kiểm tra riêng quyền người dùng, cấu hình hiệu lực, ngân sách, countTokens, generateContent, xác thực đầu ra và đọc dữ liệu. Phải có ca tái hiện và bằng chứng trước khi chọn bản sửa. Nếu không tái hiện được, giữ trạng thái chưa xác định và thu thêm tín hiệu, không công bố đã sửa.
- Không lấy việc gọi được ASSISTANT_USAGE, STATUS hoặc một câu trả lời từ bộ nhớ làm bằng chứng model hoạt động. CHECK_FLOW hiện chỉ kiểm tra một câu bản đồ, không thay thế kiểm tra tìm sân.

## 2. Giữ chung hạ tầng (US1)

- handler.ts tách action của 023 khỏi 022. llm.ts hỗ trợ khóa Gemini thứ hai tùy cấu hình, ở bản gốc assistant-handler.ts và assistant-admin.ts dùng khóa chính. So sánh cả chuẩn hóa khoảng trắng ở hai nhánh bằng khóa giả, không suy ra khóa thật bị sai.
- Quyết định ban đầu giữ ai-search-parse và khóa chính. Không chuyển sang khóa phụ hoặc Groq. [Hạn mức Gemini](https://ai.google.dev/gemini-api/docs/rate-limits) áp dụng theo dự án. Chỉ đề xuất tách khi có nhu cầu thu hồi độc lập hoặc chứng minh được lợi ích cô lập. Việc tắt 023 chỉ tác động trạng thái DuBai. Nếu nhà cung cấp từ chối khóa dùng chung, cả hai có thể bị ảnh hưởng.
- Tách kiểm tra phục hồi có thẩm quyền khỏi bật lại. Không dùng CHECK_ENABLE làm kiểm tra chỉ đọc. Bảo toàn thứ tự lệnh quản trị nếu DISABLE đến trong lúc kiểm tra.

Ngày 13/12/2026 đã xác nhận 403 lúc sinh trên server và thử thành công sau khi đổi riêng khóa DuBai theo phê duyệt. Xem [hậu kiểm](validation.md). Giữ hàm chung và ràng buộc không tự chuyển khóa.

## 3. Mốc 10 giây và ngân sách (US1–2)

- Hiện Android đặt 15 giây sau khi tạo lượt, handler kiểm ở 13 và 14 giây, provider chờ tối đa 2 giây đếm và 5 giây sinh. DomainAssistantReader.search có giới hạn riêng 5 giây. Cộng dồn các khoảng này sẽ vượt mục tiêu.
- Áp dụng [hợp đồng thời gian](contracts/gemini.md#hạn-chờ-và-dự-phòng) để tránh cộng dồn các khoảng chờ. Đối soát yêu cầu đã phát đi độc lập với việc giao diện ngừng chờ. Không tự gửi lại sau lỗi.
- Giữ cách tính trong 023 FR-030. Làm mới xác thực chỉ khi có bằng chứng yêu cầu chưa vào xử lý và giữ nguyên mã lượt. Khi kết quả chưa rõ, không coi hủy trên máy là hoàn lượt.

## 4. Xử lý trực tiếp và có ngữ cảnh (US2–5)

- AssistantSearchHints đang so khớp một tập câu nguyên mẫu. Thay bằng chuẩn hóa, nhận dạng tiêu chí có giới hạn và phát hiện phần chưa hiểu. Kiểm tra cùng bộ câu trên Android và xử lý dự phòng server. Không biến mọi câu chứa “sân” thành tìm sân.
- Dùng DomainAssistantReader với các miền 020, 030, 040 và 060. Giá tham khảo, lịch trống, quyền xem đơn phải do ứng dụng kiểm tra. Không trao quyền thực thi lệnh tùy ý cho model. So sánh giá bằng cùng đơn vị và khung thời gian khi có.
- Dùng từ khóa kết hợp nhóm ý nghĩa, ví dụ diễn đạt và xếp hạng đoạn hướng dẫn hiện có. Gemini chỉ diễn giải trên phần được duyệt. Đo bằng câu chưa dùng để xây kho. Hoãn cơ sở dữ liệu vector vì chưa có bằng chứng cần thêm dịch vụ. Không gửi lịch sử thô để giải tham chiếu.
