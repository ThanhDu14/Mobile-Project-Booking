# Log AI: Đặc tả trợ lý AI xuyên suốt app

| Trường | Nội dung |
|---|---|
| Ngày | 2026-12-05 |
| Người thực hiện | Nhóm dự án với Codex |
| Nhánh | feature/023-ai-chatbot |
| Công cụ | OpenAI Codex |
| Mục đích | Áp dụng Spec Kit để viết đặc tả feature 023 trước khi triển khai |

## Yêu cầu đã dùng

Người dùng muốn một AI Chatbot mới, mở bằng icon xuyên suốt app, giải thích cách dùng, hỗ trợ người chơi đặt sân và báo cáo đã đặt sân nào; yêu cầu viết specs trước.

## Nội dung đã tạo

- `specs/023-ai-chatbot/spec.md`: 5 user story, ngoại lệ, 33 yêu cầu chức năng, thực thể, 11 tiêu chí thành công và giả định phạm vi sau bổ sung nút hành động và rà soát phạm vi/token.
- `specs/023-ai-chatbot/checklists/requirements.md`: kiểm tra chất lượng và ghi chênh lệch với giới hạn AI của constitution.
- Thiết lập feature hiện tại cho các bước Spec Kit tiếp theo; giữ tên nhánh và mã 023 người dùng đã chọn.

## Quyết định và giới hạn

- Phân biệt chatbot nhiều lượt 023 với tìm kiếm AI 022 và chat người dùng 091.
- Chỉ hỗ trợ chuẩn bị và chuyển sang luồng đặt/hủy/thanh toán hiện có; không tự thực hiện giao dịch.
- Tra dữ liệu của tài khoản hiện tại; tổng hợp cần rõ khoảng ngày, trạng thái, tính đầy đủ và không cộng trùng lịch định kỳ.
- Hạn mức, lưu hội thoại trong phiên và khoảng tra cứu mặc định là đề xuất, được ghi rõ để người dùng rà soát.
- Không thay đổi constitution tại bước này; ghi việc cần cập nhật ràng buộc AI trước triển khai.

## Kiểm chứng

Đọc skill `speckit-specify`, resolve mẫu spec bằng script trong repo, đối chiếu constitution, hợp đồng tìm kiếm AI, đặt sân, thanh toán, lịch đặt và điều hướng hiện có. Rà soát từng yêu cầu với các kịch bản nghiệm thu và kiểm tra tài liệu không có placeholder. Chỉ thay đổi tài liệu và cấu hình chọn feature của Spec Kit; chưa triển khai, build, test ứng dụng hay xác nhận đạt các mục tiêu nghiệm thu.

## Bổ sung: nút mở thẳng trang đặt sân

Người dùng muốn trợ lý xử lý yêu cầu cơ sở/sân con/ngày/giờ rồi trả nút trong chat để mở trực tiếp trang đặt. Đối chiếu code cho thấy lưới đã nhận cơ sở/ngày/giờ và cuộn tới giờ, chưa nhận sân con hoặc chọn trước toàn khoảng. Bổ sung US2.9–12, FR-023–025, SC-009 và `feasibility.md`, gồm hợp đồng hành động, kiểm tra đối tượng thật, chọn trước một lần, kiểm tra lại slot/giá và giữ luồng giao dịch hiện có. Chưa sửa mã thực thi.

## Rà soát speckit-clarify: chỉ hỏi về app, hạn chế token

