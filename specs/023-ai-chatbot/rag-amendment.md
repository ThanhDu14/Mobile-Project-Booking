# DuBai — LLM/RAG theo yêu cầu bổ sung

Ngày 2026-12-05. Người dùng chọn Gemini trên server, sau đó chốt model `gemini-3.5-flash-lite` và đồng ý triển khai/test trên Supabase. Bổ sung này thay quyết định cũ “model chỉ parse, không sinh lời đáp” trong plan. Đầu ra vẫn là JSON giới hạn theo constitution; không mở quyền ghi nghiệp vụ cho AI.

## Luồng đã triển khai

1. Android xử lý các câu FAQ mẫu và nút hướng dẫn ngay trên thiết bị. Câu hỏi tự nhiên dùng Edge Function `ai-search-parse`, action `ASSISTANT_PARSE`.
2. Server kiểm tra Firebase auth, tài khoản, UUID/revision, rate/lock và input. Chặn câu lạc đề rõ ràng trước lời gọi model. Không có kiến thức phù hợp thì hỏi lại, không gọi model.
3. `assistant-knowledge.ts/json` truy hồi tối đa 3 đoạn từ 10 chủ đề đã duyệt: đặt sân, QR/check-in, đăng nhập, bản đồ, thanh toán, hủy/hoàn tiền, nhắn tin, voucher, hồ sơ và trợ lý. Đây là lexical RAG có nguồn; không dùng embedding, vector DB hoặc hosted File Search.
4. Câu hỏi được chiếu lên từ vựng công khai, bỏ liên hệ/URL/chuỗi không thuộc kiến thức; follow-up chỉ mang topic đã duyệt. Không gửi transcript, đơn đặt sân, QR, thông tin tài khoản hoặc vị trí sang Gemini. Nhánh hướng dẫn không gửi danh mục cơ sở hay schema tìm sân.
5. Transaction giữ ngân sách → đếm token payload bất biến một lần → sinh JSON một lần → validate schema/citation/giới hạn nội dung → quyết toán actual usage. Không tự retry model, fallback provider hoặc sửa JSON bằng lượt AI thứ hai.
6. Android hiển thị `answerText`; nguồn từ `evidenceIds` chỉ dùng nội bộ để kiểm tra, không in “RAG/feature” trong chat theo yêu cầu người dùng. Nút do app tạo từ topic/repository, không lấy URL/destination/ID nghiệp vụ do model sinh.
7. Nhu cầu tìm sân/lịch đặt dùng cùng lượt model để hiểu intent; dữ liệu thực đọc tại thiết bị qua domain 020/060. Dữ liệu cá nhân không đi vào prompt.

## Contract và kiểm soát

- GUIDE có `answerText` tối đa 600 codepoint, prompt đề nghị dưới 350; `evidenceIds` từ 1–3 ID thuộc đúng tập đã truy hồi, `patch` rỗng và không kèm missingField. Không chấp nhận prose trên intent nghiệp vụ.
- Server không nhận URL/action từ model; từ chối nguồn giả, số liệu nghiệp vụ/đường dẫn không hợp lệ và JSON bị cắt. Kiểm tra nguồn không phải là bằng chứng toán học rằng mọi câu paraphrase đều đúng; tiếp tục mở rộng bộ câu hỏi đánh giá khi thêm tài liệu.
- Cache gắn hash toàn bộ corpus phía server, phiên bản canonicalizer/config, uid, ngày VN, conversation và context đã lọc. Không chỉ tin knowledgeVersion client. Cache hit vẫn kiểm tra nguồn và gắn lại metadata request hiện tại. Index chưa sẵn sàng chỉ là cache miss, không bỏ budget.
- Giới hạn: 20 lượt/20.000 token/người/ngày; 200 lượt/200.000 token/toàn dịch vụ/ngày; input 4.096, output 384 token; 5 generation/phút và 10 tin/phút. Các trần giữ nguyên, không bảo đảm dùng đủ 20 lượt nếu chạm trần token trước.
- `thinkingLevel=minimal` cho Gemini 3.5 Flash-Lite; kiểm tra modelVersion, prompt count và tổng usage gồm thinking. Mismatch làm tắt runtime gate.

