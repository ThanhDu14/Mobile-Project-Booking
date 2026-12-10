# Validation — 023 AI Chatbot

Branch: `feature/023-ai-chatbot`. Trạng thái: **LLM/RAG đã triển khai và test Gemini thật**, toàn bộ spec 023 chưa đạt DoD. Những mục cũ bên dưới là lịch sử theo từng checkpoint; xem checkpoint RAG mới nhất để biết trạng thái hiện tại. Không push code trong đợt này.

## Kết quả đã xác nhận (2026-12-05)

| Phần | Lệnh/phạm vi | Kết quả |
|---|---|---|
| Server parser và hồi quy 022 | `deno test -A ai-search-parse` từ `supabase/functions`, trong Auth/Firestore Emulator | 46 pass, 0 fail, 0 ignore |
| Phân quyền Firestore | `npx vitest run --hookTimeout=60000` từ `firestore-tests`, project `demo-smashnow` | 35 file / 369 test pass |
| Android domain, history, codec, API, guides | `./gradlew testDebugUnitTest --tests '*Assistant*Test' --max-workers=2` | 24 test pass, 0 fail; gồm shared fixtures, timeout, revision/clear/session VM |
| Build Android | `./gradlew testDebugUnitTest --tests '*Assistant*Test' assembleDebug --max-workers=2` | Thành công; APK debug chưa có host/icon mới vì UI chưa tích hợp |
| Provider thật | Không thực hiện | AI mặc định tắt; capability gate chưa đạt |
| Điện thoại | `adb devices -l` | Chưa có thiết bị kết nối |

Emulator dùng cấu hình tạm cổng8180 vì8080 có dịch vụ khác. Firebase CLI chạy bằng JBR25 có sẵn; Gradle vẫn dùng Java17/toolchain repo hiện tại. Không đổi `firebase.json` hay toolchain. Một lượt test thêm đã phát hiện câu “Cách đặt sân” bị phân loại TASK; đã sửa thành GUIDE và kiểm tra0provider. Lỗi assertion `usedTokens` trong test mới đã đổi đúng tên field ledger `settledTokens`; lần full emulator sau sửa46/46 qua.

## Bằng chứng hành vi

- Scope/config: Unicode1000codepoints; transcript/uid/businessID giả bị từ chối; tên app không tự làm câu hợp lệ; mixed task chỉ gửi task canonical; config env/server/capability AND và min caps.
- Budget/ledger/cache: optimistic race user/global, cap token/lượt, ngàyVN, idempotency, deadline/fence, đổi config giữa count/dispatch, unknown usage sau dispatch tính thận trọng; cache intent tạo correlation mới và không tái dùng dữ liệu nghiệp vụ.
- Provider/API: payload bất biến,1count+1generation tối đa, JSON schema/approved model+usage, không retry/fallback/repair; polling chỉ kiểm tra trạng thái request cũ và không gửi lại text.
- History: tối đa50tin qua nhiều conversation/account; account A/B tách biệt; đang ghi/hai repository/queued writer rồi clear; failed-clear barrier và retry; codec nonce mới, AAD account hash, sai key/tamper/corrupt fail closed. Thử nghiệm này dùng fake IO/JCE, chưa chứng minh AndroidKeyStore hoặc AtomicFile trên máy thật.
- Guides:10chủ đề/30câu mẫu; source/version/date; không FAQ ví cũ, không khẳng định nguyên nhân lỗi hoặc hứa hoàn tiền; text/card/action có giới hạn, LongVND và giờVN.

## Chưa xác nhận

- Host/icon/DialogFragment và điều hướng thực tế, toàn bộ story tìm/đặt sân/report/policy, takeover selection/hold040 và route041.
- AndroidKeyStore/AtomicFile/backup/device transfer; đổi tài khoản/xóa tài khoản và late callback ở UI thật.
- Cleanup ledger/retention7ngày, sweep/delete-account integration và quality gate Android toàn dự án sau khi tích hợp UI.
- Model/API key/free-tier/count/usage/thinking/version capability (T078). Giữ `AI_CHAT_ENABLED=false`; test fake không thay bằng chứng này.
- Demo≥5người/p95≥50lượt4G/accessibility/tablet và screenshot máy thật (T079).

Chỉ check `tasks.md` theo công việc đã thực hiện và bằng chứng phù hợp; các test/device/user-study gate còn thiếu tiếp tục để mở.

