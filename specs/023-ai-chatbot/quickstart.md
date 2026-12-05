# Quickstart validation: 023 AI Chatbot

Đây là hướng dẫn nghiệm thu sau triển khai; hiện mới có tài liệu thiết kế. Các lớp/test023 dự kiến chưa tồn tại, không coi lệnh test hiện tại là chứng minh feature đã hoạt động.

## 1. Prerequisites

- Dùng branch feature/023-ai-chatbot, JDK/Android SDK/Deno/Node/Docker theo repo; thiết bị USB debugging đã cấp quyền.
- Chỉ project Firebase demo/emulator, Supabase local, tài khoản và dữ liệu giả. Không import credentials hoặc dữ liệu người dùng thật vào test.
- Fake provider trả typed result/count/usage, fake clock và fake Firestore transaction cho unit. Mặc định AI_CHAT_ENABLED=false, không gọi model thật trong automated tests.
- Có fixture: hai tài khoản A/B, chủ sân/admin chuyển mode, hai venue trùng tên, court thuộc venue khác, giờ/giá thay đổi, đơn thường/định kỳ/hủy/refund/pagination.

## 2. Quality gates từ repo root

```bash
./gradlew lint testDebugUnitTest assembleDebug
```

Kỳ vọng không Lint Error, test023/domain040/060 và regression022 qua; build chỉ chứa config app public, không provider/service-account key. Không dùng bài test chỉ mirror code: test race budget, quyền, lifecycle, tiền và selection semantics.

Từ thư mục supabase/functions sau khi thêm test023:

```bash
deno test -A ai-search-parse
```

Kỳ vọng test legacy022 và assistant handler/provider fake chạy được, không HTTP tới model thật; mock count/generate/retry separately. Integration cần Supabase local và fake provider server riêng, không set AI_CHAT_ENABLED trên production.

Từ firestore-tests:

```bash
npm ci
npm test
```

Kỳ vọng emulator project demo-smashnow, client không read/write assistant counters/ledger/global config, policy booking/venue cũ không bị nới. Khi chạy local services từ repo root nếu cần:

```bash
supabase start
```

Dừng local theo hướng dẫn repo sau kiểm thử. Không deploy functions/rules chỉ để chạy test.

## 3. Luồng demo trên thiết bị

1. Guest mở icon trên home/search → chỉ chủ đề FAQ; bấm xem QR/cách đặt mở đúng hướng dẫn, provider call=0. Muốn gửi tự do được mời login.
2. Login A → “Tìm sân Q10 tối mai” → “19–21h” → “có gửi xe”; điều kiện được giữ, kết quả giống bộ lọc020. Không hỏi đơn vị giá thì không tự suy luận150k là mỗi giờ.
3. “Sân1 cơ sởA,10/12/2026,6h sáng–7h sáng” (thay bằng ngày fixture còn trong hạn) → thẻ+nút → lưới đúng venue/court/ngày,2 slot chọn sẵn, không hold trước khi tự bấm tiếp tục. Xoay/back/reopen không áp lại sau user sửa.
4. Cho một slot bị chiếm hoặc court khóa trước bấm nút → không chọn một phần/đổi ngầm; thông báo và chọn lại. Thay giá → hiện giá mới, chưa xác nhận booking.
5. Hỏi lịch tuần này/đã đặt30ngày/tổng tiền → so với060, tách trạng thái/payment, không cộng trùng recurring; partial scan không có tổng giả. Hỏi đơnB từA không xác nhận tồn tại.
6. Đóng hẳn app, login lạiA → thấy history; logoutB không thấyA. Clear history lúc response đang chờ → không tái xuất hiện; quota vẫn giữ. Xóa tài khoản/gỡ app/no-backup không phục hồi history.
7. Chuyển sang mode owner/admin → icon/dialog tắt, response pending không xuất hiện. Chuyển player dùng own data, không quản lý cơ sở.

## 4. Scope/token/race — đo bằng spy, không gọi thật

Chạy [44 tình huống clarify](clarification-review.md), đo cả count-only và generation:

