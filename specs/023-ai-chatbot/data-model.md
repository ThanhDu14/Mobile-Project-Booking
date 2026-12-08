# Data Model: 023 AI Chatbot

Thiết kế dự kiến, chưa tạo collection hoặc migration. Tất cả ngày quota theo Asia/Ho_Chi_Minh, timestamp lưu UTC; tiền Long VND. Dữ liệu nghiệp vụ giữ nguồn Firestore hiện tại.

## 1. AssistantSession — chỉ trong bộ nhớ

- `uid: String?`, `mode: PLAYER`, `conversationId: UUID`, `epoch: Long`.
- `context`: intent hiện hành, trường đang hỏi, bộ lọc typed, selected venue/court/booking refs đã kiểm tra ở domain.
- `currentRequestId: UUID?`, `contextRevision: Long` tăng đơn điệu trong epoch; `phase: IDLE|SUBMITTING|READING|READY|FAILED` và phiên bản phản hồi đang áp dụng. Mỗi send mới, đổi chip/điều kiện, chọn đối tượng khác hoặc sửa tác vụ làm tăng contextRevision; chỉ retry truyền tải cùng yêu cầu bất biến giữ requestId/revision.
- Không gửi transcript sang model. Chỉ typed task state và câu hiện tại đã canonicalize theo allowlist; giới hạn tối đa6 đơn vị ngữ cảnh trong spec là trần, bản đầu dùng0 tin nguyên văn. Nội dung chưa chắc an toàn bị bỏ và hỏi lại qua chips, không trông chờ regex nhận ra mọi tên người.
- Logout, mode change, new chat, clear history: tăng epoch, bỏ ngữ cảnh và hủy coroutine; response dù tới muộn cũng không được render/persist. Cancellation app không khẳng định provider đã dừng: server vẫn settle budget.

## 2. AssistantHistory — chỉ trên thiết bị

File `noBackupFilesDir/assistant/{sha256(uid)}/history.enc`, AES-GCM nonce mới mỗi lần ghi, khóa AndroidKeyStore riêng uid hash, AtomicFile/IO dispatcher. Hash uid không phải quyền truy cập: current authenticated uid phải khớp trước load/save. Không lưu credential/QR/OTP, nội dung người dùng được redaction trước persist.

- Envelope: `schemaVersion`, `ownerUidHash`, ciphertext + nonce. Payload: tối đa 50 message toàn bộ các conversation trên tài khoản, không 50 cho mỗi conversation.
- Message: UUID, conversationId, role USER/ASSISTANT, sanitizedText, createdAt, templateId/version, sourceVersion/checkedAt, bounded cards/actions, delivery state đã chốt.
- Thẻ có refs tối thiểu và số liệu tham khảo, không token thanh toán/QR/contact/profile. Không persist trạng thái RUNNING hoặc task có thể tự phát lại.
- “Mới” tạo conversationId, không xóa history. “Xóa lịch sử” xác nhận rồi tăng epoch, xóa file/key/context tài khoản hiện tại. Tài khoản khác không bị xóa; quota/hold/đơn không thay đổi.
- Logout giữ file mã hóa nhưng không truy cập; xóa tài khoản thành công xóa file/key. Gỡ app xóa sandbox. Loại khỏi backup/cloud/device-transfer; test khôi phục không xuất hiện lại dữ liệu đã xóa.
- Corrupt/key invalid: không rơi về plaintext; thông báo và cho xóa. Migration version không hỗ trợ: bỏ khả năng khôi phục, không crash/ghi đè tài khoản khác.

## 3. IntentPatch và MessagePresentation

`IntentPatch`: enum intent, guideTopic?, venueQuery?, courtLabel?, districtId?, date ISO?, start/end HHmm?, priceMin/Max VND?, priceUnit HOUR/TOTAL/UNKNOWN?, bookingMode SINGLE/RECURRING/UNKNOWN, amenityIds[], sort?, period?, missingField?. Không nhận uid/role/URL/slotId/bookingStatus từ model. Tham chiếu “đơn này” là intent, ID do app xác định từ lựa chọn hợp lệ.

