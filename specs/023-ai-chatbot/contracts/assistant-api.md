# Contract: assistant actions trong ai-search-parse

Đặc tả gốc 023 và cập nhật cho V2.3. [Biên bản 25/12](../../121-dubai-ai-v2/validation.md#t052-v50) ghi nhận triển khai ai-search-parse v50. Các action PARSE/USAGE/RECOMMEND/SOURCE/EXPLAIN của 022 giữ response, limit và execution policy cũ. Supabase gateway/Firebase Third-party Auth và `_shared/auth.ts::requireUser` vẫn dùng như hiện tại.

## Hành vi đã đối chiếu trên V2.3

- Lệnh cục bộ và FAQ cố định không cần sinh câu trả lời. Khi dùng dịch vụ, không gửi transcript, dữ liệu đơn hoặc khóa vào prompt. Mỗi yêu cầu hợp lệ có tối đa một lần đếm và một lần sinh. Kiểm tra trạng thái bằng `ASSISTANT_USAGE` với UUID ban đầu, không gọi lại provider. Các bộ đếm của 022 độc lập.
- `AssistantViewModel` dành tối đa 7.850 ms cho parse trong luồng gửi 9.000 ms. `SupabaseAssistantApi` giới hạn từng lệnh 9.000 ms. Server ghi `deadline` sau 13.000 ms để xử lý ngân sách. Hết giờ phía Android không xác nhận rằng server đã hủy.
- `AssistantLedger` giới hạn 10 tin tự do và 5 lượt sinh mỗi phút, 100 yêu cầu mới mỗi ngày. Trần mặc định mỗi tài khoản là 20 lượt và 20.000 token mỗi ngày, theo giờ Việt Nam. Ba lượt lạc đề liên tiếp trong 5 phút khóa 5 phút. Không cộng lỗi hoặc câu chưa rõ vào chuỗi lạc đề.
- `expire-holds` gọi `_shared/assistant-cleanup.ts`. Sau hạn cộng 60 giây, tác vụ kiểm tra lại trạng thái trước khi hoàn ngân sách chưa gửi và vô hiệu hóa worker cũ. Khi đã gửi (`DISPATCHED`), thiếu số liệu sử dụng cũng không được tự hoàn. Xóa bản ghi sau thời hạn lưu 7 ngày độc lập với quyết toán. Đây là cơ chế trong mã, không xác nhận đã bật TTL Firestore trên cloud.

## 1. ASSISTANT_PARSE

POST function `ai-search-parse`, Authorization Firebase JWT đã xác minh. Không nhận uid/appRole từ body làm authority. `mode=PLAYER` chỉ là UI context, không cấp quyền. Guest không được gọi.

```json
{
  "action": "ASSISTANT_PARSE",
  "requestId": "2e3655fb-6742-4ec9-b0ce-c5cfd83822c2",
  "conversationId": "48718499-32b5-43b6-bc45-91119df5161d",
  "contextRevision": 1,
  "text": "sân 1 của cơ sở A ngày 10/12/2026 lúc 6 giờ sáng đến 7 giờ sáng",
  "context": {
    "intent": "PREPARE_BOOKING",
    "pendingField": null,
    "venueQuery": "cơ sở A",
    "date": "2026-12-10"
  },
  "recentTaskMessages": [],
  "knowledgeVersion": "assistant-guide-1"
}
```

- Max body 16KiB, text 1–1.000 ký tự Unicode sau trim (đếm theo code point cả Kotlin/TS), recentTaskMessages phải là mảng rỗng trong bản đầu; field này dành tương thích trần spec, không chấp nhận transcript nguyên văn. Server canonicalize theo allowlist và reject trường lạ; không chuyển raw body sang model.
- Context chỉ chứa task fields allowlist, không PII, tên người, uid, booking/payment objects, QR hoặc token. VenueQuery là tên cơ sở công khai; không coi là đã xác định ID.
- Tham chiếu model input gồm ngày hiện tại từ server theo giờ Việt Nam, không tin client dayKey. Context ngày cũ yêu cầu kiểm tra lại.
- Trả result typed. Status `FIXED`, `PARSED`, `UNCLEAR`, `OFF_TOPIC`, `LOCKED`, `PENDING` hoặc lỗi. `templateId` allowlist, không tùy ý HTML/text/URL.

```json
{
  "requestId": "2e3655fb-6742-4ec9-b0ce-c5cfd83822c2",
  "conversationId": "48718499-32b5-43b6-bc45-91119df5161d",
  "contextRevision": 1,
  "status": "PARSED",
  "intent": "PREPARE_BOOKING",
  "patch": {
    "bookingMode": "SINGLE",
    "venueQuery": "cơ sở A",
    "courtLabel": "sân 1",
    "date": "2026-12-10",
    "startTime": "0600",
    "endTime": "0700"
  },
  "missingField": null,
  "templateId": "CHECK_BOOKING_WINDOW",
  "usage": { "turnsUsed": 1, "turnLimit": 20, "tokensUsed": 700, "tokenLimit": 20000, "lockedUntil": null },
  "serverNow": "2026-12-05T03:00:00Z",
  "configVersion": "assistant-runtime-1"
}
```

Token sample chỉ minh họa, không số đo. Parser không trả availability/price/booking state; app lấy từ domain repositories sau đó. Output task model gồm `intent`, bounded `patch`, `missingField`, `guideTopic`; nhánh GUIDE RAG bổ sung `answerText`/`evidenceIds` theo amendment bên dưới. Output server thêm templateId/usage. Intent enum: GUIDE, SEARCH, PREPARE_BOOKING, MY_BOOKINGS, BOOKING_STATUS, POLICY, UNCLEAR, OFF_TOPIC. Patch không nhận business ID/role/URL; validate ngày, giờ, tiền, enum và nguồn danh mục trước dùng.

## 2. Execution contract

Mọi tin tự do tới server kể cả client đã có cache. Gate chạy trước provider: auth/input/request digest, rate/lock, deterministic scope/FAQ/cache. Bỏ qua cache không được né chặn. Cache chỉ phần hiểu ý định, không đáp dữ liệu cá nhân. Câu mixed rõ thì chỉ phần app; chưa tách chắc thì trả UNCLEAR cố định, không giải quyết phần ngoài app.

Khi cần AI: một count-only preflight cùng model/payload → một generation, không retry/fallback/repair. `countTokens` không phải generation, không trừ lượt AI; chịu quota HTTP/time/rate của dịch vụ. Không dùng chars/4 để chứng nhận cap. Exact count phải bao phủ system/context/schema; model/adapter không hỗ trợ thì feature AI tắt. Payload sau count bất biến; input>4.096 hoặc count fail thì không generate. Output≤384 bao gồm thinking theo capability model, candidateCount=1, không tools.

Reserved/settled và duplicate theo [data-model.md](../data-model.md). Cùng requestId đã DISPATCHED chỉ poll trạng thái qua action usage/request; không generate lại. Poll không tính tin tự do hoặc AI, nhưng giới hạn 1 lần/giây và tối đa 3 lần UI, sau đó báo thử lại trạng thái; polling không phải gửi lại text. Client auth refresh trước request, không auto resend sau timeout; nếu cần auth retry chỉ cùng requestId để ledger chống double dispatch.

## 3. ASSISTANT_USAGE

Authenticated body `{action:"ASSISTANT_USAGE", requestId?:UUID}`. Trả counts user, resetAt 00:00 VN, lockedUntil, limitedBy?, serviceAvailable và trạng thái/result terminal của requestId thuộc uid nếu có. Không nhận uid khác; không công khai global usage/token/key. Không vượt quota theo cờ client hoặc AI_UNLIMITED_UIDS của 022. Poll handler không đụng provider.

## 4. Errors

Theo envelope `_shared/auth.ts`: `{error:{code,message,...}}`, nhưng error mapper riêng assistant không trả raw exception/provider body/token/prompt. Codes: INVALID_INPUT (400), UNAUTHENTICATED (401), ACCOUNT_UNAVAILABLE (403), REQUEST_CONFLICT (409), OFF_TOPIC_LOCKED/RATE_LIMITED/DAILY_TURN_LIMIT/TOKEN_BUDGET_LIMIT/REQUEST_LEDGER_LIMIT (429), MODEL_UNAVAILABLE/SERVICE_BUDGET_LIMIT (503), MODEL_TIMEOUT (504), INVALID_MODEL_RESULT (502).

Model lỗi/safety/truncated JSON → template cố định, không repair. Trước dispatch không trừ lượt; sau dispatch lượt giữ nguyên kể cả lỗi, UI báo trước khi người dùng chủ ý gửi lại bằng requestId mới. Chỉ status/data hợp lệ mới trả nội dung hiểu câu, không biến lỗi thành không có đơn/sân.

## 5. Configuration

Server: `AI_CHAT_ENABLED=false`, `AI_CHAT_MODEL` required, `AI_CHAT_INPUT_MAX=4096`, `AI_CHAT_OUTPUT_MAX=384`, `AI_CHAT_USER_DAILY_TURNS=20`, `AI_CHAT_USER_DAILY_TOKENS=20000`, `AI_CHAT_GLOBAL_DAILY_TOKENS=200000`, `AI_CHAT_GLOBAL_DAILY_TURNS=200`, `AI_CHAT_DIGEST_SECRET` required; key Gemini hiện có qua secrets. Các cap chỉ giảm bằng config trong bản đầu, tăng vượt spec cần cập nhật tài liệu. Không dùng unlimited uid bypass.

Config change làm đổi version/cache digest; giữ day budget trước đó, không reset usage. Nếu model auto-route/version change không còn capability đã chứng minh, circuit off cho023; 022 không bị đổi policy ngầm.

## 6. Canonicalization trước provider

Server đọc câu hiện tại để xác định task rồi chỉ chuyển các trường/từ vựng đã kiểm tra: ngày/giờ/giá đúng grammar, quận/tiện ích/nhãn thao tác allowlist, tên cơ sở khớp danh mục public. Không chuyển nguyên câu hoặc các đoạn không nhận diện được. Nếu venueQuery từ client chưa khớp tên cơ sở công khai có quyền, yêu cầu chọn từ kết quả hoặc nhập lại; không coi dữ liệu client là bằng chứng public. Có thể cache danh mục tên public nhỏ trong isolate với TTL ngắn, nhưng quyền/trạng thái vẫn được domain kiểm tra lại khi dùng. Không tải lịch/đơn cho việc này.

Regex email/phone và mask displayName đã biết chỉ là lớp bổ sung, không chứng minh loại mọi tên người. Text/context không canonicalize an toàn thì trả UNCLEAR/chips, không gửi ra provider. Test sentinel tên riêng/OTP/email/QR/đơn trong input và transcript phải chứng minh chúng không xuất hiện trong count payload hoặc generation payload. Đổi lại một số từ chưa biết sẽ yêu cầu chọn thủ công; không tự nới phạm vi để tăng tỷ lệ hiểu câu.

## 7. Effective configuration và binding model

Nguồn ưu tiên không phải env thắng hoặc Firestore thắng: AI chỉ bật khi envEnabled AND serverEnabled AND verifiedCapability. Doc assistantRuntime/config thiếu/lỗi/sai kiểu mặc định tắt; approvedModelId phải trùng AI_CHAT_MODEL. Cap hiệu lực là min(env, server, trần spec/plan); thay đổi không reset usage. effectiveConfigVersion digest của cấu hình/model/capability được lưu trong ledger và response configVersion, không tin configVersion từ client.

Reserve và DISPATCHED transaction kiểm tra version/caps/enabled server hiện tại; version đổi trong lúc count làm hủy request trước dispatch và hoàn reserve chưa sinh qua CAS, không đếm/gọi lại trong cùng UUID. Model/payload/parameters sau count bất biến. Generation đã DISPATCHED trước kill switch được settle thận trọng, không tuyên bố đã dừng provider từ xa. Test envfalse/doctrue, envtrue/docfalse, docmissing, capkhácnhau, modelmismatch và tắtđổiversion giữa count/dispatch.

## 8. Context correlation và booking mode

Request/response mang conversationId, contextRevision (số nguyên không âm) để app liên kết với UUID/epoch hiện tại; không dùng revision làm authority. Request ledger digest bao gồm conversationId/contextRevision, response phải echo đúng metadata này cho cả FIXED/PARSED/UNCLEAR/PENDING. Duplicate cùng UUID khác correlation là REQUEST_CONFLICT.

IntentPatch bổ sung bookingMode SINGLE/RECURRING/UNKNOWN; RECURRING trả nhu cầu mở form041 và venueQuery đã canonicalize, không tạo lịch/slotId/action từ model. App tự resolve/check support và tạo action. PriceUnit TOTAL chỉ là ý định giới hạn tổng; model không tính giá, chia đơn vị hoặc suy luận cọc/voucher. Raw câu có ngày/giờ định kỳ không được diễn giải thành đã giữ hoặc đã prefill lịch.

## 9. Cache hit không phải retransmit

payloadDigest/requestId dùng cho identity chống gửi trùng, có conversationId/contextRevision của payload; semanticCacheKey là khóa riêng cho việc tái dùng ý định. Semantic key không chứa requestId/contextRevision/epoch hoặc bộ đếm trạng thái, nhưng bắt buộc có verified uid/conversation/day/auth scope/knowledge/canonicalizer/effective config và các trường ngữ cảnh làm thay đổi nghĩa.

Cùng nội dung/ngữ cảnh với UUID mới và revision tăng phải có thể hit cache thành công: không count, không generate, nhưng vẫn kiểm tra auth/rate/lock và tạo ledger cho UUID mới. Response echo UUID/conversationId/revision hiện tại, usage/serverNow hiện tại; không trả nguyên envelope từ cache. Lỗi, UNCLEAR/OFF_TOPIC và dữ liệu nghiệp vụ không được tái dùng. Same UUID + revision khác vẫn409; same UUID/payload retransmit không tạo request mới hoặc dispatch lại. Đổi điều kiện/uid/conversation/ngày/kiến thức/config/quyền thì không dùng lại intent cache cũ.

Kiểm thử adapter/UI phải chứng minh response cache của UUID mới không bị revision guard loại nhầm; đồng thời cache hit vẫn làm mới dữ liệu app, không biến quote/slot/đơn cũ thành hiện tại. Hợp đồng trường của ledger và khóa cụ thể ở data-model §11.

## Bổ sung RAG 2026-12-05

Theo [amendment](../rag-amendment.md), response hợp lệ có thể có status `GROUNDED`, intent `GUIDE`, patch `{}`, `guideTopic`, `answerText` (1–600 codepoint) và `evidenceIds` (1–3 ID như `guide:QR`). Server chỉ chấp nhận ID trong retrieval hiện tại. Android giải nguồn/nút từ catalog app; model không gửi action/URL. Cache chỉ lưu đáp hướng dẫn công khai cùng intent, không lưu dữ liệu đơn. Corpus hash phía server tham gia cache key.

`AssistantContext.guideTopic` tùy chọn giúp câu follow-up ngắn giữ topic; không gửi raw transcript. GUIDE RAG không gửi context nghiệp vụ/danh mục sang model. FAQ chính xác, lạc đề rõ hoặc không có nguồn vẫn không gọi model.

Operator action `ASSISTANT_ADMIN` có STATUS/CHECK_ENABLE/DISABLE/CHECK_FLOW và token server riêng; không thuộc API mà người chơi được phép gọi. Không dùng Firebase JWT hoặc anon key để bật model. Không có endpoint LLM mới và nhánh 022 không đổi.