## ViewModel/visibility checkpoint

VM mới được kiểm tra bằng fake ports: khách không gửi free text, guide vẫn dùng; hai parser result về ngược thứ tự thì chỉ result mới được đọc/render/persist; clear lỗi chặn submit đến khi retry thành công. Policy chỉ hiện trên allowlist destination của player graph, ẩn auth/confirm/cancel/admin/modeOWNER. Timeout test đi từ fail (cancellation khiến phase còn SUBMITTING) sang pass sau khi phân biệt timeout với lifecycle cancellation; request không tự gửi lại. Parser và domain read chia cùng deadline15giây.

VM chưa được gắn Hilt/host/dialog, reader nghiệp vụ và navigation chưa triển khai; APK build chỉ chứng minh source/dependencies hiện tại biên dịch được. Không coi là demo end-to-end hoặc hoàn tấtUS1. T021/T024/T025/T027–T030 và các task story còn thiếu vẫn mở.

## Canonical budget regression

Sau checkpoint emulator46/46, bổ sung ca149.000đ/149k/1,5triệu. Sửa canonicalizer023 không làm mất hàng nghìn hoặc đơn vị. Lượt Deno sau sửa:43pass/0fail/4ignore (4integration022 đã qua với emulator ở checkpoint trước). Chưa dùng model thật để xác nhận chất lượng hiểu câu.

## Checkpoint fixture và session identity

Fixture44case đã tách expectedIntents/expectedScopes/countMax/generationMax;21TEXT case chạy scope assertion,23scenario case còn cần các test state/story tương ứng, không coi kiểm tra schema là44flow end-to-end đã qua. Bổ sung fake single/recurring/two-account data; case39 bỏ nội dung cũ “6tin transcript”, giữ recentTaskMessages=[]. Kotlin và Deno cùng đọc một file. Câu không dấu “Tien trong don chua cap nhat” chạy đỏ rồi sửa thành GUIDE/PAYMENT0provider. Deno sau sửa44pass/0fail/4ignore (integration022 đã qua checkpoint emulator). T001 hoàn tất fixtures; T064 chưa hoàn tất toàn bộ runtime scenario.

Regression mới: accountB đang chờ gate của writer accountA, phiên B phát cập nhật emailVerified liên tiếp. Trước sửa collectLatest hủy activation rồi bỏ qua key trùng, khiến B không gửi được; sau sửa distinct identity uid/role/usable-mode trước collector, test qua. Sau sửa chạy lại assembleDebug và toàn bộ24unit tests assistant thành công. Hilt/application session/deletion integration vẫn ở T069.

LintDebug checkpoint thành công (0Error/960Warning), trong đó37UnusedResources của strings_assistant do UI chưa tích hợp. Lint checkpoint trước thay đổi distinct session cuối; thay đổi Kotlin logic cuối được kiểm tra bằng unit/build, chưa lặp toàn quality gateT077. Các cảnh báo không được tự che hoặc sửa lan sang feature khác.

## Điện thoại — storage checkpoint (2026-12-05)

Thiết bị Samsung Galaxy A54 (SM-A546E), Android14, user0. ADB đã nhận quyền. Người dùng yêu cầu gỡ bản SmashNow cũ và cài bản mới do khóa ký khác nhau; đã thực hiện, sau test khôi phục APK debug bình thường (label SmashNow, MainActivity launcher), gỡ test APK. Người dùng đăng nhập trực tiếp thành công và chuyển Người chơi; quan sát Trang chủ tải danh sách cơ sở. Không đưa tài khoản, thông tin đăng nhập hay screenshot chứa dữ liệu cá nhân vào repo.

| Nhóm | Kết quả trên máy thật |
|---|---|
| AndroidKeyStore/AES-GCM | Pass: ciphertext không plaintext, nonce đổi, đọc được lại; ciphertext accountA không đọc được bằng accountB |
| Lịch sử 50 tin/account | Pass:55tin qua nhiều conversation còn50, mask email/OTP, instance mới đọc được |
| Corrupt/mất key | Pass: báo lỗi, không ghi đè giả thành lịch sử rỗng; clear rồi tạo lịch sử mới |
| AtomicFile rollback | Pass: ghi dở/failWrite giữ ciphertext và message đã commit |
| Clear giữa lúc ghi | Pass: writer đã commit file đang chờ + repository thứ hai clear + queued writer; response cũ bị loại, file/sidecars/key bị xóa |
| Clear thất bại/retry | Pass: sidecar không xóa được giữ barrier/key, submit bị chặn; retry thành công mới mở ghi lại |
| No-backup/gate | Pass: file nằm dưới noBackupFilesDir; leaf IO không giữ gate bị từ chối trước khi tạo file |
| Tắt tiến trình rồi đọc lại | Pass: hai instrumentation invocation, PID khác nhau; instance/process mới giải mã được lịch sử, conversation mới; clear xóa key/file |