- Người dùng yêu cầu dùng `speckit-clarify` và chỉ cho câu hỏi liên quan app để tránh tốn token. Đọc skill trong repo và chạy prerequisite một lần, kiểm tra không có extension hook.
- Không hỏi thêm vì phạm vi đã được người dùng chỉ rõ; ghi chỉ dẫn trực tiếp trong Clarifications, không tạo câu hỏi/câu trả lời giả. Các mức số bổ sung được đánh dấu đề xuất, không coi là đã được xác nhận riêng.
- Làm rõ câu ngoài phạm vi, câu trộn ý định, phản hồi cố định không cần AI, câu bổ sung theo ngữ cảnh, chống giả chỉ dẫn và khóa lạc đề/gửi dồn. Không cam kết mọi câu lạc đề đều được nhận diện với 0 token.
- Bổ sung giới hạn một lời gọi/câu, đầu vào/đầu ra/ngữ cảnh/token mỗi ngày, dùng lại ý định trong phiên, kiểm tra lại dữ liệu nghiệp vụ và số liệu không chứa nội dung riêng tư. Mặc định khách chỉ dùng hướng dẫn có sẵn, muốn gửi tự do cần đăng nhập.
- Ghi kết quả rà soát theo nhóm Spec Kit và 44 tình huống tại `specs/023-ai-chatbot/clarification-review.md`. Checklist được đánh giá lại, giữ nguyên 20/20 mục; chênh lệch constitution và thiết kế ngân sách toàn dịch vụ chuyển sang plan.
- Chỉ kiểm tra tính nhất quán tài liệu, ID yêu cầu, liên kết và định dạng. Chưa thêm bộ lọc chạy thật, chưa gọi nhà cung cấp, chưa test ứng dụng hoặc đo mức token thực tế.

## Clarify tiếp tục — quyết định lưu lịch sử

Người dùng chọn A: lưu lịch sử trên thiết bị theo tài khoản, có nút xóa. Đã thay quy định chỉ lưu trong phiên tại US5/FR-017, bổ sung thực thể lịch sử cục bộ và nghiệm thu: mở lại app, tách tài khoản, xóa lịch sử, phản hồi chờ, xóa tài khoản, không sao lưu đám mây. Giới hạn 50 tin mỗi tài khoản là mặc định đề xuất; giới hạn 6 tin gửi AI không thay đổi. Không tạo cơ chế lưu thật tại bước đặc tả. Checklist được rà soát lại, giữ nguyên 20/20 mục.

## Clarify câu 2 — xử lý lạc đề lặp lại

Người dùng chọn A: sau 3 câu lạc đề liên tiếp trong vòng 5 phút, khóa gửi tự do trong 5 phút; vẫn dùng được hướng dẫn và nút chức năng. Ghi đáp án vào Clarifications, làm rõ US5.5 khóa ngay sau kết quả câu thứ ba, không đợi câu thứ tư; chức năng khác không gỡ khóa sớm. Cập nhật Assumptions để không còn coi quyết định này là mặc định chưa xác nhận. Rà soát checklist giữ 20/20; chưa sửa mã thực thi.

## Clarify câu 3 — phạm vi vai trò hiện tại

Người dùng chọn A và nhấn mạnh “hiện tại”: chỉ chế độ người chơi; chủ sân/admin chuyển về chế độ người chơi thì dùng được. Đã ghi vào Clarifications, FR-001 và Assumptions; chặn dữ liệu quản lý và phản hồi cũ khi chuyển chế độ. Không diễn giải đây là giới hạn vĩnh viễn; mở rộng vai trò cần đặc tả sau. Rà soát checklist giữ 20/20; chưa sửa mã thực thi.

## Clarify câu 4 — số lượt AI mỗi ngày

Người dùng chọn A: tối đa 20 lượt AI/người/ngày, làm mới 00:00 giờ Việt Nam; không tính hướng dẫn cố định và nút chức năng. Ghi vào Clarifications, bỏ 20 lượt/ngày khỏi danh sách mặc định chưa xác nhận, giữ FR-019/030 nhất quán. Trần token là đề xuất riêng, không suy diễn việc chọn A thành xác nhận mọi ngưỡng kỹ thuật. Rà soát checklist giữ 20/20; chưa sửa mã thực thi.

## Clarify câu 5 — khách chưa đăng nhập

