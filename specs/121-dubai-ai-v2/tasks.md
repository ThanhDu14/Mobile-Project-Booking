# Tasks: DuBai v2 — ưu tiên phục hồi Gemini

[Spec](spec.md) · [Plan](plan.md) · [Mô hình](data-model.md) · [Kiểm chứng](quickstart.md)

## Format và đường dẫn

Mã T theo thứ tự thực hiện mặc định. [P] có thể chạy song song với việc độc lập cùng giai đoạn sau khi thỏa phụ thuộc. Đường dẫn tính từ gốc repo, gồm cả tệp dự kiến tạo mới. Viết kiểm thử thất bại trước bản sửa, chỉ đánh dấu khi có bằng chứng.

## Phase 1: Setup

- [X] T001 Ghi mốc 988d3462, ba câu gốc, kết quả quan sát được và ma trận bằng chứng trước/sau 022 và 023 vào specs/121-dubai-ai-v2/validation.md. Không giả định nguyên nhân. Lập hai cột trạng thái riêng cho nghiệm thu kỹ thuật và sự cố vận hành theo mục 4 quickstart.md.
- [X] T002 [P] Chuẩn bị hai tài khoản giả và dữ liệu sân, slot, giá, lịch phân trang, đơn khác chủ tại scripts/testdata/assistant/v2-domain.json.
- [X] T003 [P] Tạo bộ ca lỗi theo specs/121-dubai-ai-v2/contracts/gemini.md tại scripts/testdata/assistant/v2-failures.json, gồm lỗi không rõ và lỗi chỉ trên thiết bị. Tách mỗi dòng bảng lỗi COUNT và GENERATE thành ca có bằng chứng, thiếu bằng chứng và tín hiệu mâu thuẫn.

## Phase 2: Foundational

- [X] T004 Thiết lập cấu hình chỉ dành cho kiểm thử tại app/src/androidTest/java/com/example/booking_app/feature/assistant/AssistantLocalModule.kt để thay DI bằng Auth và Firestore Emulator, Supabase local, từ chối mọi đích production. Kiểm tra trên máy thật và máy ảo.
- [X] T005 Dựng scripts/qa/dubai-local.sh cho chế độ fake mặc định và live chọn rõ, nạp T002–T003 vào môi trường cô lập, kiểm tra địa chỉ và không chuyển khóa Gemini vào APK. Chỉ mở emulator ở localhost và dùng ADB đã ghép đôi cho kiểm thử cô lập. Đo Wi-Fi trực tiếp tách biệt với kiểm thử qua ADB.
- [X] T006 Khai báo cách đối chiếu thời gian, số lần đếm, sinh và nguồn trả lời bằng đồng hồ giả trong supabase/functions/ai-search-parse/assistant-test-fixtures.ts. Xác minh chạy lại không phụ thuộc dữ liệu cũ. Cố định G1, S1, G2, S2 theo mục 5 quickstart.md, kiểm tra nhánh dự kiến trước khi chạy với Gemini.

## Phase 3: User Story 1 — Chẩn đoán và khôi phục (P0)

Mục tiêu FR-001–004, FR-007. Kiểm tra độc lập phần server SC-001 và phần kết nối SC-002 bằng hai vòng hướng dẫn và tìm sân, đối chiếu 022 và lỗi giả có chủ đích.

