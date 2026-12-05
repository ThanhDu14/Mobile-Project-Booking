# DuBai — bổ sung LLM/RAG theo yêu cầu mới

Ngày2026-12-05. Người dùng chọn dùng tiếp Gemini trên server. Đây là thay đổi so với plan ban đầu chỉ dùng model phân tích intent/patch và render FAQ cố định. Trạng thái: retrieval nền đã có test; pipeline trả lời RAG/model thật chưa triển khai hoặc bật. Không coi UI DuBai hiện tại là LLM chatbot hoàn chỉnh.

## Quyết định

- Dùng Edge Function ai-search-parse, GEMINI_API_KEY trong server secrets; không đưa khóa vào APK. Đã xác nhận secret có tồn tại bằng CLI, không đọc/in giá trị. Server chưa có các secret AI_CHAT_* và digest dành cho023 trong danh sách đã kiểm tra.
- Retrieval lấy kiến thức app đã duyệt, trả tối đa3chunk với ID/topic/source/version. Bản đầu là lexical retrieval trên tài liệu nhỏ, không thêm vectorDB/embedding service trả phí. Kho server khởi tạo từ guides.vi.json; không chứa user/booking/QR/contact data.
- Bộ lọc lạc đề trước retrieval/generation: bài tập, code, thơ, thời tiết, đầu tư, jailbreak. Mixed request chỉ xử lý phần tác vụ app an toàn. Tên SmashNow/DuBai không tự làm câu hợp lệ. Ngoài phạm vi rõ ràng0generation; không có nguồn thì hỏi lại hoặc trả chưa đủ thông tin.
- Bước LLM kế tiếp phải cho Gemini nhận câu hỏi tác vụ đã loại dữ liệu riêng tư và chunks truy hồi. Đầu ra JSON theo schema: intent/patch có sẵn cùng answerText≤600ký tự, evidenceIds trong danh sách nguồn đã truy hồi. App hiển thị câu trả lời và nguồn; không nhận URL/action/destination tùy ý từ model. Đây là phần mở rộng contract, chưa bật bằng cách đổi flag đơn thuần.
- Số liệu động (giá/slot/đơn/trạng thái/tiền) lấy qua domain/backend theo quyền currentuid; không dùng tài liệu tĩnh để đoán. Booking/payment/cancel vẫn phải xác nhận ở luồng gốc. Không gửi đơn, danh tính, OTP, QR hoặc transcript sang model.
- Giữ budget/count/preflight/fencing/cache và20lượt/ngày; không retry/fallback/repair sinh thêm lượt. Cache phải gắn phiên bản tri thức thực ởserver, không chỉ tin knowledgeVersionclient.

## Việc đã làm

`assistant-knowledge.ts/json` truy hồi nguồn app, tạo safeQuestion bằng từ vựng public và loại unknown strings, tối đa3chunks. Test nguồnQR/PAYMENT, chặn code/bài tập, bỏ sentinel/email khỏi safeQuestion đã qua. Module chưa nối vào handler/provider; không tuyên bố đã có câu trả lời từ Gemini.

## Còn phải làm trước khi bật

1. Cập nhật schema Parsed/Reply/API/Android để mang answerText/evidenceIds; validate citation thuộc đúng retrieval, error không giả làm answer.
2. Mở rộng canonicalization/scope để câu hỏi hỗ trợ tự nhiên vào RAG; tránh nhánh GUIDE cố định cũ nuốt mọi câu hỏi trước model. Giữ PII/scope safeguards.
3. Nối retrieval → count/reserve → Gemini JSON → validate → settlement → Android renderer, giữ UUID/revision guards; không tạo lời gọi thứ hai để viết prose.
4. Bind hash/version corpus vào semantic cache; test prompt injection, off-topic/mixed, thiếu nguồn/citation sai, numeric claims và regressions022.
5. Cấu hình AI_CHAT_MODEL/ENABLED/digest + runtime capability bằng model/key thực đã kiểm chứng theo quickstart. Chỉ bật sau test dữ liệu giả; ghi rõ model/version/usage/count/output bound và không tự tăng hạn mức.

Tài liệu tham khảo chính: [Gemini structured output](https://ai.google.dev/gemini-api/docs/structured-output), [Google RAG codelab](https://codelabs.developers.google.com/codelabs/production-ready-ai-with-gc/7-advanced-agent-capabilities/building-agents-with-retrieval-augmented-generation). Không dùng hosted FileSearch có chi phí trong bước này.