Người dùng chọn A: khách xem hướng dẫn bằng nút chọn có sẵn, đăng nhập để chat tự do hoặc dùng AI. Ghi vào Clarifications/Assumptions, đối chiếu US1.2, FR-006/031 và ca 42. Khách không gọi nhà cung cấp AI, không tra lịch cá nhân. Hoàn tất 5/5 câu clarify; checklist 20/20, không thay checkbox hoặc nội dung checklist. Báo cáo nêu rõ ghi chú cũ của checklist về lưu trong phiên/20 lượt chưa xác nhận đã được thay thế bởi spec sau clarify. Kiểm tra ID, liên kết, số câu hỏi và định dạng tài liệu; chưa build/test app hoặc đo token thực tế. Bước sau là speckit-plan, xử lý constitution và các cấu hình kỹ thuật còn là đề xuất.

## speckit-plan — thiết kế Phase 0/1

Người dùng yêu cầu speckit-plan. Đọc skill, chạy setup-plan, đọc constitution và source; dùng research agent theo yêu cầu rõ trong skill để rà provider/budget và review thiết kế. Kiểm tra tài liệu Google/Android chính thức, không đọc secrets hoặc gọi model thật.

Đã tạo plan.md, research.md, data-model.md, contracts/assistant-api.md, contracts/navigation-and-ui.md và quickstart.md. Giữ parser JSON trong ai-search-parse, dùng domain repositories Kotlin đọc dữ liệu và dựng phản hồi theo mẫu, vì vậy không sửa constitution/không tạo endpoint LLM mới. Bổ sung feature link vào docs/features/02-court-search/README.md.

Làm rõ spec: một generation/câu, có tối đa một count-only preflight; bước đếm không sinh nội dung/trừ lượtAI, vẫn có rate/deadline. Không gửi nguyên transcript; chỉ typed state/canonical task fields an toàn. Không suy diễn các thay đổi kỹ thuật này thành câu trả lời clarify mới.

Review phát hiện và đã sửa: quyết định xung đột selection trước apply/consume, không tin regex có thể loại mọi PII, fence chặn worker tới muộn sau reclaim ngân sách, và tính OFF_TOPIC từ model đúng một lần vào streak. Scope private/history/defaults giữ các quyết định đã chốt.

Kiểm tra tài liệu: ID/5 câu clarify, cấu trúc mẫu, liên kết nội bộ, không placeholder và whitespace; checklist hiện21/21 sau bổ sung coverageFR026–033 và sửa ghi chú cũ. Không build/test ứng dụng vì không sửa mã thực thi, không deploy/commit/push. Chưa tạo tasks.md; bước sau speckit-tasks.

## speckit-tasks — phân rã công việc triển khai

Người dùng yêu cầu speckit-tasks. Đọc skill/mẫu, chạy setup-tasks, đối chiếu spec, plan, data model, research, contracts, quickstart và constitution; không có extension hook. Tạo tasks.md gồm 79 task trong 8 phase, tất cả chưa check: Setup 3, Foundation 16, US1 11, US2 12, US3 10, US4 7, US5 13 và Polish 7. Có 19 task đánh dấu [P] với điều kiện prerequisite đã xong và file khác nhau.

Mỗi story có mục tiêu và kiểm thử độc lập, paths dự kiến, test trước implementation, dependency graph, parallel examples và MVP strategy. Bao phủ history riêng tư, user/global budget race và fencing, generated OFF_TOPIC đếm đúng một lần, chọn trước toàn khoảng và hỏi xung đột trước apply, query own uid, capped reports, policy read-only và hồi quy 022. Capability model là release gate, không đánh dấu xong nếu thiếu cấu hình hoặc chưa đạt. Không tạo agent, chạy build, gọi AI, triển khai code hoặc deploy ở bước này.

Kiểm tra số task, ID liên tục, checkbox, story label, path, mapping FR/SC, linked artifacts và whitespace. Cập nhật spec/plan/feature index ghi đã có tasks nhưng feature chưa triển khai. Bước tiếp theo đề xuất speckit-analyze để rà tính nhất quán trước implementation.

## Remediation analyze và chuẩn bị commit Spec Kit

Người dùng cho phép sửa 4 điểm analyze và yêu cầu khoảng 4–5 commit. Đã sửa tài liệu: route041 venue-only fail-closed, revision/currentRequestId xuyên pipeline, env/server/capability AND và min caps, TOTAL theo quote đúng court/window trước voucher. Thêm priceConstraint vào action để thẻ lịch sử kiểm tra lại đúng ngân sách, explicit click mở revision mới. Không thay đổi 5 câu trả lời clarify.