## Triển khai

- Supabase: cập nhật duy nhất function `ai-search-parse`, giữ nhánh 022. Secrets `GEMINI_API_KEY` đã tồn tại; bổ sung AI_CHAT_ENABLED/MODEL/DIGEST_SECRET. Không đưa key vào APK, log hay repo.
- Operator action `ASSISTANT_ADMIN`: STATUS/CHECK_ENABLE/DISABLE/CHECK_FLOW, yêu cầu token riêng trong server secret `AI_CHAT_OPERATOR_TOKEN`; token người chơi/anon không được phép. CHECK_ENABLE chỉ thử câu hỏi hướng dẫn công khai cố định, có khóa 60 giây và fence để DISABLE thắng phản hồi cũ. Thu hồi token vận hành sau khi xác nhận xong.
- Runtime `assistantRuntime/config` có model đã duyệt, capability, caps và corpus identity. Không tự bật chỉ vì có API key. CHECK_FLOW chỉ chạy câu hỏi bản đồ công khai cố định qua ledger/provider thật, bằng định danh probe hệ thống riêng; không nhận câu hỏi/uid tùy ý, không đọc nghiệp vụ, throttle 60 giây và không đổi enablement. Lượt probe chịu budget hệ thống.
- Firebase: bổ sung đúng composite index COLLECTION `assistantRequests(semanticCacheKey ASC, cacheableSuccess ASC)`. Client không đọc/ghi ledger/runtime; không cần mở Rules cho AI.
- Audit Rules cho thấy bản đang deploy khác repo ở quản trị danh mục, trạng thái LOCKED và dailyStats (feature 120). Đây là chênh lệch ngoài thay đổi RAG; không gộp triển khai Rules chưa được rà nghiệp vụ vào lần bật chatbot.

## Đọc dữ liệu và phạm vi còn lại

`DomainAssistantReader` đọc kết quả tìm sân theo điều kiện, tối đa 3 thẻ; lịch đặt lấy tối đa 10 đơn/nhóm trạng thái và luôn nói rõ “phần đã tải”. Mở chi tiết đơn phải đọc server và kiểm tra current uid; cơ sở phải ACTIVE; đặt định kỳ kiểm tra hỗ trợ hiện tại. Không tự hold, thanh toán, gửi tin hoặc hủy đơn.

Chưa hoàn tất DoD của toàn bộ spec 023: tự chọn chính xác court/slot và xử lý selection/hold cũ; lọc TOTAL theo quote từng sân/khung giờ; báo cáo toàn lịch sử có phân trang; cleanup ledger 7 ngày/delete-account; bộ Espresso và đánh giá ≥5 người/p95 4G. Các task đó vẫn để mở. RAG dùng kho hướng dẫn nhỏ đã duyệt, chưa tự đồng bộ toàn bộ tài liệu repo.

## Nguồn kỹ thuật

- [Gemini 3.5 Flash-Lite](https://ai.google.dev/gemini-api/docs/models/gemini-3.5-flash-lite)
- [Structured output](https://ai.google.dev/gemini-api/docs/structured-output)
- [Thinking levels](https://ai.google.dev/gemini-api/docs/thinking)
- [Pricing](https://ai.google.dev/gemini-api/docs/pricing)

Kết quả lệnh, probe thực và test điện thoại được ghi riêng tại [validation.md](validation.md).

## Bổ sung theo câu hỏi thường gặp

Câu gợi ý chung đã nhận diện chắc chắn có thể dùng dữ liệu020 trực tiếp với0model calls. SEARCH không có bộ lọc là hợp lệ; không bắt venue/date/time trước khi gợi ý. `AssistantSearchOptions(limit, excludeVenueIds)` chỉ là điều kiện trình bày tại thiết bị, không gửi ID sang prompt/context. Reader trả cơ sở ACTIVE, cap150 candidates, dùng cùng xếp hạng020 và kiểm tra lại quyền/trạng thái khi mở. Xem [QA37 câu](../../docs/qa/dubai-common-questions.md).
