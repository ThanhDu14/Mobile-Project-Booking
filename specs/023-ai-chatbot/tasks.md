# Tasks: Trợ lý AI xuyên suốt SmashNow (023)

**Branch**: `feature/023-ai-chatbot` · **Created**: 2026-12-05

**Input**: [plan](plan.md), [spec](spec.md), [research](research.md), [data model](data-model.md), [API contract](contracts/assistant-api.md), [UI/navigation contract](contracts/navigation-and-ui.md), [quickstart](quickstart.md).

**Tests**: Có task kiểm thử vì spec/constitution yêu cầu logic nghiệp vụ, phân quyền, ngân sách/concurrency và hồi quy đặt sân. Viết test hành vi trước implementation tương ứng, xác nhận fail vì hành vi chưa có; chỉ fake/emulator/local cho tự động, không dùng model/project thật.

**Format**: `- [ ] Tnnn [P?] [USn?] mô tả + đường dẫn`. Mọi task ban đầu chưa hoàn thành. `[P]` chỉ cho tác vụ file khác, sau khi prerequisite đã xong; không yêu cầu chạy agent tự động. Đường dẫn từ repo root, file mới là đích dự kiến; không thêm module/thư viện hoặc đổi contract 022.

**Scope**: Đây là danh sách công việc, không phải đã triển khai. 20 lượt/ngày và 5 quyết định clarify giữ nguyên; token/model capability là cấu hình kỹ thuật và release gate trong plan. Không tự commit/push/deploy khi chỉ tạo tasks.

## Phase 1: Setup — fixtures và điểm tích hợp

**Goal**: Chuẩn bị fixture giả và các interface dùng chung, không nâng toolchain hoặc thêm thư viện.

**Independent Test**: Fixture không chứa PII thật; contract fake có thể chạy mà không Firebase/model thật.

- [X] T001 Tạo fixture 44 ca phạm vi từ clarification-review, hai uid giả, clock qua nửa đêm, venue trùng tên và lịch thường/định kỳ trong `scripts/testdata/assistant/cases.json`; tách expected intent/count/generate để chạy chung Kotlin và Deno.
- [X] T002 [P] Ghi cấu hình mẫu không chứa secret trong `supabase/functions/ai-search-parse/.env.assistant.example`: AI_CHAT_ENABLED=false, model bắt buộc, cap user 20 lượt/20k token và global 200 lượt/200k token, input 4096/output 384; hướng dẫn secret digest/key chỉ qua secret store; fixture runtime config mặc định enabled=false, approvedModelId/configVersion/caps rõ, không tự bật server doc khi khởi động.
- [x] T003 Khai báo port parser/history/readers và host/navigator trong `app/src/main/java/com/example/booking_app/feature/assistant/domain/AssistantPorts.kt`, `app/src/main/java/com/example/booking_app/core/assistant/AssistantHost.kt`, `app/src/main/java/com/example/booking_app/core/assistant/AssistantNavigator.kt`; sealed action types và fake bindings dùng được ở các story, không import UI/data xuyên feature.

**Checkpoint**: Hoàn thành và kiểm tra các hành vi của phase; chưa vượt qua checkpoint thì không coi tích hợp phase đã xong.

## Phase 2: Foundational — contract, phạm vi, ngân sách và parser

**Goal**: Hoàn thành nền tảng dùng chung trước khi tích hợp story; giữ execution 022 nguyên trạng.

**Independent Test**: Fake provider chứng minh fixed=0 calls, count≤1/generate≤1, reservation đồng thời không vượt cap, không lộ dữ liệu.

