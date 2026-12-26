# Quickstart validation: 023 AI Chatbot

DuBai V2.3 kế thừa 023. Xem [đối chiếu theo task gốc](validation.md#v23-023) và [hậu kiểm v50](../121-dubai-ai-v2/validation.md#t052-v50). Các mục dưới đây mô tả cả các ca còn cần nghiệm thu. Không dùng số thứ tự SC của 121 để chốt SC cùng số ở 023.

## Kiểm tra nhanh trên V2.3

1. Với khách, mở hướng dẫn cố định. Với tài khoản thử, hỏi “Tìm sân Quận 10”, sau đó “dưới 90k/h”. Kiểm tra còn quận 10 và trần 89.999 đồng mỗi giờ. Khi hỏi “149k cả buổi từ 18h đến 20h ngày mai”, so tổng các ô với 149.000 đồng trước voucher và cọc. Không tự nới giá.
2. Thử thẻ chọn giờ khi đã có lựa chọn trên lưới. Không tự giữ chỗ. Chỉ thao tác trên lưới sau khi người chơi đồng ý. Còn thiếu một số ca ghi đè lựa chọn cũ và phục hồi thẻ, xem T032–T044.
3. Với provider giả, ngắt phản hồi sau khi đã gửi. Quan sát `ASSISTANT_USAGE` theo mã cũ, không gửi lại nội dung. Lặp lại với lỗi 503, khóa 5 phút và hết ngân sách. Theo dõi riêng lượt 022 và 023. Xóa lịch sử không đặt lại hạn mức.
4. Chạy nhóm Deno dưới đây, sau đó kiểm tra `test/assistant-bookings.test.ts` từ `firestore-tests` với Firestore Emulator. Kiểm tra CPU và RAM trước khi chạy Gradle. Xem mục 9 để thử lại lịch sử trên thiết bị riêng.

```bash
(cd supabase/functions/ai-search-parse && deno test --allow-env --allow-read \
  assistant-{limits,cleanup,budget,fixtures,request,handler,scope,cache,quota}.test.ts)
```

Các ca tự động này dùng dữ liệu giả. Mục 5 và mục tiêu 4G, thử với người mới cần bằng chứng riêng.

## 1. Prerequisites

- Dùng bản tích hợp 023 và 121, JDK/Android SDK/Deno/Node/Docker theo repo; thiết bị USB debugging đã cấp quyền.
- Chỉ project Firebase demo/emulator, Supabase local, tài khoản và dữ liệu giả. Không import credentials hoặc dữ liệu người dùng thật vào test.
- Fake provider trả typed result/count/usage, fake clock và fake Firestore transaction cho unit. Mặc định AI_CHAT_ENABLED=false, không gọi model thật trong automated tests.
- Có fixture: hai tài khoản A/B, chủ sân/admin chuyển mode, hai venue trùng tên, court thuộc venue khác, giờ/giá thay đổi, đơn thường/định kỳ/hủy/refund/pagination.

## 2. Quality gates từ repo root

```bash
./gradlew lint testDebugUnitTest assembleDebug
```

Kỳ vọng không Lint Error, test023/domain040/060 và regression022 qua; build chỉ chứa config app public, không provider/service-account key. Không dùng bài test chỉ mirror code: test race budget, quyền, lifecycle, tiền và selection semantics.

Từ thư mục `supabase/functions` với các Emulator đã sẵn sàng:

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

## 9. Kiểm thử lưu trữ trên điện thoại (không cần AI/backend)

Dùng `AssistantHistoryFlowTest` và `AssistantHistoryRestartTest` với fake SessionManager, AndroidKeyStore/AtomicFile thật. Test chỉ tạo/xóa uid fixture ngẫu nhiên. Runner dùng Application thường, manifest test bỏ FirebaseInitProvider và launcher, nên không chạy observer đăng nhập/notification hoặc gọi backend. Mặc định các test này skip; phải truyền `assistantStorageChecks=true` và dùng build có flag dưới đây.

```bash
./gradlew assembleDebug assembleDebugAndroidTest \
  -PassistantStorageDeviceTest=true \
  -PadminTestRunner=com.example.booking_app.feature.assistant.AssistantStorageTestRunner
```

Có thể thêm `-PadminLocalAppId=true` để dùng package `.adminlocal` không có launcher khi cần giữ bản chính. Flag này không kéo test admin cũ vào bộ storage. Nếu chạy trên package chính, chỉ cập nhật đè khi cùng khóa ký; gỡ bản khác khóa sẽ mất dữ liệu local và chỉ thực hiện khi người dùng đã cho phép. Không tự gỡ app để xử lý lỗi cài đặt.

Sau khi cài cả hai APK vào thiết bị đã chọn:

```bash
adb -s DEVICE_SERIAL shell am instrument --user 0 -w -r \
  -e assistantStorageChecks true \
  -e class com.example.booking_app.feature.assistant.AssistantHistoryFlowTest \
  com.example.booking_app.assistantstorage.test/com.example.booking_app.feature.assistant.AssistantStorageTestRunner
```

Test process restart chạy hai invocation riêng cho `AssistantHistoryRestartTest#writeBeforeProcessExit` rồi `#readAfterProcessRestartAndClear`, cùng `-e assistantRunId RUN_UUID` và `-e assistantStorageChecks true`; force-stop target package giữa hai lần. Dùng run UUID mới mỗi đợt. Gói `.adminlocal` có cùng test APK ID, cần target package đúng build đang dùng. Ca read kiểm tra PID khác lần write, đọc được message cũ và xóa file/key fixture.

Kết thúc: gỡ riêng `com.example.booking_app.assistantstorage.test`, gỡ package `.adminlocal` nếu chính đợt test vừa tạo. Build lại `./gradlew assembleDebug` không các flag test và cài bản bình thường khi đã thử bằng package chính. Kiểm tra label SmashNow, launcher MainActivity và đăng nhập/player mode. Không để APK storage không có launcher làm bản app cuối trên máy.

Bộ này kiểm chứng storage, không thay test icon/chat/navigation/booking/report, Hilt session/deletion, backup/transfer hoặc model thật. Không check toàn T074 chỉ vì storage pass.

## Trạng thái triển khai RAG 2026-12-05

Đã có xác nhận riêng từ người dùng để deploy production. Model được chốt `gemini-3.5-flash-lite`, secrets cấu hình trên Supabase; runtime được bật sau capability probe thật. Xem [rag-amendment.md](rag-amendment.md) và [validation.md](validation.md), không dùng cấu hình parser-only ở các checkpoint cũ để suy ra trạng thái hiện tại.

Khi cấu hình lại: giữ key/digest trong secret store; tạo operator token riêng tạm thời, dùng ASSISTANT_ADMIN/CHECK_ENABLE (không nhận câu hỏi tùy ý), kiểm tra STATUS rồi unset token. Thay model phải kiểm chứng lại; không tự tăng output/token caps. Function giữ verify_jwt=false vì tự xác thực Firebase JWT ở handler; không bỏ bước requireUser.

Index cache đã READY. Không cần migration SQL, bucket mới, Firebase Cloud Function, vector DB hoặc mở quyền client ledger/runtime. Không dùng Firebase TTL trả phí thay cho task cleanup chưa triển khai. Rules quản trị120 có chênh lệch cần rà riêng, không nằm trong bước bật DuBai.

## Bổ sung T073–T074 · Sao lưu và gỡ ứng dụng trên AVD tạm

Cần Android SDK, KVM và system image Android 34 default x86_64. Kiểm tra CPU và RAM trước khi build. Chạy từ thư mục gốc, đợi Gradle hoàn tất rồi mới khởi động AVD.

```bash
./gradlew --no-daemon --max-workers=1 -PadminLocalAppId=true -PassistantStorageDeviceTest=true \
  -PadminTestRunner=com.example.booking_app.feature.assistant.AssistantStorageTestRunner \
  :app:assembleDebug :app:assembleDebugAndroidTest
bash scripts/qa/dubai-backup-avd.sh
```

Script chỉ gỡ gói .adminlocal trên AVD mới do chính script tạo. Không chạy lệnh gỡ thủ công trên điện thoại. Mỗi chế độ tạo một UUID mới, một tệp đối chứng ở filesDir và dữ liệu mã hóa kèm .new, .bak trong noBackupFilesDir. Sau khi gỡ/cài lại phải mất cả tệp đối chứng lẫn khóa. Sau khôi phục phải có đúng tệp đối chứng, không có lịch sử, khóa hoặc phụ bản. LocalTransport dùng [cờ chuyển thiết bị của Android 14](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/android-14.0.0_r1/packages/LocalTransport/src/com/android/localtransport/LocalTransport.java) để kiểm tra hai chính sách trên một AVD. Xem [hướng dẫn kiểm thử backup của Android](https://developer.android.com/identity/data/testingbackup).

## Bổ sung T079 · Chấm biên bản SC-006 và SC-007

Dùng `python3 scripts/qa/dubai_field.py turns.csv participants.csv` với hai tệp CSV UTF-8 lưu ngoài Git. Dòng đầu phải đúng tên và thứ tự cột, đánh số từ 1 liên tiếp. Không lưu tên, UID, nội dung chat, số điện thoại hoặc mã hỗ trợ.

- `turn,network,elapsed_ms,outcome` cho ít nhất 50 lượt trên 4G ổn định. Ghi network là `4G`, đo từ gửi đến hiển thị trả lời hoặc thông báo không xử lý được. outcome là `answer`, `unavailable` hoặc `no_response`. Không loại lượt lỗi. Nếu không có phản hồi, ghi thời gian quan sát và no_response. P95 theo hạng làm tròn lên phải ≤10000 ms, tối đa ≤15000 ms và không có lượt mất phản hồi.
- `participant,uncoached,guide,choose_time,week,elapsed_s` cho ít nhất 5 người mới chưa được hướng dẫn. Các cột từ uncoached đến week ghi 1 hoặc 0. Đo tổng thời gian mỗi người bằng giây, làm tròn lên. Cần ít nhất 4 người tự tìm hướng dẫn, chuyển từ chat sang chọn giờ và xem lịch tuần này trong 300 giây mỗi người.

Người quan sát xác nhận điều kiện mạng, người tham gia độc lập và kết quả TalkBack riêng. Công cụ chỉ chấm số liệu đã cung cấp, không xác nhận nguồn gốc hoặc tự đóng T079.