`MessagePresentation`: templateId, validated arguments, text ≤600 ký tự, ≤5 card, ≤3 typed actions, checkedAt?, sourceVersion?, completeness COMPLETE/PARTIAL/NOT_APPLICABLE. Chỉ renderer ghép câu/tiền; model không cung cấp text/action label tùy ý.

`ReportPage`: bounded range `[from,to)`, rows, cursor?, scannedCount, complete, partialReason?, totals?. Không total toàn khoảng nếu partial. Default 30 ngày gần nhất đến now; tuần Monday00:00 → next Monday00:00 giờ Việt Nam. Group recurring sessions theo bookingId duy nhất; số sân theo venueId duy nhất. Không cộng group total với session total; thiếu phân bổ chỉ báo số không xác định.

## 4. Server documents — deny client read/write

| Path | Nội dung | Vòng đời |
|---|---|---|
| `users/{uid}/assistantUsage/{yyyyMMdd}` | usedTurns, reservedTurns, settledTokens, reservedTokens, updatedAt | 7 ngày đề xuất, dọn bằng routine hiện có mở rộng |
| `users/{uid}/assistantControl/current` | minuteWindowStart, messagesInWindow, generationsInWindow/reserved, streak, streakStartedAt, lockedUntil | Theo uid, không reset khi xóa lịch sử; user deletion dọn |
| `users/{uid}/assistantRequests/{requestId}` | payloadDigest, contextDigest, semanticCacheKey?, cacheableSuccess, dateKey, configVersion, state, reservation, dispatchAt, leaseVersion, reservationDeadline, outcomeCode, scopeOutcomeApplied, sanitized intent?, usage totals | Tối đa 7 ngày; không lưu raw text/history/đơn |
| `assistantBudgets/{yyyyMMdd}` | global used/reserved tokens/turns, updatedAt | Cùng dateKey, global cap không dựa client |
| `assistantRuntime/config` | enabled, approvedModelId/configVersion, caps, capability status | Chỉ vận hành server, không editable từ app |

Client lấy usage qua authenticated action, không mở Rules read cho các document này. Service account bypass Rules nên handler tự kiểm tra uid/auth. Cache ý định chỉ trong ledger cùng uid/conversation/ngày/ngữ cảnh có ý nghĩa/knowledgeVersion/effectiveConfigVersion theo semanticCacheKey được định nghĩa ở mục11; payloadDigest dành riêng cho chống gửi trùng; không cache raw prompt hoặc nội dung nghiệp vụ. Không trả cache cá nhân cho uid khác. Tối đa 100 ledger mới/user/day là trần bảo vệ lưu trữ đề xuất; vượt trần chỉ hướng dẫn/nút thủ công, không âm thầm gọi AI.

`requestId` UUID do client tạo; digest gồm action, sanitized current text, context, versions. Cùng id khác digest → REQUEST_CONFLICT; cùng id cùng digest → response/state cũ, không tính rate hoặc dispatch lại. Chỉ request đã auth và có ID hợp lệ mới tạo ledger. Header mode không cấp quyền; owner/admin vẫn chỉ own player data ở domain read.

## 5. State machine ngân sách

`RECEIVED → FIXED_DONE` cho FAQ/off-topic/unclear xác định; hoặc `RECEIVED → RESERVED → COUNTING → COUNTED → DISPATCHED → SETTLED`.

