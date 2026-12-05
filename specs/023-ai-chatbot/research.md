# Research: 023 AI Chatbot

Ngày: 2026-12-05. Nghiên cứu code và tài liệu chính thức; chưa kiểm tra key thật hoặc gọi model.

## R1 — Constitution và endpoint

**Decision**: Thêm actions `ASSISTANT_PARSE`/`ASSISTANT_USAGE` trong `ai-search-parse`. Model chỉ trả enum/patch JSON; Kotlin dựng lời đáp/thẻ/action từ dữ liệu có quyền và mẫu được duyệt. Không endpoint LLM mới hoặc backend nghiệp vụ thứ hai.

**Rationale**: Constitution v1.2.0 cho phép endpoint này, yêu cầu schema và cấm AI ghi nghiệp vụ. Chat nhiều lượt được thể hiện qua structured state, không cần model tự viết văn bản.

**Alternatives**: Endpoint ai-chatbot/free-form bị loại vì cần amendment PR riêng và biểu quyết 3/4. Kiến trúc chọn ở đây giải quyết chênh lệch đã ghi trong clarify mà không sửa constitution.

## R2 — Đếm token và giới hạn lời gọi

**Decision**: Tối đa một `countTokens` trước tối đa một `generateContent` mỗi câu cần AI; nhánh cố định có 0 cả hai. Không retry, đổi key/model hoặc gọi sửa JSON. Chuẩn hóa spec thành “một lần sinh”, ghi riêng count-only preflight để không hứa sai.