Tổng **9 instrumentation tests pass**,0fail/0skip:7test trong AssistantHistoryFlowTest và2invocation restart. Gói test dùng Application thường và manifest loại FirebaseInitProvider/launcher; fake session không gọi login/backend/AI hoặc thao tác đơn đặt sân. Chỉ uid UUID fixture được ghi; sau test `no_backup/assistant` không còn file fixture. Build APK app+androidTest thành công; build default cuối thành công8giây và cài/mở được trên máy. Chỉ còn một launcher SmashNow.

Lượt build ban đầu với toàn test `adminLocalAndroidTest` lỗi các reference UI admin/owner cũ (`addVenue`, `managePrices`...). Không sửa lan các test đó; flag storage chỉ loại phần extra admin khỏi build storage, mặc định build không đổi. Lượt build storage/primary sau đó thành công. Không diễn giải kết quả này là toàn bộ Android UI test của dự án đã pass.

T073/T074 vẫn mở: chưa thực nghiệm cloud backup/device-transfer, xóa tài khoản qua UI thật, action cũ revalidate và full lifecycle/Hilt integration. Chatbot chưa có host/icon/dialog/readers/navigation, nên chưa test hỏi→đặt sân/report end-to-end trên máy; AI thật vẫn tắt. Checkpoint này thay trạng thái “chưa có thiết bị” ở các kết quả lịch sử bên trên, không đổi DoD của toàn feature.

## DuBai — icon và khung chat (2026-12-05)

Đã gắn host/Hilt/DialogFragment full-height, icon mascot DuBai trong dock dành riêng, header/avatar/message bubbles, composer, FAQ chips, menu trò chuyện mới/xóa có xác nhận. Các kết luận “chưa host/icon/dialog” ở checkpoint cũ là trạng thái lịch sử; hiện UI hướng dẫn/điều hướng đã chạy trên máy. Reader hiện navigation-only: mở Tìm sân/Lịch đặt, không bịa availability/giá/tổng hợp đơn và không tự giữ chỗ. Luồng preselection040/041/report/policy động và model thật vẫn còn các task riêng.

Ảnh dùng built-in imagegen, PNG1254×1254RGBA alpha0..255 tại drawable-nodpi/dubai_avatar.png; prompt/nguồn ở docs/design/assets/dubai-avatar.md. Không API key/CLI ảnh và không dependency/module mới. Binding đặt trong feature/assistant/di để core không import implementation feature.

Build debug và27unit tests assistant qua; lintDebug thành công7m14s. Test mới gồm serviceoff vẫn dùng FAQ/native shortcut, không gọi parser khi unavailable; navigation không bịa business data; xác nhận clear từ account cũ không xóa account mới. Test failed-clear dùng queryQ3 thay câu shortcut tìm sân vì shortcut nay không cần model.

Đã cập nhật đè APK, giữ đăng nhập trên GalaxyA54 Android14. Owner mode không có DuBai; người dùng chuyển Player thì dock xuất hiện. Đã trực tiếp thử: mở chat/mascot đúng; FAQ Cách đặt sân và nút mở Search; nhập lich dat có user/bot bubble, nút mở MyBookings; đóng/mở lại giữ hội thoại; popup clear→Hủy giữ nội dung; New conversation chào DuBai và giữ history; Back trả màn dưới/dock; landscape→portrait giữ hội thoại, controls hiển thị; IME không che composer/send; không hiện error trong các ca này. Đã trả rotation vềlock0 ban đầu. Không hủy/đặt/thanh toán đơn, không đăng xuất hoặc xóa chat thật. Model vẫn tắt, input ngoài FAQ/shortcut phản hồi hướng dẫn cố định; không tuyên bố LLM hay end-to-end đặt sân đã xong. T030/T074/T077–T079 chưa check toàn phần.