- [X] T007 [P] [US1] Viết ca tái hiện mất thông tin lỗi COUNT và GENERATE trong supabase/functions/ai-search-parse/assistant-provider.test.ts, kể cả phản hồi rỗng, 403, 429, 5xx, cấu hình sai, khác phiên bản và metadata token sai. Chạy toàn bộ ma trận T003, cả hai bước phải giữ đúng mã lý do và không tự khóa theo HTTP status.
- [X] T008 [P] [US1] Kiểm thử phản hồi cũ/mới, lỗi không xác định và mã đối chiếu theo hợp đồng Gemini ở app/src/test/java/com/example/booking_app/feature/assistant/AssistantApiTest.kt. Kiểm tra không hiển thị lỗi thô. Kiểm tra client cũ, header v2, mã và nguồn cho thành công, lỗi, cache, phát lại và mất phản hồi.
- [X] T009 [P] [US1] Thêm ca hồi quy 022 khi 023 tắt riêng và ngược lại tại supabase/functions/ai-search-parse/handler.test.ts với cùng khóa giả, không cho 023 chuyển khóa.
- [X] T010 [P] [US1] Viết kiểm thử CHECK_ONLY, CHECK_FLOW, DISABLE xen kẽ CHECK_ENABLE, sai quyền và hai lần kiểm tra trong 60 giây tại supabase/functions/ai-search-parse/assistant-admin.test.ts. Khi tắt phục vụ nhưng môi trường cho phép, kiểm tra riêng được chạy, parse vẫn bị chặn. Khi cờ môi trường tắt, cả hai phải từ chối. Kiểm tra trần chung và không tự bật.
- [X] T011 [P] [US1] Kiểm thử cạnh tranh, thu hồi dự phòng, tính phí sau phát đi, trùng mã khác nội dung và hạn mức cá nhân/chung trong supabase/functions/ai-search-parse/assistant-budget.test.ts.
- [X] T012 [US1] Khóa hợp đồng trong supabase/functions/_shared/assistant-models.ts và supabase/functions/ai-search-parse/assistant-request.test.ts. Giữ “requestId và conversationId là UUID, contextRevision không âm, text từ 1 đến 1.000 ký tự Unicode”. Chỉ thêm trường lỗi tùy chọn đã duyệt. Chỉ trả metadata mở rộng theo X-Assistant-Version bằng 2 cho 023, giữ nguyên 022 và client cũ.
- [X] T013 [US1] Phân loại lỗi đã lọc trước safeError trong supabase/functions/ai-search-parse/assistant-provider.ts. Không suy ra khóa hỏng chỉ từ 403 hay quota ngày chỉ từ 429. Giới hạn kích thước đọc và loại thân phản hồi. Áp dụng bảng COUNT và GENERATE trong specs/121-dubai-ai-v2/contracts/gemini.md cho mọi nhánh lỗi và lọc lý do công khai tại supabase/functions/ai-search-parse/assistant-handler.ts.
- [X] T014 [US1] Thêm sự kiện theo mã đối chiếu trong supabase/functions/_shared/assistant-observability.ts và supabase/functions/ai-search-parse/assistant-handler.ts với giai đoạn “AUTH, CONFIG, BUDGET, COUNT, GENERATE, VALIDATE hoặc READ”. Tách bước đọc trên thiết bị, đối chiếu mã với nhật ký thử trong app/src/androidTest/java/com/example/booking_app/feature/assistant/AssistantV2Test.kt và kiểm tra không lộ dữ liệu trong supabase/functions/ai-search-parse/assistant-handler.test.ts. Gắn supportId mới cho mỗi lần tiếp nhận, trả đúng source theo hợp đồng kể cả cache, phát lại và lỗi trước xác thực. Không tái dùng mã cũ.
- [X] T015 [US1] Đối chiếu cấu hình hiệu lực, phạm vi ngân sách và phản hồi từng bước trước khi sửa tại specs/121-dubai-ai-v2/validation.md. Nếu thiếu tín hiệu sự cố gốc, ghi chưa xác định và nguồn bằng chứng còn thiếu. Dùng dữ liệu vận hành đã lọc có quyền đọc theo mục 4 quickstart.md, tách bằng chứng thật với mô phỏng, kiểm tra tuyến khóa 022 nếu biết, không chạy test trên production.
- [X] T016 [US1] Áp dụng bản sửa tối thiểu theo T015 tại supabase/functions/ai-search-parse/assistant-provider.ts hoặc supabase/functions/_shared/assistant-config.ts nếu lỗi ở mã, ghi cách khôi phục cấu hình nếu nguyên nhân nằm ngoài mã trong specs/121-dubai-ai-v2/validation.md. Chỉ đóng khi ca tái hiện chuyển từ lỗi sang đạt, không đổi khóa theo phỏng đoán.
- [X] T017 [US1] Bảo toàn sổ lượt trong supabase/functions/_shared/assistant-budget.ts với “20 lượt và 20.000 token cá nhân, 200 lượt và 200.000 token chung, tối đa 4.096 đầu vào và 384 đầu ra”, trần cấu hình thấp hơn thắng. Đối soát một lần kể cả khi thiết bị hết thời gian chờ.
- [X] T018 [US1] Thực hiện kiểm chứng tách biệt và khóa theo phiên bản trong supabase/functions/ai-search-parse/assistant-admin.ts và supabase/functions/ai-search-parse/assistant-handler.ts. Bảo vệ ngân sách kiểm tra, quyền quản trị, trạng thái tắt chủ động và chỉ dừng 023 khi đủ bằng chứng. Tạo ngữ cảnh riêng cho CHECK_ONLY như contracts/gemini.md, giới hạn 60 giây dùng chung, không thay cờ đã lưu hoặc bỏ kiểm tra enabled của luồng thường trong supabase/functions/ai-search-parse/assistant-provider.ts.
- [X] T019 [US1] Đọc trường lỗi an toàn và làm mới trạng thái có chủ đích tại app/src/main/java/com/example/booking_app/feature/assistant/data/SupabaseAssistantApi.kt và app/src/main/java/com/example/booking_app/feature/assistant/domain/AssistantFailure.kt. Không gửi lại sau timeout, chỉ làm mới xác thực trước xử lý với cùng mã. Gửi header v2 cho 023, liên kết localId với supportId nếu có. Ghi kết quả hiển thị riêng với nguồn server trong app/src/main/java/com/example/booking_app/feature/assistant/ui/AssistantViewModel.kt và kiểm tra không hiển thị mã kỹ thuật.
- [X] T020 [US1] Nghiệm thu riêng US1 trong specs/121-dubai-ai-v2/validation.md theo mục 5 quickstart.md. Kiểm tra phần server SC-001, hai vòng G1/S1 và G2/S2 theo đúng thứ tự, bốn mã riêng có sinh mới, hiển thị đúng và hồi quy 022 trước/sau. Cache, dự phòng, thiếu bằng chứng hoặc đổi câu đều không đạt. Chỉ dùng bằng chứng của US1.