- [X] T004 Tạo models shared trong `app/src/main/java/com/example/booking_app/feature/assistant/domain/AssistantModels.kt`: `uid: String?`, `mode: PLAYER`, `conversationId: UUID`, `epoch: Long`, phase `IDLE|SUBMITTING|READING|READY|FAILED`; IntentPatch gồm “guideTopic?, venueQuery?, courtLabel?, districtId?, date ISO?, start/end HHmm?, priceMin/Max VND?, amenityIds[], sort?, period?, missingField?” và priceUnit HOUR/TOTAL/UNKNOWN đúng data-model §1/3, không business ID/role/URL từ model. Thêm bookingMode SINGLE/RECURRING/UNKNOWN, currentRequestId và contextRevision không âm; revision tăng khi đổi nhu cầu, không chỉ khi đổi phiên.
- [X] T005 [P] Viết test scope/canonicalization trước implementation trong `supabase/functions/ai-search-parse/assistant-scope.test.ts`: lạc đề rõ, mixed intent, không dấu, câu bổ sung theo pendingField, unknown name/PII/OTP/QR sentinel, recentTaskMessages không rỗng và không dùng tên app làm bằng chứng hợp lệ.
- [X] T006 Triển khai scope/canonicalizer trong `supabase/functions/_shared/assistant-scope.ts`: text “1–1.000 ký tự Unicode sau trim”, body 16KiB, transcript rỗng, allowlist task grammar/catalog public; phần chưa chắc an toàn trả UNCLEAR/chips, fixed branch không gọi count hoặc generation.
- [X] T007 [P] Viết test budget race/caps/day rollover trong `supabase/functions/ai-search-parse/assistant-budget.test.ts`:20 lượt/ngày,5 generation/phút,10 tin/phút,20k token/user và 200k token/global,200 global turn; reserve callback retry không gọi provider, ngày VN không tin client. Thêm config matrix tests tại `supabase/functions/ai-search-parse/assistant-config.test.ts`: env/doc/capability AND, min caps, missing/malformed/model mismatch fail closed và không reset usage.
- [X] T008 [P] Viết test ledger/fencing/settlement trong `supabase/functions/ai-search-parse/assistant-request.test.ts`: duplicate cùng/different digest, crash COUNTING/DISPATCHED, late worker sau reclaim, usage thiếu và OFF_TOPIC generated tăng streak đúng một lần. Kiểm tra ledger bind conversationId/contextRevision, UUID cũ khác correlation bị409; config version đổi sau count thì không DISPATCHED, reservation hoàn theo fence. Thêm `supabase/functions/ai-search-parse/assistant-cache.test.ts`: UUID/revision mới nhưng nghĩa không đổi hit cache0count/0generate, envelope metadata mới; cùng UUID khác revision409, context/day/conversation/config/quyền khác miss, lỗi/UNCLEAR/OFF_TOPIC không cache.
- [X] T009 [P] Viết test client deny cho user usage/control/requests và global budget/config trong `firestore-tests/test/assistant-security.test.ts`; test account A/B và admin không được sửa counters để vượt cap, không nới quyền booking hiện có.
- [X] T010 Tạo cấu hình/schema server trong `supabase/functions/_shared/assistant-config.ts` và `supabase/functions/_shared/assistant-models.ts`: enum/patch/template allowlist, errors an toàn; tách 023 khỏi limit 10, fallback và AI_UNLIMITED_UIDS của 022; capability/config thiếu thì AI tắt. Chuẩn hóa approvedModelId/capability binding và effectiveConfigVersion; envEnabled AND serverEnabled AND verifiedCapability, caps=min(env,server,trần), đọcdoc lỗi giữ AI tắt.
- [X] T011 Triển khai reservation user/global trong `supabase/functions/_shared/assistant-budget.ts`: dành 4.480 token và1 reservedTurn, count xong thu hẹp exactInput+384, dispatch chốt lượt; scope lock3 câu/5 phút khóa 5 phút, invalid/error/unclear không tăng; lookup cache không né rate. Reserve/DISPATCHED transaction xác minh effectiveConfigVersion mới nhất; config thay sau count hủy pre-dispatch, không retry, đã DISPATCHED vẫn settle thận trọng.
- [X] T012 Triển khai ledger/state machine trong `supabase/functions/_shared/assistant-budget.ts` (ledger cùng module transaction): UUID+HMAC payload/context/version digest, request mới tối đa 100/user/day, CAS leaseVersion/state/deadline trước COUNTED/DISPATCHED; callback transaction không có external call, unknown generation không hoàn theo TTL. Tạo semanticCacheKey tách payloadDigest theo data-model §11 trong `supabase/functions/_shared/assistant-cache.ts`; ledger thêm cacheableSuccess/semantic key, lookup đúng uid/key limit1, index cần thiết ở `firestore.indexes.json`, không scan toàn ledger. Giữ request identity ổn định với snapshot khi config đổi.
- [X] T013 [P] Viết fake-provider contract tests trong `supabase/functions/ai-search-parse/assistant-provider.test.ts`: exact counted payload bất biến, input 4096/output 384 gồm thinking, count fail không generate/không trừ lượt, metadata sai ngắt model, no retry/fallback/tool/repair và không log prompt/key. Assert kill/version change giữa count/dispatch ngăn generation; model/payload đã đếm không bị thay sau preflight.
- [X] T014 Tạo adapter Gemini riêng 023 trong `supabase/functions/ai-search-parse/assistant-provider.ts` trả parsed/usage/finishReason/modelVersion; một count-only rồi một generation, candidateCount=1, count bao phủ system/schema, validate JSON/enum/giới hạn, giữ reservation nếu usage không tin cậy.
- [X] T015 Thêm dispatch additive ASSISTANT_PARSE/ASSISTANT_USAGE trong `supabase/functions/ai-search-parse/assistant-handler.ts` và `supabase/functions/ai-search-parse/handler.ts`: requireUser trước xử lý, auth account locked/deleting, fixed/cache paths, polling1lần/giây và no provider ở usage, error envelope không raw exception; các action022 không đổi. Echo conversationId/contextRevision cho mọi status, dùng chúng trong request digest; không coi revision client là quyền. Cache hit tạo envelope mới theo UUID/conversationId/revision và usage/serverNow mới; không trả nguyên cached response, vẫn qua auth/rate/lock và ghi ledger FIXED_DONE/INTENT_CACHE_HIT cho request mới.
- [X] T016 Xác minh deny-by-default cho các path mới tại `firestore.rules`; chỉ thêm deny tường minh nếu wildcard hiện có cho phép, tuyệt đối không mở read/write client. Chạy test assistant-security trên Emulator và giữ regression Rules hiện có.
- [X] T017 Tạo DTO/Supabase adapter trong `app/src/main/java/com/example/booking_app/feature/assistant/data/SupabaseAssistantApi.kt`: UUID requestId giữ qua auth refresh, không auto resend khi timeout, usage poll tối đa3 lần, không uid authority trong body; map error/status, typed context và recentTaskMessages=[]. DTO mang conversationId/contextRevision; trả result có correlation để coordinator bỏ toàn bộ callback cũ trước render/history/effect. Test/deserialize cache response metadata mới phải qua correlation guard; không tự ghép metadata cũ từ local cache hoặc bỏ bước refresh dữ liệu nguồn.
- [X] T018 Tạo presentation contract và renderer nền trong `app/src/main/java/com/example/booking_app/feature/assistant/domain/AssistantPresentation.kt`: “text ≤600 ký tự, ≤5 card, ≤3 typed actions”, checkedAt/sourceVersion/complete; không nhận prose/label/URL tự do từ model, Long VND và timezoneVN.
- [X] T019 Gắn Hilt production/fake ports trong `app/src/main/java/com/example/booking_app/feature/assistant/di/AssistantModule.kt`; fake model độc lập network, server AI mặc định tắt; xác nhận không dependency/module mới và domain-only imports.

**Checkpoint**: Hoàn thành và kiểm tra các hành vi của phase; chưa vượt qua checkpoint thì không coi tích hợp phase đã xong.

## Phase 3: US1 — Mở trợ lý và hướng dẫn app (P1, MVP)

**Goal**: Icon nhất quán, guest FAQ, người đăng nhập hỏi cách dùng và nhận nút đúng chức năng; giữ trạng thái màn dưới.

**Independent Test**: Từ home/search/map/account mở/đóng trợ lý, kiểm tra guest/login/mode và30 câu FAQ; không cần đơn đặt sân.