- Transaction đầu kiểm tra account/day/rate/lock, đặt request và giữ user/global token 4.480, reservedTurn=1, reserved generation-rate slot=1. Provider call không nằm trong transaction callback.
- Đánh dấu COUNTING trước count-only HTTP; duplicate pending chỉ nhận PENDING. Count payload cố định; lỗi/quá cap → REJECTED_PRE_DISPATCH, hoàn token/turn reservation, message rate vẫn tính. Crash COUNTING không count lại; không có generation, có thể reclaim reservation sau deadline bằng kiểm tra state nguyên tử.
- COUNTED thu hẹp reserve thành exactInput+384. DISPATCHED transaction chuyển reservedTurn sang usedTurn trước generation một lần. Crash giữa DISPATCHED và gọi thật vẫn tính một lượt thận trọng, không retry vì không chứng minh chưa gửi.
- SETTLED chỉ khi trusted usage nhất quán: released unused token, settled actual; không cộng cached token lần hai. Thiếu usage, timeout sau dispatch hoặc response không xác định → UNKNOWN_CHARGED, giữ worst case như đã dùng; không hoàn dựa client cancel.
- Nếu token thực vượt cap/mâu thuẫn count, giữ mức reservation, ngắt model/circuit và báo vận hành, không claim tiếp tục bảo đảm cap. Trường hợp này fail release validation, không phải chấp nhận vượt cap trong nghiệm thu.
- Mốc nửa đêm: dayKey lấy tại reserve, gọi/settle cùng ledger ngày đó; request mới dùng ngày mới. Không chuyển nợ reservation sang ngày mới hoặc reset lock theo ngày. Request terminal cũ không được dispatch lại sau ngày mới.
- Ngoài phạm vi xác định: tăng streak dưới transaction, câu thứ ba trong 5 phút đặt lockedUntil=now+5min. FIXED refusal, no count/generate. Không tính network error/invalid/ambiguous là off-topic. Nút hợp lệ không gỡ khóa đã đặt.

## 6. Existing records không đổi ownership

Venues/courts/pricing/slots, bookings/recurringGroups và refund quotes dùng contracts hiện có. 023 không ghi vào các collection nghiệp vụ. Lưới 040 vẫn là nơi authoritative chọn/hold; idempotency requestId đặt sân khác UUID message chatbot.

## 7. Fencing và kết quả phạm vi sau generation

Mỗi reservation có leaseVersion/fence tăng khi reclaim. COUNTED và DISPATCHED phải CAS đúng state/fence/deadline và reservation user/global còn được giữ trong cùng transaction; late worker đã bị reclaim không được gọi generation. Janitor không reclaim DISPATCHED/UNKNOWN_CHARGED dựa TTL. Count-only quá hạn có thể hoàn khi đã nguyên tử chuyển REJECTED_PRE_DISPATCH, mọi continuation cũ bị fence chặn.

OFF_TOPIC do model trả hợp lệ cũng phải settle token/lượt và cập nhật streak/lockedUntil đúng một lần theo scopeOutcomeApplied/requestId trong transaction. Nhánh fixed và nhánh model dùng cùng quy tắc đếm; duplicate response không tăng streak hai lần. UNCLEAR, safety/error/truncated JSON không tăng. Token settlement và scope update phải idempotent, không để retry callback phát sinh generation.

## 8. Thứ tự phản hồi trong cùng hội thoại

Mỗi stage parser → domain read/Flow → render/history → navigation effect giữ snapshot `(uid, epoch, conversationId, contextRevision, currentRequestId)`. Chỉ áp dụng kết quả nếu toàn tuple vẫn khớp coordinator hiện tại; kiểm tra ngay trước mọi write UI/context/history, gồm kết quả lỗi. Sửa nhu cầu tăng revision, hủy collector/job cũ; coroutine cancellation chỉ hỗ trợ, tuple check mới là rào bảo vệ cuối. Retry có chủ ý là UUID/revision mới; polling/auth refresh cùng payload giữ tuple. Revision client không cấp quyền, không đổi ledger/token settlement server.

## 9. Booking mode và ngân sách tổng

IntentPatch thêm `bookingMode: SINGLE|RECURRING|UNKNOWN`; không thêm chuỗi lịch vào model. RECURRING chỉ xác định venue và mở form041 sau kiểm tra isRecurringAccepted trả thành công true. Không dùng getOrDefault(true) của luồng cũ làm chứng cứ. Những ngày/giờ người dùng đã nói chỉ giữ làm thông tin tham khảo; 023 không hứa đã áp vào form041.

TOTAL là tổng tiền sân trước voucher cho một court/toàn window; không dùng group total, tiền cọc hoặc suy đoán giảm giá. Reader020 lấy candidate không áp priceMin/Max của TOTAL vào filter giá/giờ; reader040 dùng cùng SlotPricing hiện hành và lịch trống để tính từng court phù hợp. So LongVND với priceMin/Max tổng mà không làm tròn ngân sách. Không đủ giá/window/lịch thì chưa có kết luận phù hợp. Capped candidates vẫn là partial, không báo không có sân một cách đầy đủ. Thẻ dùng court/quote thật đáp ứng tổng, không lấy giá court rẻ nhất để hứa cho court khác.