Đã thêm 2 task định kỳ, đánh lại số:81task,20[P], shared26/US1=11/US2=14/US3=10/US4=7/US5=13; tất cả chưa check. Rà cấu trúc/ID, đường dẫn/link, JSON examples, checklist21/21, whitespace và đối chiếu 4 phát hiện; ghi kết quả ở specs/023-ai-chatbot/analysis-review.md. Không phát hiện CRITICAL/HIGH còn mở trong tài liệu sau sửa, chưa kiểm chứng runtime.

Chia tài liệu theo 5 nhóm commit: đặc tả và phạm vi; research/plan/data model; API/navigation contracts; tasks/quickstart; review/feature index/AI log. Chỉ stage paths liên quan023, giữ riêng docs/reports/presentation/. Không push, không thêm secrets, không sửa source/constitution, không chạy build/test app cho thay đổi tài liệu.

## Xử lý A4/A5 sau analyze tiếp theo

Người dùng yêu cầu xử lý hai lỗi MEDIUM mới. Đã chỉnh spec/plan/data-model/contracts/tasks/research/quickstart và báo cáo/checklist: tách payloadDigest dùng cho identity khỏi semanticCacheKey không chứa UUID/revision; cache hit vẫn qua guard và tạo envelope mới với metadata/usage hiện tại. Không tái dùng dữ liệu nghiệp vụ hoặc response cũ.

Làm rõ history operation gate Singleton theo uid cho load/append/clear/key và accepted epoch/revision transition; clear pending/failure barrier, không re-enter Mutex hoặc lồng khóa hai tài khoản, không báo thành công trước khi xóa hoàn tất. Bổ sung ca ghi đang chạy/hai writer/hai repository/rollback/delete failure/retry/cancellation trong tasks hiện có. Không đổi task IDs, vẫn81task/20[P],33FR/11SC và5câu clarify.

Chỉ sửa tài liệu thiết kế; kiểm tra cấu trúc/IDs/link/JSON/whitespace và độ phủ hai quyết định, chưa viết source hoặc chạy test ứng dụng/model. Các commit đã có giữ nguyên; không tạo commit mới hoặc push trong lần chỉnh này. Tài liệu thuyết trình vẫn giữ riêng.

## Implement — milestone 1: input, phạm vi và cấu hình

Đã commit tài liệu A4/A5 ở7a707b43, bắt đầu implement theo skill; checklist21/21. Người dùng cho phép làm trước phần chưa cần điện thoại; ADB hiện không có thiết bị, phần test máy thật chờ sau. Không đánh dấu release gate/DoD đã đạt.

Tạo fixture44ca mô tả, cấu hình mẫu không secret, request/parse validators, scope/canonicalization allowlist và config env/server/capability AND/min caps/fail-closed. Không nối endpoint022 ở milestone này. Deno test đỏ vì thiếu module trước khi code; sau implementation7test scope/config qua, gồm Unicode/code-point, từ chối transcript/uid/ID giả, lạc đề/mixed/follow-up và config sai kiểu. Không gọi provider thật. Hoàn tất T002/T005/T006/T010; các phần còn lại vẫn chưa check.

## Implement — milestone 2: ledger, ngân sách và semantic cache

17Deno tests scope/config/budget/request/cache qua bằng fake Firestore, gồm tranh chấp optimistic hai thiết bị/tài khoản, cap user/global,5generation và10message/phút, hoàn reservation trước dispatch, usage không rõ sau dispatch tính một lần, ngàyVN, fence reclaim/config change và khóa off-topic generated/fixed đúng một lần. Cache identity khác semantic key, lookup đúng uid/conversation/day/context/config và chỉ trả value intent, không response cũ. Model chưa được gọi.