- [X] T020 [P] [US1] Viết tests scope/guide/visibility trong `app/src/test/java/com/example/booking_app/feature/assistant/AssistantGuideTest.kt`:30 câu đã duyệt, lạc đề fixed0 AI, guide chưa biết không bịa, guest chỉ buttons, owner/admin chỉ dùng ở player mode.
- [x] T021 [P] [US1] Viết VM interaction tests trong `app/src/test/java/com/example/booking_app/feature/assistant/AssistantViewModelGuideTest.kt`:4 trạng thái, auth thành công/thất bại, request đang chờ, close/open, message roles và no direct datasource. Test Q10→Q3 cùng epoch và chip ngày đổi trong lúc parser/domain-read đang chạy: success/error cũ không đổi UI/context/history.
- [X] T022 [US1] Đối chiếu source app hiện hành và tạo guide versioned trong `app/src/main/assets/assistant/guides.vi.json` cùng `app/src/main/res/values/strings_assistant.xml`: đặt sân, QR, liên hệ chủ sân, login/map/payment issue, source/updatedAt; không FAQ ví giả lập cũ.
- [X] T023 [US1] Triển khai guide repository/renderer trong `app/src/main/java/com/example/booking_app/feature/assistant/data/AssetAssistantGuideRepository.kt` và `app/src/main/java/com/example/booking_app/feature/assistant/domain/GuideAssistantUseCase.kt`; fixed greetings/refusal, một câu hỏi làm rõ/lượt, ba chip chức năng khi thiếu context.
- [X] T024 [US1] Tạo `app/src/main/java/com/example/booking_app/feature/assistant/ui/AssistantViewModel.kt` với StateFlow/Channel, gọi port/usecase thay vì Firebase; điều phối guide intents và giữ working session/epoch, history dùng port chưa phụ thuộc storageUS5. Coordinator tăng contextRevision khi send/chip/đối tượng đổi; chỉ áp dụng tuple uid/epoch/conversationId/contextRevision/currentRequestId khớp, kể cả callback lỗi.
- [X] T025 [US1] Tạo DialogFragment và message/card/chip adapters trong `app/src/main/java/com/example/booking_app/feature/assistant/ui/AssistantFragment.kt`, `app/src/main/java/com/example/booking_app/feature/assistant/ui/AssistantMessageAdapter.kt`, `app/src/main/res/layout/fragment_assistant.xml`, `app/src/main/res/layout/item_assistant_message.xml`; XML/ViewBinding, đủ loading/content/empty/error, label/icon resources,48dp, sáng/tối.
- [X] T026 [US1] Tạo visibility policy trong `app/src/main/java/com/example/booking_app/core/assistant/AssistantVisibilityPolicy.kt`: hiện ở các destination player củaUS1, ẩn auth/OTP/QR/confirm/assistant/management; close và epoch invalidate khi mode đổi, không dựa appRole để lộ màn quản lý.
- [X] T027 [US1] Triển khai guide/search/list navigation allowlist cơ bản trong `app/src/main/java/com/example/booking_app/core/assistant/DefaultAssistantNavigator.kt` và `app/src/main/res/navigation/nav_main.xml`; full-height dialog giữ màn dưới, Back đóng dialog, không URL tùy ý hoặc action riêng graph030.
- [X] T028 [US1] Tích hợp vùng icon dành riêng tại `app/src/main/res/layout/activity_main.xml` và host trong `app/src/main/java/com/example/booking_app/MainActivity.kt`; chừa vùng map/lưới/nút chính, dùng interface core, không listener dư và không mất scroll/filter/hold timer.
- [X] T029 [US1] Kết nối guide/error/login actions vào `app/src/main/java/com/example/booking_app/feature/assistant/ui/AssistantViewModel.kt` và `app/src/main/java/com/example/booking_app/feature/assistant/ui/AssistantFragment.kt`; action chưa có dữ liệu dẫn tới picker/màn gốc, không tự chọn booking/owner.
- [X] T030 [US1] Chạy và bổ sung Espresso guest/FAQ/backstack/mode trong `app/src/androidTest/java/com/example/booking_app/feature/assistant/AssistantGuideFlowTest.kt`; xác nhận criteriaUS1 và ghi minh chứng MVP tại `specs/023-ai-chatbot/validation.md`, chưa đánh dấu toàn feature hoàn tất. [Kết quả A54](validation.md#t030-a54).

**Checkpoint**: Hoàn thành và kiểm tra các hành vi của phase; chưa vượt qua checkpoint thì không coi tích hợp phase đã xong.

## Phase 4: US2 — Hội thoại tìm sân và mở lưới chọn sẵn (P1)

**Goal**: Giữ điều kiện qua nhiều lượt và mở đúng venue/court/date/window từ nút chat, không giữ chỗ tự động.

**Independent Test**: So20hội thoại2–4lượt với tìm thủ công;15 ca hành động đúng/slot mất/giá đổi/trùng tên/rotate/back, nohold trước khi tiếp tục.

- [x] T031 [P] [US2] Viết tests conversation/filter equivalence trong `app/src/test/java/com/example/booking_app/feature/assistant/AssistantSearchTest.kt`: giữ/sửa từng field, giáHOUR/TOTAL/UNKNOWN, hỏi lại 6hsáng/tối/ngày/venue trùng, no-results chỉ khi complete, nới điều kiện phải chọn. Thêm TOTAL149.000đ/2giờ loại quote150.000đ, giá nhiều rule, court khác giá, thiếu window, voucher/cọc không thay giá sân; ngân sách không làm tròn.
- [x] T032 [P] [US2] Viết preselection regression tests trước implementation trong `app/src/test/java/com/example/booking_app/feature/booking/AssistantBookingSelectionTest.kt`: “courtId:String?”, “assistantActionId:String?”, caller cũ không preselect, từngslot mất, consumed một lần, hỏiselection/hold cũ trước apply và không gọi hold.
- [x] T033 [P] [US2] Viết test route041 trong `app/src/test/java/com/example/booking_app/feature/assistant/AssistantRecurringBookingTest.kt`: RECURRING hỗ trợ true mới có nút, false/error/mơ hồ/đổi support bị chặn, mở đúng venue-only form, không prefill chuỗi/giữ chỗ và route thường040 không đổi.
- [x] T034 [US2] Tạo read bridge020 trong `app/src/main/java/com/example/booking_app/feature/assistant/data/DomainAssistantSearchReader.kt`: dùng CourtSearchRepository, time/window/price unit/catalog có thật, complete/capped/partial và quyền vị trí hiện có; không viết backendsearch thứhai. Với TOTAL không đưa total budget vào priceMin/Max per-hour020; giữ bounded candidates và partial, chuyển đúng court/window cho reader040 để so quote thực.
- [x] T035 [US2] Tạo resolver court/venue qua domain040 trong `app/src/main/java/com/example/booking_app/feature/assistant/data/DomainAssistantBookingReader.kt`: court thuộc venue và active, ngày trong 30 ngày/giờ chưa bắt đầu/bước 30 phút/2–8 slot/operating hours; model names không tự thành ID. Chỉ dùng guard ngày/slot040 cho SINGLE; TOTAL tính tổng từng court bằng pricing hiện hành trước voucher, không lấy cọc hoặc chia/ceil budget. RECURRING dùng reader hỗ trợ riêng.
- [x] T036 [US2] Tạo multi-turn planner trong `app/src/main/java/com/example/booking_app/feature/assistant/domain/SearchConversationUseCase.kt`: pendingField/patch rõ, không xóa điều kiện khác, VN dates theo clock, context không có raw transcript, chưa đủ an toàn thì chips, capped không khẳng định đủ kết quả. Khi contextRevision đổi hủy collector trước và bỏ mọi emit/result có tuple cũ; bookingMode=RECURRING không giả lập ngày đơn hoặc tự chọn chuỗi lịch.
- [x] T037 [US2] Thêm Safe Args tùy chọn courtId/assistantActionId tại `app/src/main/res/navigation/nav_player.xml`, giữ venueId/date/startTime/endTime yyyyMMdd/HHmm và compatibility020/030; không thay đường xác nhận/hold.
- [x] T038 [US2] Tạo pure preselection planner trong `app/src/main/java/com/example/booking_app/feature/booking/domain/usecase/PrepareAssistantSelectionUseCase.kt`: toàn khoảng liên tục,2–8 slot=1–4giờ/sân, slot có nguồn hợp lệ, không chọn một phần/tự đổi, tính giá qua use case hiện có.
- [x] T039 [US2] Tích hợp planner/consumedmarker trong `app/src/main/java/com/example/booking_app/feature/booking/ui/BookingSlotGridViewModel.kt`: hỏi giải quyết selection/hold cũ trước mutation, revalidate sau đồng ý, realtime/lost slot theo040, không reset/giải phónghold ngầm; backend requestId đặt sân khácchat.
- [x] T040 [US2] Hiển thị hỏi xung đột, giá mới và cuộn đúng court/time trong `app/src/main/java/com/example/booking_app/feature/booking/ui/BookingSlotGridFragment.kt` và `app/src/main/java/com/example/booking_app/feature/booking/ui/BookingSlotUiEffect.kt`; rotate/onResume/recollect không apply lại.
- [x] T041 [US2] Mở rộng `app/src/main/java/com/example/booking_app/core/assistant/DefaultAssistantNavigator.kt` với OPEN_VENUE/OPEN_BOOKING_GRID: actionId do app tạo sau resolve dữ liệu thật, reauth/revalidate theo context hiện tại, dialog đóng trước navigate, stale action không ghi đè lựa chọn im lặng. Giá mới vượt TOTAL thì không tự preselect/tăng budget; báo điều chỉnh nhu cầu. Action mang priceConstraint typed HOUR/TOTAL/minVnd/maxVnd, kể cả khi lưu lịch sử. Bấm lại thẻ cũ mở contextRevision mới từ payload đã kiểm tra, revalidate rồi effect phải khớp revision/currentRequestId hiện tại.
- [x] T042 [US2] Thêm `app/src/main/java/com/example/booking_app/feature/assistant/domain/RecurringBookingAssistantUseCase.kt`, `app/src/main/java/com/example/booking_app/feature/assistant/data/DomainAssistantRecurringReader.kt` và OPEN_RECURRING_BOOKING trong `app/src/main/java/com/example/booking_app/core/assistant/DefaultAssistantNavigator.kt`, `app/src/main/res/navigation/nav_player.xml`: đọc RecurringBookingRepository.isRecurringAccepted(forceRefresh=true) fail closed, mở bookingRecurringConfigFragment bằng venueId sau revalidation, không điền/hold chuỗi; wire intent vào AssistantViewModel.
- [x] T043 [US2] Nối search/preparebooking presentation vào `app/src/main/java/com/example/booking_app/feature/assistant/ui/AssistantViewModel.kt` và `app/src/main/java/com/example/booking_app/feature/assistant/domain/SearchConversationUseCase.kt`: thẻ tóm tắt đúng sân/ngày/giờ/giá/checkedAt và nút Mở trang đặt sân, không thông báo đã giữ chỗ.
- [x] T044 [US2] Tạo Espresso end-to-end search→chat→grid trong `app/src/androidTest/java/com/example/booking_app/feature/assistant/AssistantBookingFlowTest.kt`: caller 020/030 cũ, partial availability, reject takeover, back/rotate và không tạo hold trước bấm tiếp tục gốc; chạy regression 040 liên quan.

**Checkpoint**: Hoàn thành và kiểm tra các hành vi của phase; chưa vượt qua checkpoint thì không coi tích hợp phase đã xong.

## Phase 5: US3 — Tra lịch đặt và tổng hợp sân đã đặt (P1)

**Goal**: Tra own-bookings theo khoảng ngày, status/payment tách biệt, tổng có căn cứ và nút mở đúng đơn.

**Independent Test**: Hai tài khoản và≥20 bộ dữ liệu gồm recurring/refund/pagination/empty/error; giá trị trả ra khớp 060, không rò đơn khác.

- [x] T045 [P] [US3] Viết report/range tests trong `app/src/test/java/com/example/booking_app/feature/assistant/AssistantReportTest.kt`: mặc định 30 ngày, tuần Monday→Sunday VN, Long VND, bookingId/venueId duy nhất, không cộng group+child, partial không có total toàn khoảng.
- [x] T046 [P] [US3] Bổ sung Emulator ownership/date-range tests trong `firestore-tests/test/assistant-bookings.test.ts`: A không đọc/xác nhận đơn B, owner/admin ở player chỉ query own uid; không sửa Rules để tiện báo cáo.
- [x] T047 [US3] Thêm read-only date-range contract ở `app/src/main/java/com/example/booking_app/feature/booking_management/domain/BookingManagementRepository.kt` và models range/page nếu thiếu; current uid từ session, `[from,to)`, cursor ổn định và không phụ thuộc tabs/status.
- [x] T048 [US3] Triển khai query range trong `app/src/main/java/com/example/booking_app/feature/booking_management/data/FirestoreBookingManagementRepository.kt` và index cần thiết trong `firestore.indexes.json`: userId==currentUid/startAtfromto/orderBy(startAt,documentId),50 đơn/trang, thiếu index không fallback quét toàn collection.
- [x] T049 [US3] Tạo DTO/mapper trong `app/src/main/java/com/example/booking_app/feature/assistant/domain/AssistantReportModels.kt`: checkedAt/source/completeness, status booking/payment riêng; tối đa 200 buổi/10 giây/1 lần tổng hợp, range≤366 ngày, dài hơn hỏi chia nhỏ không coi lạc đề.
- [x] T050 [US3] Triển khai pure calculator trong `app/src/main/java/com/example/booking_app/feature/assistant/domain/BookingReportCalculator.kt`: số sân/số buổi đúng, tiền subtotal/paid/remaining/refund có căn cứ, recurring thiếu phân bổ thì unknown, load partial chỉ tổng phần đã tải.
- [x] T051 [US3] Tạo bridge/usecase trong `app/src/main/java/com/example/booking_app/feature/assistant/data/DomainAssistantMyBookingsReader.kt` và `app/src/main/java/com/example/booking_app/feature/assistant/domain/MyBookingsAssistantUseCase.kt`: refresh nguồn khi hỏi lại, phân biệt empty/error, “đơn này” mơ hồ phải chọn, không truy vấn rộng khi thiếu context.
- [x] T052 [US3] Mở rộng `app/src/main/java/com/example/booking_app/core/assistant/DefaultAssistantNavigator.kt` cho OPEN_MY_BOOKINGS/OPEN_BOOKING_DETAIL: ownrefs revalidate, booking/group có thật, quyền mới nhất, không tiết lộ tồn tại đơn ngoài quyền.
- [x] T053 [US3] Nối intent MY_BOOKINGS/BOOKING_STATUS vào `app/src/main/java/com/example/booking_app/feature/assistant/ui/AssistantViewModel.kt` và renderer: tối đa 5 thẻ/3 action, Xem thêm, range/time/status/partial rõ, không gửi đơn/tiền vào model.
- [x] T054 [US3] Chạy flow và invalidation/pagination regression 060 tại `app/src/androidTest/java/com/example/booking_app/feature/assistant/AssistantMyBookingsFlowTest.kt` và `app/src/test/java/com/example/booking_app/feature/booking_management/AssistantBookingRangeTest.kt`; reset loaded pages khi dữ liệu thay đổi và chứng minh không trùng số liệu.

**Checkpoint**: Hoàn thành và kiểm tra các hành vi của phase; chưa vượt qua checkpoint thì không coi tích hợp phase đã xong.

## Phase 6: US4 — Chính sách và chuyển sang thao tác có xác nhận (P2)

**Goal**: Giải thích chính sách hiện hành/quote có căn cứ, chỉ điều hướng tới màn thực hiện, không tự giao dịch.

**Independent Test**: Đơn đủ/không đủ điều kiện hủy, đặt cọc/voucher/trạng thái thanh toán; hỏi hoặc bấm nút chat không thay đổi nghiệp vụ.

- [x] T055 [P] [US4] Viết policy/quote tests trong `app/src/test/java/com/example/booking_app/feature/assistant/AssistantPolicyTest.kt`: source 050/060, quote ước tính còn hiệu lực, tiền Long, không lấy FAQ ví cũ, không giả làm hoàn tiền đã xong.
- [x] T056 [P] [US4] Viết no-write/navigation tests trong `app/src/test/java/com/example/booking_app/feature/assistant/AssistantPolicyActionTest.kt`: câu đặt luôn/hủy giúp/thanh toán luôn chỉ mở luồng gốc; spy hold/cancel/payment/chat-send bằng 0, quyền thu hồi không mở trái phép.
- [x] T057 [US4] Cập nhật chủ đề policy có source/updatedAt theo 050/060 trong `app/src/main/assets/assistant/guides.vi.json` và `app/src/main/res/values/strings_assistant.xml`; không tự sửa mức tiền/chính sách gốc.
- [x] T058 [US4] Tạo bridge quote read-only trong `app/src/main/java/com/example/booking_app/feature/assistant/data/DomainAssistantPolicyReader.kt` gọi estimateQuote 060 sau own booking validation; không gọi cancelBooking/cancelRemainingGroup, báo không ước tính được khi lỗi.
- [x] T059 [US4] Tạo `app/src/main/java/com/example/booking_app/feature/assistant/domain/PolicyAssistantUseCase.kt`: hỏi chọn đơn khi cần, phân biệt policy chung/ước tính/kết quả xác nhận, nguồn/mốc thời gian và dẫn qua chi tiết đơn để xác nhận lại.
- [x] T060 [US4] Nối policy intents/actions vào `app/src/main/java/com/example/booking_app/feature/assistant/ui/AssistantViewModel.kt` và `app/src/main/java/com/example/booking_app/core/assistant/DefaultAssistantNavigator.kt`; chỉ allowlist đích gốc, business permission được kiểm tra lại và không gửi tin 091 thay người dùng.
- [x] T061 [US4] Chạy Espresso/no-write flow tại `app/src/androidTest/java/com/example/booking_app/feature/assistant/AssistantPolicyFlowTest.kt`: quote đổi theo thời gian và quay về chat, spy dữ liệu nghiệp vụ không đổi trước xác nhận của luồng gốc.

**Checkpoint**: Hoàn thành và kiểm tra các hành vi của phase; chưa vượt qua checkpoint thì không coi tích hợp phase đã xong.

## Phase 7: US5 — Lưu hội thoại, lỗi, hạn mức và tiếp tục dùng app (P2)

**Goal**: History riêng tài khoản, xóa được, không backup; khôi phục không tự gửi, lỗi/hết lượt không chặn luồng thủ công.

**Independent Test**: Đóng app/login lại, A→B→A, xóa khi còn response, model timeout/hết token/khóa và corrupt file; không crash/rò/tựgiao dịch.

- [x] T062 [P] [US5] Viết history/crypto tests với fake cipher/IO cho JVM; Android Keystore thật được kiểm tra ở T074, trong `app/src/test/java/com/example/booking_app/feature/assistant/AssistantHistoryTest.kt`: “tối đa 50 message toàn bộ các conversation trên tài khoản, không 50 cho mỗi conversation”, schema không tương thích/corrupt, riêng uid, AtomicFile, sanitized text không QR/OTP/credentials. Dùng fake IO/latch kiểm tra clear giữa check/commit, hai writer/hai repository cùng uid, key/sidecar deletion, lỗi write/rollback/delete và clear retry; không chỉ test callback chưa bắt đầu ghi. Thêm timeout test chứng minh command không re-enter gate và chuyển account không giữ hai khóa cùng lúc.
- [x] T063 [P] [US5] Viết epoch/restore tests trong `app/src/test/java/com/example/booking_app/feature/assistant/AssistantLifecycleTest.kt`: logout/newchat/clear/modeswitch hủy context, latecallback không render/persist, close/open vàrotate giữ context, app restart không restore RUNNING/auto-action. Bổ sung test same-conversation revision/currentRequestId cho parser, Flow, error và history write; server vẫn settle UUID cũ, không hoàn theo client cancel. Test invalidation epoch/revision được xếp cùng operation gate với file commit; clear pending chặn submit/late effects, chỉ báo xong sau writer trước đó đã bị clear xóa và writer cũ chờ sau bị loại.
- [x] T064 [P] [US5] Bổ sung Deno44case/rate/lock/quota tests tại `supabase/functions/ai-search-parse/assistant-limits.test.ts`: giữ3 câuliêntiếp/5 phút→khóa 5 phút, OFF_TOPICmodelđếm 1 lần, unclear/error không đếm; clear/restart không reset quota server, poll không generate.
- [X] T065 [US5] Tạo history models/serializer trong `app/src/main/java/com/example/booking_app/feature/assistant/data/AssistantHistoryEnvelope.kt`: schemaVersion/ownerUidHash/ciphertext/nonce, msgUUID/conversationId/USER|ASSISTANT/sanitizedText/createdAt/template/source/cards/actions; không persisttask/token QR.
- [X] T066 [US5] Triển khai cryptoIO trong `app/src/main/java/com/example/booking_app/feature/assistant/data/AssistantHistoryCipher.kt`: AES-GCM nonce mớimỗi lần ghi, AndroidKeyStore riêng uidhash, không plaintext fallback; file/keylỗi báo khôi phục thất bại và cho xóa. Key create/delete và AtomicFile write/rollback chỉ chạy dưới operation gate chung, không có đường cryptoIO độc lập bỏ qua serialization.
- [X] T067 [US5] Triển khai historyrepository trong `app/src/main/java/com/example/booking_app/feature/assistant/data/EncryptedAssistantHistoryRepository.kt`: `noBackupFilesDir/assistant/{sha256(uid)}/history.enc`, AtomicFile/IO dispatcher, current uidcheck, tối đa 50 tin/account, clearxóa file + key và chặn ghi epoch cũ. Dùng gate Singleton theo uid từ `app/src/main/java/com/example/booking_app/feature/assistant/domain/AssistantHistoryOperationCoordinator.kt`, chia sẻ mọi instance/session coordinator: load/append/clear/key và accepted epoch/revision transitions tuần tự; recheck tuple trong gate, clear xóa cả sidecars; lỗi giữ barrier, không báo xóa xong giả. Mỗi command lấy gate đúng một lần, helper không re-enter Mutex; không giữ khóa accountA rồi chờ accountB và không báo clear thành công khi coroutine bị hủy trước acknowledgement.
- [X] T068 [US5] Thêm Xóalịch sử có xác nhận/Cuộc trò chuyện mới/restore trong `app/src/main/java/com/example/booking_app/feature/assistant/ui/AssistantFragment.kt`, `app/src/main/java/com/example/booking_app/feature/assistant/ui/AssistantViewModel.kt` và `app/src/main/res/values/strings_assistant.xml`; mới giữ history, clear không đổiquota/hold. Kiểm tra tuple ngay trước persist/effect, không chỉ lúc bắt đầu coroutine; late response không ghi file sau contextRevision thay đổi. Trạng thái đang xóa chặn submit và late effects; lỗi hiển thị retry clear, không phát lại save cũ; thành công chỉ sau operation gate xác nhận hoàn tất.
- [x] T069 [US5] Tích hợp session/deletion hooks trong `app/src/main/java/com/example/booking_app/feature/assistant/domain/AssistantSessionCoordinator.kt` và `app/src/main/java/com/example/booking_app/feature/assistant/di/AssistantModule.kt`: logout chặn file uid cũ, A→Bkhông lộA, đăng nhập lại A xem history, xóa tài khoản thành công xóa local file/key, mode quảnlý bỏresponse. Gắn Hilt Singleton per-uid operation gate và dùng cùng gate cho accepted epoch/revision transition, logout/account deletion và history lifecycle; không tạo Mutex riêng từng Fragment/repository.
- [x] T070 [US5] Thêm usage/locked/error/retry state vào `app/src/main/java/com/example/booking_app/feature/assistant/ui/AssistantViewModel.kt` và `app/src/main/res/values/strings_assistant.xml`: phân biệt lượt/token/servicecap, reset 00:00 VN, 15 giây kết thúc chờ, retry có chủ ý với UUID mới báo trừ lượt; fixed/buttons không bị khóa ngầm.
- [x] T071 [P] [US5] Viết cleanup/reclaim tests trong `supabase/functions/ai-search-parse/assistant-cleanup.test.ts` và `supabase/functions/delete-account/assistant-cleanup.test.ts`: late worker COUNTING bị fence chặn, DISPATCHED unknown không hoàn TTL, user delete dọn usage/control/requests/cache đúng uid.
- [x] T072 [US5] Triển khai janitor retention 7 ngày và reclaim có fence trong `supabase/functions/_shared/assistant-cleanup.ts`, tích hợp routine `supabase/functions/expire-holds/handler.ts` và cleanup `supabase/functions/delete-account/handler.ts`; không gắn lỗi 023 để bỏ qua expire hold/dọn account gốc, không xóa ledger trước retention đã chốt.
- [ ] T073 [US5] Xác minh history ở noBackupFilesDir và loại phụ bản nếu có tại `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/backup_rules.xml`, `app/src/main/res/xml/data_extraction_rules.xml`; không tắt backup dữ liệu các feature khác, kiểm tra cloud/device-transfer/gỡ app.
- [ ] T074 [US5] Chạy persistence/security/device tests tại `app/src/androidTest/java/com/example/booking_app/feature/assistant/AssistantHistoryFlowTest.kt`: restart/corrupt/A→B→A/clear late callback/deleteaccount/backuprestore; history cũ chỉ tham khảo, bấm action revalidate dữ liệu mới và không phát lại task. Thêm ca thiết bị hai instance/clear-during-write/failed-clear-retry, xác minh không file/key/sidecar hoặc message cũ xuất hiện lại sau clear thành công.

**Checkpoint**: Hoàn thành và kiểm tra các hành vi của phase; chưa vượt qua checkpoint thì không coi tích hợp phase đã xong.

## Phase 8: Polish — tích hợp, bằng chứng và quality gates

**Goal**: Đạt kiểm thử tích hợp và cập nhật trạng thái đúng; không tự deploy hoặc coi cấu hình model đã được kiểm chứng.

**Independent Test**: Các quality gate và SC001–011 có bằng chứng; AI không bật nếu capability/model chưa qua gate.

- [X] T075 Bổ sung/chạy regression routing 022 và function 023 tại `supabase/functions/ai-search-parse/handler.test.ts`, `supabase/functions/ai-search-parse/assistant-handler.test.ts`: 022 limits/fallback/output không đổi, provider spies và dữ liệu fake, không network model thật.
- [x] T076 Rà private/log/error/trace tại `supabase/functions/_shared/assistant-observability.ts` và adapter 023: chỉ outcome/count/latency, đếm count/generate riêng, không prompt/hội thoại/đơn/secret; hoàn thiện delete/ledger/request cap/circuit metrics.
- [x] T077 Chạy `./gradlew lint testDebugUnitTest assembleDebug`, Deno `deno test -A ai-search-parse expire-holds delete-account` (từ supabase/functions) và Firebase Emulator `firestore-tests/package.json`, Supabase local integration theo `specs/023-ai-chatbot/quickstart.md`; ghi lệnh/kết quả/giới hạn vào `specs/023-ai-chatbot/validation.md` và sửa lỗi trước bước sau.
- [x] T078 Thực hiện capability gate thủ công riêng bằng dữ liệu giả theo `specs/023-ai-chatbot/quickstart.md` và ghi bằng chứng tại `specs/023-ai-chatbot/validation.md`: model/free-tier/no-card/count/schema/usage/thinking bound/version; nếu không có cấu hình hoặc không đạt, giữ AI_CHAT_ENABLED=false và ghi rõ chưa đạt, không thay model/tăng cap/tự deploy.
- [ ] T079 Chạy demo với ≥5 người, đo p95 ≤10 giây trên ≥50 lượt mạng 4G, điện thoại+w600dp,sáng/tối/font lớn/48dp và các state tại `specs/023-ai-chatbot/validation.md`; chờ tối đa 15 giây, kiểm tra cả khi provider không khả dụng, bằng chứng demo AI thật tách fake.
- [x] T080 [P] Cập nhật hướng dẫn/thông số đã dùng trong `specs/023-ai-chatbot/quickstart.md`, `specs/023-ai-chatbot/contracts/assistant-api.md` và `docs/features/02-court-search/README.md`; chỉ đánh dấu feature hoàn thành khi đủ DoD, không mở rộng scope/constitution bằng tài liệu.
- [x] T081 Ghi AI log implementation/review/test và tổng kết FR001–033/SC001–011 trong `docs/ai-log/2026-12-05_codex_023-ai-chatbot-spec.md` và `specs/023-ai-chatbot/validation.md`; cập nhật checkbox `specs/023-ai-chatbot/tasks.md` theo bằng chứng, không đánh dấu xong chỉ vì tạo file.

**Checkpoint**: Hoàn thành và kiểm tra các hành vi của phase; chưa vượt qua checkpoint thì không coi tích hợp phase đã xong.

## Dependencies & Execution Order

```text
Phase1 Setup → Phase2 Foundation
                  ├→ US1: host/guide shell → tích hợp UI chung
                  ├→ US2: search/prepare-booking + form041 → nối shellUS1
                  ├→ US3: own booking reports → nối shellUS1
                  ├→ US4: policy read-only → nối shellUS1 và port own-booking
                  └→ US5: persistence/lifecycle → nối session/history port và shellUS1
US1 + US2 + US3 + US4 + US5 → Phase cuối: integration/release validation
```

- Setup và Foundation phải xong trước khi bật xử lý story trong app. Foundation test có thể được viết đỏ sau khi fake/ports tồn tại; provider/network calls không nằm trong callback transaction.
- Trong mỗi phase: tests trước behavior implementation; models/ports trước services; reader/use case trước VM/navigation integration. Chạy lại regression nếu sửa shared file.
- US2/US3 có thể làm domain/test độc lập sau Foundation, nhưng UI integration chờ shellUS1. US4 dùng fake own-booking reader để test độc lập, tích hợp quote dùng portUS3 khi có; không bắt buộc làm report calculatorUS3 mới test đượcpolicy. US5 test storage/lifecycle độc lập bằng fake host/parser.
- Các task cùng sửa AssistantViewModel, navigator, guides hoặcDI phải nối tiếp hoặc chia patch/review; không đánh dấu `[P]` cho những implementation ấy. Cleanup/test của US5 chờ server state/mocks Foundation ổn định.
- Capability gate không khóa việc viết/test bằng fake. Feature có thể demo phần deterministic nhưng không tuyên bố AI thật hoàn tất nếu gate chưa đạt. Không tiếp tục gọi thật để bù cho thiếu cấu hình.

## Parallel Execution Examples

| Story | Công việc có thể song song khi prerequisite đủ | Điểm nối phải tuần tự |
|---|---|---|
| US1 | Guide/scope test và VM interaction test ở hai file riêng | Guide data → usecase → VM/UI → host/navigation integration |
| US2 | Search equivalence test, preselection test và route041 test; domain020 reader và planner040 sau ports khi không sửa chung | Args + planner → VM040 → fragment → navigator/chat |
| US3 | Report calculator tests và Rules ownership tests | Date-range contract → datasource/index → reader/calculator → UI |
| US4 | Quote/policy tests và no-write action tests | Policy source + reader → planner → sharedVM/navigator |
| US5 | History tests, epoch tests và server limits tests ở file riêng | Envelope → cipher → storage → lifecycle/UI, cleanup test → janitor |

Đây là cơ hội tổ chức công việc, không giao việc song song lên cùng file. `[P]` chỉ có hiệu lực sau các task nền thuộc cùng phụ thuộc đã xong; thứ tự số task là trình tự mặc định an toàn.

## Implementation Strategy

**MVP first**: Setup + Foundation + US1 để demo icon/hướng dẫn, guest gate, câu hỏi trong phạm vi và nút điều hướng cơ bản. Dùng fake để kiểm chứng sớm; đây chưa phải toàn bộ feature 023, chưa có persistence US5 hoặc tìm/đặt US2 nên không đánh dấu DoD toàn tính năng.

**Incremental**: Sau US1 thêm US2 để chứng minh giá trị đặt sân, tiếp US3 cho lịch/tổng hợp, US4 cho policy, US5 cho persistence/lỗi. Có thể phát triển logic/test US2–US5 độc lập bằng ports/fake, tích hợp shell theo dependency bên trên. Tất cả story và quality gates cần đạt trước công bố hoàn tất 023.

**Acceptance mapping**: FR001–006→Foundation+US1; FR007–009/023–025→US2 (gồm route041 và TOTAL); FR010–012→US3; FR013–015→US4+ownershiptests; FR016/018–022/026–033→Foundation+US5; FR017→US5. SC001/002→US1, SC003/009→US2, SC004/005→US3+security, SC008→US5, SC010/011→Foundation+US5, SC006/007→validation cuối. Chốt tiền Long, status nguồn và no-write được kiểm tra xuyên story.

## Tiến độ tự động ngày 26/12/2026

Đã xác minh và chốt thêm sáu task có implementation và test tương ứng trên nhánh này.

| Task | Bằng chứng |
|---|---|
| T003 | `AssistantPorts`, `AssistantHost`, `AssistantNavigator` và action sealed được tách khỏi UI/data. |
| T032 | `AssistantGridProposalTest` và `AssistantNavigationReaderTest` chặn preselect khi slot, giá, ngày, sân hoặc lựa chọn đã thay đổi. |
| T033 | `AssistantNavigationReaderTest` kiểm tra recurring venue được hỗ trợ mới mở route, venue không hỗ trợ bị chặn. |
| T035 | `AssistantDomainReaderTest` và navigation reader revalidate venue ACTIVE, court, cửa sổ ngày/giờ, giá và tổng buổi trước khi tạo action. |
| T041 | `DefaultAssistantNavigator`, `AssistantNavigationReaderTest` kiểm tra actionId native, stale card, giá đổi và account switch. |
| T042 | Route `OPEN_RECURRING_BOOKING` kiểm tra `isRecurringAccepted(forceRefresh = true)`, truyền venueId và không tạo hold. |

T030 đã đạt trên A54. [Kết quả T032–T044 trên A54](validation.md#us2-a54) ghi nhận 13/13 task trong nhóm. Đã chốt thêm T036, T037, T039, T040 và T044. Tại mốc US2, checklist đạt **67/91**.

### Lịch đặt, báo cáo và chính sách ngày 26/12/2026

[Biên bản US3 và US4](validation.md#us34-a54) ghi nhận thêm 15 task, gồm T045, T047–T056 và T058–T061. T046 và T057 đã được tính trước. Tổng **82/91**. Còn T063, T069–T070, T073–T074 và T076–T079. Cần triển khai index trước khi phát hành truy vấn mới.

## Mốc đối chiếu trước T030 và US2 ngày 26/12/2026

[Đối chiếu 023 với V2.3](validation.md#v23-023) ghi nhận **44/81 task gốc** và **10/10 task bổ sung**, tổng **54/91**. Bảy ô mới có bằng chứng gồm T031, T046, T062, T064, T071, T080 và T081. Còn 37 task gốc, bao gồm các điều kiện nghiệm thu bản phát hành.

## Task Summary

| Phase | Story | IDs | Số task | Có [P] |
|---|---|---|---:|---:|
| 1 | Shared | T001–T003 | 3 | 1 |
| 2 | Shared | T004–T019 | 16 | 5 |
| 3 | US1 | T020–T030 | 11 | 2 |
| 4 | US2 | T031–T044 | 14 | 3 |
| 5 | US3 | T045–T054 | 10 | 2 |
| 6 | US4 | T055–T061 | 7 | 2 |
| 7 | US5 | T062–T074 | 13 | 4 |
| 8 | Shared | T075–T081 | 7 | 1 |

**Tổng: 81 task**, trạng thái check được cập nhật theo bằng chứng implementation; 20 task có [P] khi đủ phụ thuộc. Đã bổ sung phạm vi041, revision guard, config precedence và TOTAL theo remediation analyze.

## Release gate và phạm vi hoàn thành

T078 chỉ được check khi model thực sự qua capability gate; thiếu cấu hình hoặc không đạt thì ghi điều kiện còn thiếu trong validation.md và giữ task chưa check. T079 chỉ xác nhận phần AI thật khi T078 đã đạt; kết quả fake không thay bằng chứng ấy. Mọi thay đổi code sau T077 cần chạy lại các gate liên quan. Các cơ hội [P] không cho phép bỏ qua dependency, test đỏ hoặc thay đổi file đồng thời.

## Làm rõ A4/A5

Cache hit semantic không dùng lại response correlation, không né rate/lock và không thay nguồn dữ liệu nghiệp vụ. Per-uid operation gate phải được triển khai trước khi coi US5 storage/lifecycle hoàn tất; test clear giữa thao tác ghi là test bắt buộc, không chỉ happy path. Vẫn81task/20[P], IDs và thứ tự story giữ nguyên.

## Bổ sung RAG theo yêu cầu mới (R001–R008)

Không thay số/đánh dấu xong các task gốc chỉ vì có pipeline RAG.

- [X] R001 Mở rộng JSON Parsed/Reply và kiểm thử câu trả lời/citation giả, schema sai, cache correlation trong `assistant-rag.test.ts`.
- [X] R002 Nối retrieval public + safe question + topic follow-up; hash corpus server trong cache; chặn lạc đề/PII; kiểm thử thiếu index cache.
- [X] R003 Tách schema GUIDE RAG khỏi task extraction; tối đa một count/generation, thinking minimal, kiểm chứng model Gemini 3.5 Flash-Lite thực.
- [X] R004 Android hiển thị lời đáp, ẩn nhãn nguồn kỹ thuật và tạo nút app-owned; unit test VM/API, giữ session/revision/history guards.
- [X] R005 Domain reader tìm sân và lịch đặt trong phạm vi đã tải; server revalidation cho booking detail, venue ACTIVE/recurring support; unit test. Chưa bao hàm các yêu cầu nâng cao T031–T051.
- [X] R006 Operator gate có token riêng/capability probe/throttle/fence/disable; test quyền, failure; deploy Supabase sau xác nhận người dùng.
- [X] R007 Audit Firebase Rules và tạo riêng index cache, không sửa quyền đọc/ghi AI ở client hoặc triển khai các thay đổi Rules ngoài phạm vi.
- [X] R008 Test đường Android → Gemini → lời đáp/nút (nguồn kiểm tra nội bộ) và câu lạc đề trên điện thoại; ghi AI log/validation kết quả thật, thu hồi token operator sau khi xong.

## Rà câu hỏi thường gặp theo phản hồi người dùng (R009–R010)

- [X] R009 Sửa recommendation/đơn/hướng dẫn/follow-up routing; giữ số quận, ngày ISO, giờ/court trong canonical task; hướng dẫn model không bắt đủ lịch khi chỉ xin gợi ý; câu gợi ý rõ không cần model. Thêm options số lượng và loại cơ sở đã gợi ý tại thiết bị; reader trả thẻ thật/giá tham khảo/đánh giá, cap150 candidates, không bịa lịch trống. Quota cập nhật theo phiên tài khoản, không rơi mất vì local request đổi revision và không poll chồng.
- [X] R010 Kiểm thử bộ37 câu hỏi routing/canonicalization + unit reader/VM/search regression; build/cài và test câu ví dụ/câu tiếp theo trên điện thoại, cập nhật báo cáo và AI log. Không dùng kết quả routing fake để tuyên bố đã đánh giá model thật cho cả37 câu.
