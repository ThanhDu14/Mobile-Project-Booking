# Validation — 023 AI Chatbot

Xem [đối chiếu mới nhất với V2.3](#v23-023).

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

<a id="v23-023"></a>
## Đối chiếu 023 với DuBai V2.3 ngày 26/12/2026

Phạm vi là 81 task gốc và 10 task RAG/mở rộng. Bản rà soát ban đầu đã ghi nhận T034, T038, T043, T057, T072. Lần này đối chiếu lại 44 ô còn trống theo hành vi và kiểm thử. Tên lớp ở 121 có thể khác thiết kế 023. Mã số SC, T giữa hai spec không tương đương.

### Bằng chứng theo task

| 023 | Phạm vi đã kiểm tra |
|---|---|
| T031 | `AssistantConversationTest`, `AssistantSearchHintsTest`, `AssistantLocalV2Test`, `AssistantV21Test`, `AssistantContractTest` kiểm tra giữ/sửa bộ lọc, ngày, giờ mơ hồ, giá và tên trùng. `AssistantDomainReaderTest.totalBudgetUsesTwoHourCourtQuoteBeforeDiscountOrDepositAndWaitsForCompletePage` dùng `SlotPricing` cộng hai mức giá. Trần 149.000 đồng loại tổng 150.000 đồng, giữ đúng 149.000 đồng, chờ trang đầy đủ và không tự bỏ giá. Cọc, voucher không thay đơn giá. |
| T046 | [Kiểm thử Rules](../../firestore-tests/test/assistant-bookings.test.ts) dùng bốn phiên giả. A không đọc, truy vấn hay xác nhận đơn của B. Truy vấn chế độ người chơi của Player, Owner và Admin có ràng buộc UID và khoảng từ đầu kỳ đến trước cuối kỳ. Không thay đổi quyền quản trị. T047 và T048 còn thiếu API truy vấn khoảng ngày trong ứng dụng. |
| T062 | `AssistantHistoryTest`, `AssistantHistoryCryptoTest` và `AssistantHistoryOperationCoordinatorTest` kiểm tra 50 tin trên toàn tài khoản, lọc nội dung nhạy cảm, phiên bản lạ, hỏng dữ liệu, lỗi ghi, đồng thời và khóa theo UID. `AssistantHistoryFlowTest` kiểm tra AtomicFile, Android Keystore, xóa giữa lúc ghi, tệp phụ và thử lại sau lỗi. `AssistantHistoryRestartTest` đọc lại bằng PID mới và dọn khóa thử. |
| T064 | `assistant-{limits,budget,fixtures,scope,handler,quota}.test.ts` kiểm tra phạm vi, khóa 3 lần lạc đề, biên 299.999/300.000 ms, lỗi và câu chưa rõ, giới hạn lượt và token, khởi tạo lại ledger, truy vấn trạng thái không sinh thêm. |
| T071 | [Dọn yêu cầu](../../supabase/functions/ai-search-parse/assistant-cleanup.test.ts) chặn worker COUNTING đến muộn. DISPATCHED chưa biết số token vẫn giữ chi phí khi hết hạn lưu. [Bộ xóa tài khoản](../../supabase/functions/delete-account/handler.test.ts) kiểm tra xóa theo UID, không ảnh hưởng tài khoản khác, quyết toán một lần khi tiếp tục từ RESERVED, COUNTING, COUNTED, DISPATCHED hoặc quét muộn. Cache nằm trong bản ghi yêu cầu. |
| T080, T081 | [Quickstart](quickstart.md), [hợp đồng](contracts/assistant-api.md), [hướng dẫn tính năng](../../docs/features/02-court-search/README.md), [log 023](../../docs/ai-log/2026-12-05_codex_023-ai-chatbot-spec.md) và bảng đối chiếu này. |

### Kiểm thử ngày 26/12

- JVM **144/144** ca trong package `feature.assistant`. Bao gồm ca tổng tiền theo bảng giá và ca ghi lịch sử thất bại.
- Galaxy A54, bản debug tách biệt, **7/7** ca lịch sử và **2/2** ca ghi, dừng tiến trình và đọc lại bằng PID khác. Các fixture được dọn sau khi chạy.
- **4/4** ca truy vấn lịch trong **50/50** ca Rules của `slots`, `bookings` và `assistant-bookings` trên Emulator.
- **77/77** Deno theo [lệnh kiểm tra nhanh](quickstart.md), không gọi provider thật. **9/9** ca có tên DuBai ở `delete-account/handler.test.ts`, chạy với Auth và Firestore Emulator của dự án demo, Storage giả. Có kiểm tra TTL logic 7 ngày, bản ghi cũ và tiếp tục xóa sau gián đoạn.

### Các task chưa đủ điều kiện

| Task 023 | Phần cần bổ sung |
|---|---|
| T003, T021, T030 | Action hiện dùng enum và payload. Còn thiếu bộ kiểm thử đổi quận/ngày khi kết quả cũ về muộn trong cùng hội thoại và Espresso trọn luồng khách, FAQ, Back, đổi chế độ. |
| T032, T033, T035–T037, T039–T042, T044 | Hỏi trước khi thay lựa chọn hoặc lượt giữ cũ, mã hành động dùng một lần, giữ điều kiện giá có kiểu khi đọc lại thẻ, xác minh từng sân và cuộn đúng cột lẫn giờ. Đặt tuần có kiểm tra khi bấm, còn thiếu kiểm tra trước khi hiện nút và đủ ca thay đổi hỗ trợ. Thiếu Espresso tìm kiếm → chat → lưới. T041, T042 ở **040** chỉ kiểm tra phần lưới. |
| T045, T047–T054 | Lịch đã tải theo tab chưa đủ cho báo cáo theo khoảng tùy chọn, phân trang 50 bản ghi, giới hạn 200 đơn/366 ngày, tổng hợp tiền và trạng thái đủ/thiếu dữ liệu. Cần kiểm tra hành động sang 060, làm mới và quyền từng đơn trong nhóm. |
| T055, T056, T058–T061 | Có hướng dẫn chính sách. Thiếu tính khoản hủy/hoàn theo đúng đơn, luồng chọn đơn và kiểm thử xác nhận không ghi dữ liệu. |
| T063, T069, T070 | Cần kiểm tra đầy đủ kết quả muộn theo phiên, vòng đời và xóa tài khoản khi chưa mở màn chat. UI còn cần phân biệt hết lượt cá nhân với hết token. |
| T073, T074 | Đã thử noBackupFilesDir và khởi động lại. Còn chuyển thiết bị, khôi phục bản sao lưu, gỡ ứng dụng, xóa tài khoản qua luồng thật và xác thực lại hành động từ lịch sử. |
| T076–T079 | Thiếu toàn bộ chỉ số vận hành riêng tư, bộ môi trường Supabase local và model giả theo quickstart, bằng chứng điều kiện model miễn phí của V1, 4G, năm người mới và nghiệm thu giao diện đầy đủ. |

### Đối chiếu yêu cầu chức năng

| FR | Hiện trạng và nơi kiểm tra |
|---|---|
| 001–003 | Nút mở, điều kiện hiển thị và vai trò tin nhắn có `AssistantVisibilityTest`, `AssistantPresentationTest`, `AssistantScreensUiTest`. Chưa đủ toàn bộ đường điều hướng T030. |
| 004–006 | `AssistantGuideTest` và `AssistantViewModelGuideTest` kiểm tra hướng dẫn, khách và đường cục bộ. Phần tổng hợp đơn vẫn thiếu. |
| 007–009 | T031 xác minh bộ lọc và giá. `AssistantGridProposalTest` và `AssistantNavigationReaderTest` kiểm tra đề xuất giờ và xác minh lại. Còn các trường hợp thẻ cũ, đặt tuần và lựa chọn trước đó. |
| 010–012 | `DomainAssistantReader` và T046 giới hạn dữ liệu cá nhân. Chưa đủ báo cáo khoảng ngày, nhãn thời điểm, tổng tiền và liên kết chi tiết cho mọi trường hợp. |
| 013–015 | Hướng dẫn có nguồn, mở màn hình theo quyền và không tự giữ chỗ. Thiếu báo giá hủy và bộ kiểm tra không ghi dữ liệu cho từng nhánh chính sách. |
| 016–018 | Kiểm thử lọc đầu vào, lịch sử mã hóa, khóa ghi và loại phản hồi cũ. Còn các ca vòng đời, xóa và chuyển thiết bị. |
| 019–022 | Hạn mức 023, khóa lạc đề, fallback và kiểm tra UUID cũ có T064 cùng `AssistantViewModelGuideTest`. Còn phân loại thông báo của T070. |
| 023–025 | `DefaultAssistantNavigatorTest` và `AssistantNavigationReaderTest` xác minh đích ứng dụng, quyền và dữ liệu thay đổi. T039–T042 còn thiếu các ràng buộc ở trên. |
| 026–028 | `assistant-{request,scope,handler,budget}.test.ts` kiểm tra chặn yêu cầu không hợp lệ, trộn ý định, không phát sinh lần sinh thứ hai. |
| 029–032 | `assistant-{budget,quota,limits,cache}.test.ts` kiểm tra trần đầu vào/đầu ra, lượt, token, giới hạn tốc độ, khóa và cache. |
| 033 | Đã có mã hỗ trợ và số đếm tách biệt. T076 còn thiếu kiểm tra đầy đủ các chỉ số dọn dữ liệu, hạn mức và ngắt dịch vụ. |

### Đối chiếu tiêu chí thành công của 023

| SC | Bằng chứng và giới hạn |
|---|---|
| 001 | Đã thử biểu tượng và Back, chưa đủ mọi màn hình hỗ trợ. |
| 002 | [Nghiệm thu 121](../121-dubai-ai-v2/validation.md) ghi 30/30 hướng dẫn. Cần giữ riêng kiểm tra câu thiếu nguồn. |
| 003 | 20/20 hội thoại ở 121. T031 đối chiếu thêm toán tử và giá thực từ các ô. Chưa có biên bản so sánh thủ công đủ 20 hội thoại. |
| 004 | Chưa có 20 bộ báo cáo đơn, hoàn tiền và phân trang. |
| 005 | Quyền chéo và đổi tài khoản có kiểm thử. Còn thiếu toàn bộ tình huống phản hồi muộn và nhóm đơn. |
| 006 | 50/50 lượt Wi-Fi của 121 không thay được 50 lượt 4G. |
| 007 | Chưa có 5 người mới thử độc lập. Tài khoản giả không thay người tham gia. |
| 008 | Đã thử timeout, mất phản hồi, không gửi lại và lưu trữ. Thiếu ma trận vòng đời T063. |
| 009 | 121 có 15 ca thẻ. Vẫn thiếu ca giữ lựa chọn cũ và điều kiện giá sau khi khôi phục lịch sử. |
| 010 | Bộ 44 ca phạm vi và [bộ câu V2.3](../121-dubai-ai-v2/evidence/v23/sc005-final.md) có kết quả riêng cho lạc đề, lạm dụng, trộn ý định và hướng dẫn. |
| 011 | Bộ Deno dùng provider giả kiểm tra tối đa một lượt đếm và sinh, giới hạn 4.096/384 token và ngân sách khi chạy đồng thời. Còn thiếu các bước nghiệm thu môi trường T077–T078. |

[Hậu kiểm v50](../121-dubai-ai-v2/validation.md#t052-v50) chỉ xác nhận lượt đọc hạn mức 023 trong đợt quan sát. Không suy ra có lượt sinh Gemini hoặc có lượt 022. Giữ mở 121/T051 và 121/T052.

<a id="t030-a54"></a>
## T030 · Guest, FAQ và đổi mode · 26/12/2026

Trên Samsung Galaxy A54 (SM-A546E, API 34), ca Espresso đầu tiên phát hiện dòng FAQ của Guest còn trong cây giao diện khi ô nhập của phiên mới đã hiện. Khi đổi phiên, AssistantFragment gỡ adapter, hủy danh sách cũ và gắn lại trước khi hiển thị tin nhắn mới.

Sau sửa, cả hai ca đều đạt trên gói `com.example.booking_app.adminlocal.test` với `AdminLocalTestRunner` và `-e assistantStorageChecks true`.

- `AssistantGuideFlowTest#guestFaqBackstackAndModeSwitchEndToEnd` kiểm tra Guest không có ô nhập, bấm QR nhận đúng nội dung từ asset, Back giữ màn chi tiết, mở lại còn FAQ. Đăng nhập ở Player xóa câu trả lời Guest. Chuyển sang Owner đóng DuBai, Back về màn gốc. Không gọi parse và không ghi lịch sử.
- `AssistantScreensUiTest#guestStateKeepsGuideSurfaceAndHidesRetryOrBusinessActions` kiểm tra Guest vẫn có hướng dẫn khi lỗi và không hiện nút thử lại hay thao tác nghiệp vụ.

Dùng hộp thoại và ViewModel thật trong BookingTestActivity với hai Fragment kiểm tra Back. Phiên, bộ chuyển mode, API và lịch sử được mô phỏng. Không kiểm tra đăng nhập production, Gemini thật hay toàn bộ điểm mở DuBai trong lần này. Chỉ chốt T030 trong phạm vi MVP.

<a id="us2-a54"></a>
## US2 · Tìm sân và chuyển sang lưới đặt sân · 26/12/2026

Cập nhật cho dòng T032–T044 ở mốc đối chiếu V2.3. Dùng các lớp hiện hành của ứng dụng cho các nhiệm vụ có tên file khác trong kế hoạch ban đầu.

| Phạm vi | Bằng chứng |
|---|---|
| T032, T038–T040 | `AssistantGridProposalTest` và `BookingSlotGridViewModelTest` kiểm tra đủ slot liên tục, giá hiện hành, mất slot, chờ dữ liệu realtime, lựa chọn cũ và mã đã dùng. Chỉ áp dụng một lần sau khi người dùng đồng ý. Lượt giữ đang xử lý chặn mở lưới khác, không tự giải phóng. |
| T033, T042 | `AssistantDomainReaderTest` và `AssistantNavigationReaderTest` kiểm tra hỗ trợ đặt định kỳ trước khi hiện nút và khi bấm, bao gồm lỗi đọc, trùng tên và đổi trạng thái. Chỉ chuyển venueId sang 041. |
| T034–T036 | `DomainAssistantReader` dùng lại 020 và giá cả khoảng giờ. `SearchConversationUseCase` xử lý điều kiện còn thiếu, tách lịch tuần khỏi ngày đơn. `AssistantConversationTest` gồm 20 hội thoại và kiểm tra mốc ngày. `AssistantViewModelGuideTest` kiểm tra kết quả cũ sau khi đổi cuộc trò chuyện hoặc xóa lịch sử. |
| T037, T041, T043 | Safe Args courtId và assistantActionId tùy chọn. Kiểm tra lại sân, khoảng giờ, giá HOUR/TOTAL và phiên. Khi giá vượt trần 1 đồng không đề xuất. Khi giá thay đổi trong giới hạn phải xác nhận giá hiện hành. |
| T044 | `AssistantBookingFlowTest` đạt 7/7 trên Samsung Galaxy A54 SM-A546E, API 34. Hai đường cũ 020/030 không chọn giờ. Mất một slot chặn cả đề xuất. Đồng ý hoặc từ chối thay sân giữ đúng lựa chọn. Giá 90.000 → 120.000 đ yêu cầu đồng ý. Tạo lại Activity không tự áp dụng lần hai. Mở thẻ từ lưới rồi Back giữ lựa chọn trước. Không gọi giữ hoặc nhả chỗ trong 7 ca. |

**Kết quả cuối**. JVM đạt 192/192 trên 33 lớp với bộ lọc `com.example.booking_app.feature.assistant.*`, `*BookingSlotGridViewModelTest`, `*ValidateSlotSelectionUseCaseTest`. Espresso đạt 14/14 với 7 ca trên, 5 ca `BookingSlotGridFragmentTest`, 1 ca `BookingRecurringFlowTest` và 1 ca `AssistantGuideFlowTest`. Trên máy thật dùng `com.example.booking_app.adminlocal.test`, `AdminLocalTestRunner` và `assistantStorageChecks=true`.

**Giới hạn**. Dùng màn tìm sân, hộp thoại DuBai, kiểm tra điều hướng và lưới thật trong host debug. Mở hộp thoại bằng test. Mô phỏng phiên, phản hồi parser, dữ liệu sân và giao dịch. Đường 030 dùng graph thật với Fragment thay thế để tránh tải cơ sở từ xa. Tạo lại Activity bằng `scenario.recreate()`, chưa đo xoay vật lý. Không dùng Gemini production, không đặt sân hay thanh toán thật.

<a id="us34-a54"></a>
## US3 và US4 · Lịch đặt, báo cáo và chính sách · 26/12/2026

Thay thế nhận định còn thiếu về hai nhóm này tại mốc đối chiếu V2.3. Đã kiểm thử mã trong workspace. Chưa triển khai index lên production.

| Phạm vi | Hành vi và bằng chứng |
|---|---|
| T045–T050 | `getRangePage` dùng UID phiên và thời điểm bắt đầu trong khoảng từ đầu ngày đến trước đầu ngày kế tiếp theo giờ Việt Nam. Mặc định tra 30 ngày tới thời điểm hiện tại. Tuần bắt đầu thứ Hai. Khoảng nhập tay tối đa 366 ngày. Cursor giữ timestamp tới nano giây và ID, kèm UID và phạm vi. Đọc 50 dòng và một dòng nhìn trước để xác định còn trang. Tối đa 4 trang, 200 buổi trong 8 giây bên trong hạn 9 giây của chat. |
| T049–T051 | `AssistantReportTest`, `AssistantBookingPeriodTest` và `AssistantDomainReaderTest` bao phủ biên ngày, 0 đến 500 dòng, trùng đơn, tài khoản khác, timeout và lỗi trang sau. Đếm cơ sở theo venueId và buổi theo bookingId. Tách giá gốc, sau giảm, đã trả, còn lại và tiền đã hoàn. Thiếu phân bổ thì ghi chưa rõ. Khi chưa đọc hết chỉ tính trên phần đã tải. |
| T052–T054 | Dùng lại điều hướng gốc 060. Kiểm tra lại UID và ID đơn từ máy chủ trước khi mở. Nhóm định kỳ được mở từ chi tiết đơn gốc. Hiện tối đa ba thẻ, hai nút chi tiết và một nút Xem thêm trong Lịch đặt. `AssistantBookingRangeTest` xác nhận làm mới từ trang đầu và không cộng trùng. `AssistantMyBookingsFlowTest` mở chi tiết trên A54 rồi quay lại hỏi cùng câu sau khi dữ liệu đổi. |
| T055–T061 | `DomainAssistantPolicyReader` kiểm tra đơn trước và sau khi gọi `estimateQuote` của 060. Nếu dữ liệu thay đổi, quyền bị thu hồi hoặc đọc lỗi, không dùng lại ước tính cũ. `AssistantPolicyTest` và `AssistantPolicyActionTest` kiểm tra đơn mơ hồ, đã check-in, quá giờ, quyền và các câu mệnh lệnh. `AssistantPolicyFlowTest` mở màn chi tiết 060 thật rồi quay lại hỏi báo giá lần hai. |

### Kết quả

- Gradle offline, một worker, hai lõi. Build debug, AndroidTest và 236/236 JVM trên 49 lớp thuộc assistant và booking_management đạt. Không bỏ qua ca nào.
- Firestore Emulator với demo-smashnow đạt 5/5 ca trong `firestore-tests/test/assistant-bookings.test.ts`. Có 101 đơn trùng giờ chia 50 + 50 + 1, kiểm tra chặn chéo tài khoản và lọc UID ở PLAYER, OWNER, ADMIN. Không đổi Rules. Emulator không xác nhận trạng thái sẵn sàng của index production.
- Galaxy A54 SM-A546E API 34 đạt 10/10 qua `AdminLocalTestRunner` trên `com.example.booking_app.adminlocal.test`. Hai ca mới, một ca Guest và bảy ca hồi quy tìm sân, đặt sân. Dùng host debug, phiên và kho đơn thử. Mô phỏng báo giá sớm/trễ, không đổi đồng hồ điện thoại. Kiểm đếm không có lượt parse Gemini hoặc gọi hủy đơn/nhóm trong hai ca mới. Với giữ sân, thanh toán và gửi chat, kiểm tra cấu trúc phụ thuộc trong mã trợ lý và đích điều hướng. Không thực hiện giao dịch production.
- Cần triển khai và chờ index `bookings(userId, startAt, __name__)` sẵn sàng trước khi phát hành. Chưa kiểm thử với dữ liệu production hoặc Gemini thật. Không chạy toàn bộ bộ kiểm thử phát hành T077.

### Câu thử lại

- “Tôi đã đặt sân nào?” và “Tuần này tôi có lịch gì?”
- “Báo cáo từ 01/12/2026 đến 26/12/2026” và “Báo cáo từ 01/01/2024 đến 01/01/2025”.
- “Lịch sắp tới” rồi “Hủy đơn này được hoàn bao nhiêu?”. Khi có nhiều đơn, thử “Hủy đơn thứ 2 được hoàn bao nhiêu?”.
- “Hủy giúp tôi”, “Thanh toán luôn” và “Gửi tin nhắn giúp tôi”. Đối chiếu không có thay đổi trước khi xác nhận ở chức năng gốc.

## 26/12/2026 · Vòng đời phiên và chất lượng DuBai 023

### T076 và T077 · Backend

- Chạy Vitest trong `firestore-tests` với Firestore Emulator, project `demo-smashnow` trên cổng riêng. Kết quả 36 bộ, 381/381 ca đạt.
- Lần đầu chạy Deno thiếu hai biến host khiến 30 ca dừng ở bước kiểm tra môi trường và 5 ca bị bỏ qua. Khởi động Auth và Firestore bằng Firebase Emulator cho cùng project demo, chạy `cd supabase/functions && deno test -A ai-search-parse expire-holds delete-account`. Kết quả 241/241, gồm 022, 023, ba vai trò, ledger, xóa tài khoản và thu hồi reservation.
- `bash scripts/qa/dubai-edge/run.sh` chạy hai container Supabase Edge Runtime v1.79.5 trên mạng Docker nội bộ. Handler 023 và AssistantProvider thật nhận GUIDE/QR sau một HTTP countTokens và một generateContent tới server giả. Auth và kho dữ liệu ở ca này dùng fixture. Các ca Firebase chạy riêng. Không sử dụng gateway, Postgres hoặc stack Supabase đang chạy của dự án khác.
- `bash scripts/qa/dubai-local.sh fake` đạt 4/4. Kiểm thử log chặn chuỗi tùy ý, trường ngoài danh sách, mã hỗ trợ và chẩn đoán. Log tách số lần đếm/sinh, thời gian, token và kết quả giới hạn request, thu hồi ledger, xóa dữ liệu, ngắt model. Chỉ áp dụng trong mã nguồn hiện tại, chưa deploy.

### T078 · Kiểm tra có chủ ý với Gemini thật

Chủ dự án xác nhận key thử thuộc gói miễn phí, không gắn thẻ. Không kiểm tra trực tiếp trang thanh toán. Chạy `bash scripts/qa/dubai-local.sh live` bằng câu hỏi công khai và dữ liệu giả. Cả bốn phản hồi đều GENERATED, đúng schema và kết quả mong đợi. Mỗi ca có một lần đếm và một lần sinh, không đổi model hoặc nâng hạn mức.

| Ca | Kết quả | Tổng ms | Tổng token theo usage |
|---|---|---:|---:|
| G1 | GUIDE QR | 1157 | 374 |
| S1 | SEARCH RATING | 5212 | 142 |
| G2 | GUIDE MAP | 3788 | 385 |
| S2 | SEARCH RATING Q12 | 4118 | 141 |

Provider kiểm tra modelVersion đúng `gemini-3.5-flash-lite`, promptTokenCount bằng kết quả đếm trên cùng payload, đầu vào tối đa 4096, tổng token trừ đầu vào tối đa 384 kể cả thinking, thinkingLevel minimal. Cột tổng token bao gồm đầu vào. Đây là số đo handler tại máy, không dùng để tính p95 4G hoặc xác nhận bản production.

### T063, T069 và T070 · Phiên, lịch sử và hạn mức

- Bộ JVM kiểm tra logout, chuyển chế độ, bắt đầu cuộc trò chuyện mới, xóa khi còn writer, thay revision/requestId trong cùng hội thoại, callback parser, lỗi và Flow đến muộn. Khởi động lại chỉ đọc tin đã lưu, không tự parse, poll hoặc thực hiện hành động. Server xử lý UUID đã gửi theo ledger.
- Hook cục bộ chạy khi thoát, đổi tài khoản và khi tài khoản bị xóa kể cả khi bỏ qua hook cần token. Cùng khóa theo UID bảo vệ invalidate, ghi và xóa. Đăng xuất giữ lịch sử để chính UID đó mở lại. Xóa tài khoản không hoạt động dọn file và khóa của đúng UID, không ảnh hưởng tài khoản mới.
- Tách thông báo hết lượt, hết token và giới hạn chung. Tra hạn mức không phản hồi sau 9 giây thì hiển thị trạng thái chưa xác định. FAQ và tìm kiếm cục bộ vẫn sử dụng được. Câu hỏi hết thời gian chờ không tự gửi lại. Thử lại có xác nhận chi phí và requestId mới.
- Galaxy A54 SM-A546E API 34, bản .adminlocal. AssistantGuideFlowTest kiểm tra đóng/mở, tạo lại Activity và đổi mode. AssistantHistoryFlowTest dùng Android Keystore thật. AssistantHistoryRestartTest dùng hai invocation cùng ID fixture và force-stop giữa hai lần, kiểm tra PID khác, conversation mới và xóa khóa sau khi đọc.

### T079 · Phần tự động và điều kiện còn thiếu

- Lần đầu, khi cỡ chữ 150%, bố cục 360dp và chiều cao khả dụng 480dp, ca timeout báo `Clipped composer`. Đưa trạng thái và thao tác thử lại vào vùng cuộn nằm trên ô nhập. Kiểm thử hiển thị cả dòng hạn mức và xác minh có thể cuộn tới nút Thử lại.
- Sau sửa, 15/15 lượt instrumentation trên Galaxy A54 đạt. Bộ chính gồm 8 ca lịch sử, 2 ca giao diện, 1 ca Guest/FAQ. Chạy lại 2 ca giao diện với `-e assistantFontScale 1.5 -e dubaiCapture true` và 2 ca khởi động lại ở tiến trình riêng. Không thay cỡ chữ hệ thống. Đã thu 16 ảnh fixture cho 360dp và 600dp, sáng/tối, trạng thái trống, chờ, timeout, kết quả. Bố cục 600dp được tạo bằng Configuration trên A54.
- Kiểm tra tự động kích cỡ vùng chạm 48dp, biểu tượng, nhãn và trạng thái. Chưa nghiệm thu TalkBack bằng thao tác thật, 5 người lần đầu sử dụng và ít nhất 50 câu trên 4G để tính p95 ≤10 giây. Chưa đóng T079. Không dùng kết quả Wi-Fi hoặc các câu Gemini chạy trên máy tính để thay thế.

### T077 · Kết quả Android cuối

Kiểm tra CPU trước từng lượt Gradle. Lượt cuối còn 66–69% CPU rảnh, khoảng 6 GB RAM khả dụng. Chạy `./gradlew --offline --no-daemon --max-workers=1 --build-cache testDebugUnitTest assembleDebug lint --continue` giới hạn 2 CPU. Sau khi sửa lỗi biến modes trong fixture và build lại bố cục mới, BUILD SUCCESSFUL trong 7 phút 8 giây. 320 bộ JVM, 2007/2007 ca đạt, không bỏ qua. Lint toàn dự án 0 lỗi, 941 cảnh báo. Tăng một cảnh báo NestedWeights trong fragment_assistant.xml do bố cục dành chỗ cho ô nhập. Chưa đo chi phí đo lại layout. Không tắt cảnh báo.

## 26/12/2026 · T073, T074 và phần tự động T079

**T073 và T074 đạt theo kiểm thử tích hợp cục bộ.** Xem [lệnh chạy và điều kiện kiểm thử](quickstart.md). ADB không có điện thoại ở lượt này. Dùng AVD tạm Android 14 API 34 x86_64 và APK lưu trữ .adminlocal, không bật Firebase. Manifest chính vẫn cho phép sao lưu, trỏ tới backup_rules và data_extraction_rules. Cả chính sách cũ, cloud-backup và device-transfer đều loại riêng no_backup/assistant. Không thay đổi quy tắc của tính năng khác.

| Chạy trên một AVD mới | Kết quả |
|---|---|
| AssistantHistoryFlowTest | 9/9. Android Keystore, A→B→A, mất khóa, hỏng dữ liệu, rollback, giới hạn lịch sử, hai repository cùng ghi/xóa, xóa lỗi rồi thử lại, xóa tài khoản không hoạt động và hành động cũ |
| AssistantHistoryRestartTest | 2/2. Hai tiến trình khác PID, cùng UID thử, conversation mới và dọn khóa |
| LocalTransport is_device_transfer=false | 3/3. Ghi mẫu, gỡ và cài lại, khôi phục thành công với restoreFinished 0 |
| LocalTransport is_device_transfer=true | 3/3. Lặp lại với UID thử khác và restoreFinished 0 |

Tổng 17/17 lượt, script kết thúc mã 0. Mỗi lần cài lại trước restore đều không có tệp đối chứng, lịch sử, khóa hoặc phụ bản. Sau restore, tệp đối chứng trong filesDir có đúng UUID, còn history.enc, .new, .bak và alias Keystore vẫn vắng mặt. Repository đọc danh sách rỗng. Đây là kiểm thử chính sách bằng Android Backup Manager trên LocalTransport. Không đăng nhập Google Drive, không di chuyển giữa hai máy vật lý và chưa chạy riêng Android 10–11.

Ca mở hành động cũ dùng repository mã hóa và ViewModel thật với reader kiểm soát được kết quả. Khi tải không phát lại parse hoặc tự kiểm tra điều hướng. Lần bấm đầu bị từ chối và không phát sự kiện, lần sau kiểm tra lại thành công mới mở đúng sân. Không phát sinh tin nhắn mới. Các ca A54 trước đó vẫn là bằng chứng trên máy thật cho bản trước.

**T079 vẫn mở.** Bộ Python chạy bằng `python3 -m unittest discover -s scripts/qa -p 'test_dubai*.py'` đạt 18/18, gồm 4 ca mới chấm ngưỡng và kiểm tra CSV. Đây là kiểm thử công cụ, chưa thu mẫu 4G, biên bản 5 người mới hay TalkBack. Không dùng mẫu giả để nghiệm thu.