## 10. Cấu hình hiệu lực

`assistantRuntime/config` giữ enabled (mặc định false), approvedModelId, configVersion và các caps đã duyệt; capability record gắn đúng modelId/modelVersion/provider parameters. Environment giữ kill switch AI_CHAT_ENABLED (mặc định false), model cố định và caps cứng. Effective enabled = envEnabled AND serverEnabled AND verifiedCapability. Thiếu/không đọc được doc, sai kiểu, cap≤0 hoặc model env khác approvedModelId thì AI tắt, không fallback sang env-only.

Cap hiệu lực = min(env cap, server cap, trần spec/plan) cho từng đơn vị; không dùng giá trị client. effectiveConfigVersion là digest của toàn cấu hình hiệu lực/model/capability, nằm trong ledger/cache. Đọc doc/config và so version trong transaction reserve và ngay trước DISPATCHED; sau count nếu version đổi thì hủy pre-dispatch, hoàn reservation chưa sinh theo CAS, không count/generate lại. Tắt AI không thu hồi một generation đã DISPATCHED; vẫn settle hoặc giữ worst-case. User/global usage đang dùng không reset khi đổi config/model hoặc đổi ngày chưa đến hạn.

Booking action có priceConstraint typed HOUR/TOTAL cùng minVnd/maxVnd nguyên, chụp từ nhu cầu tạo thẻ. Explicit click thẻ lịch sử mở revision mới và kiểm tra lại constraint/nguồn; không yêu cầu tuple lịch sử vẫn active hoặc dùng lại metadata cũ để bypass guard. Giá thiếu/sai/budget không đủ thì không auto-preselect.

## 11. Hai khóa độc lập: request identity và semantic cache

- **payloadDigest**: HMAC của request body đã kiểm tra, gồm action, conversationId, contextRevision, canonical text/context và phiên bản chuẩn hóa. Kết hợp verified uid + requestId để phát hiện cùng UUID nhưng khác payload/correlation. Không dùng khóa này để tra câu hỏi lặp của UUID mới. Model/config dùng cho request đã nhận được chụp riêng trong ledger; retransmit cùng UUID phải so payload với snapshot của request gốc, không đổi identity chỉ vì cấu hình server vừa thay.
- **semanticCacheKey**: HMAC do server tạo từ verified uid, conversationId, server dayKey, verified auth-scope fingerprint, knowledgeVersion, canonicalizerVersion, effectiveConfigVersion, canonical task text và semantic context đã chuẩn hóa ổn định. semantic context chỉ gồm intent/pendingField/task selectors hợp lệ có ảnh hưởng tới cách hiểu; không chứa UUID, contextRevision, epoch, timestamps vận chuyển, phase/loading, số lượt/token hoặc nội dung đơn. Thay đổi điều kiện/ngày/quyền/nguồn kiến thức/config làm cache miss; chỉ tăng revision hoặc đổi UUID thì không.
- Cache value chỉ là intent/patch/missingField/guideTopic đã validate của kết quả thành công. Không cache toàn response envelope, usage, correlation cũ, lỗi, UNCLEAR/OFF_TOPIC, dữ liệu lịch/giá/đơn hoặc quyền đọc nghiệp vụ. ledger terminal thành công có semanticCacheKey/cacheableSuccess; truy vấn trong assistantRequests của đúng uid, key chính xác, limit1. Bổ sung index cần thiết trong implementation; không scan toàn lịch sử để tìm cache.
- Yêu cầu UUID mới vẫn qua auth/input/rate/lock và ledger trước lookup. Cache hit ghi ledger FIXED_DONE với outcomeCode=INTENT_CACHE_HIT, không reserve AI turn/token, count=0/generate=0. Renderer server tạo envelope mới theo UUID/conversationId/contextRevision/configVersion của yêu cầu hiện tại, usage/serverNow đọc mới; chỉ tái dùng intent value. Không sao chép response của UUID cũ.
- Duplicate cùng UUID/cùng payload trả response/state của chính UUID gốc và không dispatch lại; cùng UUID/khác revision vẫn REQUEST_CONFLICT. Không đánh đồng retry vận chuyển với câu hỏi mới có cùng ý nghĩa. Cache hit hợp lệ áp dụng kết quả in-scope một lần cho request mới; không gỡ khóa đã có, không né rate và không tái dùng ngoài conversation/ngày đã định.
- Sau parse-cache hit, app vẫn đọc lại giá, slot và trạng thái đơn theo quyền hiện tại. Không dùng cached data làm bằng chứng còn chỗ hoặc đã thanh toán.