Bổ sung index equality cho cache ledger; các helper reserve/count/dispatch/settle độc lập đường022, provider call nằm ngoài callback transaction. Hoàn tất T007/T008/T011/T012 ở mức module và test tương ứng; endpoint/auth integration/rules/local services còn ở task sau. Kotlin contract test cũng đã đi từ đỏ (chưa có class) sang xanh, phần models/ports được lưu ở milestone tiếp theo.

## Implement — milestone 3: domain contracts và operation gate

Tạo Kotlin DTO/context/typed action/ports, correlation guard và Unicode input validation, merge patch giữ điều kiện cũ. Tạo gate Singleton theo uid tuần tự clear/write/revision; khóa clear thất bại chỉ mở sau retry thành công, chặn re-entry và giữ phiên giữa các instance. 6JUnit tests qua sau khi chạy đỏ vì chưa có class: correlation, Unicode1000codepoints, merge, clear đang có writer/queued writer, failed clear và đổi revision/account. Không dùng Android Keystore thật ở milestone này; cipher/disk adapter và test thiết bị còn ở task sau. Hoàn tất T004; T063/T067 chưa check do chưa tích hợp persistence/lifecycle thật.

## Implement — milestone 4: endpoint và provider có giới hạn

Dispatch additive ASSISTANT_PARSE/ASSISTANT_USAGE trong function022; parser023 dùng requireUser, catalog public nhỏ, canonical text/context, fixed/cache branches, payload đóng băng trước count/dispatch, provider tối đa1count+1generation, schema-only và không retry/fallback/repair. Poll own uid giới hạn1giây; lỗi/log không chứa prompt/key/order. Model/capability sai làm tắt config023, không đổi policy022. Bổ sung trường hợp “Cách đặt sân” đi hướng dẫn cố định, không nhầm sang task cần AI.

Test đỏ trước module provider/handler; sau sửa42Deno tests qua,4 integration022 được bỏ qua khi chạy không emulator. Bộ4Rules tests mới qua trên demo-smashnow: guest/A/B/admin đều không đọc/sửa assistant counters/ledger/global/config. Không cần sửa Rules vì deny mặc định đã đúng. Dùng Java25 có sẵn cho Firebase CLI và config tạm cổng8180 do8080 có dịch vụ khác, không đổi toolchain repo. Full regression Rules và Deno với emulator đang được chạy riêng; chưa gọi model/project thật, chưa deploy. Hoàn tất T009/T013–T016; tổng feature chưa hoàn tất.

## Implement — milestone 5: lịch sử mã hóa theo tài khoản

Thêm envelope version1, ownerUidHash, AES256-GCM với nonce ngẫu nhiên và account hash làm AAD; AndroidKeyStore riêng uid, không plaintext fallback. Disk ở noBackupFilesDir/assistant/{hash}/history.enc, AtomicFile ghi/rollback, đọc có giới hạn, clear xóa file/sidecar/key. Leaf IO bắt buộc đang giữ gate account chung; repository kiểm tra current uid/correlation và chặn writer cũ khi clear chờ/thất bại. Lịch sử tối đa50tin toàn tài khoản qua nhiều conversation, redact email/phone/OTP/credentials và giới hạn Unicode không cắt surrogate.

14JUnit tests assistant qua (6contract/gate,4history,1crypto,3API). Test history có hai repository, writer đang chạy/queued writer/clear, corrupt data và failed-clear retry. Codec kiểm tra nonce khác nhau, sai account/key và dữ liệu hỏng. Android Keystore/AtomicFile/backup trên máy thật còn T062/T074, chưa coi fake IO thay bằng chứng thiết bị. Hai Gradle build chạy chồng đã gây lỗi generated artifact; đã dừng chạy chồng và chạy lại một build thành công. T065–T067 hoàn tất implementation; lifecycle/UI tích hợp còn riêng.

## Implement — milestone 6: Android API adapter và hồi quy đầy đủ

Adapter Supabase023 dùng typed DTO, giữ UUID qua auth refresh, lỗi bounded code, timeout15giây không tự gửi lại; PENDING chỉ poll ASSISTANT_USAGE tối đa3lần cách1giây, không gửi lại text. Reply phải khớp requestId/conversationId/revision kể cả semantic cache hit, usage không truyền uid. Ba unit tests API qua trong tổng14tests assistant; test đỏ trước khi có adapter. T017 hoàn tất.