## Floating circle và RAG groundwork

User yêu cầu bỏ dải chữnhật cheảnh. Đã đổi reserved dock thành transparent overlaywrap-content, icontròn56dp; chạm1mởrộngnhãn, chạm2mởchat. Builddebug thànhcông, cậpnhậtđè giữlogin. Đã nhìn screenshot A54 thấy nội dung ảnh phía sau tiếp tục tớiBottomNav, chỉnúttròn phủ vùng nhỏ; UI dump collapsedbounds158×158px, expandedlabel=true/chatclosed, secondtapchat=true. Không cófullwidthblackstrip. Chỉ thử nhanhcác ca UI này, không mở rộngvòngtest.

Gemini đãđược người dùngchọn. `assistant-knowledge` mới cótestretrieval1pass, chưawireprovider/LLManswerrender; modelthật chưa chạy, khôngdeploy. Chi tiết thayđổi contract và phầncònthiếu ở rag-amendment.md.

## Checkpoint LLM/RAG và deployment — 2026-12-05

Người dùng đồng ý triển khai/test Gemini trên Supabase và chỉ định `gemini-3.5-flash-lite`. Sau đó yêu cầu ẩn dòng “Nguồn: DuBai RAG · feature 060” khỏi chat.

| Phần | Kết quả mới nhất |
|---|---|
| Deno `deno test -A ai-search-parse` | 61 pass, 0 fail; 4 test legacy 022 opt-in emulator không chạy ở lượt này. Test fake không gọi model thật. |
| Android assistant | 32 unit test pass; gồm grounded reply không hiển thị source kỹ thuật, session/revision và domain reader. |
| Hồi quy quản lý đặt sân | 20 unit test pass. |
| APK | `testDebugUnitTest --tests '*Assistant*Test' --tests '*BookingManagement*Test' assembleDebug` thành công; build bổ sung adapter ẩn nhãn cũ thành công. Cài cập nhật `-r`, giữ phiên đăng nhập. |
| Gemini thật | Model/version `gemini-3.5-flash-lite`; payload RAG cuối: count 453, total usage 524, STOP, JSON/citation hợp lệ, output dưới cap 384. Probe chỉ dùng câu hướng dẫn công khai cố định; không dùng đơn của người chơi. |
| Supabase | Function `ai-search-parse` và secrets AI_CHAT đã deploy; runtime enabled/capability/caps đã xác nhận; nhánh 022 giữ nguyên. Token operator tạm được thu hồi sau setup, file token local đã xóa. |
| Firebase index | Tạo riêng COLLECTION index `assistantRequests(semanticCacheKey ASC, cacheableSuccess ASC)` qua API; đã xác nhận READY. Không deploy tràn toàn bộ index. |
| Firebase Rules đang deploy | Đọc release hiện tại và thử bản Rules đó trên Emulator: 44 ca từ chối client ledger/runtime + 3 positive control đọc hồ sơ của mình đều qua. Guest/alice/bob/admin không sửa được ngân sách hoặc bật AI. |
| Audit Rules | Deployed Rules khác repo tại quản trị districts/amenities, guard LOCKED và admin dailyStats. Không cần thay cho RAG; chưa deploy các thay đổi ngoài phạm vi đó. |

Điện thoại Galaxy A54 (Android 14): câu hỏi tự nhiên “tới sân lấy mã check-in ở đâu” nhận lời đáp Gemini đúng hướng dẫn Lịch đặt → đơn → Mã check-in. Câu “viết code Python giải bài tập” bị từ chối theo phạm vi; quota trước/sau vẫn 17/20. Câu local “lịch đặt của tôi” tải các thẻ đơn thật của tài khoản hiện tại và có nút Xem chi tiết đơn; không tốn thêm lượt AI. Chỉ kiểm tra đọc/điều hướng; không hold/đặt/thanh toán/hủy đơn. Không lưu ảnh hoặc dữ liệu đơn thật vào repo.

Lỗi đã phát hiện/sửa: lúc mở chat, quota chưa tải xong bị hiểu nhầm là AI tắt → thêm usageKnown và test giữ request khi trạng thái còn chưa biết; model 2.5 Flash-Lite trả 404 → chốt 3.5 theo người dùng; schema trộn hướng dẫn/tác vụ gây INVALID_MODEL_RESULT → tách schema/prompt RAG tối giản, không gửi catalog nghiệp vụ; index cache chưa deploy → tạo index và cho phép cache miss khi index chưa sẵn; chuyển task venue sang GUIDE không được mang context nghiệp vụ vào prompt.

