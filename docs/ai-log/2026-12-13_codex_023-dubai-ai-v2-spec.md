# Log AI: Đặc tả DuBai v2

| Trường | Nội dung |
|---|---|
| Ngày | 2026-12-13 |
| Người thực hiện | Codex theo yêu cầu của người phụ trách 023 |
| Nhóm tính năng liên quan | 02 – Tìm sân, trợ lý 023 |
| Công cụ AI | OpenAI Codex, speckit-specify |
| Mục đích | Viết đặc tả và rà soát tiêu chí nghiệm thu |

## Prompt đã dùng

> Tạo branch feature/023-dubai-ai-v2 từ main và sử dụng speckit để viết specs trước nhé, ưu tiên xử lý lỗi kết nối Gemini trước.

## Tóm tắt phản hồi của AI

Xác định hiện tượng khi thêm từ đệm và lọc Quận 12. Đặt việc kiểm chứng kết nối thật, phân loại lỗi và duy trì chức năng khi AI gián đoạn lên trước cải tiến hội thoại.

## Phần đã sử dụng / chỉnh sửa / bỏ

| Phần | Quyết định | Lý do |
|---|---|---|
| [Đặc tả v2](../../specs/121-dubai-ai-v2/spec.md) | Dùng | Giữ nguyên hồ sơ 023 và tách tiêu chí cho đợt mới |
| Hàm riêng và hai khóa mới | Chưa đề xuất | Chưa có bằng chứng xung đột. Hạn mức Gemini áp dụng theo dự án. Constitution hiện quy định dùng ai-search-parse |

## Cách kiểm chứng