Full Firestore Rules regression qua trên demo-smashnow; Deno ai-search-parse với Auth/Firestore Emulator46tests qua,0fail/0ignore, gồm4integration022 cũ và additive router mới. T075 hoàn tất. Không gọi provider thật hoặc deploy/push. Nội dung hướng dẫn/presentation đang ở bước test đỏ và chưa ghép UI; không tuyên bố đã có chatbot hoạt động trong app.

## Implement — milestone 7: hướng dẫn cố định và presentation

Thêm guide version assistant-guide-1, updatedAt2026-12-05,10chủ đề/30câu đã duyệt, đối chiếu route/resource010/011/020/021/030/040/050/060/091. Nội dung thanh toán theo màn hiện hành (có sandbox nếu màn chỉ rõ), không dùng FAQ ví cũ; QR check-in khác QR chuyển khoản; không cam kết nguyên nhân lỗi, hiệu lực voucher hay tiền hoàn. Parser không cung cấp prose/actions; renderer tạo text≤600codepoints,≤5cards,≤3actions, nguồn/completeness và formatLongVND/giờVN.

17unit tests assistant qua sau bước đỏ missing classes. Thêm regression xác nhận hướng dẫn QR/mật khẩu không bị cơ chế mask user-input làm mất nghĩa: template assistant được app kiểm soát chỉ mask contact; user text vẫn mask credentials/OTP/QR, business/QR token không đưa vào template. Dữ liệu và mã nguồn guide không có secret. T018/T022/T023 hoàn tất; VM/icon/dialog chưa tích hợp, nên các taskUS1 còn mở. Full Rules trước đó35files/369tests qua, Deno46tests với emulator qua.

## Implement — milestone 8: state machine hội thoại và guard callback

Thêm ViewModel StateFlow/Channel qua domain ports, observer session/mode, local FAQ guest gate, guide/usage/error states, new conversation/clear retry và correlation trước domain read/history/effect. Chỉ UI tuple mới nhất được cập nhật; clear thất bại chặn submit; old request server vẫn settle. Thêm visibility allowlist player graph và test. Chưa gắn Hilt/host/dialog/readers thật nên taskUS1 integration vẫn mở; không mở icon tạm hoặc giả lập dữ liệu trong app chính.

22JUnit tests assistant qua và assembleDebug thành công. Timeout test trước sửa phát hiện15giây đã cancel nhưng phase vẫn SUBMITTING; sửa catch timeout riêng, dùng deadline chung cho parser/read và không tự resend. Guest, out-of-order same-conversation reply, failed-clear retry và visibility đều qua. Lint đang chạy riêng; chưa đánh dấu T077. T020/T026 hoàn tất; T021/T024 và lifecycle còn ca/integration cần bổ sung. validation.md ghi bằng chứng và các giới hạn.

## Implement — milestone 9: giữ đúng số tiền khi canonicalize tiếng Việt

Test mới phát hiện149.000đ bị rút thành149 và1,5triệu chưa giữ đúng đơn vị. Sửa grammar tiền theo nhóm hàng nghìn/thập phân và scale k/nghìn/ngàn/triệu thành nguyênLongVND trước provider;149.000đ và149k cùng ra149000dong,1,5triệu ra1500000dong. Giữ cap0..1tỷ, số không nguyên/sai grammar không được làm tròn hoặc nâng ngân sách. Không đổi policy/contract022 hay gọi model.

Test mới chạy đỏ trước sửa, sau sửa toàn bộ Deno ai-search-parse43tests pass;4emulator022 không chạy trong lượt không emulator này (đã qua trong full46test trước đó). Thay đổi chỉ ở canonicalizer023; không cần chạy lại Rules không đổi.

## Implement — milestone 10: shared fixtures và session transition regression