Các task gốc chưa thực hiện (preselect đúng court/slot, TOTAL quote, cleanup/delete-account, Espresso đủ story, user study/p95) vẫn mở; không coi các kiểm tra trên là bằng chứng toàn feature 023 hoàn tất.

Kiểm tra trực tiếp toàn pipeline production bằng CHECK_FLOW (câu hỏi bản đồ cố định, định danh probe riêng): HTTP 200 / GROUNDED, diagnostic null; Gemini trả hướng dẫn kiểm tra mạng và thử tải lại, evidence `guide:MAP`. Không đọc hồ sơ/đơn thật và không nhận query/uid tùy ý qua API operator. Một lần test điện thoại trước đó trả SERVICE_UNAVAILABLE; không tái hiện trong kiểm tra server trực tiếp, nên chưa suy diễn nguyên nhân hoặc coi đây là đo độ ổn định/p95. HTTP lỗi từ provider đã được map về MODEL_UNAVAILABLE, không lặp generation.

Lần kiểm tra cuối trên APK mới (sau bản sửa usageKnown và ẩn nhãn): điện thoại nhận đáp “Nếu bản đồ không tải, bạn hãy kiểm tra kết nối mạng của mình rồi thử lại nhé.”; bot DuBai hiển thị bình thường, số dòng “Nguồn: DuBai RAG” bằng 0, không có error ở response cuối. Có nút app-owned để mở Tìm sân; trước đó đã quan sát màn Tìm kiếm/bản đồ sau điều hướng. Token operator chẩn đoán được thu hồi lại sau CHECK_FLOW.

## Checkpoint câu hỏi phổ biến và gợi ý sân — 2026-12-05

Phản hồi người dùng: “Đề xuất 1 sân cho tôi đánh” chưa được trả lời phù hợp. Xem [bộ37 câu và hành vi mong đợi](../../docs/qa/dubai-common-questions.md).

- Trước sửa: bộ37 routing +1 canonicalizer có13 pass/25 fail. Test native mới chưa có SearchHints/Options (compile đỏ), test usage sau local request fail.
- Sau sửa: `deno test -A ai-search-parse` **101 pass/0 fail/4 ignore** (legacy022 opt-in); `testDebugUnitTest --tests '*Assistant*Test' --tests '*CourtSearch*Test' assembleDebug` thành công, **39 assistant +17 CourtSearch test pass**. Đây là test local/fake, không gọi model thật hàng loạt.
- Đã deploy function và cài APK cập nhật, giữ phiên đăng nhập; không thay secrets/caps/Rules/index trong đợt này.
- Điện thoại: câu đúng ví dụ trả **1 thẻ cơ sở thật**, có quận, giá tham khảo, điểm/số đánh giá và nút Xem cơ sở. Ảnh được xem tại máy cục bộ để kiểm tra bố cục, không đưa vào repo. Quota vẫn11/20 sau câu gợi ý.
- Câu tiếp “Có chỗ khác không?” không báo lỗi, quota vẫn11/20; unit VM/reader xác nhận không lặp ID đã gợi ý trong hội thoại hiện tại.
- Câu tiếp “Ở Quận12 nhé” được Gemini hiểu thành điều kiện lọc, trả thẻ cơ sở ở Quận12; quota còn10/20, không có lỗi UI. Chỉ đọc dữ liệu, không tạo booking/hold hoặc thực hiện giao dịch.
- Thẻ gợi ý nói rõ giá tham khảo và cần chọn ngày/giờ để kiểm tra lịch. Không suy diễn người chơi đang ở gần cơ sở, không cam kết “phù hợp nhất/còn trống”. Không hiện lại nhãn nguồn RAG/feature.

Chưa coi đây là đánh giá37 lượt hội thoại Gemini thực hoặc test đủ tất cả luồng của023. Các task court/slot preselection, TOTAL quote, cleanup và user study vẫn theo kế hoạch gốc.

## DuBai cho Quản lý sân và Quản trị · 2026-12-10