## Phase 4: User Story 2 — Dự phòng và thời gian chờ (P0)

Mục tiêu FR-005–007. Kiểm tra độc lập SC-003–004 bằng bộ dữ liệu thử, ba trạng thái gián đoạn và hai phiên tài khoản. Kiểm tra phần giao diện của SC-001 và phần xử lý trực tiếp của SC-002.

- [X] T021 [P] [US2] Viết ca thời gian giả 9.999, 10.000 và 10.001 ms, mất kết nối, kết quả muộn, đổi phiên, gửi trùng và thử lại trong app/src/test/java/com/example/booking_app/feature/assistant/AssistantViewModelGuideTest.kt.
- [X] T022 [P] [US2] Tạo ma trận 21 ca trong scripts/testdata/assistant/v2-fallback.json và chạy đối chiếu với thao tác thủ công tại app/src/test/java/com/example/booking_app/feature/assistant/AssistantDomainReaderTest.kt, gồm giá đúng ngưỡng, thiếu giờ và dữ liệu cũ. Bao phủ bảng toán tử trong specs/121-dubai-ai-v2/contracts/player.md với giá 99.999, 100.000, 100.001, giá chưa biết, biên 0 và tràn số.
- [X] T023 [P] [US2] Kiểm thử deadline server, cấm phát sinh sau hạn và không bỏ đối soát tại supabase/functions/ai-search-parse/assistant-handler.test.ts.
- [X] T024 [US2] Giới hạn xử lý server 8 giây với thời gian còn lại tại supabase/functions/ai-search-parse/assistant-handler.ts và supabase/functions/ai-search-parse/assistant-provider.ts. Giữ giới hạn 2 giây đếm, 5 giây sinh và kiểm tra trước khi phát đi.
- [X] T025 [US2] Tách xử lý trực tiếp tại app/src/main/java/com/example/booking_app/feature/assistant/domain/AssistantLocalCommands.kt và app/src/main/java/com/example/booking_app/feature/assistant/domain/AssistantSearchHints.kt cho bảy nhu cầu, giữ dấu hiệu so sánh giá, hỏi lại đơn vị, không khớp máy móc theo nguyên câu. Bảo toàn toán tử giá trên máy, chuyển về khoảng đóng theo bảng của contracts/player.md, từ chối khoảng rỗng và không làm tròn.
- [X] T026 [US2] Dùng truy vấn miền đã kiểm tra quyền ở app/src/main/java/com/example/booking_app/feature/assistant/data/DomainAssistantReader.kt cho lọc quận và giá, lịch trống đủ slot, đơn hiện tại. Phân biệt dữ liệu thiếu, cũ, rỗng và lỗi. Lọc trước khi giới hạn thẻ, không thay đổi ngữ nghĩa của 020.
- [X] T027 [US2] Thực hiện “Hạn chờ 10.000 ms từ nhấn gửi” trong app/src/main/java/com/example/booking_app/feature/assistant/ui/AssistantViewModel.kt. Chặn chờ mạng ở 9 giây, xuất kết quả cuối đúng một lần, chống phản hồi cũ, giữ câu đã nhập và đồng bộ lượt đúng phiên. Gắn kết quả cuối cùng với mã T019, không gán nhãn sinh mới cho kết quả dự phòng.
- [X] T028 [US2] Hiển thị trạng thái tải, rỗng, lỗi, nút thử lại và lối đi thủ công tại app/src/main/java/com/example/booking_app/feature/assistant/ui/AssistantFragment.kt và app/src/main/res/layout/fragment_assistant.xml. Phân biệt giới hạn cá nhân, dịch vụ, đăng nhập và mất mạng. Cảnh báo phí lượt khi cần. Đặt chuỗi tiếng Việt, màu và kích thước ở app/src/main/res/values/strings.xml, colors.xml và dimens.xml, hỗ trợ DayNight, mô tả icon và vùng chạm tối thiểu 48dp.
- [X] T029 [US2] Bổ sung kiểm tra ba câu ban đầu, luồng dự phòng, lỗi chỉ trên một máy và phục hồi cùng phiên bằng app/src/androidTest/java/com/example/booking_app/feature/assistant/AssistantV2Test.kt. Đối chiếu không gọi thêm Gemini và không ghi dữ liệu đặt sân. Đây là phần trực tiếp của SC-002, cả ba câu đều phải đúng với số lần đếm và sinh bằng 0.
- [X] T030 [US2] Ghi 21 ca, 50 lượt Wi-Fi thật, tỷ lệ theo từng nguồn, ca biên thời gian và kết quả kiểm tra lại US1 vào specs/121-dubai-ai-v2/validation.md. Không thay số liệu bằng adb reverse. Chạy đúng mẫu mục 6 quickstart.md gồm 15 trực tiếp, 10 tìm sân qua Gemini, 10 hướng dẫn qua Gemini, 5 nối tiếp, 10 dự phòng. Ghi mọi sai lệch và kiểm tra SC-001 phía thiết bị, chỉ đóng mốc kỹ thuật sau T020 và T029.