Hoàn thiện fixture44case với expectedintent/scope/count/generation riêng,21TEXT scope assertions và23scenario metadata, fake single/recurring/two-account data vàclockVN. Kotlin/Deno dùng chung JSON, không coi schema test là44flow runtime đã đạt. Cập nhật case39 theo contract transcript rỗng. Test mới đỏ ở câu không dấu “Tien trong don chua cap nhat”; sửa thành hướng dẫnPAYMENT0provider. Deno44tests pass,4legacy integration không chạy trong lượt không emulator này (đã qua checkpoint46tests). Hoàn tất T001.

Test chuyển account khi writer cũ đang giữ gate phát hiện emailVerified refresh cùnguid hủy activation đang chờ rồi bị lastKey bỏ qua. Sửa distinct uid/role/usable-mode trước collectLatest để refresh không liên quan không cắt activation; mode/role/uid đổi vẫn invalidate. Test đỏ trước sửa, sau sửa assembleDebug và24unit tests assistant qua. LintDebug checkpoint trước sửa logic cuối qua0error/960warning;37warningUnusedResources mới là strings chưa gắnUI. Không suppress cảnh báo, không thay dependency/toolchain.

Tổng10implementation commits theo các milestone (ngoài6commit tài liệu trước đó); số commit không đồng nghĩa feature hoàn tất. Host/icon/DialogFragment/Hilt production readers, search→grid040/041, own reports/policy, lifecycle/cleanup và các quality/device/model/user-study gate còn mở theo tasks.md. ADB vẫn chưa có thiết bị; không deploy/push/gọi AI thật/cài APK. Duy trì AI mặc định tắt. validation.md ghi các kết quả và giới hạn; docs/reports/presentation không stage.

## Device checkpoint — Android Keystore/AtomicFile thật

Người dùng kết nối điện thoại, cho phép gỡ SmashNow cũ/cài bản mới, sau đó tự đăng nhập và vào Người chơi. Đã nhận GalaxyA54 Android14 quaADB. Bản cũ khác khóa ký; đã gỡ/cài theo chỉ dẫn mới, kết thúc khôi phục APK bình thường và gỡ test APK, xác nhận một MainActivity launcher và quan sát Trang chủ player tải dữ liệu. Không chọn tài khoản hoặc nhập credentials thay người dùng.

Thêm runner Application thường, manifest test không FirebaseInitProvider/launcher và flag assistantStorageDeviceTest chỉ tác động debug test rõ ràng; không dependency/module mới. Có thể dùng packageisolated .adminlocal, nhưng lần chạy cuối dùng package chính theo yêu cầu người dùng. Gói test không gọi AI/Firebase backend; SessionManager giả, chỉ uid UUID fixture. Lượt build extra admin-local cũ lỗi reference UI không liên quan; flag storage không kéo phần extra ấy vào compile, không sửa feature khác.

9instrumentation tests qua trên máy thật:7storage tests và2lần chạy process restart riêng. Xác nhận nonce/ciphertext, A→B→A,50tin qua nhiều conversation, corrupt/missingkey, rollbackAtomicFile, clear khi writer đã ghi và queuedwriter/twoinstances, failedclear/retry/sidecar/key cleanup, noBackupFilesDir và gate. Process mới cóPID khác giải mã được file cũ và tạo conversation mới; clear xóa key/file. Sau test không còn file fixture. Default APK build/cài/mở thành công; người dùng đăng nhập thành công.

Cập nhật quickstart/validation với cách chạy và giới hạn, không check toàn T073/T074: backup/transfer, deleteaccount/Hilt lifecycle/actions/UI chưa kiểm chứng. Chưa có icon/chatUI nên không tuyên bố full luồng chatbot/đặt sân/report đã chạy. AI thật giữ tắt; không deploy/push. Commit bổ sung test/bằng chứng ngoài10milestone trước, không ép số commit để báo feature hoàn tất.

## DuBai — user-requested mascot và chat UI

Người dùng yêu cầu thêm icon/khung chat và đặt tên DuBai. Dùng skill imagegen/built-in tạo mascot cầu lông xanh nền alpha, lưu PNG vào drawable-nodpi; prompt và nguồn ghi trong docs/design/assets/dubai-avatar.md. Không key/CLI mới.