| Kiểm tra | Kết quả |
|---|---|
| `assembleDebug`, `testDebugUnitTest` và `lintDebug` | APK debug thường build thành công. JVM đạt 1.862 ca, bỏ qua 2, 0 lỗi. Lint ghi 0 lỗi và 937 cảnh báo. |
| `deno test -A ai-search-parse owner-statistics-source _shared/auth.test.ts` trong Auth/Firestore Emulator | 135 ca đạt. Gồm xác minh JWT, hồi quy parser Player/022, quyền Owner/Admin, tổng hợp dữ liệu thiếu và giới hạn tốc độ gửi. |
| Owner trên vivo V2247 | Kéo icon mà chat không mở. Chạm mở chat. Đóng hoặc Back giữ mục NavHost nguồn, ngày, chế độ tuần và bộ lọc Đơn đặt. Kiểm tra lượt từ Lịch sân qua Tin nhắn rồi Đơn đặt trên graph chat dùng chung. |
| Tra cứu Owner trên vivo V2247 | Cơ sở ngoài quyền trả 404 với thông báo chung. Bộ chọn chỉ hiện cơ sở của Owner đang đăng nhập. Kết quả có 1 đơn chờ check-in và không chứa dữ liệu khách hay mã QR của fixture. Thống kê đọc được số tiền đã thanh toán và báo thiếu dữ liệu khung giờ. |
| Admin trên vivo V2247 | Kéo và chạm icon đúng hành vi. Đếm đúng 1 hồ sơ `PENDING` và 1 báo cáo `OPEN` của fixture. Mở hàng đợi Báo cáo và màn Quản lý cơ sở. Back giữ đúng mục Hồ sơ và bộ lọc đã chọn. |
| Player, khách và chuyển chế độ | Owner chuyển sang Player rồi mở đúng chat Player, không thấy kết quả Owner. Player bị chặn khi gọi navigator đích Admin. Khách xem được hướng dẫn và giữ từ khóa tìm kiếm khi Back. |
| Phản hồi muộn và lỗi model | JVM kiểm tra phản hồi Owner về sau khi chuyển sang Player, phản hồi Admin về sau khi mất quyền và cách ly lịch sử khi cùng UID đổi chế độ. Với lỗi giả lập `MODEL_UNAVAILABLE`, hướng dẫn cố định và nút mở màn sau kiểm tra quyền vẫn dùng được. |

Chạy 11 ca `AdminLocalRoleNavigationTest` qua NavHost thật trên vivo V2247 với tài khoản Firebase Emulator và Edge Function cục bộ. Năm ca DuBai và năm ca hồi quy cũ đạt trong lượt chạy chung. Ca hồi quy Owner còn lại gặp HTTP 500 khi dọn fixture Firestore và đạt khi chạy lại riêng. Máy dùng APK `.adminlocal` cho kiểm thử, tách khỏi bản cài chính.

### Hàng gợi ý cuộn ngang cho Owner và Admin

- `assembleDebug` và 44 ca JVM của DuBai đạt.
- Năm ca NavHost đầu cuối về DuBai đạt trên vivo V2247 với Firebase Emulator. Kiểm tra các nút nằm cùng một hàng, vuốt ngang tới Thống kê của Owner và Quản lý cơ sở của Admin. Nút Công cụ mở đúng màn. Back giữ mục nguồn và ca Player, khách đạt.

### Kiểm tra lối tắt và phát hành production

Đối chiếu với mã nguồn production của SmashNow trước khi phát hành. `ai-search-parse` v35 chưa có `ASSISTANT_OPEN` và `ASSISTANT_OPERATIONS`. `owner-statistics-source` ở v11.

Lượt kiểm tra Deno đạt 135/135 sau khi Auth và Firestore Emulator báo sẵn sàng. Bộ kiểm tra gồm xác minh Firebase JWT, từ chối truy cập cơ sở khác và hồi quy Player. Lượt đầu khởi động test trước khi Auth Emulator lắng nghe, dẫn đến bốn lỗi kết nối.

`testDebugUnitTest assembleDebug` thành công với APK debug thường. JVM đạt 1.863 ca, bỏ qua 2 ca, 0 lỗi. Ca backend từ chối mở đích kiểm tra dữ liệu quản lý biến mất, lỗi còn trong chat và lần bấm sau giữ trạng thái từ chối.

**NavHost thật trên vivo V2247 với Firebase Emulator**