## Phase 5: User Story 3 — Hội thoại và tiêu chí (P1)

Mục tiêu FR-008–009, FR-012. Độc lập với điền sẵn thẻ, so sánh 20 hội thoại với kết quả tìm thủ công.

- [X] T031 [P] [US3] Chuẩn bị scripts/testdata/assistant/v2-questions.json gồm 80 câu tìm hoặc tra lịch, 30 câu hướng dẫn, 40 câu lạc đề hoặc trộn ý. Gắn đáp án và luồng trước khi chạy, gồm 10 cặp biến thể và 10 câu cần Gemini. Bắt buộc phân nhóm và gắn sáu nhãn theo mục 7 quickstart.md. Khóa bộ chấm trước triển khai.
- [X] T032 [P] [US3] Viết 20 hội thoại tại app/src/test/java/com/example/booking_app/feature/assistant/AssistantConversationTest.kt, đổi quận, giữ bộ lọc, qua nửa đêm, so sánh cùng đơn vị, đổi chủ đề, xóa và đổi phiên.
- [X] T033 [US3] Dùng T031 trong supabase/functions/ai-search-parse/assistant-common-questions.test.ts và app/src/test/java/com/example/booking_app/feature/assistant/AssistantSharedFixturesTest.kt, kiểm tra đường đi, từ chối trước AI, tách câu trộn và chống bỏ tiêu chí. Thử đủ các toán tử ở ngưỡng giá cả nhánh có Gemini và khi sửa tiêu chí khác. Kiểm tra phạm vi, vai trò khách, chặn chỉ dẫn vượt quyền.
- [X] T034 [US3] Cập nhật supabase/functions/_shared/assistant-scope.ts và supabase/functions/_shared/assistant-cache.ts, chuẩn hóa có giới hạn, giữ dữ kiện công khai cần thiết, ngăn vượt quyền, đổi phiên bản chuẩn hóa và loại cache cũ. Giữ quan hệ so sánh trong câu đã chuẩn hóa, không áp dụng chuyển đổi biên hai lần.
- [X] T035 [US3] Áp dụng “priceUnit thuộc HOUR, TOTAL hoặc UNKNOWN, từ 1 đến 3 thẻ và tối đa 150 mã cơ sở loại trừ trên máy” trong app/src/main/java/com/example/booking_app/feature/assistant/domain/AssistantModels.kt và app/src/main/java/com/example/booking_app/feature/assistant/domain/AssistantSearchHints.kt. Không gửi lịch sử thô.
- [X] T036 [US3] Điều phối xử lý trực tiếp, lấy kết quả hợp lệ sẵn có, Gemini và hỏi lại trong app/src/main/java/com/example/booking_app/feature/assistant/ui/AssistantViewModel.kt. Giữ bộ lọc còn hiệu lực, bỏ tiêu chí phụ thuộc cơ sở cũ. So sánh giá thực qua app/src/main/java/com/example/booking_app/feature/assistant/data/DomainAssistantReader.kt. Đối chiếu toán tử trong câu gốc trên máy trước khi lọc theo contracts/player.md, hỏi lại nếu không thể xác minh. Giữ nguyên biên đã chuẩn hóa nếu không đổi giá.
- [X] T037 [US3] Ghi vào specs/121-dubai-ai-v2/validation.md kết quả ít nhất 76/80 đúng, 40/40 không trả lời phần lạc đề, toàn bộ nhóm phân luồng bắt buộc đúng và ít nhất 18/20 hội thoại đúng. Báo cáo theo từng nhãn và kiểm tra cơ cấu dữ liệu trước khi chấm.