Tích hợp dock không che map/grid, DialogFragment full-height, ViewBinding/RecyclerView, Hilt production ports, mascot/header/bot bubbles, FAQ chips, composer, native search/bookings buttons, new-chat/clear-confirm/retry/guest states. Main host ẩn management/auth/modal, unregister listeners khi destroy; context qua activity VM. Native allowlist không URL/transaction, navigation-only reader không bịa số liệu. Serviceoff vẫn xử lý FAQ/shortcut và không gửi parser; UI nói rõ hướng dẫn có sẵn. Clear confirmation mang sessionGeneration, đổi account hủy draft/prompt, callback cũ không được clear tài khoản mới.

TDD missing navigation reader trước code; sau cập nhật27unit tests qua và assembleDebug thành công. LintDebug qua. Đã install-r giữ login và kiểm tra thật trên A54: ownerhidden/playerdock, mở/đóng/back/history, FAQ→Search, typedlichdat→MyBookings, keyboard, cancel-clear, newchat, rotation. Không booking/payment/cancel mutations, không xóa history thật. Screenshot/uid/email không lưu repo; giữ docs/reports/presentation riêng. Người dùng đề nghị tự test, chốt các ca hiện tại và không mở thêm vòng kiểm tra. AI/preselection/report/backend gates còn mở, không deploy/push.

## DuBai — floating circle và yêu cầu Gemini/RAG

Người dùng phản hồi dải nền chữ nhật che ảnh. Đã sửa tận gốc: navhost trongFrameLayout, launcher wrap-content nền trong suốt nổi bottom-end; nút56dp/corner28dp mặc định chỉ cóavatar, chạm lần đầu hiện nhãn DuBai/caption, lần hai mởchat, đổi màn/đóng chat trở vềtròn. Thay yêu cầu cũ về reserved dock bằng chỉ dẫn mới của người dùng. Builddebug qua, install-r giữlogin; xác nhận trênA54 circle158×158px, không códải đen, firsttap label/secondtapchat đều đúng. Không chạy lại toàn suite/lint cho thay đổi layout nhỏ.

Người dùng muốn LLM/RAG hiểu app và chọn Gemini trênserver. Đã giải thích bảncũ chỉintentparser/FAQ, chưaanswerRAG. CLI secretslist xác nhận GEMINI_API_KEY có sẵn, chỉ inname khônggiátrị, không yêu cầu key mới. Thêm retrieval module/corpus publicapp vàtest đỏ missingmodule→xanh1test, chưa nối handler/provider hoặc bậtAI. rag-amendment.md ghi schemaanswer/citation, sourcecurrentuid, scope/PII/budget/cache và các bước cònthiếu. Không tuyênbố LLM/RAG đãhoàn tất; khôngdeploy/gọi modelthật.

## Ngày 26/12/2026 · Đối chiếu V1 với DuBai V2.3

Lê Quốc Hưng dùng Codex kiểm tra lại 44 dòng mở theo [task gốc](../../specs/023-ai-chatbot/tasks.md). Đã thêm kiểm thử giá tổng buổi, quyền đọc lịch, ghi lịch sử thất bại, khóa lạc đề và quyết toán yêu cầu đến muộn. Cập nhật quickstart, hợp đồng và hướng dẫn theo V2.3. [Biên bản FR-001–033 và SC-001–011](../../specs/023-ai-chatbot/validation.md#v23-023) ghi lý do giữ lại từng nhóm task.

- Đạt 144/144 ca JVM trong `feature.assistant`, 7/7 ca lưu trữ và 2/2 ca khởi động lại trên Galaxy A54, 4/4 ca quyền đọc đơn, 77/77 Deno và 9/9 ca DuBai khi dọn dữ liệu hoặc xóa tài khoản trên Emulator.
- Chốt thêm T031, T046, T062, T064, T071, T080 và T081. Tổng 54/91, còn 37. Không gọi Gemini thật, không thay đổi production. Chưa đủ bằng chứng đóng toàn bộ 023 hoặc 121/T051, T052.