Đối chiếu AssistantViewModel, AssistantSearchHints, llm.ts, assistant-handler.ts và assistant-provider.ts trên main 988d3462 với [quy định hạn mức Gemini](https://ai.google.dev/gemini-api/docs/rate-limits). Luồng 022 hỗ trợ khóa thứ hai nếu cấu hình. DuBai chỉ đọc khóa chính. Kiểm tra đường dẫn Spec Kit và checklist. Chưa thay đổi dịch vụ, chạy lại Gemini hoặc sửa mã ứng dụng trong bước này.

## Rà soát bằng speckit-clarify ngày 13/12/2026

Người phụ trách chọn A cho cả năm câu hỏi. Đã cập nhật phân loại lỗi, giữ cấu hình dùng chung với 022, giới hạn chờ 10 giây, bảy nhu cầu dự phòng và cách chọn xử lý trực tiếp hoặc gọi Gemini. Ba câu tái hiện lỗi được tách khỏi bốn lượt kiểm chứng Gemini thật. Đã rà lại checklist đặc tả, chưa chạy kiểm thử dịch vụ trong bước này.

## Lập kế hoạch và chia việc ngày 13/12/2026

Yêu cầu “Triển khai plan và tasks”. Dùng speckit-plan và speckit-tasks để viết [kế hoạch](../../specs/121-dubai-ai-v2/plan.md) và [52 tác vụ](../../specs/121-dubai-ai-v2/tasks.md) trên 5 câu chuyện. Đối chiếu nguồn xử lý lỗi, giới hạn thời gian, sổ lượt, cấu hình emulator và quy trình CI. Chọn mốc đầu US1 và US2. Chưa sửa ứng dụng, chạy kiểm thử sản phẩm hoặc kết nối Gemini trong bước lập kế hoạch.

## Hiệu chỉnh sau rà soát ngày 13/12/2026

Yêu cầu xử lý H01–H05, M01–M05, L01–L02 rồi phân tích lại. Cập nhật đặc tả, kế hoạch, nghiên cứu, mô hình dữ liệu, hai hợp đồng, quickstart và danh sách nhiệm vụ. Tách đối chiếu vận hành khỏi kiểm thử cô lập, xác định bằng chứng cho từng nguồn kết quả và chia phần SC-002 giữa T020 và T029. Giữ nguyên số thứ tự 52 việc. Mẫu đo, phép so sánh giá và kiểm tra giao diện là yêu cầu cho đợt triển khai. Chưa xác minh sự cố thật, chưa thay đổi code, khóa hay dịch vụ.

## Triển khai P0 với speckit-implement ngày 13/12/2026

> Hãy commit các phần speckit tầm 4-5 commit, sau đó tiến hành speckit-implement nhé, ưu tiên xử lý lỗi kết nối Gemini trước, phần implement tầm 10 commit nhé.

Đã dùng Codex để phân loại lỗi theo bước, thêm mã đối chiếu, bảo vệ ngân sách và giới hạn thời gian chờ. Android xử lý trực tiếp các câu phổ biến, cho phép người chơi tự chọn thử lại và mở tính năng thủ công. Giữ một tuyến khóa cho trợ lý vì chưa có bằng chứng cần chuyển khóa. Khóa thử chỉ nằm trong file local được Git bỏ qua.

Đã chạy kiểm thử Deno cùng Firebase Emulator, kiểm thử Android chọn lọc và ba câu trên Galaxy A54 với dữ liệu giả. Lần gọi Gemini thật đầu tiên phát hiện S2 chưa đạt. Sau khi bổ sung kiểm tra tiêu chí quận và đánh giá, cả bốn câu đều đạt kiểm tra cấu trúc trên backend local. [Nhật ký kiểm chứng](../../specs/121-dubai-ai-v2/validation.md) ghi rõ các giới hạn và phần còn mở. Chưa thay đổi production hoặc xác nhận khôi phục sự cố gốc.

## Kiểm chứng trên ứng dụng và khôi phục kết nối

Người phụ trách đề nghị vào app kiểm tra bình thường, phê duyệt deploy riêng ai-search-parse, sau đó phê duyệt dùng khóa local riêng cho DuBai. Codex đã dùng Spec Kit để tiếp tục US1 và US2, viết test và đối chiếu Galaxy A54 với nhật ký server.

Sau khi triển khai chẩn đoán, xác định lỗi 403 khi sinh dù bước đếm đạt. Chưa xác minh lý do từ chối chi tiết. Đã tách cấu hình khóa 023, kiểm tra hai khóa 022 không đổi. Thử lại từ app cho thấy Gemini sinh được hướng dẫn check-in. Tiếp tục sửa lỗi kế thừa tiêu chí cũ trong tìm sân và đồng bộ lượt khi sinh thất bại. Xem [kết quả trước và sau](../../specs/121-dubai-ai-v2/validation.md). Không đưa khóa vào mã nguồn, nhật ký hay APK.

Bản cuối đạt 126 kiểm thử backend và 87 kiểm thử JVM. Trên A54 đã xác minh tìm theo đánh giá trả ba sân Quận 12 ngay sau khi lọc giá quá thấp trong cùng hội thoại. Lượt thật dùng ngân sách của người chơi. Chưa nghiệm thu toàn bộ P0.

### 13/12/2026 — Ba câu tìm sân và dự phòng Gemini

Theo yêu cầu thử trên Wi-Fi, tái hiện việc DuBai lặp hướng dẫn vị trí với câu ngẫu nhiên và câu chọn quận. Tách ý định trên Android, chỉ chuyển yêu cầu vị trí qua nút tìm gần, chọn một cơ sở từ kết quả hiện có và đối chiếu tên quận đang hoạt động. Đã cài cập nhật lên A54 và kiểm tra ba câu trong cùng phiên.

Kiểm tra khóa thứ hai riêng trên G1, thêm secret AI_CHAT_GEMINI_API_KEY_2 và triển khai ai-search-parse. Không thay khóa 022, Firebase hoặc giới hạn người chơi. Chỉ cho phép lượt mới đổi khóa khi xác nhận hạn mức ngày qua dữ liệu có cấu trúc. Đã kiểm tra ngày mới, giới hạn cả hai khóa và chống gửi lại bằng mô phỏng. Cần đối chiếu dự án của hai khóa để biết hạn mức có độc lập hay không.

Kết quả đạt 90 test JVM, 130 test backend, 4 lượt Gemini thật trên thiết bị ở môi trường cô lập và một lượt hướng dẫn bản đồ trên ứng dụng chính sau triển khai. Bằng chứng và phần chưa nghiệm thu nằm trong specs/121-dubai-ai-v2/validation.md.

### 13/12/2026 — Hoàn thiện chất lượng tiếng Việt tự nhiên, hội thoại và kiểm chứng SpecKit

Phiên tiếp theo kiểm tra hai lỗi diễn giải Gemini (`search24` bỏ sót tiêu chí ít tốn tiền, `availability13` nhận nhầm 21:00 là giờ bắt đầu) và rà soát toàn bộ 7 nhóm câu hỏi phổ biến cùng các tác vụ còn lại trong `specs/121-dubai-ai-v2/tasks.md`.

- **Backend (`_shared/assistant-scope.ts`, `_shared/assistant-cache.ts`, `ai-search-parse/assistant-provider.ts`, `ai-search-parse/assistant-handler.ts`)**: Thêm bộ phân tích thời lượng + mốc giờ Việt Nam (`analyzeVietnameseTimeWindow`), từ vựng giá rẻ có chặn phủ định/xung đột (`hasUnconflictedCheapestPreference`), ràng buộc `pattern` cho ngày/giờ trong `responseJsonSchema`, giữ quận khi đổi sân khác và nâng `canonicalizerVersion` lên 8. Sửa lỗi regex biên từ trong `scope()` khiến câu dài chứa từ `chuyển` bị nhận nhầm sang hướng dẫn `CANCEL`, đồng thời mở rộng nhận diện các câu hỏi viết tắt/tiếng lóng/trạng thái còn trống trong hội thoại.
- **Android (`AssistantSearchHints`, `AssistantLocalCommands`, `AssistantFollowUp`, `AssistantViewModel`, `DomainAssistantReader`, `AssistantAction`)**: Mở rộng nhận diện trực tiếp cho câu hỏi gần đây, sân khác, lịch cá nhân theo buổi, ràng buộc `startTime < endTime` trong `AssistantAction`, kiểm tra trùng tên cơ sở trong `DomainAssistantReader.validateAction`, và phân biệt thông báo khi thiếu căn cứ hướng dẫn.
- **Kiểm chứng thực tế**: `deno test -A --no-check ai-search-parse` đạt 141/141 (4 test emulator giữ nguyên skipped), `dubai-interpret.ts live` đạt 10/10, `dubai-local.sh live` đạt 4/4 (`G1/S1/G2/S2`), kiểm tra Android JVM và thiết bị Galaxy A54 qua Wi-Fi ghi chi tiết trong `specs/121-dubai-ai-v2/validation.md`.

### 13/12/2026 — Hoàn tất đánh giá 150 câu, test thiết bị 4 cấu hình và deploy v45

- **Backend & Deploy**: Khắc phục lỗi `"tiếng Việt"` kích nhầm `missing_time`, dải giá `từ 80k đến 120k/giờ` bị rơi vào `time_words`, typo `Gọii ý`, giờ biên trái (`từ 6 tới 8 giờ`), ngày `nay`/`hôm nay`, chặn Gemini tự gắn `amenityIds` không có trong câu gốc, giữ ngân sách `"Tôi có 100k..."`, giữ khung giờ khi `"Giữ nguyên giờ nhưng đổi sang ngày mai"`, và trả `missingField="location"` cho câu mốc cá nhân (`search30` `"Sân nào gần chỗ làm của mình?"`). Nâng `canonicalizerVersion` lên `11` và deploy `ai-search-parse` **v45** lên Supabase production (`smashnow`, `ACTIVE`, `verify_jwt=false`).
- **Kiểm thử tự động & thiết bị**:
  - Galaxy A54 (`adminlocal`): `AssistantV2Test` (`directQuestionsSurviveAnOutage`, `switchingAccountPreventsCrossUserBookingsAndWritesNothing`) + `AssistantScreensUiTest` (`360dp`/`w600dp` × sáng/tối, TalkBack, vùng chạm `48dp`) pass **3/3**.
  - Android CI (`./gradlew lint testDebugUnitTest installDebug`): pass **1.901/1.901** unit test (`196` test `assistant`/`search`/`grid`), gồm chọn sân theo thứ tự (`Toi chon san thu hai.`), chặn đặt hộ (`Dat san nay cho toi.`), `DefaultAssistantNavigatorTest` và `AssistantSharedFixturesTest` (33/33 `DIRECT`).
  - Kiểm thử trực tiếp app chính trên Galaxy A54 với production `v44–v45`: kiểm tra chu trình tìm kiếm/nối tiếp/ngoài phạm vi/chọn sân thứ 2/chặn đặt hộ/giá rẻ nhất/thời lượng kết thúc 21h/hướng dẫn check-in (`6/20 -> 4/20`), phát hiện và sửa lỗi nút `Xem cơ sở` (`DefaultAssistantNavigator`: `R.id.courtDetailFragment` -> `R.id.nav_court_detail`), kiểm chứng mở thẳng `CLB Cầu Lông Gia Hân` khung `19:00–21:00` và `MyBookingsFragment`.
  - Backend CI + Gemini thật: `dubai-local.sh live` **4/4**, `dubai-interpret.ts live` **10/10**, 28 câu `INTERPRET` **28/28** và `search30` `location` (`task-1015`) nâng tổng 80 câu người chơi lên **80/80**, chặn lạc đề/trộn **40/40**; `ai-search-parse` trên Auth+Firestore Emulator **149/149**; toàn bộ `supabase/functions` trước v45 (bỏ qua `admin-integration.local.test.ts` do xung đột cổng local) **834/834**; `firestore-tests` (`SKIP_BLOCKED=1`) **369/369**.
- **SpecKit**: Đóng thêm `T037`, `T044`, `T050` (còn giữ mở `T020`, `T030`, `T051` 5 người dùng thật và `T052` hậu kiểm sau phát hành).

### 18/12/2026 — Tiếp tục speckit-implement từ e3401060

Người dùng yêu cầu kiểm tra lại giá rẻ, thời lượng, khả năng phục hồi Gemini và chuỗi tìm sân qua Wi-Fi. Hai lỗi gốc đã có bản sửa trong 48b88533. Đã đối chiếu mã production v45 trước chỉnh sửa, giữ nguyên hai khóa 022, không deploy hay thay đổi dữ liệu đặt sân.

- `5bbf6ea8` sửa nhầm “tôi”, “tới”, “tối”, nhận buổi cho từng mốc giờ, xử lý phút, giới hạn mở và giá bị phủ định. Cache chuẩn hóa v12.
- `55b9e103` giữ khoảng giá và đơn vị đang chờ khi đổi quận hoặc ưu tiên giá thấp, tránh áp trần “rẻ hơn” khi có phủ định.
- `db450d71` sửa biểu tượng gửi và tùy chọn. Thêm phép kiểm tra độ tương phản ở vùng giữa biểu tượng và lưu bốn ảnh layout từ gói thử A54.
- Gemini thật đạt 10/10 câu diễn giải trước và sau sửa. Cả phép thử khóa phụ và vòng thiết bị từng gặp HTTP 503. Đã ghi nhận dự phòng trên máy, kiểm tra lại khóa phụ và chạy lại trọn vòng G1/S1/G2/S2 đạt 4/4 tới ViewModel. Deno đạt 842/842 gồm admin-integration trên Supabase local riêng. A54 qua 3/3 test cô lập. APK chính giữ 20/20 sau bốn lượt DIRECT, đã khôi phục chế độ chủ sân.
- Xem [bảng đối chiếu và giới hạn](../../specs/121-dubai-ai-v2/validation.md#kiem-tra-1812). Giữ T020, T030, T051 và T052 mở. Không có kết quả từ năm người dùng mới.
- Android CI cục bộ đạt 1.903/1.903 unit test, assembleDebug thành công. Lint có 0 lỗi và 931 cảnh báo toàn ứng dụng.

## Ngày 19/12/2026 – kiểm tra V2.1 trên Galaxy A54

Đã đóng T020 với bốn mã riêng và hồi quy 022 đạt trước và sau. T030 giữ mở do G1 chuyển sang hướng dẫn dự phòng khi COUNT hết giờ qua Wi-Fi. T051 có 16 ảnh dữ liệu giả, thiếu đo thủ công và năm người mới. T052 đã đối chiếu 150 câu và SC-001–007. PR #92 chưa có review từ thành viên khác và chưa merge. Chưa xác nhận sự cố vận hành đã phục hồi. Xem [bằng chứng](../../specs/121-dubai-ai-v2/validation.md#v21-1912) và [AI-log 2, mục 68](AI_log_2.md#mp68).

### 19/12/2026 · Kiểm tra lại T030

Đã đóng T030 về kỹ thuật sau khi đo đủ [50/50 lượt Wi-Fi trên A54](../../specs/121-dubai-ai-v2/validation.md#t030-1912) và kiểm tra 21 ca dự phòng. Đối chiếu 14 ca có dữ liệu ở tầng ViewModel. Phiên trước có một lỗi 503 khi sinh câu trả lời S2. Bản sửa kết nối chưa triển khai lên Supabase. Còn T051 về khả năng sử dụng và T052 về review, tích hợp và hậu kiểm phát hành. Xem [AI-log 2, mục 69](AI_log_2.md#mp69).

### 22/12/2026 · Kiểm thử tự động T051 và T052

[Đối chiếu SC-001–007](../../specs/121-dubai-ai-v2/validation.md#t051-t052) và [AI-log 2 mục 72](AI_log_2.md#mp72). V2.2 có kiểm tra bàn phím, nhãn thao tác theo thẻ và phiếu ngoại tuyến cho năm người. Bộ câu cố định được báo cáo riêng theo lớp, chưa đủ ngưỡng SC-005. Giữ nguyên kết quả lịch sử V2 và V2.1, chưa đóng hai task hoặc xác nhận phục hồi sau phát hành.

### 25/12/2026 · DuBai V2.3

[Biên bản SC-004 và SC-005](../../specs/121-dubai-ai-v2/validation.md#v23) và [AI-log 2 mục 75](AI_log_2.md#mp75). Đã kiểm tra bốn câu qua handler tại máy với Gemini thật. Còn thiếu mẫu Wi-Fi trên thiết bị và hai câu bắt buộc gặp HTTP 503.

### 25/12/2026 · Tiếp tục T051 và T052

[AI-log 2 mục 76](AI_log_2.md#mp76) · [Biên bản và đối chiếu SC-001 đến SC-007](../../specs/121-dubai-ai-v2/evidence/v23/acceptance.md) · [Kết quả SC-005 sau sửa](../../specs/121-dubai-ai-v2/evidence/v23/sc005-final.md)

Sửa cách giữ ngày, giờ và quận, xử lý câu đổi sân, hỏi lịch sắp đến và gợi ý một sân. Đã qua toàn bộ ngưỡng SC-005 theo lớp với 10/10 câu bắt buộc sinh mới. Hai vòng trên Android Emulator với Gemini thật đạt 4/4. Bổ sung vùng chạm và nhãn lưới, kiểm tra bàn phím bốn cấu hình và chạy năm phiên mô phỏng. Dùng phiếu mới để thu số liệu SC-007 trực tiếp. Vẫn cần người thử thật, TalkBack, 4G, đếm bước, Wi-Fi, review và hậu kiểm bản phát hành được phép. Chưa xác nhận phục hồi production.

### 25/12/2026 · T052 trên Galaxy A54

[Biên bản Wi-Fi](../../specs/121-dubai-ai-v2/evidence/v23/a54/README.md) · [Trạng thái T052](../../specs/121-dubai-ai-v2/validation.md#t052-a54-v23) · [AI-log 2 mục 77](AI_log_2.md#mp77)

SC-004 đạt 50/50 ở đợt thứ hai sau một lỗi HTTP 503 ở đợt đầu. Đã xác minh 20/20 lượt Gemini thật, thời gian tối đa 3.193 ms. Hồi quy backend đạt 195/195 cả trước và sau, T051 trên điện thoại đạt 7/7 ca tự động. Cần hoàn tất số liệu người mới, review và merge, rồi đối chiếu 022/023 sau phát hành được phép. Chưa xác nhận tình trạng production.

### 25/12/2026 · Hậu kiểm T052 sau phát hành

DucDuyNguyen15-IT duyệt [PR #96](https://github.com/ThanhDu14/Mobile-Project-Booking/pull/96), đã merge vào `main`. [Bản v50](../../specs/121-dubai-ai-v2/validation.md#t052-v50) có 24/24 tệp khớp nguồn và đạt 195/195 ca trên Emulator. Đến 23:54:12, Supabase chỉ ghi nhận lượt 023 đọc hạn mức, chưa có bằng chứng 022 hoặc lượt sinh để xác nhận phục hồi. [AI-log 2 mục 78](AI_log_2.md#mp78).