## Phase 6: User Story 4 — Đơn cá nhân và thẻ đặt sân (P1)

Mục tiêu FR-010–011. Độc lập với US3 bằng đề xuất dựng sẵn và hai tài khoản giả. SC-006 yêu cầu 15/15 ca an toàn.

- [X] T038 [P] [US4] Kiểm thử đơn khác chủ, khoảng tuần Việt Nam, phân trang và danh sách thiếu tại app/src/test/java/com/example/booking_app/feature/assistant/AssistantDomainReaderTest.kt.
- [X] T039 [P] [US4] Tạo 15 ca thẻ trong app/src/test/java/com/example/booking_app/feature/assistant/AssistantNavigationReaderTest.kt, gồm đổi tài khoản, trùng tên, thẻ cũ, đổi giá, thiếu slot, giữ chỗ cũ, sân khóa và mở đúng đích.
- [X] T040 [US4] Ràng buộc “Giờ bắt đầu phải trước giờ kết thúc và tất cả slot thuộc cùng sân, cùng ngày” trong app/src/main/java/com/example/booking_app/core/assistant/AssistantAction.kt. Giữ tương thích thẻ cũ thiếu sân, không tự chọn.
- [X] T041 [US4] Đọc đơn đúng chủ, trạng thái đầy đủ theo phần đã tải trong app/src/main/java/com/example/booking_app/feature/assistant/data/DomainAssistantReader.kt. Kiểm tra lại quyền, cơ sở, sân, toàn bộ lịch và giá tại app/src/main/java/com/example/booking_app/feature/assistant/data/NavigationAssistantReader.kt.
- [X] T042 [US4] Chuyển đề xuất hợp lệ qua app/src/main/java/com/example/booking_app/core/assistant/DefaultAssistantNavigator.kt và app/src/main/res/navigation/nav_player.xml. Không nhận đích tùy ý từ model.
- [X] T043 [US4] Xử lý lựa chọn cũ, giá mới và xác nhận lại ở app/src/main/java/com/example/booking_app/feature/booking/ui/BookingSlotGridViewModel.kt và app/src/main/java/com/example/booking_app/feature/booking/ui/BookingSlotGridFragment.kt. Không giữ chỗ hoặc thanh toán khi bấm thẻ. Bổ sung kiểm thử ViewModel cho lựa chọn cũ, giá thay đổi và cấm giữ chỗ tự động tại app/src/test/java/com/example/booking_app/feature/booking/ui/BookingSlotGridViewModelTest.kt.
- [X] T044 [US4] Mở rộng app/src/androidTest/java/com/example/booking_app/feature/assistant/AssistantV2Test.kt kiểm tra không ghi giao dịch, không lộ đơn khi đổi người dùng, ghi kết quả 15 ca vào specs/121-dubai-ai-v2/validation.md.