## 12. Tuần tự hóa history và invalidation

Một AssistantHistoryOperationCoordinator dùng chung theo uid, scope Singleton qua Hilt, giữ Mutex/serial queue cho từng tài khoản trong toàn tiến trình; không tạo khóa riêng cho từng Fragment/repository instance. Gate này bao trùm load/read-modify-write/append/restore, tạo/xóa key, AtomicFile commit/rollback/delete và các chuyển epoch/revision được chấp nhận liên quan tới history. Session coordinator dùng cùng gate; không chỉ kiểm tra tuple ở một thời điểm rồi để clear hoặc chuyển phiên bản chen vào giữa kiểm tra và commit.

Append nhận snapshot tuple từ pipeline. Khi vào gate phải kiểm tra lại current uid/epoch/conversation/revision/UUID; sai thì bỏ trước tạo key, đọc hoặc ghi. Chuẩn bị dữ liệu ngoài gate không cấp quyền commit. Trong gate thực hiện đọc/ghép tối đa50 tin, nonce/key/encrypt, AtomicFile start/finish hoặc rollback; release gate bằng finally. Hai append không được làm mất bản ghi của nhau; hai repository instance cùng uid phải dùng chung gate.

Khi xác nhận xóa, UI vào trạng thái đang xóa, chặn submit/hiệu ứng đến muộn và hủy job đang chờ. Lệnh clear được thực hiện trong cùng gate: tăng epoch/đặt lại context, xóa file cùng mọi sidecar do AtomicFile quản lý và xóa key. Writer đã vào gate trước clear có thể kết thúc trước đó nhưng clear phải xóa toàn bộ kết quả ấy trước khi báo thành công. Writer cũ còn xếp hàng sau clear phải bị tuple mới từ chối trước khi tạo key/file. Chỉ cho phép ghi cuộc trò chuyện mới sau clear thành công bằng tuple mới; không tự phát lại dữ liệu cũ.

Các bước xác nhận đổi revision/epoch của coordinator được tuần tự với commit, để không tồn tại khoảng chen giữa kiểm tra tuple và chốt file. Hủy coroutine chỉ hỗ trợ trải nghiệm; không thay thế gate. Nếu file/key delete hoặc ghi thất bại: không báo xóa thành công, không mở lại writer cũ, giữ barrier chặn lưu và cho thử lại clear có kiểm soát. Retry clear phải idempotent khi file hoặc key đã mất; không ảnh hưởng tài khoản khác/quota/đơn. Logout/đổi tài khoản và xóa account dùng cùng cơ chế, không bỏ qua gate chỉ vì UI đã đóng.

Test cần dùng latch/fake IO để dừng writer sau kiểm tra tuple hoặc giữa AtomicFile write, yêu cầu clear, rồi nhả writer: sau clear hoàn tất không còn bản ghi/key cũ hoặc file sidecar; queued writer cũ không tái tạo chúng. Test cả hai thứ tự thắng gate, hai writer, hai repository, lỗi ghi/rollback/xóa và clear retry.

Gate không được lồng/re-enter: mỗi command chỉ lấy Mutex một lần; helper file/key chạy trong operation context do coordinator cấp, không gọi ngược public method lấy cùng khóa. Không giữ khóa uidA trong lúc chờ uidB; đổi tài khoản được coordinator tuần tự hóa sau khi thao tác của uidA kết thúc. Cancellation/error phải rollback thao tác ghi hoặc giữ clear barrier phù hợp, giải phóng khóa bằng finally; không tự đánh dấu clear thành công khi chưa có acknowledgement hoàn tất.