- FAQ/off-topic rõ/locked/invalid/budget hết: count=0, generation=0.
- Câu cầnAI: count≤1, generation≤1; count>4096/lỗi → generation=0, không trừ lượtAI; rate vẫn tính.
- Generation payload đúng bản đã count, output≤384 gồm thinking; thiếu usage giữ reservation; không model/key fallback hoặc AI_UNLIMITED_UIDS bypass.
- 2 request đồng thời sát20lượt/20kuser/200kglobal: reservation transaction không vượt; callback retry không phát sinh provider call.
- Duplicate same requestId: không gọi lại dù timeout/auth refresh; khác digest409. Crash sauDISPATCHED không redispatch. Rollover00:00VN settle đúng ngày cũ, lock không reset theo ngày.
- 3 off-topic liên tiếp/5phút → khóa ngay sau câu3 trong5phút. App restart/clear/new chat không gỡ. Buttons không callAI/gỡ khóa; lỗi provider/ambiguous không tính streak.
- 10 lượt liên tiếp/50tin và query lặp: context≤6 đơn vị chuẩn hóa, không transcript và inputcap, không gửi transcript/cá nhân/QR/đơn; chỉ parse cache, dữ liệu nghiệp vụ vẫn refresh.

## 5. Capability gate có chủ ý trước release

Bước này là kiểm tra tích hợp thủ công riêng, không thuộc các test tự động hoặc việc lập plan. Chỉ dùng dữ liệu giả, key trong secret store; không log token/prompt.

- Cấu hình AI_CHAT_MODEL rõ và free tier/no-card; xác minh count endpoint trên đúng payload, metadata usage, modelVersion, max output/thinking và schema thực tế.
- Model không đáp ứng hoặc tự route thay đổi capability: AI_CHAT_ENABLED giữfalse, không tự nâng trần/chọn model khác. Không tuyên bố generic model name là đã đạt gate.
- Đo p95 trên50câu/4G, kết thúc chờ15giây,5người thử theoSC007, UI sáng/tối/w600dp và accessibility48dp.
- Thu bằng chứng screenshot/video, test summary, counter không PII và cập nhật AI log. Chưa pass thì không ghi feature hoàn tất.

## 6. Ca hồi quy sau review thiết kế

- Có selection/hold cũ: hủy chuyển phải giữ nguyên lựa chọn/consumed marker; đồng ý thì revalidate trước apply.
- Truyền tên riêng/email/OTP/QR/mã đơn giả trong text/recentTaskMessages: không xuất hiện trong payload count/generate; transcript không rỗng bị reject.
- Worker COUNTING trả muộn sau janitor reclaim: fence cũ không thể COUNTED/DISPATCHED, generation=0.
- OFF_TOPIC từ model ba lần trong cửa sổ: đã dùng token/lượt theo thực tế và khóa đúng một lần ở lần3; duplicate không tăng streak.
- Thiếu index cho date-range060: lỗi có hướng xử lý, không fallback đọc toàn bộ collection.

## 7. Nghiệm thu bổ sung sau analyze

- RECURRING: venue hỗ trợ mở đúng form041 theo venueId, không tự prefill hay hold; false/error/đổi support trước bấm đều không mở như đã được phép. Giữ tương thích040.
- Cùng hội thoại: Q10 trả sau Q3 hoặc parserA trả sau chip đổi ngàyB, chỉ tuple hiện tại được render/persist/navigate. Test cả callback thành công/lỗi, Flow emit muộn, stale action và usage settlement request cũ.
- Config: envfalse/doctrue, envtrue/docfalse, docmissing, capenv20/server10→10, modelmismatch→off; đổi version/kill sau count trước dispatch→0generation, hoàn reserve đúng CAS, không reset usage. ĐãDISPATCHED vẫn settle/worstcase, không giả vờ remote cancel.
- TOTAL:149.000đ/2giờ loại quote150.000đ;148.000đ hoặc149.000đ đúng đơn vị được chấp nhận nếu đủslot; giá theo nhiều rule, tiền cọc/voucher, thiếuwindow, chọn courtđắt hơn và tănggiá vượtbudget khi bấm không được dùng quote sai hoặc tựtăngbudget.

## 8. Cache và clear trong lúc ghi

- Cùng canonical query/semantic context, UUID mới + revision tăng trong cùng conversation/day: count0/generate0, response echo metadata mới và không bị guard bỏ; business data vẫn refresh. Same UUID/khác revision409; đổi uid/conversation/day/context/knowledge/config/auth scope thì miss. Cache không tái dùng lỗi/UNCLEAR/OFF_TOPIC hoặc old response envelope.
- Latch chặn writer giữa check và commit; yêu cầu clear, thử cả writer thắng gate trước và clear thắng trước. Khi clear báo xong: không history/key/sidecar cũ, queued old writer không tái tạo; new tuple mới được ghi cuộc trò chuyện mới.
- Hai writer/hai repository cùng uid phải chia sẻ operation gate, không mất append; tài khoản khác độc lập. Ép lỗi write/rollback/delete/key và retry clear: không báo thành công giả, không mở lại writer cũ, không đụng quota/đơn.