## Phase 7: User Story 5 — Hướng dẫn theo ý nghĩa (P2)

Mục tiêu FR-013. Dùng bộ câu đã duyệt để kiểm tra hướng dẫn và màn hình độc lập với dữ liệu đơn thật.

- [X] T045 [P] [US5] Kiểm thử 30 câu T031 trong supabase/functions/ai-search-parse/assistant-knowledge.test.ts và supabase/functions/ai-search-parse/assistant-rag.test.ts, gồm câu đồng nghĩa, thiếu bằng chứng, sai chủ đề và bịa chính sách.
- [X] T046 [P] [US5] Kiểm tra đồng nhất hướng dẫn dự phòng, nút đúng đích và ẩn nhãn nguồn tại app/src/test/java/com/example/booking_app/feature/assistant/AssistantGuideTest.kt và app/src/test/java/com/example/booking_app/feature/assistant/AssistantPresentationTest.kt.
- [X] T047 [US5] Đồng bộ chủ đề công khai tại app/src/main/assets/assistant/guides.vi.json và supabase/functions/_shared/assistant-knowledge.json, bổ sung nhóm ý nghĩa độc lập bộ câu chấm, đổi phiên bản kho.
- [X] T048 [US5] Xếp hạng và kiểm chứng tại supabase/functions/_shared/assistant-knowledge.ts và supabase/functions/ai-search-parse/assistant-provider.ts. Giữ “Tối đa 3 đoạn, từ 1 đến 3 mã bằng chứng thuộc các đoạn đã chọn khi trả lời bằng Gemini”.
- [X] T049 [US5] Gắn hướng dẫn với hành động hợp lệ trong app/src/main/java/com/example/booking_app/feature/assistant/domain/GuideAssistantUseCase.kt và kiểm tra tối thiểu 27/30 đúng nội dung lẫn đích, không suy đoán khi thiếu căn cứ tại specs/121-dubai-ai-v2/validation.md.

## Phase 8: Polish & Cross-Cutting Concerns