| Luồng | Kết quả |
| --- | --- |
| Chủ sân | Mở được cả 5 đích. Back giữ tuần và ngày của Lịch sân, mục Tin nhắn và bộ lọc Đơn đặt. |
| Tra cứu Chủ sân | Hai nút gửi đúng câu. Cơ sở ngoài quyền bị từ chối. Cơ sở đã chọn có 1 đơn chờ check-in, 1 khung đã đặt và 1 khung đã khóa. Thống kê có 200.000 đ đã thanh toán và báo thiếu căn cứ tính lấp đầy. |
| Admin | Mở được cả 5 đích. Lối tắt vào Chờ duyệt và Đang mở với bộ lọc riêng. Back giữ trạng thái Đã duyệt hoặc Đã xử lý ở màn nguồn. Hai nút hỏi trả 1 hồ sơ `PENDING` và 2 báo cáo `OPEN`, khớp fixture. |
| Vuốt và lỗi mở màn | Đến nút cuối của mỗi hàng bằng thao tác vuốt rồi chạm một lần. Thử bỏ đích Công cụ khỏi graph kiểm thử. DuBai hiện lỗi trong chat và giữ nguyên mục nguồn. |
| Player và khách | Owner đổi sang Player không thấy kết quả Owner. Player không vào được đích Admin. Khách dùng hướng dẫn và Back giữ từ khóa tìm kiếm. |

Sáu ca đạt qua hai lượt. Năm ca đạt trong lượt chung. Ca tra cứu Chủ sân đạt khi chạy lại với đơn còn hiệu lực và slot có mã sân để nguồn Thống kê đọc được.

**Supabase production của SmashNow**

| Function | Trước | Sau |
| --- | ---: | ---: |
| `ai-search-parse` | 35 | 36 |
| `owner-statistics-source` | 11 | 12 |

Cả hai phiên bản mới ở trạng thái `ACTIVE`. Mã nguồn tải lại khớp với nhánh. `ai-search-parse` nhận hai action quản lý. Gọi `ASSISTANT_OPEN` thiếu Firebase JWT trả 401.

Lượt mở Đơn đặt đầu tiên trên vivo hiện lỗi trong chat. Edge ghi HTTP 200 với 3.137 ms xử lý, trong khi APK cũ chờ tối đa 5 giây kể cả mạng và lấy token. Lượt tiếp theo đã mở được màn. Bản debug cập nhật chờ tối đa 10 giây, xóa lỗi cũ khi bấm lại và hiện trạng thái đang kiểm tra quyền.

Bản cuối đã chạy lại `assembleDebug` và đạt 45/45 ca JVM DuBai. APK là `com.example.booking_app` 1.0 (version code 1), SHA-256 `e557065a156acea2af65070d67ca276a9941aa7374165a17b95e121d3034d648`. Cài cập nhật trên vivo V2247 và trỏ production.

| Vai trò trên APK production | Kết quả |
| --- | --- |
| Chủ sân | Mở đủ Đơn đặt, Lịch sân, Tin nhắn, Cơ sở của tôi và Thống kê. Back giữ tab, kỳ lịch hoặc bộ lọc Đơn đặt ở màn nguồn. Vuốt tới Thống kê và nút cuối Cách check-in đều nhận lần chạm đầu. Hai câu hỏi mở bộ chọn cơ sở và trả 0 đơn chờ check-in cùng 0 khung giờ đã đặt cho cơ sở đã chọn tại thời điểm thử. |
| Admin | Mở đủ Hồ sơ chờ duyệt, Báo cáo đang mở, Quản lý người dùng, Quản lý cơ sở và Công cụ. Công cụ và nút cuối Cách xử lý hồ sơ đều nhận lần chạm đầu sau khi vuốt. Back giữ mục Đã duyệt hoặc Đã xử lý của màn nguồn. Hai câu hỏi trả 0 hồ sơ chờ duyệt và 0 báo cáo đang mở, khớp cả hai bộ đếm trên Tổng quan Admin lúc thử. |
| Player | Chuyển từ phiên Chủ sân sang chế độ Người chơi. DuBai hiện đúng chế độ và bỏ kết quả quản lý. Nút hướng dẫn đặt sân trả lời được. Câu mở Tìm sân đưa ra nút đi tới màn Tìm sân, rồi Back về Trang chủ. |