**Rationale**: chars/4 chỉ là ước lượng, không chứng minh hard cap. Đếm đúng payload/model gồm chỉ dẫn/schema/context, đóng băng payload sau count. Count lỗi/quá trần/không bao phủ đầy đủ thì không generation. Count-only không sinh phản hồi hoặc tăng lượt AI; vẫn chịu rate/deadline và quota dịch vụ. [Google token counting](https://aistudio.google.com/docs/tokens).

**Alternatives**: Tokenizer không tương thích, trim/count lặp, tăng cap sau JSON bị cắt hoặc fallback provider đều bị loại.

## R3 — Provider/schema

**Decision**: Gemini REST hiện có, adapter riêng trả parsed/usage/finishReason/modelVersion. `AI_CHAT_MODEL` bắt buộc cấu hình rõ; không kế thừa ngầm model 022/alias. `AI_CHAT_ENABLED=false` mặc định. Chỉ bật sau xác minh free tier/no-card và output gồm thinking ≤384; tắt thinking nếu model hỗ trợ, nếu không phải chứng minh combined bound. Một candidate, no tools/search/code/function execution.

**Rationale**: llm.ts hiện bỏ usage, default output 640/2.048; handler 022 có vòng fallback và AI_UNLIMITED_UIDS, không phù hợp 023. Structured output vẫn cần validation nội dung. [JSON schema](https://aistudio.google.com/docs/structured-output), [thinking](https://aistudio.google.com/docs/thinking), [generate usage](https://aistudio.google.com/api-reference/generate-content).

**Alternatives**: Dùng nguyên chain/bypass 022, free-form answer hoặc model name cũ suy đoán còn chạy bị loại. Không thay execution mặc định của 022.

## R4 — Budget và idempotency

**Decision**: requireUser + Firestore runTransaction. Dành 4.480 token user/global trước preflight; sau count thu hẹp input thực +384. Trước generation ghi DISPATCHED và chốt một lượt. Provider calls ở ngoài transaction callback có thể retry. Duplicate requestId cùng digest không call lại; khác digest lỗi conflict. Crash sau DISPATCHED không tự generation lại; thiếu usage giữ reservation.

**Rationale**: Tránh double call/vượt cap khi nhiều thiết bị và hoàn ngân sách sai sau timeout. Count fail trước generation trả token reservation, không trừ lượt, rate vẫn tính. Reservation generation không rõ kết quả không tự hết hạn để hoàn trong cùng ngày.

**Alternatives**: Counter UI, reserve sau model, provider call trong transaction và unlimited bypass đều bị loại. 200k token/200 generation toàn dịch vụ/ngày là default đề xuất demo, không phải quota của Google.

## R5 — Dữ liệu và navigation

**Decision**: Tái dùng CourtSearchRepository (020), BookingRepository (040), BookingManagementRepository (060) qua domain/Hilt; thêm read contract khoảng ngày nếu thiếu. Dùng rules/price/status hiện có; tổng hợp có scan cap và complete/partial. Booking grid nhận thêm courtId và apply selection once.

**Rationale**: Search Kotlin đã tính giá/window/busy slots; viết lại server engine dễ khác kết quả. nav_player.xml nhận venue/date/start/end nhưng VM mới chọn ngày/cuộn giờ, chưa chọn sân con/toàn khoảng.

**Alternatives**: Model tạo slotId/URL rồi navigate, tự đổi sân/giờ hoặc giữ chỗ khi hỏi bị loại.

## R6 — Local history/host

**Decision**: JSON versioned mã hóa AES-GCM/AndroidKeyStore, AtomicFile tại noBackupFilesDir, khóa theo uid, 50 tin/account. Không Room/agent SDK. Epoch/context tách transcript; không persist in-flight task. Host icon có vùng layout riêng, core navigator interface.

**Rationale**: Đáp ứng quyết định lưu cục bộ/xóa/tách tài khoản, không server transcript; 50 tin không cần DB. Kiểm tra backup/cloud/device-transfer khi implement. Key hỏng/decrypt fail báo không khôi phục được và cho xóa, không crash/đọc chéo.

**Alternatives**: Plaintext SharedPreferences, server history, Room chỉ cho 50 tin hoặc icon overlay không chừa vùng tương tác bị loại. Nguồn: [Android Auto Backup](https://developer.android.com/identity/data/autobackup) loại noBackupFilesDir khỏi backup; [Android Keystore](https://developer.android.com/privacy-and-security/keystore) giữ khóa không xuất ra ngoài để thực hiện mã hóa.

## Kết luận

Các điểm Deferred có quyết định kỹ thuật cụ thể, không thêm dependency/sửa constitution. Model thực tế là release gate với trạng thái tắt an toàn, không giả định đã test thành công. Tài liệu nguồn được kiểm tra ngày ghi trên đầu; xác minh lại capability trước khi bật AI.

## R7 — Rà soát thiết kế và riêng tư

**Decision**: Không gửi raw recentTaskMessages; dùng typed state + canonical task fields allowlist. Unknown names/text không thể chứng minh an toàn thì hỏi lại bằng chips. Tên venue chỉ gửi khi đối chiếu danh mục public. Cả count và generation đều dùng cùng canonical payload.

**Rationale**: Regex email/phone không bảo đảm loại được mọi tên người hoặc bí mật. Chấp nhận ít linh hoạt hơn thay vì vi phạm FR-016. Bổ sung fencing reservation, off-topic settlement idempotent và quyết định xung đột selection trước apply.

**Alternatives**: Tin client đã redaction, gửi transcript rồi nhờ model tự bỏ PII, hoặc cho worker hết lease tiếp tục generation đều bị loại.

## R8 — Quyết định bổ sung sau analyze

**Decision**: Giữ yêu cầu041 bằng route mở form venue-only thay vì hoãn; thêm currentRequestId/contextRevision để chống response đảo thứ tự; env+server+capability cùng phải bật và áp min caps; TOTAL so quote đúng court/window, không chia/làm tròn threshold theo giờ.

**Rationale**: nav_player hiện có bookingRecurringConfigFragment chỉ nhận venueId, nên route này không cần hứa prefill ngoài contract. Epoch riêng không đổi khi người chơi chỉ sửa quận/giờ. Hai nguồn config cần kill switch rõ ràng. CourtSearchCriteria.withRoundedPrices làm tròn max lên nghìn, không phù hợp để đảm bảo ngân sách TOTAL sau chia thời lượng.

**Alternatives**: Hoãn041 trái FR009 hiện có; chỉ hủy coroutine, cho một nguồn config tự bật, hoặc lấy quote150.000đ hợp lệ dưới tổng149.000đ đều bị loại. Đây là chỉnh tài liệu thiết kế theo yêu cầu người dùng, chưa đổi source thực thi.

## R9 — Cache identity và history operation ordering

**Decision**: Tách request identity khỏi semantic intent cache; tạo envelope mới khi cache hit UUID mới. Dùng operation gate Singleton riêng theo uid để tuần tự hóa storage/key/clear và các chuyển phiên bản được chấp nhận.

**Rationale**: Revision tăng để chặn response cũ không được làm mọi câu hỏi lặp miss cache. Một response envelope cũ cũng không thể dùng cho request mới. Với history, kiểm tra tuple trước IO chưa đủ định nghĩa thứ tự clear/write; gate xác định rõ điểm commit và kết quả khi writer đang chạy.

**Alternatives**: Dùng request digest chứa revision làm cache key, trả response nguyên bản, hoặc coi AtomicFile/cancel coroutine tự giải quyết toàn bộ thứ tự clear/write đều bị loại. Không cần thư viện mới; dùng coroutines Mutex/serial queue hiện có. Đây là thiết kế và test cases, không kết quả chạy ứng dụng.