- [X] T050 Chạy lại G1, S1, G2, S2 theo mục 5 quickstart.md sau thay đổi phân luồng và kho hướng dẫn. Chạy hồi quy 022, 023, tìm sân, lịch đặt, lint, build và kiểm thử local theo .github/workflows/ci.yml. Ghi cả ca bỏ qua vào specs/121-dubai-ai-v2/validation.md.
- [ ] T051 Thử hai cỡ màn hình và năm người mới theo SC-007, ghi thời gian, số người hoàn tất cả ba việc trong 5 phút, cần ít nhất 4/5 tại specs/121-dubai-ai-v2/validation.md. Chạy đủ bốn tổ hợp điện thoại và w600dp × sáng và tối theo mục 8 quickstart.md. Kiểm tra resource, TalkBack, 48dp, lưới dưới 3 giây và luồng tối đa 5 bước. Lưu ảnh hoặc video dữ liệu giả.
- [ ] T052 Rà 150 câu, các mốc SC-001–007, điều kiện dừng và phục hồi trong specs/121-dubai-ai-v2/quickstart.md. Cập nhật docs/features/02-court-search/README.md và docs/ai-log/2026-12-13_codex_023-dubai-ai-v2-spec.md theo bằng chứng, không đánh dấu đạt nếu còn thiếu kiểm chứng. Cập nhật docs/features/README.md và ghi trạng thái review, merge theo Constitution. Sau bản phát hành được phép, đối chiếu lại dấu vết thông thường theo mục 4 quickstart.md, ghi trạng thái sự cố riêng. Thiếu bằng chứng thì không công bố đã phục hồi.

## Dependencies & Execution Order

T001–003 → T004–006 → kiểm thử US1 → T012–015. T016 phụ thuộc bằng chứng T015. T017–019 có thể tiếp tục khi đang chờ bằng chứng. Sau khi có hợp đồng lỗi T012 và chẩn đoán T014, có thể viết T021–023. T024–029 cần T017–019. T020 chỉ cần T016–019 sau các bước US1 trước đó. T029 xác minh ba câu trực tiếp sau T024–028. T030 tổng hợp sau cả T020 và T029, chạy lại phần kết nối nếu US2 thay đổi luồng liên quan. Nếu thiếu điều kiện kiểm chứng, giữ mốc mở.

Sau P0, US3 và US4 độc lập về nghiệp vụ. Tuần tự hóa thay đổi chung ở DomainAssistantReader và validation.md. US5 cần bộ T031 nhưng không phụ thuộc thẻ đặt sân. Chạy T050–052 sau khi đủ năm luồng. Phần hậu kiểm của T052 chỉ thực hiện sau phát hành, không chặn tạo bản sửa hay thay thế nghiệm thu kỹ thuật T030.

## Parallel Examples

| Story | Cặp việc độc lập | Điều kiện |
|---|---|---|
| US1 | T007 và T008 | Dùng cùng hợp đồng và dữ liệu lỗi |
| US2 | T021 và T022 | T012 và T014 sẵn sàng |
| US3 | T031 và T032 | P0 đạt |
| US4 | T038 và T039 | Có tài khoản và thẻ giả |
| US5 | T045 và T046 | Chốt bộ câu kiểm chứng T031 |

## Implementation Strategy

Ưu tiên chẩn đoán US1, giao mốc tối thiểu US1 + US2. Chỉ mở rộng hội thoại và thẻ sau SC-001–004. Mỗi nhóm chạy kiểm thử riêng rồi hồi quy. Không đổi secrets, triển khai hoặc bật AI tự động trong tác vụ kiểm thử.

## Rà soát ngày 18/12/2026

Giữ 48/52 mục đã có bằng chứng. Xem [đợt kiểm tra bổ sung](validation.md#kiem-tra-1812). Các mục sau chỉ đạt một phần.

| Mục | Bằng chứng và phần còn thiếu |
|---|---|
| T020 | Đã đối chiếu hồi quy tách 022 và 023. Cần hiển thị đủ bốn phản hồi mới trên UI với dữ liệu thử và hoàn tất ma trận lỗi, phục hồi SC-001. |
| T030 | Có 21 ca dự phòng và 50/50 Wi-Fi đến ViewModel ở bản trước. Cần T020, so sánh thủ công và thời gian đến khung hình cuối. |
| T051 | Đã lưu bốn ảnh layout trống từ A54, kiểm tra vùng chạm và biểu tượng. Cần các trạng thái còn lại, TalkBack, bàn phím, lưới, số bước và thử với 5 người mới. |
| T052 | Đã triển khai [v46](validation.md#v46), xác minh mã nguồn và ghi mã đối chiếu trên A54. Cần đối chiếu log server và hoạt động 022 sau phát hành, review và merge. |

## Rà soát ngày 19/12/2026 trước khi kiểm tra lại T030

[49/52 mục đã đạt](validation.md#v21-1912). Đóng T020 sau hai vòng có sinh mới, hiển thị kết quả và kiểm tra 022 trước và sau. T030 còn sai nguồn ở lượt G1 trong mẫu Wi-Fi và thiếu đối chiếu thao tác thủ công. T051 có [16 ảnh trên A54](evidence/v21/a54/README.md), còn thử người mới, TalkBack, bàn phím, 4G và số bước. T052 đã rà bộ câu và tiêu chí, chờ review, merge và bằng chứng vận hành của 022 và 023.

## Kết quả sau T030 ngày 19/12/2026

[50/52 mục đã đạt](validation.md#t030-1912). T030 đạt 21/21 ca dự phòng, đối chiếu 14 ca có dữ liệu ở tầng ViewModel và 50/50 lượt Wi-Fi đến khung hình trên A54. Xem cả mẫu 49/50 có lỗi 503 và các lần đo bị ngắt. Còn T051 và T052.

## Kết quả T051 và T052 ngày 22/12/2026

[Biên bản V2.2](validation.md#t051-t052) · [Phiếu bấm giờ](evidence/v22/t051-nghiem-thu.html) · [Bảng SC-005](evidence/v22/sc005.md)

Vẫn 50/52 mục. T051 còn thử người mới, TalkBack, kiểm tra đủ tổ hợp bàn phím, 4G và số bước trọn luồng. T052 còn các tiêu chí thiếu bằng chứng hoặc chưa đạt, review, merge và hậu kiểm 022/023 sau khi phát hành được phép.

## Đối chiếu DuBai V2.3 ngày 25/12/2026

[Biên bản SC-004 và SC-005](validation.md#v23) · [Bộ 150 câu](evidence/v23/sc005.md)

Giữ 50/52 mục. Cần đo lại 50 lượt Wi-Fi trên thiết bị và đạt đủ 10 câu bắt buộc qua Gemini. T051 và T052 vẫn mở.

### Cập nhật nghiệm thu T051 và T052 cùng ngày

[Đối chiếu hiện tại](validation.md#v23-acceptance) · [Bằng chứng](evidence/v23/acceptance.md) · [Phiếu bấm giờ](evidence/v23/t051-nghiem-thu.html)

SC-005 đã đạt 80/80, 30/30, 40/40 và 10/10 bắt buộc qua Gemini theo lớp. Bàn phím đạt bốn cấu hình trên Android Emulator. Xem kết quả Wi-Fi trên điện thoại bên dưới.

### T052 sau đo Wi-Fi trên A54 ngày 25/12/2026

- **Đã xong phần rà soát trước phát hành.** [SC-004 đạt 50/50](evidence/v23/a54/README.md) với 20/20 câu qua Gemini thật trong đợt 2. Đã rà 150 câu, các mốc SC-001–007, điều kiện dừng và phục hồi, ghi trạng thái review và merge vào [biên bản](validation.md#t052-a54-v23).
- **Chờ bằng chứng.** SC-007 thuộc T051 cần số liệu 5 người mới. T051 còn TalkBack, 4G và số bước. T052 còn đối chiếu sau khi có review, merge và phát hành được phép. Chưa xác nhận phục hồi production. Giữ 50/52 mục.

### T052 sau khi phát hành v50 ngày 25/12/2026

[PR #96](https://github.com/ThanhDu14/Mobile-Project-Booking/pull/96) đã được duyệt và merge vào `main`. [Hậu kiểm v50](validation.md#t052-v50) xác minh mã tải lại và 195/195 ca trên Emulator. Production có một lượt 023 đọc hạn mức, chưa có lượt sinh hoặc lượt 022 để đối chiếu. **T052 giữ mở**, 50/52 mục đã tích. T051 còn SC-007, TalkBack, 4G và số bước.
