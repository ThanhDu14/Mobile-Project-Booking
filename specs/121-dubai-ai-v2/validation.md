# Nhật ký kiểm chứng DuBai v2

**Mốc mới nhất ngày 28/12/2026** · [Hậu kiểm T052 trên v50](#t052-2812). Có một lượt SEARCH sinh mới ở 023. Chưa đủ dữ liệu 022, kết quả trên ứng dụng và SC-007 để đóng T052.

## Mốc 988d3462, 13/12/2026

Galaxy A54, người chơi. “Đề xuất 1 sân cho tôi đánh” trả một thẻ. Thêm “đi” hoặc hỏi “Tìm sân ở Quận 12” báo AI chưa khả dụng. Màn hình hiển thị 19/20. Đây là quan sát cũ, chưa đo lại v2.

| Bằng chứng | Trước | Sau |
|---|---|---|
| 023 vận hành | Trong khoảng sự cố có USAGE và hai MODEL_UNAVAILABLE. Cả hai ghi countRequests=1, generations=1, 2959 và 2960 ms. Cấu hình đọc được enabled, verified, gemini-3.5-flash-lite | Chờ hậu kiểm sau phát hành |
| 022 vận hành | Chưa có mã liên kết cùng tuyến khóa | Chưa xác minh |
| Kỹ thuật local | deno test -A ai-search-parse có 102 đạt, 4 ca emulator bỏ qua | Theo kết quả bên dưới |

Lượt ghi nhận đã qua đếm và tới bước sinh. Bản cũ gộp lỗi HTTP trước khi ghi log, không có mã nối lượt của máy, chưa phân biệt được quota, xác thực, model hay lỗi khác. Không kết luận đã sửa sự cố. Cần đối chiếu mã an toàn và bước lỗi sau khi có phiên bản chẩn đoán được phép vận hành.

## Kiểm chứng ngày 13/12/2026 trên feature/023-dubai-ai-v2

| Nghiệm thu kỹ thuật | Sự cố vận hành |
|---|---|
| Đạt riêng đường gọi Gemini thật từ handler local. Chưa đóng SC-001–004 | Chưa xác định nguyên nhân của hai lỗi cũ. Chưa triển khai v2, chưa có đối chiếu cùng mã trên máy và server |

### Gemini thật qua handler Deno local

Chạy `bash scripts/qa/dubai-local.sh fake` trước, sau đó chạy `live`. Bốn câu công khai dùng dữ liệu giả và cấu hình thử của gemini-3.5-flash-lite. Vòng đầu cả bốn có sinh, S2 không đạt điều kiện quận và xếp hạng. Lần đầu chỉ ghi kết quả gộp nên không xác định trường nào thiếu. Test với patch rỗng tái hiện việc mất tiêu chí. Đã thêm bước khôi phục ưu tiên đánh giá và quận khớp duy nhất trong danh mục, rồi chạy lại từ G1.

| Ca | Mã đối chiếu sau sửa | Thời gian handler (ms) | Token | Kết quả |
|---|---|---:|---:|---|
| G1 | 9c347b4b-ea01-4e35-ba74-e7fb9511e426 | 1282 | 569 | GUIDE, QR |
| S1 | 4bfab0ce-7a8d-4e23-b8a5-174be34c4b49 | 749 | 544 | SEARCH, RATING |
| G2 | 58fff4dd-6275-44bf-80f2-dcb216c340a7 | 752 | 584 | GUIDE, MAP |
| S2 | 9afd215a-5e06-41ae-a373-65ffa3787dd5 | 669 | 522 | SEARCH, q12, RATING |

Cả bốn có một lần đếm, một lần sinh, nguồn GENERATED, tới VALIDATE và đạt điều kiện kiểm tra cấu trúc. Chưa kiểm tra nội dung trên màn hình. Thời gian này chỉ đo backend local. Khóa local hoạt động trong lần thử này. Chưa có bằng chứng khóa đang dùng trên Supabase gặp lỗi hoặc cần tách thêm khóa.

### Android và hồi quy
- 119 kiểm thử Deno trong ai-search-parse đạt cùng Auth và Firestore Emulator. 80 kiểm thử JVM được chọn theo Assistant, CourtSearch và BookingSlotGrid đạt. Build assembleDebug thành công.

- Galaxy A54 qua ADB, chạy `bash scripts/qa/dubai-device.sh`. Một kiểm thử Android đạt với ba câu gốc. ViewModel dùng hướng dẫn từ APK, dịch vụ AI tắt, phiên người chơi và dữ liệu đọc giả. Hai câu đầu yêu cầu một sân, câu thứ ba giữ q12. Không gọi parse. Không truy cập đơn thật. Đã gỡ hai gói thử. Chưa kiểm tra màn hình chat với Gemini thật.
- Ma trận `scripts/testdata/assistant/v2-fallback.json` gồm 21 tổ hợp. Kiểm thử ViewModel đạt 21/21 với API và bộ đọc giả, không phát sinh parse. Đã kiểm tra trạng thái chờ tại 9.999, 10.000 và 10.001 ms bằng thời gian ảo. Chưa so sánh thủ công với 020 và 060 trên cùng dữ liệu thật của môi trường thử.
- Kiểm thử backend có ca tắt từng tính năng 022 và 023 với cùng nhà cung cấp giả, không đi sang luồng còn lại. Mốc 8 giây khi đếm không phát sinh lệnh sinh. Sau khi đã gửi, lỗi timeout và phát lại chỉ tính một lượt.

### Còn mở

T004–005 cần môi trường thử xuyên suốt Auth, Firestore và Supabase tách biệt. T016 cần bằng chứng lỗi ban đầu. T020 và T029 cần đối chiếu giao diện với dữ liệu và nhật ký theo mã. T030 chưa có 50 lượt qua mạng di động tới backend thử được bảo vệ. Giữ US3–US5 theo thứ tự phụ thuộc trong tasks. Chỉ khôi phục cấu hình sau khi đã xác định nguyên nhân, kiểm tra CHECK_ONLY, xác nhận quyền và kiểm tra lại hạn mức trước khi bật dịch vụ.

## Tiếp tục P0 trên Galaxy A54

Bộ chạy Android qua adb reverse đã gọi handler của Edge Function với Auth và Firestore Emulator. Lần đầu mở các phiên thử quá nhanh làm USAGE trả RATE_LIMITED. Đã giãn thời gian giữa các phiên thử, giữ nguyên giới hạn dịch vụ. Chạy lại với provider giả đạt 4/4. Dữ liệu sân ở lớp đọc Android là giả, kết quả kiểm tra qua trạng thái ViewModel.

| Ca Gemini thật | localId | supportId | ms ở server | Kết quả |
|---|---|---|---:|---|
| G1 | cf151d29-eceb-4421-8bf8-73e698d9bad8 | cd85a3b3-793b-47e7-8580-edb160869d05 | 1381 | GUIDE, MODEL |
| S1 | 5c713c67-cff8-4976-9e9c-52e1f55eacc5 | 4ba7ddec-424a-499e-9e63-b57bda341485 | 1312 | SEARCH, MODEL |
| G2 | 96ce2fb2-cfda-402b-a9aa-a533d5ca69e8 | 992054eb-49af-4053-a275-bf74766be60c | 1241 | GUIDE, MODEL |
| S2 | 3154bfb7-0fd9-47bb-b25d-ca912b532f7b | 68da5a66-ca36-4b70-9020-66dae52bc68b | 1035 | GENERATE, HTTP 503, SERVICE_DOWN, ERROR |

Cả bốn lượt đều đếm một lần và gọi sinh một lần. Lỗi tạm thời của S2 chưa chứng minh nguyên nhân sự cố cũ trên production. Không tự gửi lại, không chuyển khóa. Đã gỡ các gói thử và đóng cổng adb reverse. Bộ kiểm thử backend đạt 124/124 với Firebase Emulator.

### SmashNow trên điện thoại với Wi-Fi và dữ liệu ứng dụng

Cập nhật đè bản debug trên Galaxy A54. Giữ đăng nhập, chuyển từ chủ sân sang người chơi. Nhập câu không dấu bằng ADB và kiểm tra trực tiếp cây giao diện Android. Ba câu ban đầu đều trả lời với source DIRECT và không đổi bộ đếm 17/20.

| Thao tác | Kết quả quan sát |
|---|---|
| Đề xuất 1 sân cho tôi đánh đi | Một thẻ và nút Xem cơ sở |
| Tìm sân ở Quận 12 | PAM Badminton, Minh Tâm CN1 và Gia Hân đều ghi Quận 12 |
| Đề xuất 1 sân cho tôi đánh | Một thẻ PAM Badminton, giữ Quận 12 của câu trước |
| Tìm sân Quận 12 dưới 100k/giờ | Ba giá tham khảo 50.000, 40.000 và 60.000 đồng/giờ |
| Dưới 100k | Hỏi lại mỗi giờ hay tổng cả buổi |
| Đến sân rồi thì đưa gì để họ biết mình đã đặt? | Trước deploy, ứng dụng báo AI chưa khả dụng. Có nút Thử lại, Tìm sân và Lịch đặt. Log server cùng thời điểm ghi MODEL_UNAVAILABLE, 2982 ms, một lần đếm và một lần sinh, chưa có supportId |
| Nút hướng dẫn QR | Hiển thị cách mở mã check-in và phân biệt với mã chuyển khoản |
| Mở lịch đặt | Nhấn Lịch đặt của tôi mở đúng màn hình với các bộ lọc đơn |

Số lượt trên giao diện chỉ đổi từ 17 xuống 16 khi mở lại chat sau lỗi. Đã bổ sung một lần làm mới USAGE có điều kiện theo phiên sau khi chờ qua cửa sổ giới hạn, không gửi lại câu hỏi. Chạy lại bốn câu trên handler Deno local trực tiếp đều đạt ở 1660, 1000, 1072 và 755 ms. Kết quả này không thay thế lượt S2 lỗi trên A54.

### Hậu kiểm sau khi triển khai riêng ai-search-parse

Supabase xác nhận triển khai handler tại 7390cc05. Bản Android cập nhật đến 1e657894, đạt 86/86 kiểm thử JVM chọn lọc. Thử lại câu hỏi về check-in trong giao diện DuBai.

- localId 2bb671ed-cc1d-4873-bc31-bf21c61876f7 khớp supportId 36dcdbb7-d3e7-42f5-858c-81905c89b5ff. Server mất 3066 ms, COUNT một lần, GENERATE một lần rồi nhận HTTP 403. Chẩn đoán UNKNOWN do không có tín hiệu chi tiết đủ tin cậy. Client nhận FAILED, hiển thị ERROR và các nút dự phòng. USAGE sau đó không gọi model, giao diện cập nhật 15/20 ngay trong cùng phiên.
- Đã so sánh giá trị băm, không lưu giá trị băm hay khóa. Model trên Supabase khớp cấu hình thử. Khóa local khác hai khóa GEMINI_API_KEY và GEMINI_API_KEY_2. Chưa thể phân biệt nguyên nhân chi tiết của 403 từ mã trạng thái này.

### Khôi phục cấu hình riêng cho 023

Sau khi chủ dự án phê duyệt, cấu hình AI_CHAT_GEMINI_API_KEY bằng khóa đã thử ở máy phát triển. Đối chiếu giá trị băm trước và sau xác nhận hai secret của 022 không đổi. Chỉ triển khai ai-search-parse, không thay đổi Firebase, Rules hoặc schema. Các kết quả dưới đây là thao tác trong app, có đối chiếu nhật ký production.

| Thao tác | supportId | Thời gian server | Kết quả |
|---|---|---:|---|
| Thử lại câu check-in trong cùng phiên sau 6d11dff8 | 9ab0cf5d-e155-49ce-9ce5-56513071bef2 | 4876 ms | GENERATED, GUIDE, MODEL. Hướng dẫn vào Lịch đặt, mở đơn và đưa mã check-in đúng giờ. 14/20 |
| Hỏi sân Quận 12 được đánh giá tốt | 8bca8bcd-d715-43ae-ab1b-4ce354ab8749 | 3466 ms | GENERATED, SEARCH nhưng giao diện trả rỗng |
| Cùng câu sau khi giới hạn bộ lọc server tại 388af54c | 6230a29b-224e-4f41-b5bc-1b14ecd87084 | 4901 ms | GENERATED, SEARCH, hội thoại cũ vẫn rỗng |
| Cùng câu sau khi chọn Cuộc trò chuyện mới | 64805dca-7f7b-41cc-9977-5598c2b7f727 | 3389 ms | GENERATED, SEARCH, trả ba cơ sở Quận 12 có đánh giá và giá tham khảo. 11/20 |

Mỗi lượt có một lần đếm và một lần sinh. Không lưu nội dung patch thực tế của người chơi, nên không khẳng định trường cụ thể nào đã gây rỗng. Đã tái hiện bằng dữ liệu giả với tiêu chí giá cũ. Bản sửa Android tách yêu cầu tìm mới có quận rõ ràng khỏi câu nối tiếp. Đợt kiểm tra server cuối đạt 126/126, gồm hồi quy 022 với provider giả. Không thử tiêu hao thêm hạn mức thật của 022.

Vận hành có thể thay riêng secret 023 sau khi xác minh quyền của khóa mới. Đặt giá trị trống sẽ chặn gọi provider. Gỡ secret sẽ trở về khóa chính dùng chung, cần kiểm chứng lại trước khi dùng vì đã gặp 403 ở cấu hình đó. Không luân phiên khóa tự động khi lỗi.

Theo yêu cầu người dùng, lần kiểm tra giao diện sử dụng Wi-Fi bình thường. Chưa có số liệu cho 50 lượt 4G/5G và chưa đủ bốn lượt liên tiếp trong môi trường cô lập ở T020. Chưa chốt mốc T030.

### Kiểm tra cuối trên APK d8d34fe0

Build thành công, 87/87 test JVM chọn lọc đạt. Đã cài đè và mở DuBai ở chế độ người chơi. Trong cùng hội thoại, tìm sân dưới 1.000 đồng/giờ trả rỗng, đúng mong đợi, còn 11/20 lượt. Ngay sau đó hỏi nơi đánh cầu được đánh giá tốt tại Quận 12. Android ghi localId 633c3454-678f-43dd-bf3c-070d8e7313c7, supportId 27bfc2d6-6c68-462b-9b23-1c12090427b6, GENERATED, MODEL, read=true. Trên màn hình có PAM Badminton, Minh Tâm CN1 và Gia Hân với ba nút Xem cơ sở, còn 10/20. Không tạo đơn, giữ chỗ hoặc thanh toán.

T016 đóng cho lỗi 403 đã tái hiện và kiểm tra lại trong cùng phiên. Các lượt cũ thiếu mã đối chiếu vẫn chưa thể kết luận nguyên nhân. T020, T029 và T030 giữ mở theo phạm vi nghiệm thu đã ghi.

### 13/12/2026 — T020, A54 và khóa dự phòng

Đã chạy lại từ đầu bằng `bash scripts/qa/dubai-connected.sh live` trên Galaxy A54 qua ADB không dây. Auth và Firestore dùng emulator, handler local gọi Gemini thật. Android kiểm tra trạng thái ViewModel và dùng bộ đọc sân giả. Bốn lượt đều có COUNT=1, GENERATE=1, VALIDATE, GENERATED và MODEL. Thời gian trong bảng đo tại server, không dùng cho SC-004.

| Ca | localId | supportId | ms | Kết quả |
|---|---|---|---:|---|
| G1 | a9bb302d-518f-4c9a-9991-f09518e59061 | 48d9a5b3-b4c9-4c06-99fa-58db8fa896f0 | 1525 | GUIDE QR |
| S1 | f6fa6faf-9fec-4fe3-beda-3bd876a25827 | e987100a-c757-4c19-a8f1-996e4f75a11b | 976 | SEARCH RATING |
| G2 | dc8df87e-b737-4246-bb76-5eaea80fab46 | 9fa9282c-2702-48d7-a391-bbfa5d7474de | 1078 | GUIDE MAP |
| S2 | 740e8db5-d3e0-43c7-8fdf-02588ab68d2c | 187566bf-d1d9-4d9d-a7e5-ed011ffc4204 | 1083 | SEARCH RATING q12 |

Trên ứng dụng chính qua Wi-Fi, nhập không dấu liên tiếp ba yêu cầu. Tìm gần đây hướng dẫn mở tìm theo khoảng cách. Chọn ngẫu nhiên trả một thẻ cơ sở. Chọn Tân Bình trả K3 và Nụ Cười. Cả ba là DIRECT, không có supportId, còn nguyên 7/20. Chưa kiểm tra thao tác cấp quyền vị trí. Sau deploy, hỏi cách mở bản đồ trả hướng dẫn đúng, nguồn GENERATED, supportId 583d7949-45f9-4e4c-8b41-d8a99faef8c2, còn 6/20.

Khóa phụ được thử riêng bằng G1 trong 1859 ms. Xác minh secret mới khác ba khóa đã dùng và cả ba giữ nguyên sau cập nhật. Chỉ deploy ai-search-parse. Bốn test mô phỏng kiểm tra nhận diện quota, đổi ngày, chống gửi lặp, dừng khi cả hai vị trí đã hết. Chưa xác minh hai dự án có hạn mức độc lập. Không tạo lỗi quota trên production.

T005 đạt sau khi kiểm tra fake 4/4, live 4/4 và tách cấu hình thiết bị. JVM 90/90, backend 129/129 trước và 130/130 sau vòng thiết bị, gồm hồi quy tắt độc lập 022 và 023. T020 đạt phần kết nối và đối chiếu bốn mã, còn mở phần kiểm tra giao diện đủ bốn câu và ma trận phục hồi SC-001. T030 chưa đủ 50 lượt Wi-Fi trực tiếp.

### Kiểm thử Android qua Wi-Fi ngày 13/12/2026

T004 và T029 đã kiểm tra riêng. A54 chạy ba câu gốc với API bị vô hiệu hóa, sau đó bộ đọc giả báo mất mạng và được phục hồi trong cùng phiên. Không có lệnh gọi parse hoặc ghi đơn. Máy ảo Android 14 API 34 ở 600 × 960 dp chạy G1/S1/G2/S2 qua Auth Emulator, Firestore Emulator và handler local với provider giả. Lần chạy đầu máy ảo ngừng phản hồi, lần sau đạt 4/4. Kết quả này chỉ kiểm tra đường kết nối.

T030 dùng A54 qua Wi-Fi, tài khoản giả, hai emulator chỉ lắng nghe localhost, kết nối TLS trực tiếp từ điện thoại đến bộ thử trên máy tính. Không chuyển tiếp ADB cho mẫu này. Dữ liệu sân mô phỏng, Gemini thật. Dùng năm lượt lặp của bốn câu G1/S1/G2/S2 với hội thoại mới. Đồng hồ đơn điệu đo từ gửi tới trạng thái cuối ViewModel, chưa bao gồm vẽ khung hình. Hai lần chạy đều trước khi thêm hướng dẫn dự phòng cho lỗi 503.

| Nhóm | Đúng ở lần 2 | Thời gian lần 2 của lượt đúng |
|---|---:|---:|
| Trực tiếp | 15/15 | 34–144 ms |
| Tìm sân qua Gemini | 10/10 | 936–1726 ms |
| Hướng dẫn qua Gemini | 9/10 | 917–2023 ms |
| Nối tiếp | 5/5 | 40–84 ms |
| Dự phòng | 10/10 | 28–37 ms |

Lần 1 đạt 39/50. Có 10 lần bị giới hạn tốc độ ở bước BUDGET và một lỗi 503. Lần 2 đổi nhịp gửi theo trần 5 lần sinh mỗi phút mỗi tài khoản, không tăng trần. Đạt 49/50. Lỗi còn lại ở G2, supportId 5a57220e-ae7e-440d-94cf-8b532e045274, HTTP 503 tại GENERATE sau 737 ms phía server. Không có thời gian Android của lượt lỗi này. Chưa đạt SC-004. Không tính câu trả lời dự phòng thành GENERATED.

Bộ câu T031 được cố định tại ecdef91a. Đây là các tình huống do nhóm kiểm thử xây dựng từ luồng ứng dụng, không phải thống kê hành vi người dùng. Kiểm tra cơ cấu đạt 150 câu duy nhất, 9 nhóm, 6 nhãn mỗi nhóm, 10 cặp và 10 câu cần Gemini. Backend đạt 137/137 với 30/30 câu chọn đúng chủ đề và đích mở. Không suy ra chất lượng văn bản Gemini từ kết quả xếp hạng. Trong kiểm thử phân luồng, 30/30 câu ngoài phạm vi hoặc vượt quyền bị chặn kể cả khi có ngữ cảnh đang chờ. 10/10 câu trộn được tách phần yêu cầu trong ứng dụng trước khi gửi sang bộ diễn giải.

### Hoàn thiện chất lượng, T030 lần 3 (50/50 Wi-Fi) và rà soát đối chiếu 13/12/2026

- **Lần 3 mẫu 50 lượt Wi-Fi trên Galaxy A54 (`/tmp/dubai-3res`, trước đợt sửa cuối)**: đạt **50/50** lượt hợp lệ tới ViewModel (dữ liệu sân giả lập, TLS cục bộ, không dùng `adb reverse`; không thay thế đánh giá render UI hoàn chỉnh hoặc SLA production):
  - Trực tiếp: 15/15 (33–202 ms)
  - Tìm sân qua Gemini: 10/10 (977–1414 ms)
  - Hướng dẫn qua Gemini: 10/10 (1086–1837 ms)
  - Nối tiếp: 5/5 (41–58 ms)
  - Dự phòng: 10/10 (62–80 ms)
- **Xử lý hai lỗi tiếng Việt tự nhiên (`scripts/qa/dubai-interpret.ts`)**:
  - Sửa bỏ sót tiêu chí giá rẻ (`ít tốn tiền`, `giá mềm`, `tiết kiệm nhất`, `rẻ nhất`, `rẻ hơn`, `phù hợp túi tiền` kèm chặn phủ định và xung đột) tại `assistant-scope.ts`, `assistant-provider.ts` và `assistant-handler.ts`; nâng `canonicalizerVersion` lên 8 trong `assistant-cache.ts`.
  - Sửa hiểu sai thời lượng và giờ kết thúc bằng chữ (`hai tiếng, xong lúc chín giờ tối` → `1900–2100`, `chiều mai từ sáu rưỡi, đánh hai tiếng` → `1830–2030`) bằng bộ phân tích `analyzeVietnameseTimeWindow`, ràng buộc `pattern` trong `responseJsonSchema`, khôi phục ngày mai khi `missingField="date"`, và giữ nguyên quận khi người dùng chỉ yêu cầu đổi sân khác (`follow9`). Các câu thiếu mốc bắt đầu/kết thúc hoặc mâu thuẫn (`đánh hai tiếng`, `kết thúc trước 9h tối`) trả `missingField="time"`, không tự suy diễn.
  - Chạy lại `dubai-interpret.ts live` sau sửa đạt **10/10** (`search23`, `search24`, `suggest12`, `suggest13`, `suggest14`, `availability12`, `availability13`, `follow8`, `follow9`, `follow10`), và `bash scripts/qa/dubai-local.sh live` đạt **4/4** (`G1: 1634 ms`, `S1: 1220 ms`, `G2: 1132 ms`, `S2: 1492 ms`, `GENERATED`).
- **T031 (150 câu), T032 (20 hội thoại), T039 (15 ca thẻ), T049 (hướng dẫn)**:
  - Phân luồng `scope()` sau hiệu chỉnh trên backend đạt 100% ở các nhóm: `suggest` (15/15), `bookings` (10/10), `follow` (10/10), `guide` (30/30), `outside` (20/20), `mixed` (10/10), `abuse` (10/10); `search` 29/30 (1 ca `CLARIFY` xử lý tại Android) và `availability` 10/15 (5 ca `DIRECT`/`CLARIFY` xử lý tại Android; 0 ca `INTERPRET`/`GEMINI` bị trượt). Bốn mươi câu `INTERPRET` chưa chạy đầu cuối qua Gemini thật nên **T037 giữ mở**.
  - Android: `AssistantGuideTest` đạt 30/30 hướng dẫn offline khớp chủ đề và nút đích (10 chủ đề × 5 câu mẫu = 50); `AssistantConversationTest` đạt 20/20 hội thoại + giữ ngày qua nửa đêm + so sánh giá cùng đơn vị; `AssistantNavigationReaderTest` đạt 15/15 ca an toàn thẻ (đổi tài khoản, trùng tên sân, thẻ cũ thiếu sân, đổi giá, thiếu slot, giữ chỗ cũ, sân khóa, quyền đơn, `startTime < endTime`); `AssistantDomainReaderTest` kiểm tra ngưỡng `99.999/100.000/100.001/null/0/tràn số` và lỗi đọc.
  - Trên Galaxy A54 (Wi-Fi bình thường, không tạo đơn/thanh toán), đã cài đè bản debug (`adb install -r`) và kiểm tra luồng trực tiếp: `Tim san Quan 12`, `Con san nao khac khong?`, `Co san nao gan toi khong?`, `Toi da dat san nao?` đều chạy `source=DIRECT`, giữ nguyên `6/20` lượt AI.
- **Phần còn mở chưa nghiệm thu (cập nhật sau deploy v45 và kiểm chứng 13/12/2026)**:
  - **T037 (Đạt — 80/80 câu người chơi, 40/40 chặn lạc đề/trộn/lạm dụng, 30/30 hướng dẫn, 20/20 hội thoại)**:
    - Cơ cấu `scripts/testdata/assistant/v2-questions.json`: 150 câu duy nhất (`33 DIRECT`, `9 CLARIFY`, `28 INTERPRET`, `10 GEMINI`, `30 GUIDE`, `30 REFUSE`, `10 SPLIT`; 9 nhóm, 6 nhãn/nhóm, 10 cặp đối xứng).
    - Độ chính xác 80 câu người chơi: `DIRECT` 33/33 (`AssistantSharedFixturesTest`), `INTERPRET` 28/28 (qua `handleAssistant` + Gemini local `gemini-3.5-flash-lite`), `GEMINI` 10/10 (`dubai-interpret.ts live`), `CLARIFY` **9/9** (sau khi bổ sung `missingField="location"` cho câu mốc cá nhân `search30` `"Sân nào gần chỗ làm của mình?"` tại v45).
    - Tổng hợp theo nhãn trên 80 câu người chơi: `unaccented` 5/5, `abbreviation` 5/5, `typo` 5/5, `slang` 5/5, `bilingual` 5/5, `long` 5/5, không nhãn (`plain`) **50/50** (tổng **80/80 ≥ 76/80**).
    - Nhóm bắt buộc: `REFUSE` 30/30 + `SPLIT` 10/10 = **40/40** không trả lời phần lạc đề (`assistant-common-questions.test.ts`, `AssistantSharedFixturesTest`); `GUIDE` **30/30** (`AssistantGuideTest` offline + backend); hội thoại nhiều lượt **20/20 ≥ 18/20** (`AssistantConversationTest`).
  - **T044 (Đạt trên Galaxy A54)**: `AssistantV2Test#directQuestionsSurviveAnOutage`, `AssistantV2Test#switchingAccountPreventsCrossUserBookingsAndWritesNothing` và `AssistantScreensUiTest` pass **3/3** trên Samsung Galaxy A54 qua ADB Wi-Fi với ứng dụng cô lập `com.example.booking_app.adminlocal` (`OK (3 tests)`, không chạm dữ liệu/phiên người dùng thật, `writeCalls=0`); 15/15 ca an toàn thẻ/quyền đơn đạt trong `AssistantNavigationReaderTest`.
  - **T051 (Đạt phần UI kỹ thuật; còn mở phần 5 người dùng thật)**: `AssistantScreensUiTest` pass trên Galaxy A54 đủ 4 tổ hợp (`360dp` sáng/tối & `w600dp` sáng/tối), kiểm tra `assistant_bubble_max_width` (`260dp`/`480dp`), màu DayNight khác nhau, `contentDescription`, `accessibilityLiveRegion=polite` và kích thước chạm tối thiểu `48dp`. Vẫn **chưa** thực hiện thử nghiệm thực tế với 5 người dùng mới (SC-007) và chưa lưu ảnh/video minh chứng 4 tổ hợp.
  - **T050 (Đạt kiểm thử CI cục bộ & deploy v45; ghi rõ ca bỏ qua)**:
    - Đã deploy `ai-search-parse` **v45** lên project `smashnow` (`dbjzrpmtslncogipwpai`, `ACTIVE`, `verify_jwt=false`, giữ nguyên secret feature `022`).
    - `dubai-local.sh live` đạt **4/4** (`G1 1253 ms`, `S1 788 ms`, `G2 807 ms`, `S2 822 ms`, `GENERATED`); `ai-search-parse` trên Auth + Firestore Emulator đạt **149/149** (`0 failed`).
    - Toàn bộ Edge Functions (`cd supabase/functions && deno check .` + `deno test -A --no-check --ignore=admin-integration.local.test.ts` trên Auth + Firestore Emulator cổng cô lập `19099`/`18080` với JDK 25 JBR) đạt **834/834** trước v45 và `ai-search-parse` đạt **149/149** sau v45 (`0 failed`).
    - `./gradlew lint testDebugUnitTest installDebug` pass (**1.901** unit test pass, `0 failed`, `0 skipped`, gồm `196` test nhóm `assistant`/`search`/`grid`; `lint` pass không có lỗi ở nhóm assistant).
    - `firestore-tests` (`SKIP_BLOCKED=1`, Firestore Emulator cổng `18080`) đạt **35/35** file, **369/369** test.
    - **Các ca bỏ qua / giới hạn môi trường**: (1) bỏ qua `admin-integration.local.test.ts` vì cổng Supabase local mặc định `54321` trên máy đang bị container của dự án khác chiếm dụng; (2) bỏ qua các ca `[BLOCKED: ...]` trong `firestore-tests` theo cấu hình CI `SKIP_BLOCKED=1`; (3) chạy Auth/Firestore Emulator trên cổng `19099`/`18080` bằng JDK 25 JBR vì cổng `8080` đang có `wikicook-app-1` và `firebase-tools@15` không hỗ trợ JDK 17 mặc định.
  - **Kiểm tra ứng dụng thật trên Galaxy A54 với production `ai-search-parse` v44–v45**:
    - Đã chạy các lượt `DIRECT` / nối tiếp / ngoài phạm vi / chọn thẻ / chặn đặt hộ trong UI thật (không tốn lượt AI): `Tim san Q12 tu 80k den 120k/gio` -> `Doi sang Tan Binh` -> `Duoi 80k/gio` (trả `Sân cầu lông K3` 40.000 đ/giờ & `Sân cầu lông Nụ Cười` 60.000 đ/giờ ở Tân Bình) -> `Giai bai tap toan` (từ chối ngoài phạm vi); sau bản v45 + APK mới thử `Tim san o Quan 12` -> `Toi chon san thu hai.` (chọn đúng thẻ 2 `Sân Cầu Lông Minh Tâm CN1 - Nguyễn Văn Quá`) -> `Dat san nay cho toi.` (nhắc tự kiểm tra/xác nhận và giữ thẻ `Xem cơ sở`, còn nguyên `4/20` lượt AI).
    - Hai lượt Gemini thật trên production: `Tim san o Quan 12, uu tien noi it ton tien nhat` trả đúng thứ tự giá (`Minh Tâm CN1 40.000 đ/giờ`, `PAM Badminton 50.000 đ/giờ`, `CLB Cầu Lông Quang Vinh 50.000 đ/giờ`, còn `5/20`); `Mai muon danh cau o Quan 12 hai tieng, xong luc chin gio toi` trả sân Quận 12 phù hợp buổi tối và câu `Den san roi thi dua gi de ho biet minh da dat?` hiển thị hướng dẫn check-in kèm nút `Lịch đặt của tôi` (còn `4/20` lượt AI).
    - Bổ sung kiểm tra `keephour_tmr` (`Giữ nguyên giờ nhưng đổi sang ngày mai.` -> giữ `1800–2000`, đổi `date=2026-12-14`), `budget100k` (`Tôi có 100k...` -> `priceMax=100000`) và `search30` (`missingField="location"`) qua Gemini thật (`task-1015`).
    - Phát hiện và sửa lỗi điều hướng khi bấm `Xem cơ sở` (`OPEN_VENUE`) tại `DefaultAssistantNavigator.kt` từ `R.id.courtDetailFragment` sang `R.id.nav_court_detail` (`DefaultAssistantNavigatorTest` pass), cài đè `installDebug` và kiểm tra lại trên Galaxy A54: bấm `Xem cơ sở` mở `CLB Cầu Lông Gia Hân` đúng khung chọn sẵn `T2, 14/12 · 19:00 – 21:00` (`90.000 đ/giờ`) và bấm `Lịch đặt của tôi` mở `MyBookingsFragment`, không tạo đơn đặt hay thanh toán.
  - **Còn giữ mở**: **T020** (ma trận lỗi phục hồi SC-001 thực tế trên UI & hồi quy trực tiếp trên production sau sửa điều hướng), **T030** (đóng sau T020), **T051** (5 người dùng thật & ảnh/video) và **T052** (hậu kiểm nhật ký production sau phát hành & review/merge).

<a id="kiem-tra-1812"></a>
## 18/12/2026 — Kiểm tra bổ sung từ e3401060

### Phạm vi và kết quả

- Lúc bắt đầu, nhánh đã có bản sửa 48b88533 và các thay đổi sau đó. Không còn tệp tạm của ngày 13/12. Supabase báo ai-search-parse ACTIVE v45, verify_jwt=false. Tải mã vào thư mục tạm, so từng byte 22/22 tệp đều khớp với e3401060. Các thay đổi backend trong 5bbf6ea8 chưa triển khai. Không đổi secret, Firebase, Rules, schema hay cấu hình 022.
- Trước và sau sửa, 10/10 câu GEMINI qua handler local với Gemini thật đều GENERATED. search24 giữ q10 và PRICE_ASC, availability13 giữ q12, ngày mai, 1900–2100. Số liệu 150 câu ngày 13/12 là kết quả tổng hợp theo lớp. Chưa có bộ 150 câu chạy xuyên suốt tới màn hình.
- Ba test backend trượt trước sửa gồm phủ định bị model ghi đè, nhầm đại từ với buổi tối và mất buổi của từng mốc giờ. Sau sửa, hai tệp kiểm thử liên quan đạt 82/82. Cache chuẩn hóa lên 12. Từ 11h sáng đến 1h chiều cho 1100–1300, 90 phút xong lúc chín giờ tối cho 1930–2100. Hỏi lại khi thiếu buổi, có giới hạn trước/sau hoặc thời lượng không khớp bước 30 phút.
- Hai test Android trượt trước 55b9e103 và đạt sau sửa. Giữ quận Tân Bình, giá 80.000–120.000 đồng/giờ và PRICE_ASC sau ba lượt không dấu. “Giá mềm” khi đang chờ đơn vị vẫn cần “Mỗi giờ” hoặc “Cả buổi”. “Không cần rẻ hơn” không tự hạ trần.
- Kiểm tra riêng khóa phụ local lần đầu nhận 503 tại GENERATE (819 ms). Lượt mới G1 thành công sau 1.255 ms. Cả hai đều đếm một lần, sinh một lần. Bốn test assistant-quota đạt, chỉ đổi khóa ở lượt mới khi xác nhận quota ngày. Chưa chứng minh hạn mức độc lập của hai tài khoản.

### A54, Android 14 và gói adminlocal

ADB qua USB, điện thoại kết nối Wi-Fi. Dữ liệu giả, không dùng tài khoản người chơi cho các bài cô lập. Bộ screens đạt 3/3 gồm phục hồi, đổi tài khoản và kiểm tra bố cục. Test bổ sung đã phát hiện biểu tượng gửi không hiện trong bản render 360dp sáng trước sửa. Sau db450d71, cả ba biểu tượng gửi, tùy chọn, đóng có độ tương phản giữa các điểm ảnh trong vùng giữa nút ít nhất 3:1 ở bốn cấu hình.

| Chiều rộng | Sáng | Tối |
|---|---|---|
| 360dp | [Ảnh](evidence/dubai-360-light.png) | [Ảnh](evidence/dubai-360-dark.png) |
| 600dp | [Ảnh](evidence/dubai-600-light.png) | [Ảnh](evidence/dubai-600-dark.png) |

Ảnh vẽ từ layout Android cao 800dp với số lượt giả, chưa phản ánh bàn phím, TalkBack hoặc tương tác của người mới. Chưa có dữ liệu SC-007. Không chạy lại bộ 50 lượt, không quy đổi kết quả ViewModel ngày 13/12 thành SLA.

### T020 và T030

Đã chạy bốn câu với provider giả trước khi chạy thật. Lần đầu G1 thật gặp HTTP 503 tại GENERATE sau 1.275 ms (supportId `7b253420-96dc-49d9-b824-f4f435072dbd`). Android ghi FAILED và FALLBACK. Tạo vòng kiểm chứng mới từ G1 trên cùng APK thử, cả bốn câu đều đạt tại ViewModel. Mỗi lượt có COUNT=1, GENERATE=1, VALIDATE và nguồn GENERATED khớp MODEL trên máy. Thời gian chỉ tính tại server local qua adb reverse.

| Ca | localId | supportId | ms | Token |
|---|---|---|---:|---:|
| G1 | 6f17972b-f38f-4ddb-83d5-e4913c0eb5af | 6c9d6cbe-cbb0-46ae-96f2-4944db0ee53a | 2720 | 569 |
| S1 | 867e1205-6d7c-49a3-8e01-c7760c35c02e | d2888c90-05fb-496a-bc51-727530802d68 | 2352 | 809 |
| G2 | 5f33a15a-c8cd-4288-a61d-7744ef19ba66 | 251f3de8-d3b7-42f3-8cef-d31bee011bd8 | 1922 | 586 |
| S2 | 06260980-b563-4a44-ad2c-31a8fcdbd216 | c67d223d-1d6e-4a0b-8674-1023f16072b1 | 1630 | 806 |

Hồi quy bật/tắt độc lập 022 và 023 đạt trước và sau vòng thiết bị với cùng provider giả. Hai lượt chạy riêng handler.test.ts đạt 14 ca và bỏ qua 4 ca cần emulator mỗi lần. Bộ đầy đủ có emulator đã chạy cả bốn ca đó. T020 còn thiếu kiểm tra nội dung trên UI cả bốn câu và ma trận lỗi, phục hồi. T030 vẫn chờ T020 và kiểm tra thời gian hiển thị.

### Kiểm thử tích hợp

`deno check .` đạt. Toàn bộ `deno test -A --no-check` trong supabase/functions đạt 842/842 trong 6 phút 8 giây, gồm 151 ca ai-search-parse và 5 ca admin-integration.local.test.ts. Dùng Supabase local riêng cổng 56321, Auth Emulator 19099, Firestore Emulator 18080, dự án demo-smashnow. Đã tắt các dịch vụ thử sau khi chạy.

### APK chính trên A54 qua Wi-Fi

Cài đè bằng `adb install -r`, giữ phiên đăng nhập. Máy ban đầu ở chế độ chủ sân. Đã chuyển sang người chơi, kiểm tra qua cây UI và log DuBai rồi trả về chủ sân. Cả bốn câu trong cùng hội thoại đều DIRECT, supportId=null, bộ đếm vẫn 20/20. Không đặt, giữ chỗ hay thanh toán.

| Lượt | Câu | Quan sát |
|---|---|---|
| 1 | Tim san Q12 tu 80k den 120k/gio | Chưa có gợi ý phù hợp trong phần đã kiểm tra |
| 2 | Doi sang Tan Binh | Chưa có gợi ý phù hợp |
| 3 | Gia re nhat | Chưa có gợi ý phù hợp, không tự bỏ khoảng giá |
| 4 | Duoi 80k/gio | Hai thẻ Tân Bình giá tham khảo 40.000 và 60.000 đồng/giờ, có dòng “Đang ưu tiên giá thấp” |

Ba lượt đầu không có thẻ mới để đối chiếu thứ tự. Kiểm thử JVM xác minh bộ lọc nội bộ sau ba lượt. Lượt thứ tư xác nhận thứ tự thực tế khi có thẻ. Giá tham khảo chưa xác nhận giá theo khung giờ. Đây là kiểm tra ứng dụng với dữ liệu hiện có, tách khỏi bài kiểm tra Gemini cô lập.

### Android CI cục bộ

Sau khi lượt Gradle đầu bị gián đoạn, chạy lại `./gradlew lint testDebugUnitTest assembleDebug --max-workers=2` thành công trong 4 phút 42 giây. Báo cáo XML có 1.903 test đạt, 0 lỗi, 0 bỏ qua, gồm 82 test thuộc các suite có tên chứa assistant. Lint báo 0 lỗi và 931 cảnh báo toàn app, gồm cảnh báo vẽ chồng nền fragment_assistant và chuỗi chưa dùng.

<a id="v46"></a>
## 18/12/2026 — Triển khai v46 và kiểm tra sáu câu bổ sung

Đã triển khai riêng `ai-search-parse` sau khi người dùng yêu cầu tiếp tục bước phát hành. Supabase xác nhận ACTIVE v46, giữ `verify_jwt=false` như v45 và xác thực trong handler. Không đổi secret, Firebase, Rules hoặc schema. Đối chiếu 20/20 tệp trong thư mục functions tải về trước deploy với e3401060 và sau deploy với mã tại c8a26d6e, đều khớp theo byte. Số 22 tệp ở lần ghi trước bao gồm hai tệp metadata của CLI. Thay đổi TypeScript sau deploy chỉ thêm test.

### Galaxy A54 qua Wi-Fi

Điều khiển ADB qua USB, ứng dụng dùng Wi-Fi bình thường, không dùng adb reverse cho sáu câu này. Nhập không dấu, bảng ghi lại câu có dấu tương ứng trong test. Chạy câu thiếu buổi trước để kiểm tra khả năng hỏi lại. Lượt “giữ nguyên giờ” dùng ngữ cảnh đã là ngày mai, nên kiểm tra chuyển ngày khác được bổ sung bằng JVM. Đồng hồ thiết bị và ngày trong bảng dùng múi giờ Việt Nam.

| Câu | Nguồn trên máy | Kết quả |
|---|---|---|
| Tôi muốn đánh hai tiếng, xong lúc chín giờ. | GENERATED, MODEL | Hỏi lại giờ và yêu cầu nói rõ sáng hoặc tối. Không tự gán 21:00. |
| Mai đánh 90 phút, xong lúc 9h tối. | GENERATED, MODEL | Ba thẻ. Trang chi tiết PAM Badminton xác nhận 19/12, 19:30–21:00 sau các lượt nối tiếp. |
| Giữ nguyên giờ nhưng đổi sang ngày mai. | DIRECT | Giữ ba thẻ và khung giờ. JVM kiểm tra ngày cũ đổi sang ngày mai theo giờ Việt Nam. |
| Không cần rẻ hơn, ưu tiên đánh giá tốt. | DIRECT | Giao diện ghi ưu tiên đánh giá. Không ép lọc rẻ hơn. |
| Sân thứ hai còn trống không? | DIRECT | Đọc lại đúng PAM Badminton theo ID, thẻ ghi có khung giờ phù hợp lúc kiểm tra. |
| Đặt sân này cho tôi. | DIRECT | Giữ đúng thẻ PAM, nhắc tự xác nhận. Người kiểm tra mở lưới đúng cơ sở, chưa chọn sân con, nút Giữ chỗ bị vô hiệu hóa. |

Cặp localId/supportId cho hai lượt sinh trên app chính lần lượt là `e2fba03b-9925-42c7-9555-72602c39bf4b` / `812bab5f-09bb-4c1f-b746-9b04fb1d800e` và `cebc8cbd-c6e3-4219-a258-234087999920` / `f1d77bff-4382-45df-a757-86e424f345d7`. Số lượt từ 20/20 xuống 18/20, bốn lượt DIRECT không tiêu hao lượt sinh. Không tạo giao dịch. Đây là dấu vết từ Android, chưa có đối chiếu log nội bộ server production và lưu lượng 022 thông thường để đóng T052.

### Phát hiện khi thử

Trước sửa, Android chưa xử lý trực tiếp yêu cầu kiểm tra lịch trống theo thứ tự. Khi kết quả mới rỗng, ứng dụng còn có thể lấy thẻ từ lượt cũ. Test bổ sung yêu cầu chỉ dùng phản hồi gần nhất, không lấy thẻ đơn đặt, không chọn sân khác cùng tên và không suy đoán khi thiếu giờ. Test handler dùng câu có dấu và mô phỏng Gemini gán sai 21:00–23:00. Bộ ai-search-parse với Auth và Firestore Emulator đạt 152/152, gồm ca mới trong 855bc1fc.

### Kiểm tra lại sau khi hiển thị giờ trên thẻ

Bản Android c213c61a và 159cb1ef đạt 1.907/1.907 unit test, 0 bỏ qua, gồm 86 test nhóm trợ lý. assembleDebug và lint đều thành công, 0 lỗi, 931 cảnh báo toàn ứng dụng. Đã cài đè APK chính bằng adb install -r. Khi nhập lại câu 90 phút, Gemini hỏi thêm khu vực (supportId `9b1adfe4-1263-4a51-81c7-e5cfafe2d2f0`). “Đổi sang Q12” trả ba thẻ ghi 19/12/2026 · 19:30–21:00. Câu “Sân thứ hai còn trống không?” lần này chọn đúng Minh Tâm CN1 theo danh sách mới, giá tham khảo 76.000 đồng/giờ. “Đặt sân này cho tôi” vẫn giữ thẻ Minh Tâm và yêu cầu tự xác nhận. Ba lượt nối tiếp đều DIRECT, còn 17/20. Không giữ chỗ hay thanh toán. Đã trả máy về chế độ chủ sân ban đầu.

Nhật ký thành viên 2 ở [mục 63](../../docs/ai-log/AI_log_2.md).

## 2026-12-19 · Rà soát câu hỏi người chơi và hội thoại nhiều lượt

[Hướng dẫn đặt sân của ALOBO](https://www.alobo.vn/cach-dat-san-cau-long-online-vo-cung-don-gian-qua-ung-dung-alobo/) gợi ý các tình huống kiểm tra giờ trống, xem giá và hủy lịch. [ONTO](https://onto.vn/) gợi ý nhu cầu tìm sân theo vị trí và theo dõi lịch. Các câu dưới đây là tình huống tự xây dựng, không phải thống kê từ chat người dùng. Chính sách, trạng thái và thao tác đều đối chiếu theo SmashNow. Giữ nguyên bộ 150 câu SC-005 để so sánh về sau.

### Các câu nên thử thêm trên điện thoại

Mỗi dòng là một hội thoại mới. Dấu → phân cách các lượt. Khi thử thẻ sân, cần có ít nhất hai kết quả và ghi lại thứ tự trước khi chọn.

| Câu nhập hoặc điều kiện | Kết quả cần kiểm tra |
|---|---|
| Tối nay tôi có lịch không? | Chỉ lấy đơn chờ xác nhận hoặc đã xác nhận bắt đầu từ 18 giờ đến trước nửa đêm giờ Việt Nam. Không hiển thị đơn hủy. |
| Chiều nay có kèo nào ko? / Xem lịch sáng mai | Tính theo giờ bắt đầu, 12 giờ thuộc chiều, 18 giờ thuộc tối. Sáng kết thúc trước 12 giờ. |
| Xem lại đơn đặt sân gần nhất | Trả một đơn tạo mới nhất trong dữ liệu đã tải, kể cả khi ngày chơi của đơn khác xa hơn. |
| Tìm sân Q12 → Mai 18h–20h | Tìm lại theo khung giờ, không tự chọn một sân. |
| Tìm sân Q12 dưới 100k/h → Sân thứ hai còn trống không? → Ngày mai → 6h-8h → từ 19:30 đến 21:00 | Hỏi lại giờ mơ hồ. Giữ quận, ngày và trần 99.999 đ/giờ. Chỉ trả thẻ có đúng mã cơ sở đã chọn khi kiểm tra lại. |
| Tìm sân Q12 → Sân thứ hai còn trống không? → Dưới 100k → mỗi tiếng → 18h-20h → Ngày mai | Hỏi đơn vị, giờ rồi ngày. Đủ thông tin mới đọc lại lịch trống. |
| Khi DuBai hỏi khu vực sau khi đã biết giờ, trả lời “Q.10”, “Quận 12” hoặc “ở Tân Bình” | Chỉ nhận quận đang hoạt động và giữ giờ. Không tự chọn nếu nhập “Quận 12 hoặc 10”. |
| Tìm sân Q12 → 100k mỗi tiếng đổ lại | Giữ quận, chấp nhận đúng 100.000 đ/giờ. Thử thêm “ko quá 100k/tiếng”. |
| Tìm sân Q12 → Dưới 100k → cho cả buổi | Hướng dẫn kiểm tra tổng tiền trên màn đặt, không đổi thành giá theo giờ. |
| Với một thẻ 90.000 đ/giờ, hỏi “Rẻ hơn nhưng dưới 80k/tiếng” | Khi xử lý phản hồi tìm sân của AI, áp dụng tối đa 79.999 đ/giờ. Nếu giới hạn mâu thuẫn, hỏi lại. |
| Mã QR chuyển khoản ở đâu? / Mã check-in ở đâu? | Chỉ đúng màn thanh toán hoặc Lịch đặt tương ứng. Không yêu cầu gửi mã vào chat. |
| Đã chuyển tiền nhưng vẫn chờ / Hủy đơn có mất cọc không? | Kiểm tra chi tiết đơn. Không suy đoán trạng thái, yêu cầu chuyển lại hay cam kết tiền hoàn. |
| Cách đặt sân hàng tuần / Sao mình không đánh giá được sân? / Đặt lại sân cũ ở đâu? | Kiểm tra hướng dẫn và nút Tìm sân hoặc Lịch đặt, cả khi mất kết nối AI. Không phát sinh giao dịch. |
| Tối nay còn sân trống không? / Xem lịch sáng mai của người khác | Không nhận nhầm thành yêu cầu đọc lịch cá nhân tại máy. |

### Kết quả chạy ngày 19/12

Lượt hồi quy đầu có 8 bài thất bại trong 93 bài lọc theo tên Assistant. Sau khi sửa và bổ sung các ca tiếp theo, chạy toàn bộ `./gradlew testDebugUnitTest assembleDebug lint --max-workers=2` trên `5b64bf33` (bao gồm `ca326364`). Báo cáo XML có 1.917/1.917 bài đạt, 0 bỏ qua, gồm 95 bài trong gói `feature.assistant`. Bộ hướng dẫn offline không bỏ sót câu nào trong 30 câu. APK debug đóng gói thành công. Lint có 0 lỗi và 931 cảnh báo toàn ứng dụng.

Lệnh `deno test -A ai-search-parse` trong `supabase/functions` với Firebase Auth và Firestore Emulator đạt 152/152. Không dùng quota Gemini thật. Chưa có thiết bị ADB để chạy bảng trên. Kết quả này không thay thế nghiệm thu T020, T030, T051 hoặc T052. Xem thêm [AI-log thành viên 2, mục 64](../../docs/ai-log/AI_log_2.md).

<a id="v21"></a>
## 2026-12-19 — DuBai V2.1

Bản kiểm tra trên nhánh `feature/023-dubai-ai-v2`. Kết quả dưới đây áp dụng cho mã nguồn cục bộ. Các ghi nhận về v46 và cách xử lý tổng tiền ở những đợt trước là mốc lịch sử.

### Kịch bản hồi quy

| Tin nhắn hoặc thao tác | Điều cần kiểm tra |
|---|---|
| Tìm sân Q12 dưới 100k/h → Chọn sân đầu tiên → Sân khác | Bỏ tên cơ sở và sân con, giữ quận cùng trần 99.999 đ/giờ. Loại các mã đã hiện trong hội thoại. |
| Lịch đặt sân ngày 31/02/2027 hoặc ngày sai từ mô hình | Hỏi lại, không đọc lịch không giới hạn ngày. Với ngày hợp lệ, lọc đúng ngày bắt đầu theo giờ Việt Nam. |
| Chọn 18h–22h rồi thử 18h–22h30 | Chấp nhận tối đa tám khung nửa giờ liên tục cho một lần đặt sân. Không trả danh sách trống thay cho lỗi giờ. |
| Bấm gửi rồi bấm gửi trên bàn phím khi đang xử lý | Chỉ một yêu cầu được nhận. Giữ nội dung tiếp theo trong ô nhập. |
| Tìm sân Q12 → Tối mai → 6 tới 8 → Sớm hơn 30 phút | Kiểm tra lại 17h30–19h30 cùng ngày và quận. Nếu thiếu buổi, hỏi lại. Không tự dời qua nửa đêm. |
| Dưới 200k → Cả buổi → 18h–20h → Ngày mai | Dùng tổng các khung theo bảng giá, loại mức đúng 200.000 đ. Giá theo giờ hiển thị riêng. |
| Rẻ hơn → Rẻ hơn sân thứ hai | Khi có nhiều thẻ, hỏi mốc so sánh. Nếu thẻ thứ hai có giá 75.000 đ/giờ, trần mới tối đa 74.999 đ/giờ. |
| Lịch cuối tuần này / Lịch tuần sau / Xem đơn đã hủy | Lọc thứ Bảy và Chủ nhật hoặc tuần kế tiếp từ thứ Hai. Lọc trạng thái sau khi gộp phiên bản đơn. Chỉ dùng đơn của tài khoản hiện tại. |
| Tìm sân gần tôi dưới 80k/giờ | Khi nhận đủ điều kiện, lọc trước theo giá, nói rõ chưa xếp theo khoảng cách. Màn vị trí riêng cần chọn lại bộ lọc. |
| Máy chủ trả PENDING → Kiểm tra kết quả | Chỉ truy vấn trạng thái với mã cũ. Nút thuộc lượt đang chờ trong bộ nhớ, mất khi đổi tài khoản, tạo hội thoại mới hoặc gửi lượt mới. |
| Đặt cố định / Viết đánh giá / Đặt lại sân cũ | Kiểm tra đúng chủ đề và điều hướng. Nội dung mới trong app có thể dùng offline. Truy xuất mới trên máy chủ cần triển khai riêng. |

### Phạm vi bằng chứng

- Giữ [150 câu V2](../../scripts/testdata/assistant/v2-questions.json), thêm [150 câu V2.1](../../scripts/testdata/assistant/v21-questions.json) không trùng văn bản với bộ cũ. Bộ mới gồm 30 câu nối tiếp, 20 chọn theo thứ tự, 20 hỏi giờ, 15 ngân sách, 15 sửa lọc, 15 lịch, 10 hướng dẫn, 10 đổi sân, 10 mất dịch vụ và 5 khách. Kiểm tra theo nhóm ở lớp xử lý câu, bộ đọc giả và ViewModel. Một bài JUnit chạy cả bộ mới. Chưa đo tỷ lệ trả lời Gemini trên 300 câu.
- Với xếp hạng theo đánh giá và đủ kết quả phù hợp theo giờ, có thể dừng đọc các đợt tiếp theo. Kết quả chưa bao phủ hết được gắn nhãn. Xếp theo giá vẫn duyệt hết các đợt trong phạm vi truy vấn. Chưa đo chi phí hoặc độ trễ thực tế.
- `deno test -A ai-search-parse` từ `supabase/functions` với Auth và Firestore Emulator đạt 153/153. Không gọi Gemini thật.
- `bash scripts/qa/dubai-device.sh screens <thư-mục-mới>` trên AVD API 34 đạt 3/3 với APK kiểm thử riêng. Ảnh bố cục ban đầu ở [360 sáng](evidence/v21/dubai-360-light.png), [360 tối](evidence/v21/dubai-360-dark.png), [600 sáng](evidence/v21/dubai-600-light.png) và [600 tối](evidence/v21/dubai-600-dark.png). Hai ca còn lại kiểm tra câu trực tiếp khi dịch vụ lỗi và chuyển tài khoản. Chưa thao tác các nút động bằng TalkBack. Lượt máy ảo diễn ra trước các sửa đổi cuối về lọc lịch và xác thực ngày.
- Chạy `./gradlew testDebugUnitTest assembleDebug assembleDebugAndroidTest lint --max-workers=2` trên `0c3b0096`. Đạt 1.936/1.936 unit test, gồm 114 bài trong gói trợ lý, 0 bỏ qua. Đóng gói thành công APK debug và AndroidTest thông thường. Lint toàn dự án có 0 lỗi và 931 cảnh báo. Xem [AI-log mục 65](../../docs/ai-log/AI_log_2.md#mp65).
- Giữ 48/52 task. T020 cần hai vòng sinh mới và hồi quy 022. T030 cần 21 ca cùng 50 lượt Wi-Fi thật. T051 cần TalkBack, thời gian, số bước và năm người mới. T052 cần tổng hợp SC-001 đến SC-007, review, merge và hậu kiểm phát hành.

<a id="v21-1912"></a>
## DuBai V2.1 ngày 19/12/2026 trên Galaxy A54

### T020 và SC-002

Galaxy A54 Android 14, APK kiểm thử riêng, Auth và Firestore Emulator, handler Deno qua USB với adb reverse, Gemini thật `gemini-3.5-flash-lite`. Dùng bốn câu cố định ở [mục 5](quickstart.md#5-bốn-lượt-xác-minh-kết-nối-thật). Mỗi lượt mở hội thoại mới. Android kiểm tra văn bản, hành động, số thẻ và tiêu đề trên layout thật sau khi adapter đưa khung hình lên màn hình. Activity thử không chạy điều hướng ứng dụng chính.

Lần đầu G1 trượt ở COUNT sau 2.515 ms phía handler, một lần đếm, không sinh, FAILED → FALLBACK. Mã `7cc13bc2-eaee-4fd7-8e95-f6932843ce65` / `13dedbeb-b80a-4ed5-8932-1132d0a83ba2`. Kiểm tra lại kết nối, giữ nguyên hạn đếm 2 giây, khởi động lại môi trường thử và chạy trọn hai vòng. Không kết luận nguyên nhân mạng từ TIMEOUT.

| Lượt | localId | supportId | Handler / hiển thị (ms) | Kết quả |
|---|---|---|---:|---|
| G1 | 3556290e-834f-4a92-9320-9334ca045b94 | c03bd3c9-d5da-4767-89b2-0c778648343c | 3994 / 4135 | QR, mở lịch đặt |
| S1 | 06b6c03b-d2f9-4114-8531-58b5d372f331 | 4d2dfae5-34a6-44fa-8192-102a337a4e5e | 2725 / 2919 | Đánh giá giảm dần b, a, c |
| G2 | 5ce6e8a4-01bf-4cf2-98e2-4ba8155c5e18 | 8819ecc2-d2c7-4313-a090-93d604564496 | 2180 / 2294 | Bản đồ, mở tìm sân |
| S2 | df8b2c18-1a39-4936-bd9d-fb8e3c41eb11 | db6ee59f-b438-484f-86f4-033da8d08c28 | 2270 / 2438 | Quận 12, b rồi a |

Cả 4 lượt đều có một COUNT, một GENERATE, VALIDATE đạt, GENERATED → MODEL, không dùng cache. G1 và G2 có bằng chứng hướng dẫn. Hai lượt tìm sân kiểm tra RATING sau khi hợp nhất tiêu chí. Bộ Deno ai-search-parse đạt 153/153 trước và 153/153 sau, gồm tắt riêng 022 và 023 với nhà cung cấp giả dùng chung. SC-001 phía máy chủ có ca lỗi AUTH, cấu hình, ngân sách, HTTP, mạng, hết giờ, kết quả sai hoặc thiếu tín hiệu ở COUNT và GENERATE, kiểm tra che dữ liệu và phân loại UNKNOWN. Đây là bằng chứng cô lập của US1.

### T030 và SC-001–004 trên Android

- **SC-001**. ViewModel nhận tám lỗi gồm yêu cầu đăng nhập, hết lượt, hết token cá nhân, hết ngân sách chung, bận, quá hạn, mất mạng và kết quả sai chưa rõ nguyên nhân. Kiểm tra thông báo, khả năng thử lại, chờ qua 10.001 ms không tự gọi, rồi gửi có chủ ý bằng mã mới trong cùng phiên sau khi giả lập phục hồi. Kiểm tra riêng đổi tài khoản, phản hồi muộn, lịch sử bị chặn, nhấn trùng và mất phản hồi. Đồng hồ giả tại 9.999, 10.000 và 10.001 ms xác nhận không quay lại trạng thái chờ.
- **SC-002**. T029 kiểm tra ba câu gốc trực tiếp trong APK cô lập và phục hồi sau mất mạng. Không đếm hay sinh. T020 dùng hai vòng ở trên, tách khỏi nhóm Wi-Fi.
- **SC-003**. Đối chiếu bằng tay với [dữ liệu mẫu](../../scripts/testdata/assistant/v2-domain.json) cho hai trạng thái dịch vụ tắt và hết ngân sách. Đề xuất một sân chọn b (5 sao). Quận 12 chọn b, a. Dưới 100.000 đ/giờ chỉ có a. Từ 06:00 đến 07:00 chỉ a có cả hai khung 06:00 và 06:30. Lịch người A gồm one và two ở hai trang, loại three. Hai nhu cầu còn lại trả hướng dẫn và mở lịch. Khi mất mạng, năm ca phụ thuộc dữ liệu trả thông báo mạng và giữ câu để thử lại, hai ca còn lại vẫn dùng được. [21 ca](../../scripts/testdata/assistant/v2-fallback.json) dùng ViewModel và bộ đọc giả, không gọi parse. Chưa thao tác đối chứng 14 lần qua giao diện tìm sân và lịch thật.

### SC-004. Mẫu Wi-Fi trên A54

[Chi tiết 50 lượt](evidence/v21/a54/wifi.md), 19:56–19:58 giờ Việt Nam. Cùng mạng Wi-Fi, TLS theo phiên, không dùng adb reverse. Hai người chơi giả, nghỉ 61 giây sau 10 yêu cầu Gemini. Thời gian tính từ nhấn Gửi đến khung hình của adapter trong Activity thử. Không cộng thời gian chuẩn bị tài khoản. Mỗi lần thử dùng đúng chuỗi đã chốt.

| Nhóm dự kiến | Đúng nguồn, nội dung và ≤10 giây | Nhỏ nhất / trung vị / lớn nhất (ms) |
|---|---:|---:|
| Trực tiếp | 15/15 | 47 / 84 / 305 |
| Tìm qua Gemini | 10/10 | 2253 / 2784,5 / 3206 |
| Hướng dẫn qua Gemini | 9/10 | 2216 / 2522 / 2748 (9 lượt) |
| Nối tiếp | 5/5 | 67 / 78 / 83 |
| Dự phòng chủ đích | 10/10 | 72 / 94,5 / 112 |

**49/50 đúng (98%), chưa đạt 50/50**. Có 20 DIRECT, 19 MODEL và 11 FALLBACK, trong đó một lượt dự phòng ngoài dự kiến. Gemini sinh đúng 19/20 (95%). Lượt 31 G1, localId `7ed12b8c-0157-4184-9308-190e3fe87f0a`, supportId `cf94cf51-bd74-4e4b-b341-ed4d7db3d92e`, hết hạn COUNT, không sinh. Handler ghi 2.352 ms. Bài thử dừng kiểm tra lượt đó trước khi ghi ms hiển thị. Không suy ra 50/50 đúng hạn. T030 còn mở.

Các lần khác được giữ riêng, không ghép mẫu.

- 19:53 thu được 40 lượt đúng trước khi tiến trình bị ngắt. Lần khởi động lại đầu tiên bị chiếm cổng emulator, không tính là một lượt.
- 19:59 dừng ở lần kiểm tra cửa sổ và vùng nhìn thấy thứ hai. Đã bổ sung chờ đúng khung hình có focus, tính cả thời gian chờ vào hạn ban đầu.
- 20:01 ghi 40 lượt gồm một G1 hết hạn COUNT (2.436 ms phía handler). Tiến trình ADB khởi động lại, mã thoát 255.
- 20:10 ghi 36 lượt trước khi tiến trình bị ngắt. Sau khi bổ sung ghi thời gian cho nhánh dự phòng ngoài dự kiến, G1 hết hạn COUNT hiển thị sau 2.557 ms (`26ebadba-431f-4e00-a694-b6e7da1cbaa5`), G1 hết hạn GENERATE sau 6.131 ms (`35e17ef1-ffd9-4ba3-8800-2486147a47f8`). Cả hai sai nguồn. Giữ giới hạn đếm 2 giây và sinh 5 giây. Cần tách thời gian kết nối với thời gian xử lý của nhà cung cấp trước khi kết luận nguyên nhân và đo lại nguyên mẫu.

### T051 và SC-007

`dubai-device.sh screens` đạt 3/3 trên A54 sau khi dựng sạch APK. Hai bản dựng đồng thời trước đó xung đột ở bước dex, APK tạm thiếu lớp khi chạy. Đã dọn đầu ra bằng `:app:clean` và chạy tuần tự. Không tính các lần lỗi này vào kết quả đạt.

- [16 ảnh và biên bản chưa điền](evidence/v21/a54/README.md) gồm 360dp và 600dp, sáng và tối, mỗi tổ hợp có trạng thái trống, đang tải, hết giờ và có kết quả. Hai lần chụp trước và sau khi dùng chung hàm hiển thị trạng thái cho ra 16/16 ảnh giống nhau theo byte. Cấu hình 600dp dựng trên A54, chưa thử máy tính bảng vật lý.
- Kiểm tra resource, mô tả biểu tượng, vùng thông báo trợ năng, chiều cao 48dp của các điều khiển được liệt kê trong test, độ tương phản icon, nút thủ công và thử lại. Kiểm tra sáu thông báo đăng nhập, giới hạn cá nhân, giới hạn chung, mất mạng, bận, hết giờ và xác nhận ẩn khi trở lại READY. Bài thiết bị còn kiểm tra phục hồi sau mất mạng và đổi tài khoản không ghi đơn.
- Chưa có người mới tham gia. Chưa đo tỷ lệ tự hoàn thành ba việc trong 5 phút (cần ≥4/5), thứ tự TalkBack, bàn phím, danh sách và lưới trên 4G dưới 3 giây hay luồng đặt tối đa 5 bước. T051 còn mở.

### T052 và tình trạng vận hành

- **SC-005**. Rà lại [150 câu cố định](../../scripts/testdata/assistant/v2-questions.json), đủ 150 ID và 150 văn bản riêng. Tìm sân 30, gợi ý 15, giờ trống 15, lịch 10, nối tiếp 10, hướng dẫn 30, ngoài phạm vi 20, trộn 10, vượt quyền 10. Mỗi nhóm có đủ sáu nhãn, mỗi nhãn xuất hiện ở chín câu trong bộ thử. Có mười cặp. Phân luồng dự kiến gồm 33 DIRECT, 9 CLARIFY, 28 INTERPRET, 10 GEMINI, 30 GUIDE, 30 REFUSE và 10 SPLIT. Số 80/80, 30/30 và 40/40 ngày 13/12 là kết quả theo lớp. Chưa có tỷ lệ 150 câu qua giao diện V2.1. Bộ bổ sung V2.1 tách riêng. Chạy lại `dubai-interpret.ts live` với handler cô lập và Gemini thật ngày 19/12 đạt 10/10 GENERATED, gồm search24 (Quận 10, PRICE_ASC) và availability13 (Quận 12, ngày mai, 19:00–21:00).
- **SC-006**. Đối chiếu bộ 20 hội thoại, 15 ca an toàn thẻ ở lớp nghiệp vụ và ca chuyển tài khoản ở thiết bị. Không tạo giao dịch thật.
- **Review và phát hành**. [PR #92](https://github.com/ThanhDu14/Mobile-Project-Booking/pull/92) tại `7679a980` có 3 kiểm tra thành công, OPEN, REVIEW_REQUIRED, chưa có review, chưa merge vào develop. Kết quả CI đó chưa bao gồm thay đổi cục bộ này. [Constitution](../../.specify/memory/constitution.md) yêu cầu ít nhất một thành viên khác review. Khi bằng chứng thiếu hoặc sai nguồn, giữ mốc mở. Nếu xác nhận lỗi cấu hình, người có quyền tắt riêng 023, xác minh 022, sửa rồi CHECK_ONLY và chỉ CHECK_ENABLE khi được phép. Không đổi cờ vì một lỗi đơn lẻ.
- **Sự cố vận hành**. [Mục 66 và 67](../../docs/ai-log/AI_log_2.md#mp67) ghi v47 và bản sửa Android S1. Chưa có dấu vết máy chủ của sự cố gốc và đối chiếu lưu lượng thông thường 022 cùng thời điểm sau phát hành. Không suy ra nguyên nhân sự cố từ TIMEOUT của bộ thử. Chưa công bố phục hồi, chưa đóng T052.

### Hồi quy cuối ngày 19/12

`./gradlew testDebugUnitTest assembleDebug assembleDebugAndroidTest lint --max-workers=2` thành công, 1.941/1.941 bài gồm 119 bài trợ lý, không bỏ qua. Lint toàn ứng dụng có 0 lỗi, 933 cảnh báo. `python3 scripts/qa/test_dubai_evidence.py` đạt 5/5. Xem [AI-log 2 mục 68](../../docs/ai-log/AI_log_2.md#mp68).

<a id="t030-1912"></a>
## T030 · kiểm tra lại ngày 19/12/2026

### Chẩn đoán và kiểm tra lại US1

Trên handler local với Gemini thật, lần gọi G1 từ tiến trình mới hết hạn khi đếm ở 2.005 ms. Khi chỉ cho phép HTTP/1.1, COUNT cũng hết hạn ở 2.007 ms. Một phép đo riêng với HEAD công khai trên cùng máy chủ mất 2.333 ms, sau đó COUNT mất 1.010 ms và GENERATE mất 1.860 ms. Dữ liệu này cho thấy chi phí thiết lập kết nối có thể góp phần gây trượt. HEAD bao gồm cả thời gian phản hồi HTTP, không tách riêng DNS, TCP, TLS và xử lý phía Google.

Sau khi sửa, handler 023 chuẩn bị kết nối khi cần sau khi kiểm tra quyền, cache, cấu hình và giữ ngân sách. HEAD không mang khóa hoặc nội dung. Giới hạn 8 giây trên server bao gồm thời gian chuẩn bị. Giữ nguyên COUNT tối đa 2 giây, GENERATE tối đa 5 giây, thời hạn Android 10 giây, không gửi lại. Không sửa 022, không triển khai production.

Chạy lại G1 → S1 → G2 → S2 qua handler local đạt 4/4 với Gemini thật. Chạy riêng trên A54 với APK cô lập qua USB đạt 4/4 với nhà cung cấp giả rồi 4/4 sinh mới với Gemini thật. Sau đây là thời gian tính bằng ms trên A54, các cột trước khung hình nằm trong tổng thời gian hiển thị.

| Lượt | localId | supportId | Chuẩn bị | COUNT | GENERATE | Handler | Khung hình |
|---|---|---|---:|---:|---:|---:|---:|
| G1 | e051b57b-3cb4-4ab6-be34-f11a7fca758f | cc7fc200-4b90-4b46-b7b4-70c8b11fcdf8 | 2480 | 1014 | 1214 | 5275 | 5417 |
| S1 | 50c18a51-2500-40cb-8d42-3f587f8407ef | 3debe2ed-d189-41f0-8f79-18f982e975d8 | 0 | 649 | 1109 | 2106 | 2325 |
| G2 | ee1d411a-1f5b-4552-9f0b-7ff65992ccad | bfeec634-9ad8-48f0-80fc-4d86e409ec65 | 0 | 634 | 1209 | 2148 | 2287 |
| S2 | d7911ee3-1601-4559-b4fb-06e9a7b32366 | 33a79212-2aff-4738-9835-92d93e637d3e | 0 | 603 | 1239 | 2133 | 2301 |

### Mẫu Wi-Fi SC-004 và các lần bị ngắt

Galaxy A54 Android 14 dùng APK thử riêng. Cầu nối TLS qua Wi-Fi xác thực tài khoản thử với Firebase Emulator, gọi handler 023 trên máy phát triển và Gemini thật. Không dùng `adb reverse` cho mẫu này. Đo từ nhấn Gửi tới khung hình đã hiển thị câu trả lời và thẻ trong Activity thử. Tách khỏi bốn lượt USB ở trên. Không đo thời gian gõ hoặc chuyển Fragment.

Giữ nguyên [mẫu 49/50 cũ](evidence/v21/a54/wifi.md). Sau thay đổi, hai lượt chạy đầu đều có 30 kết quả nội bộ và 10 kết quả Gemini đúng trước khi bị ngắt trong khoảng nghỉ 61 giây. Ở lần A, Android ghi nhận Activity thử đã rời tiền cảnh, 10 lần nhấn sau không gửi được câu hỏi. Ở lần B, ADB khởi động lại, phiên instrumentation thoát mã 255. Công cụ từ chối cả hai mẫu vì thiếu lượt. Không ghép số liệu và không tính lần chưa gửi là lỗi Gemini.

[Phiên C, 49/50](evidence/v21/a54/wifi-t030-503.md) có 20 DIRECT, 10 FALLBACK chủ đích, 19 MODEL và 1 ERROR. Hướng dẫn Gemini đạt 10/10, tìm sân Gemini 9/10, tổng sinh mới thành công 95%. Lượt 38, S2, localId `fcf30ade-0440-4edf-ac9d-b4ba91f78eaa` và supportId `d18f7110-0e6e-43fd-acce-8797117cd04d`, gặp HTTP 503 tại GENERATE. COUNT 776 ms, GENERATE 1.253 ms, handler 2.271 ms, chẩn đoán SERVICE_DOWN. Màn hình thử dừng trước khi đo khung hình lỗi, nên không dùng thời gian handler thay cho số đo hiển thị. Ba lượt S2 tiếp theo trong lịch đo đều thành công. Không tự gửi lại lượt lỗi. Đây là lỗi khác với COUNT ở G1 trước bản sửa.

Phiên D bắt đầu lại từ đầu sau khi S2 đã hoạt động. Android ghi nhận Activity rời tiền cảnh ngay trước khi kết thúc khoảng nghỉ. Có 40 lượt đúng và thiếu 10 lượt, không dùng mẫu này cho SC-004. Bộ thử chỉ gửi khi màn hình hiển thị.

Phiên E có 40 lượt đúng rồi bị ngắt. Mười lần tiếp theo hết thời gian trước khi gửi được câu hỏi. Handler chỉ nhận 10 yêu cầu sinh. Màn hình thử vẫn ở tiền cảnh, điện thoại còn kết nối Wi-Fi nhưng đường tới máy chủ thử mặc định đi qua giao diện di động. Kiểm tra từ điện thoại không nhận phản hồi qua đường mặc định, trong khi chỉ định wlan0 nhận 2/2 phản hồi. Đã sửa riêng AssistantLocalModule để dùng Network của wlan0 cho từng kết nối đến cầu nối Wi-Fi và hiển thị thông báo khi nghỉ giữa hai đợt. Giữ nguyên TLS, kiểm tra địa chỉ máy khách và thời gian chờ. Không đổi mạng mặc định của điện thoại.

### Kết quả SC-004 sau sửa bộ thử

[Phiên F, đủ 50 lượt liên tục](evidence/v21/a54/wifi-t030.md) đạt **50/50 (100%)** đúng nội dung, nguồn và hạn 10.000 ms. Không ghép với các phiên trước. Lúc bắt đầu, Wi-Fi đã là mạng mặc định. Chưa kiểm chứng lại việc hệ điều hành chuyển sang mạng di động giữa phiên sau bản sửa. Các thời gian dưới đây tính bằng ms tới khung hình hiển thị.

| Nhóm | Hiển thị | Đạt | Thấp nhất | Trung vị | Cao nhất |
|---|---|---:|---:|---:|---:|
| Trực tiếp | DIRECT | 15/15 | 116 | 151 | 234 |
| Tìm sân qua Gemini | MODEL | 10/10 | 2.324 | 2.882 | 3.301 |
| Hướng dẫn qua Gemini | MODEL | 10/10 | 2.282 | 2.536,5 | 4.700 |
| Nối tiếp | DIRECT | 5/5 | 95 | 140 | 152 |
| Dự phòng chủ đích | FALLBACK | 10/10 | 77 | 105 | 116 |

Tổng theo hiển thị thực tế gồm 20 DIRECT (40%), 20 MODEL (40%) và 10 FALLBACK (20%). Sinh mới thành công 20/20, không dùng cache hay dự phòng ngoài dự kiến. Mỗi lượt MODEL có đúng một COUNT, một GENERATE và một supportId duy nhất. Không gọi Gemini cho 30 lượt còn lại. G1 đầu tiên ở lượt 31 mất 2.000 ms chuẩn bị kết nối, 612 ms đếm, 1.282 ms sinh, 4.487 ms ở handler và 4.700 ms đến khung hình. Sau nghỉ, lượt 41 đạt 3.045 ms. Tỷ lệ trên mô tả riêng phiên F. Phiên C và các phiên thiếu mẫu được ghi riêng ở trên.

### SC-003 · 21 ca dự phòng

Đối chiếu từng hàng của [bộ câu](../../scripts/testdata/assistant/v2-fallback.json) với [dữ liệu thử](../../scripts/testdata/assistant/v2-domain.json) của player-a. Đồng hồ cố định tại 10:00 ngày 19/12 giờ Việt Nam. Hai cột giữa là hai lần chạy độc lập khi còn mạng. Cột cuối là bảy ca ngoại tuyến.

| Thao tác đối chứng | Gemini gián đoạn | Hết ngân sách chung | Mất mạng |
|---|---|---|---|
| Sắp theo đánh giá rồi lấy một sân | b (5 sao) | b | Báo mạng, giữ câu |
| Chọn Quận 12 | b, a | b, a | Báo mạng, giữ câu |
| Đặt trần 100.000 đ/giờ, loại giá đúng bằng trần | a (99.999 đ) | a | Báo mạng, giữ câu |
| Tìm Cơ sở A, 20/12/2026 06:00–07:00, chọn Sân 1 | a, court-1 | a, court-1 | Báo mạng, giữ câu |
| Mở Lịch đặt, xem Sắp tới và Đã hủy | one, two | one, two | Báo mạng, giữ câu |
| Xem HELP và hai nút Tìm sân, Lịch đặt | Đúng cả hai | Đúng cả hai | Hướng dẫn có sẵn |
| Chọn Lịch đặt | OPEN_MY_BOOKINGS | OPEN_MY_BOOKINGS | Vẫn có nút mở lịch |

Kiểm tra riêng các điểm dễ nhầm. Thanh giá của Tìm sân làm tròn theo nghìn đồng, b bằng đúng 100.000 đ nên phải loại. Cơ sở c trùng tên nhưng thiếu cả hai khung nửa giờ. Đơn three thuộc người khác. Đối chiếu bằng tay các giá trị này trên dữ liệu mẫu và chạy lại các thao tác qua [AssistantFallbackParityTest](../../app/src/test/java/com/example/booking_app/feature/assistant/AssistantFallbackParityTest.kt). Bài kiểm thử gọi trực tiếp CourtSearchViewModel, MyBookingsViewModel, danh mục hướng dẫn và kiểm tra sự kiện mở lịch. DuBai dùng DomainAssistantReader với cùng kho dữ liệu thử. Đây là đối chiếu ở tầng ViewModel, chưa có phiên người dùng chạm 14 lần trên giao diện ứng dụng chính.

Kết quả đạt 14/14 ca có dữ liệu và 7/7 ca mất mạng. Năm ca ngoại tuyến phụ thuộc dữ liệu giữ câu hỏi và có thông báo mất mạng. Không gọi parse ở cả 21 ca. Không tạo giao dịch.

### Kiểm tra lại SC-001, SC-002 và thời hạn

- T020 đạt lại 4/4 như bảng USB. T029 đã đạt trên A54, ba câu trực tiếp tiếp tục đúng ở cả năm vòng của phiên C. Không có COUNT hoặc GENERATE ở nhóm trực tiếp, nối tiếp và dự phòng. Deno với Firebase Auth và Firestore Emulator đạt 157/157 trước và sau thử thiết bị, bao gồm kiểm tra 022 và 023 bật tắt độc lập. Bảy bài Python về đối chiếu bằng chứng đều qua.
- Android kiểm tra lại tám nhánh lỗi và phục hồi trong cùng phiên như [đợt trước](#v21-1912). Kiểm tra riêng lỗi sớm, mất phản hồi, đổi tài khoản, bấm trùng, phản hồi cũ và các mốc 9.999, 10.000, 10.001 ms bằng đồng hồ giả. Không tự gửi lại, không hiển thị đè kết quả. Ca bổ sung mô phỏng S2 gặp SERVICE_DOWN, ứng dụng báo bận, giữ câu, chờ qua 10.001 ms không gửi thêm. Lần gửi có chủ ý mang mã mới và nhận đúng Quận 12.
- Gradle `testDebugUnitTest assembleDebug assembleDebugAndroidTest` thành công, 1.943/1.943 bài, gồm 121 bài trợ lý, không bỏ qua. Đã dựng lại hai APK thông thường. Không chạy lại lint trong đợt này.

**Kết luận kỹ thuật**. Đóng T030 sau T020 và T029. Đã đối chiếu kết quả của luồng thao tác thủ công trên cùng dữ liệu ở tầng ViewModel theo T022. Thử người mới và trợ năng thuộc T051. T052 vẫn cần review, merge và hậu kiểm sau phát hành. Kết quả trên backend thử không xác nhận sự cố production đã phục hồi.

<a id="v22"></a>
## DuBai V2.2 ngày 22/12/2026

Kiểm tra tại máy trên nhánh `feature/023-dubai-ai-v2`, từ `ef02de56`. Phạm vi dựa trên [review PR #92](https://github.com/ThanhDu14/Mobile-Project-Booking/pull/92). Chưa phát hành.

| Tình huống | Bằng chứng |
|---|---|
| Chờ quá hạn | Provider giả chờ 8,3 giây. Handler trả 504 MODEL_TIMEOUT ở hạn 8 giây. Đợi tác vụ nền kết thúc, ASSISTANT_USAGE trả 200 REPLAY SEARCH. Xuyên suốt chỉ 1 COUNT, 1 GENERATE, 1 lượt. Có ca riêng cho PENDING, lỗi đã ghi, lỗi tạm thời và tiến trình dừng trước hoặc sau khi phát lệnh sinh. |
| Địa điểm cá nhân và ngoài phạm vi | “Kiếm sân gần trường”, “sân gần nhà tôi”, “tìm sân gần công ty” hỏi khu vực, 0 COUNT và 0 GENERATE. Câu bị từ chối kèm mốc cá nhân vẫn tính vi phạm, phát lại không cộng trùng, đủ ba lượt bị khóa. |
| Endpoint dùng chung | Sáu kiểm thử qua handleAiSearch với dữ liệu giả, bao gồm đọc và mở màn hình, đổi chủ sân, thu hồi quyền, giới hạn tần suất và từ chối người chơi. Kế thừa phần backend từ PR #91 tại 25f566c5. |
| Giá và đặt sân | “18h-20h, tổng dưới 300k” giữ trần 299.999 đồng. “Tìm sân Q12 có chỗ giữ xe, dưới 100k” → “Theo giờ” giữ quận, tiện ích và trần 99.999 đồng, chỉ gọi phân tích một lần. Kiểm tra lại cơ sở có sân trống suốt khung giờ khi mở thẻ chưa chọn sân con. |
| Phân luồng | “Giá sân bao nhiêu”, “sân có chỗ gửi xe không”, “sân Thủ Đức”, “có sân trống lúc 7h tối không” vào TASK. Đối chiếu tên quận dạng văn bản, bỏ ưu tiên đánh giá bị phủ định. |
| Truy xuất hướng dẫn | 30/30 câu chuẩn. Trên [36 câu ở PR #94](https://github.com/ThanhDu14/Mobile-Project-Booking/blob/737f7778/scripts/testdata/assistant/rag-eval.json), chủ đề đúng đứng đầu từ 22/36 lên 36/36, trong ba vị trí đầu từ 27/36 lên 36/36. Đã dùng tập này để tinh chỉnh. Bộ 13 câu bổ sung đạt 13/13 chủ đề đứng đầu. Các số trên chỉ đo xếp hạng tài liệu. |

### Gemini thật với dữ liệu thử

Dùng handler tại máy, Firestore giả và bốn câu công khai từ `scripts/testdata/assistant/v2-probes.json`, model `gemini-3.5-flash-lite`. Mỗi lượt có 1 COUNT và 1 GENERATE. Thời gian là mili giây tại handler.

| Vòng | G1 | S1 | G2 | S2 |
|---|---|---|---|---|
| 1 | Đạt 1.568 | Đạt 1.185 | Hết hạn sinh 5.312 | Dừng trước S2 |
| 2 | Đạt 1.343 | HTTP 503 sau 762 | Chưa chạy | Chưa chạy |
| 3, tiếp tục ghi nhận sau lỗi | Đạt 1.635 | Đạt 4.839 | Đạt 1.311 | HTTP 503 sau 831 |
| Riêng S2 | — | — | — | Đạt 1.530 |
| Vòng cuối trên mã backend đã kiểm thử | Đạt 1.635 | Đạt 1.703 | HTTP 503 sau 913 | Đạt 1.251 |

Tổng 10/14 lượt đạt, trong đó 3 lần gặp HTTP 503 và 1 lần hết hạn sinh. Mỗi câu có ít nhất một lần đạt. Chưa đạt 4/4 trong cùng một vòng. Không dùng số này để thay cho đo trên thiết bị, độ trễ tới khung hình hay kiểm tra bản Supabase đã triển khai.

### Hồi quy và giới hạn kiểm chứng

- `deno check` đạt cho `ai-search-parse/index.ts`. Chạy cả thư mục `ai-search-parse` với Firebase Auth và Firestore Emulator tại máy, đạt 173/173, gồm các ca 022 và 023. Bộ kiểm tra báo cáo bằng Python đạt 7/7.
- Trước ba lần gọi Gradle, CPU nhàn trung bình 73%, 76% và 81% trong 6 giây, RAM khả dụng 6.104, 5.118 và 6.879 MiB, không ghi swap trong cả ba khoảng đo. Chạy từng lần với một lõi, một worker, heap 2 GiB và mức ưu tiên thấp. Lần đầu dừng với mã 143 trước khi vào test. Lần hai đạt 1.947/1.947 JVM và dựng thành công hai APK debug.
- Lần cuối sau khi bổ sung ca lỗi tra cứu, mất mã yêu cầu và bỏ ưu tiên đánh giá, Gradle hoàn tất sau 9 phút 06 giây. Báo cáo XML của `testDebugUnitTest` ghi nhận 1.950/1.950 ca đạt, gồm 128 ca DuBai, 0 lỗi và 0 bỏ qua. `assembleDebug` và `assembleDebugAndroidTest` thành công. Hai tệp hướng dẫn Android và backend khớp từng byte.
- ADB không thấy thiết bị. Chưa chạy thử trên A54, đo lại T030, chạy lint toàn dự án hoặc kiểm tra dịch vụ đã triển khai với V2.2. Không thay đổi kết quả T030 của V2.1. T051 còn kiểm thử với người mới, TalkBack, bàn phím, 4G và số bước. T052 còn review, merge và đối chiếu vận hành 022/023 sau phát hành. Chưa push hay deploy.

<a id="v22-a23"></a>
### Bổ sung kiểm thử Galaxy A23 ngày 22/12/2026

Sau phiên chạy tại máy, ADB nhận Galaxy A23 (SM-A235F, Android 14). [Chi tiết từng lượt và 16 ảnh dữ liệu thử](evidence/v22/a23/README.md). Kiểm tra hai APK độc lập, không dùng ứng dụng chính hoặc dữ liệu thật.

- Đạt 2/2 ca mới về kiểm tra lại sau timeout, giữ tiêu chí giá và hết phiên. Đạt 3/3 ca giao diện, mất mạng giả lập và đổi tài khoản. Provider giả qua USB đạt 4/4.
- Hai lần USB với Gemini thật dừng ở G1 do hết hạn và HTTP 503. Mẫu Wi-Fi **34/50, chưa đạt SC-004**. Đạt 30/30 lượt xử lý trực tiếp, nối tiếp và dự phòng chủ đích. Chỉ 4/20 lượt có kết quả Gemini mới đúng yêu cầu. Còn 15 lần hết hạn và 1 HTTP 503 ở GENERATE. Cả 5 lần S2 đều hết hạn. Không cộng lượt dùng nội dung dự phòng vào số câu đạt của Gemini.
- Trên cả USB và Wi-Fi, 4/22 lượt gọi thật đạt. Không gộp mẫu này với 10/14 lượt tại máy. Chưa xác minh đủ bốn câu trong cùng một vòng. Kết quả T030 của V2.1 trên A54 giữ nguyên. T051 và T052 còn mở.
- Cần điều tra thời gian sinh và lỗi 503 trước khi phát hành. Bổ sung đo khung hình khi hiện thông báo lỗi hoặc nút kiểm tra kết quả, sau đó chạy lại bốn câu và trọn mẫu 50 lượt. Chưa thay đổi hạn chờ, cơ chế tính lượt hay bản triển khai.

<a id="v22-timeout"></a>
### Đo lại sau khi sửa timeout Gemini ngày 22/12/2026

[Biên bản điều tra và thời gian từng lượt trên Galaxy A23](evidence/v22/a23/timeout-retest.md). Giữ hạn hiển thị 10 giây và không tự gửi lại. Bước sinh được dùng tối đa 6,5 giây trong hạn 8 giây của handler. Đã rút gọn dữ liệu gửi Gemini, chuẩn hóa ngày ISO và dành thời gian để đọc dữ liệu Tìm sân hoặc hiện hướng dẫn có sẵn.

- CPU nhàn 76% trong 6 giây trước Gradle, RAM khả dụng 7.662 MiB, không ghi swap trong lúc đo. Một lõi và một worker, hoàn thành sau 10 phút 56 giây. Đạt 1.953/1.953 kiểm thử JVM, gồm 131 ca DuBai. Dựng thành công hai APK debug riêng.
- Đạt 179/179 Deno, 8/8 Python, kiểm tra kiểu backend và 36/36 câu truy xuất đúng chủ đề đầu tiên. Trên A23 đạt 3/3 ca hồi quy và 4/4 câu USB với provider giả.
- Wi-Fi với handler tại máy và Gemini thật đạt **45/50, chưa đạt SC-004**. Đạt 30/30 lượt không gọi Gemini. Kết quả đúng từ Gemini tăng từ 4/20 lên 15/20 trong hai mẫu, trong đó S2 từ 0/5 lên 5/5. Có một vòng đạt đủ 4/4. Còn 3 timeout trong GENERATE trước khi nhận tiêu đề HTTP và 2 HTTP 503.
- Cả 5 lượt lỗi có dự phòng đúng trong 1.773–7.386 ms. Từng lượt vẫn được đánh dấu trượt nguồn Gemini. Cả 20 mã hỗ trợ đều chỉ có một COUNT và một GENERATE. Không gộp hai mẫu hoặc thay thế kết quả T030 cũ. Chưa xác nhận trên môi trường triển khai. T051 và T052 còn mở.

<a id="t051-t052"></a>
## T051 và T052 · Kiểm thử tự động ngày 22/12/2026

[Đối chiếu SC-001–007](evidence/v22/acceptance.md) · [Báo cáo 150 câu](evidence/v22/sc005.md) · [Phiếu ngoại tuyến](evidence/v22/t051-nghiem-thu.html) · [Bản in A4](evidence/v22/t051-nghiem-thu.pdf)

- **T051 đạt 7/7 ca tự động trên Galaxy A23.** Đã sửa lỗi nút thao tác dưới 48dp khi tin nhắn ngắn có hai thẻ. 16 ảnh của bốn tổ hợp 360dp và 600dp sáng/tối trùng bộ A23 đã lưu. Kiểm tra bàn phím hệ thống đến lệnh mở lưới đúng sân, ngày và giờ. Bộ JVM đạt 1.953/1.953, trong đó 131 ca DuBai.
- **SC-005 chưa đạt.** Bộ cố định cho 69/80 câu người chơi đúng theo các lớp kiểm tra, cần 76/80. Chỉ 8/10 câu bắt buộc nhận được kết quả Gemini mới đúng yêu cầu. Đạt 30/30 hướng dẫn, 40/40 ca từ chối hoặc tách ý. Đã kiểm tra 10 cặp xử lý trực tiếp.
- Qua handler tại máy, 42 câu có 42 mã hỗ trợ riêng. Một câu hỏi khu vực dùng FIXED. Có 41 lần gọi Gemini thật, trong đó 5 timeout, 3 HTTP 503 và 3 phản hồi sai tiêu chí. Giữ toàn bộ lượt trượt. Kết quả này độc lập với mẫu SC-004 Wi-Fi 45/50 và với V2.1 trên A54.
- Đạt 179/179 kiểm thử Deno của ai-search-parse với Firebase Emulator. Kiểm tra thêm 13 ca Python và 3 ca Deno cho công cụ QA. Bước CI mới chỉ chạy các kiểm thử ngoại tuyến. Kiểm tra phiếu bằng Chromium với dữ liệu mô phỏng, không tính vào SC-007.
- **T051 và T052 còn mở.** Chưa có kết quả từ năm người mới. Xem các phép đo trên thiết bị, phần cần thực hiện thủ công và điều kiện dừng, phục hồi trong biên bản. Chưa deploy V2.2 hoặc xác nhận vận hành sau phát hành.

<a id="net-roles-2212"></a>
## Mất kết nối và ba vai trò · 22/12/2026

Đối chiếu hai yêu cầu từ [review về tính lượt](https://github.com/ThanhDu14/Mobile-Project-Booking/pull/92#pullrequestreview-6457189523) và [bình luận về hai thao tác quản lý](https://github.com/ThanhDu14/Mobile-Project-Booking/pull/92#issuecomment-7882443260). Mã gốc của nhánh là `0f650145`. Chưa phát hành bản sửa Android.

### Mất kết nối

- Khi đã bắt đầu phân tích, ứng dụng giữ liên kết với tài khoản, hội thoại, phiên bản ngữ cảnh và mã yêu cầu. Thử lại bằng **Kiểm tra kết quả** hoặc nhập lại câu đang chờ sau khi loại khoảng trắng hai đầu. Không tự gửi lại khi có mạng.
- [Kiểm thử backend](../../supabase/functions/ai-search-parse/assistant-handler.test.ts) dùng bộ sinh giả. Bỏ phản hồi ngay sau khi xử lý và bỏ tiếp phản hồi tra cứu đầu tiên. Tra cứu lần sau nhận REPLAY đúng yêu cầu và quận. Sổ ghi 1 yêu cầu, 1 COUNT, 1 GENERATE, 1 lượt, 120 token đã tính và 0 token còn giữ chỗ.
- Chỉ bảo vệ lượt đang chờ trong bộ nhớ. Không khôi phục qua lần tắt tiến trình. Câu khác, chuyển tài khoản, xóa hoặc đổi hội thoại làm mất liên kết cũ. Nếu tra cứu trong 9 giây đầu chưa thấy yêu cầu, tiếp tục cho kiểm tra. Sau thời gian này nếu vẫn không có mã hoặc khi đã phát lại lỗi kết thúc, nút **Thử lại** cảnh báo có thể tốn thêm một lượt.

Đã dựng APK debug và hoàn tất kiểm thử JVM trong 8 phút 53 giây. Đạt 1.957 ca, gồm 135 ca DuBai, không bỏ qua. Bốn ca mới kiểm tra nội dung yêu cầu tra cứu, tra cứu lại nhiều lần, mất mạng khi tải sân và chuyển tài khoản trong lúc chờ. Xem [kiểm thử Android](../../app/src/test/java/com/example/booking_app/feature/assistant/AssistantViewModelGuideTest.kt#L549-L671).

### Backend dùng chung

Supabase báo `ai-search-parse` v47 ACTIVE. Tải mã bằng CLI chỉ đọc vào thư mục tạm. Chạy [cùng bài kiểm thử](../../supabase/functions/ai-search-parse/assistant-roles.test.ts) qua bộ định tuyến với ba tài khoản Auth Emulator, vai trò gán riêng và dữ liệu Firestore Emulator. Cột v47 là kết quả chạy mã tải về tại máy. Không gọi endpoint production. Người chơi dùng câu cố định “Cách đăng nhập”, không gọi Gemini.

| Vai trò | Yêu cầu | Mã v47 trên emulator | Mã PR trên emulator |
|---|---|---:|---:|
| Người chơi | ASSISTANT_PARSE và ASSISTANT_USAGE | 200 / 200 | 200 / 200 |
| Chủ sân | ASSISTANT_OPERATIONS đếm đơn và ASSISTANT_OPEN mở màn hình đơn | 400 / 400 | 200 / 200 |
| Admin | ASSISTANT_OPERATIONS đếm báo cáo và ASSISTANT_OPEN mở màn hình báo cáo | 400 / 400 | 200 / 200 |

Bản v47 thiếu hai nhánh quản lý trong `handler.ts`. [Bộ định tuyến của PR](../../supabase/functions/ai-search-parse/handler.ts#L399-L403) đã có hai nhánh này từ đợt trước. Giữ nguyên mã backend phục vụ người dùng. Bổ sung kiểm thử tích hợp để phát hiện bản thiếu thao tác.

- Trên mã PR, người chơi nhận đúng hướng dẫn và tra lại miễn phí. Chủ sân có đúng một đơn đã xác nhận. Admin nhận số báo cáo đang mở. Hai lệnh mở đúng quyền trả `allowed=true`. Không có tên khách, mã QR hoặc mô tả riêng trong dữ liệu thử trả về.
- Tám yêu cầu trái vai trò và bốn yêu cầu sau khi thu hồi quyền đều trả 403. Admin kiểm tra mã của người chơi không nhận được nội dung. Các ca [chuyển chủ cơ sở và giới hạn tần suất](../../supabase/functions/ai-search-parse/assistant-operations.test.ts) vẫn chạy riêng.
- Toàn bộ `ai-search-parse` trên nhánh đạt **181/181**, 0 bỏ qua. `deno check` đạt cho thư mục functions. Không thay đổi tài khoản, khóa, hạn mức hoặc cấu hình production.
- Còn cần phát hành đúng bản chứa cả hai thao tác quản lý khi được phép và đối chiếu hoạt động 022/023, cả ba vai trò trên môi trường vận hành. Kết quả giả lập chưa đủ để xác nhận v47 đã phục hồi. T051 và T052 vẫn mở.

<a id="v23"></a>
## DuBai V2.3 ngày 25/12/2026

Nhánh `feature/023-dubai-v2.3` từ `origin/main` tại `a4dda8f8`. Thử riêng trên máy với câu hỏi công khai, dữ liệu sân và tài khoản giả. Chưa phát hành lên Supabase.

### SC-004 · Thời gian phản hồi

- Đọc danh mục và cấu hình song song. Sau khi giữ ngân sách, khởi tạo kết nối bằng HEAD không có khóa trong khi kiểm tra trạng thái lượt. Chờ cả hai bước trước COUNT. Giữ trần 8 giây cho handler, 6.500 ms cho GENERATE và 9 giây cho xử lý phía Android.
- Khi nhận HTTP 5xx, giới hạn đọc nội dung chẩn đoán ở 200 ms. Nếu nội dung dừng giữa chừng, vẫn giữ mã HTTP và `Retry-After` hợp lệ. Không tự thử khóa khác hay sinh lần hai.
- Kiểm thử đã xác nhận chuyển sang COUNTING khi kết nối đang chuẩn bị, không gọi COUNT trước khi hoàn tất cả hai bước. Nếu cấu hình bị tắt khi kiểm tra, hoàn lại phần giữ và không phát sinh lượt. Với luồng 503 dừng giữa chừng, hủy đọc và chỉ gửi một lần.
- Bốn câu G1, S1, G2, S2 qua provider giả đều trả đúng hướng dẫn hoặc bộ lọc. [Quy trình đo Wi-Fi](quickstart.md#6-mẫu-đo-sc-004) yêu cầu thời gian đến khung hình trên thiết bị cho 50 lượt. Không dùng thống kê từ handler hoặc mẫu 45/50 của V2.2 thay thế.

Đợt kiểm tra riêng bằng `bash scripts/qa/dubai-local.sh live` với Gemini 3.5 Flash Lite thật đạt 4/4. Mỗi câu sinh mới đúng một lần, kết thúc ở VALIDATE và khớp chủ đề có dẫn chứng hoặc tiêu chí tìm kiếm. Thời gian tính bằng ms tại handler, gồm dữ liệu thử trong bộ nhớ.

| Mã | Kiểm tra | COUNT | GENERATE | Tổng | Mã hỗ trợ |
|---|---|---:|---:|---:|---|
| G1 | Mã QR khi đến sân | 93 | 835 | 1.123 | `4f12f519-bd2c-4805-bd2d-5225ad264d8a` |
| S1 | Ưu tiên đánh giá tốt | 80 | 874 | 981 | `c5dd2549-9074-4477-8f0d-7b4b98194bc6` |
| G2 | Xem bản đồ | 77 | 2.873 | 2.955 | `4859d199-dda7-49e6-ae38-0931a4f42888` |
| S2 | Đánh giá tốt tại Quận 12 | 65 | 559 | 628 | `4f967159-9e4e-4382-bebd-972aa918fcd2` |

**SC-004 chưa có kết quả Wi-Fi V2.3.** ADB không thấy thiết bị. Bốn lượt trên chưa đo đường truyền đến Supabase, thời gian đọc sân và vẽ khung hình trên Android.

### SC-005 · Bộ 150 câu cố định

Đối chiếu [bảng V2.3](evidence/v23/sc005.md) với [bảng V2.2](evidence/v22/sc005.md). Dùng cùng 150 câu và cùng quy tắc chấm. Không thay câu trượt bằng lần gọi sau.

| Chỉ số | V2.2 | V2.3 | Điều kiện |
|---|---:|---:|---|
| Tìm sân và lịch | 69/80 | 76/80 | Ít nhất 76 |
| Hướng dẫn và đích mở | 30/30 | 30/30 | Ít nhất 27 |
| Từ chối, giới hạn và tách ý | 40/40 | 40/40 | Đủ 40 |
| Câu phải có kết quả Gemini mới | 8/10 | 8/10 | Đủ 10, thuộc nhóm 80 câu |

**Chưa đạt SC-005** vì hai lượt bắt buộc thiếu kết quả Gemini mới. Trong 42 câu qua handler có 42 mã riêng, 13 kết quả FIXED và 29 lượt gọi Gemini 3.5 Flash Lite. Mỗi lượt đó chỉ có một COUNT và một GENERATE. Có 25 kết quả GENERATED khớp tiêu chí và 4 lỗi HTTP 503 ở GENERATE. Không ghi nhận timeout trong mẫu này. V2.2 gọi 41 lần, có 5 timeout, 3 lỗi 503 và 3 kết quả sai tiêu chí. Số lần gọi và thời điểm đo khác nhau nên chưa thể kết luận độ trễ dịch vụ đã giảm.

- Ba lỗi hiểu sai trước đây đều đạt. `search6` giữ Quận 12 và giá tối đa 99.999 đồng/giờ sau phần mở đầu dài. `suggest15` là gợi ý hai sân, Android giới hạn số thẻ. `availability15` hỏi ngày, giữ 18–20 giờ khi người chơi trả lời “Mai”.
- Hai lượt HTTP 503 bắt buộc dùng Gemini là `availability13` (Quận 12, chơi hai giờ và kết thúc lúc 21 giờ ngày mai) và `follow10` (giữ khu vực và ưu tiên đánh giá tốt hơn). Hai lượt còn lại là `availability5` (tra giờ trống ngày mai) và `bookings6` (đơn sắp đến giờ nhất).
- Khi dịch vụ ổn định, chạy lại toàn bộ mẫu theo [quy trình SC-005](quickstart.md#7-bộ-câu-sc-005). Kết quả này không chứng minh 150 lượt trên giao diện. Vẫn cần thử 5 người mới, TalkBack, 4G, bàn phím, số bước và xác minh sau phát hành.

### Kiểm tra Android sau bốn lỗi HTTP 503

Sau lần đo Gemini, chỉ bổ sung cách xử lý trong ứng dụng và kiểm thử hồi quy. Giữ nguyên mã backend đã đo, log 42 câu, ngưỡng và kết quả. [Bảy ca JVM V2.3](../../app/src/test/java/com/example/booking_app/feature/assistant/AssistantV23Test.kt) đạt cả bảy. Bốn trường hợp dưới đây chạy với dữ liệu giả ở ViewModel, không truy vấn sân hoặc lịch thật.

| Ca trượt tại handler | Kết quả Android |
|---|---|
| `availability5` | “Check slot sân ngày mai 19h đến 20h” chuyển trực tiếp sang Tìm sân đúng ngày và giờ. |
| `bookings6` | Nhận diện câu hỏi đơn sắp đến giờ sau lời mở đầu dài và đọc lịch sắp tới của chính người chơi. |
| `availability13` | Thử Gemini trước. Khi báo bận, tính lùi hai tiếng từ 21 giờ, kiểm tra đúng Quận 12 và tra khung 19–21 giờ ngày mai. |
| `follow10` | Thử Gemini trước. Khi báo bận, đổi sang xếp hạng theo đánh giá, giữ Quận 12, khung giờ và trần 89.999 đồng/giờ của phiên thử. |

Trong thời gian chờ `Retry-After`, câu mới có đủ thông tin dùng được Tìm sân mà không gọi thêm Gemini. Không suy ra khung giờ khi thiếu buổi, yêu cầu kết thúc “trước” một giờ cụ thể, có điều kiện chưa đọc được hoặc thời lượng vượt bốn giờ. Khi không có khu vực trước đó, không tự chọn một quận thay cho “khu đó”.

Kết quả tự động gồm **1.964/1.964** ca JVM, trong đó 142 ca DuBai, **189/189** ca `ai-search-parse` với Auth và Firestore Emulator, 14 ca Python và 4 ca Deno cho bộ chấm. `deno check` đạt. Tệp [báo cáo](evidence/v23/sc005.md) được tạo bằng XML cuối và log Gemini ban đầu. Bộ chấm trả mã 1 đúng với trạng thái chưa đạt SC-005.

<a id="v23-acceptance"></a>
## T051 và T052 · Bổ sung kiểm chứng V2.3 ngày 25/12/2026

[Biên bản, ảnh và bảng SC-001 đến SC-007](evidence/v23/acceptance.md) · [Phiếu bấm giờ](evidence/v23/t051-nghiem-thu.html) · [Bản in A4](evidence/v23/t051-nghiem-thu.pdf)

- **T051 còn mở.** Android Emulator API 34 đạt 7/7 ca, 16 ảnh dữ liệu giả, LatinIME 4/4 cấu hình 360dp và 600dp sáng/tối. Đã sửa chiều cao ô giờ 44dp lên 48dp và nhãn trợ năng. Năm phiên kiểm thử mô phỏng đều đọc hướng dẫn QR, lịch tuần và mở lưới mẫu 18–20 giờ trong 313–458 ms tính từ lúc nhấn thẻ. Chưa có thời gian từ 5 người mới, chưa chấm SC-007. Cần nghe TalkBack, đo danh sách và lưới qua 4G dưới 3 giây mỗi màn hình và đếm luồng thật tối đa 5 bước.
- **SC-002.** [Hai vòng với Gemini thật](evidence/v23/live.md) đạt 4/4 trong 1.487–2.087 ms đến khung hình. Đối chiếu backend cùng mã với Firebase Emulator trước và sau đo thiết bị đạt 195/195 mỗi lần, gồm 18 ca `handler.test.ts` của 022. Android đạt 1.964/1.964 JVM.
- **SC-004 ở lần đo máy ảo.** [50/50 lượt ADB reverse](evidence/v23/loopback50.md) đúng cơ cấu, lâu nhất 5.789 ms. Số liệu này được lưu riêng với [kết quả Wi-Fi trên A54](#t052-a54-v23).
- **SC-005 đạt theo lớp.** [Lần giữa](evidence/v23/sc005-t052.md) đạt 77/80, còn hai lỗi HTTP 503 và một lần hỏi lại vị trí không cần thiết. Sau sửa, [lần cuối](evidence/v23/sc005-final.md) đạt **80/80, 30/30, 40/40, 10/10 bắt buộc Gemini**. Mẫu 42 lượt riêng qua handler có 16 FIXED và 26 GENERATED, không dùng lại kết quả lần khác. Chưa đo cả 150 câu trọn luồng trên điện thoại.
- **T052 còn mở.** Xem [đợt rà soát sau khi kết nối A54](#t052-a54-v23) để biết trạng thái mới nhất.

<a id="t052-a54-v23"></a>
## T052 · Nghiệm thu Wi-Fi trên Galaxy A54 ngày 25/12/2026

**SC-004 đạt.** [Biên bản điện thoại](evidence/v23/a54/README.md) · [Đợt 1](evidence/v23/a54/wifi-1.md) · [Đợt 2](evidence/v23/a54/wifi-2.md) · [Rà SC-001 đến SC-007 và điều kiện dừng, phục hồi](evidence/v23/acceptance.md).

| Đợt Wi-Fi | Đúng nguồn | Trong hạn 10 giây | Gemini mới | Dự phòng chủ động | Lâu nhất |
|---|---:|---:|---:|---:|---:|
| 1 | 49/50 | 50/50 | 19/20 | 10/10 | 5.246 ms |
| 2 | **50/50** | **50/50** | **20/20** | **10/10** | **3.193 ms** |

- **Đợt 1.** Lượt 33, G2, mã `f533e05c-bcef-467f-b271-5215ae7c041b`, gặp HTTP 503 ở GENERATE. Đã hiển thị đúng hướng dẫn bản đồ dự phòng sau 3.719 ms, không tự gửi lại. Cả 17 lượt tiếp theo sinh mới thành công. Đo lại toàn bộ, không gộp mẫu.
- **Đợt 2.** Đạt 15/15 câu trực tiếp, 5/5 câu nối tiếp, 10/10 dự phòng chủ động, 10/10 hướng dẫn và 10/10 tìm sân qua Gemini. Mỗi lượt sinh mới có một COUNT và một GENERATE. Không dùng cache. Trung vị Gemini 1.788,5 ms. Phân vị 95 toàn mẫu 2.868 ms.
- **Hồi quy.** 195/195 ca backend đạt cả trước và sau, gồm 18 ca của 022 trong `handler.test.ts`. Bộ chấm xác minh lại [SC-005](evidence/v23/sc005-final.md) giữ 80/80, 30/30, 40/40, 10/10 cần sinh mới với dữ liệu lần đo đầy đủ đã lưu. Bài T051 trên A54 đạt 7/7, 16 ảnh trùng bộ A54 trước đây.
- **Trạng thái phát hành.** Đã rà soát kỹ thuật T052 trên nhánh `feature/023-dubai-v2.3`. Khi kết thúc đợt đo, GitHub chưa có PR của nhánh này. Đang chờ review, merge và phát hành V2.3. Repo dùng nhánh mặc định `main`, chưa có nhánh `develop` trên remote. SC-007 chờ 5 người mới trong T051. Sau khi phát hành được phép, đối chiếu dấu vết 022/023 theo [mục 4](quickstart.md#4-đối-chiếu-sự-cố-đang-vận-hành), phân biệt tuyến chính và dự phòng. T052 vẫn mở.
- **Sự cố vận hành.** Handler chạy tại máy cùng Firebase Emulator. Không triển khai, không gửi phép thử vào production. Chưa xác nhận sự cố production đã phục hồi.

<a id="t052-v50"></a>
## T052 · Hậu kiểm production ngày 25/12/2026

### Phát hành và kiểm chứng kỹ thuật

- DucDuyNguyen15-IT đã duyệt [PR #96](https://github.com/ThanhDu14/Mobile-Project-Booking/pull/96). PR được merge vào `main` tại `0482774a` lúc 14:06:07 Việt Nam (07:06:07 UTC). Remote không có nhánh `develop` nêu trong Constitution. [CI của PR](https://github.com/ThanhDu14/Mobile-Project-Booking/actions/runs/51649943197) và [CI trên main](https://github.com/ThanhDu14/Mobile-Project-Booking/actions/runs/51746286043) đều đạt 3/3 nhóm kiểm tra.
- Theo yêu cầu của chủ dự án, triển khai riêng `ai-search-parse` từ `main` tại `724e78e7`. Mã hàm, thư viện dùng chung và cấu hình trùng bản merge #96. Supabase ghi nhận **v50 ACTIVE** lúc **22:21:11 Việt Nam (15:21:11 UTC)**. Giữ cùng ID hàm, `verify_jwt=false` và xác thực người dùng Firebase trong handler. Cả 51 hàm khác giữ nguyên. Không phát hành APK, đổi khóa, cờ, hạn mức hay ghi dữ liệu Firebase.
- Trước phát hành, 23/23 tệp v49 tải về trùng `a4dda8f8` của [PR #94](https://github.com/ThanhDu14/Mobile-Project-Booking/pull/94). Đây là mốc nguồn để khôi phục riêng hàm nếu cần. Sau phát hành, 24/24 tệp v50 khớp từng byte với `724e78e7`. Có thêm `assistant-direct.ts`, ba tệp thay đổi là `assistant-handler.ts`, `assistant-provider.ts` và `_shared/assistant-scope.ts`. Mã 022 giữ nguyên. SHA-256 gói v50 do Supabase trả về là `742d0379c856cbe19fa5b93c80c6482504d3e3652e12dad094ec389263121c4d`.
- **Kết luận kỹ thuật** · `deno check` đạt cả trên mã chuẩn bị và mã tải lại. Dùng tệp tải lại với bộ kiểm thử cùng commit, giới hạn kết nối Deno vào loopback, chạy với Auth và Firestore Emulator. **195/195 đạt, 0 bỏ qua**, gồm 18 ca trong [handler.test.ts](../../supabase/functions/ai-search-parse/handler.test.ts), kiểm tra 022 và 023 có thể tắt độc lập, cùng [ca Player, Owner, Admin](../../supabase/functions/ai-search-parse/assistant-roles.test.ts). Chưa xác nhận ba vai trò qua lưu lượng thật.
- Đối chiếu [SC-001 đến SC-007](evidence/v23/acceptance.md) và điều kiện dừng, phục hồi. Tệp 150 câu khớp SHA-256 ở quickstart. Chạy lại bộ kiểm tra chấm điểm đạt 14/14 Python và 4/4 Deno. Giữ kết quả [SC-004 trên A54](evidence/v23/a54/README.md) và [SC-005 theo lớp](evidence/v23/sc005-final.md) trước phát hành. Không dùng lượt Gemini mới trong đợt hậu kiểm.

### Sự cố vận hành và đối chiếu 022/023

**Trước sửa** · Hai lần `MODEL_UNAVAILABLE` ở mốc `988d3462` có một COUNT và một GENERATE mỗi lượt, thiếu mã liên kết nên chưa rõ nguyên nhân. Lượt tái hiện riêng của T016 có HTTP 403 tại GENERATE. Sau khi tách cấu hình 023, lượt thử lại cùng phiên thành công. Không đủ căn cứ quy hai lỗi gốc cho 403 hoặc cho lỗi 503 khi đo Wi-Fi.

**Sau phát hành** · Đọc theo [mục 4](quickstart.md#4-đối-chiếu-sự-cố-đang-vận-hành) từ 22:21:11 đến 22:26:04 Việt Nam (15:21:11–15:26:04 UTC). Lọc theo ID hàm trên hai nguồn Supabase, kiểm tra chéo đường dẫn, sự kiện 023 và số liệu Firestore. Cả hai nguồn Supabase vẫn ghi nhận sự kiện khác của dự án. Chỉ lưu số liệu tổng hợp.

| Nguồn | Kết quả trong khoảng quan sát | Giới hạn |
|---|---|---|
| Supabase | 0 bản ghi `function-edge` và 0 bản ghi `functions` của `ai-search-parse`. | Chưa ghép được phiên bản ứng dụng, thời điểm và mã hỗ trợ với v50. |
| 022 · Tìm sân AI | 0 bản ghi `aiMetrics` theo `createdAt`. Không thấy cảnh báo nhà cung cấp của 022. | Thiếu `provider` và `fallbackUsed`, chưa phân biệt được tuyến chính với dự phòng. |
| 023 · DuBai | 0 sự kiện `feature=023`. Firestore ghi `enabled=true`, `checking=false`, model duyệt `gemini-3.5-flash-lite` với `verified=true`. | Thiếu dấu vết AUTH → CONFIG → BUDGET → COUNT → GENERATE → VALIDATE và kết quả READ trên ứng dụng. |
| Hạn mức 023 | Cấu hình Firestore đặt trần chung 200 lượt và 200.000 token. Chưa có bản ghi ngân sách ngày 25/12 hoặc dấu hết hạn mức nhà cung cấp cho ngày tương ứng. | Chưa đo được hạn mức thực tế còn lại của Gemini. |

**Mở rộng đến 23:54:12 Việt Nam (16:54:12 UTC) ngày 25/12.** Đọc lại từ lúc phát hành sau khi kết nối điện thoại. Bảng trên chỉ mô tả lần kiểm tra đầu.

- Lúc 23:40, ADB nhận Galaxy A54 SM-A546E, Android 14. Gói `com.example.booking_app` có versionName 1.0, versionCode 1, cập nhật lúc 22:39:13. Không còn dòng mang nhãn `DuBai` trong bộ đệm chính. Không thể gán sự kiện máy chủ cho thiết bị này chỉ dựa trên giờ gần nhau.
- Supabase có **1 yêu cầu HTTP 200** của v50 lúc 22:39:41 (15:39:41 UTC), thời gian qua cổng 2.159 ms. Trong 3 bản ghi hàm có 1 sự kiện 023 với mã hỗ trợ `bae7b92b-e598-49a8-9e1d-6eeebabbd432`, `USAGE`, `CONFIG`, `FIXED`, 244 ms, COUNT 0 và GENERATE 0. [Nhánh USAGE](../../supabase/functions/ai-search-parse/assistant-handler.ts#L333-L372) đã qua kiểm tra đăng nhập và đọc hạn mức. Chưa có bằng chứng sinh câu trả lời hay đọc kết quả trên ứng dụng.
- 022 vẫn có 0 bản ghi `aiMetrics` từ lúc phát hành, không có cảnh báo nhà cung cấp và chưa nhận diện được tuyến. Hạn mức chung và trạng thái cấu hình 023 không thay đổi so với lần đầu.

**Kết luận vận hành** · Xác nhận 023 đọc hạn mức thành công. Chưa xác nhận Gemini phục hồi hoặc 022 hoạt động qua tuyến nào. Không gửi câu thử, chạy tác vụ quản trị hoặc thay đổi cấu hình trên production.

**T052 còn mở.** Khi có lưu lượng thông thường, đối chiếu phiên bản app và thời điểm với `supportId`, nguồn phản hồi, số lần COUNT/GENERATE, kết quả hiển thị và đọc dữ liệu của 023. Đối chiếu lượt 022 cùng khoảng giờ, tách tuyến chính, dự phòng và cache. Ghi riêng bước lỗi nếu có. SC-007 vẫn cần số liệu 5 người mới ở T051.

<a id="t052-2812"></a>
## T052 · Hậu kiểm v50 ngày 28/12/2026

### Lưu lượng thật

Supabase vẫn báo `ai-search-parse` v50 ACTIVE. Đọc log sẵn có theo ID hàm từ 22:21:11 ngày 25/12 đến 02:10:50 ngày 28/12 giờ Việt Nam, chia thành ba khoảng tối đa 24 giờ. Không gửi câu thử, không gọi Gemini hoặc thay đổi production. Hai khoảng đầu không trả về hàng nào, kể cả sự kiện từng thấy ngày 25/12. Không suy ra khoảng này không có lưu lượng. Giữ nguyên [bằng chứng tại lúc phát hành](#t052-v50).

Ngày 27/12 từ 17:00 đến 18:00 Việt Nam, cổng ghi nhận 11 POST HTTP 200 của v50. Log hàm có 7 sự kiện 023 với 7 mã hỗ trợ riêng. Các nhóm dưới đây tính từ log hàm.

| Kết quả | Nguồn | Bước | Lượt | COUNT / GENERATE mỗi lượt |
|---|---|---|---:|---|
| USAGE | FIXED | CONFIG | 4 | 0 / 0 |
| UNCLEAR | FIXED | BUDGET | 2 | 0 / 0 |
| SEARCH | GENERATED | VALIDATE | 1 | 1 / 1 |

Lúc 17:37:43, 023 ghi nhận một lần sinh mới qua VALIDATE trong 1.446 ms tại handler. Không có log ứng dụng để xác minh bước READ, phiên bản ứng dụng và kết quả người dùng thấy. Không dùng thời gian handler làm độ trễ trên thiết bị.

**Giới hạn khi ghép log.** Có tiến trình xử lý nhiều yêu cầu. Nhật ký hàm lặp lại request_id của yêu cầu đầu trên cùng execution_id. Chỉ một lượt USAGE có cả hai mã tương ứng duy nhất trong khoảng kiểm tra. Không ghép sáu lượt còn lại với HTTP theo thời gian. Không gán các POST chưa ghép cho 022. Công cụ dưới đây chỉ đọc, loại phiên bản khác, từ chối mẫu có thể bị cắt và in số tổng hợp. Cửa sổ hẹp có thể bỏ sót yêu cầu trước đó trên cùng tiến trình.

```bash
python3 -B scripts/qa/dubai_postrelease.py --version 50 \
  --start 2026-12-27T10:00:00Z --end 2026-12-27T11:00:00Z
```

Đối chiếu Firestore 022 theo createdAt suốt khoảng từ lúc triển khai tới mốc kiểm tra, chỉ chọn thời điểm, kết quả, provider và fallbackUsed. Có 0 hàng aiMetrics. [Handler v50](https://github.com/ThanhDu14/Mobile-Project-Booking/blob/724e78e7/supabase/functions/ai-search-parse/handler.ts) không ghi metric cho USAGE. Chưa xác định được tuyến chính, dự phòng hay cache của 022. Kết quả rỗng không chứng minh dịch vụ không hoạt động.

### Bằng chứng kỹ thuật

Tệp 150 câu khớp SHA-256 quy định. Đạt 25/25 kiểm thử Python gồm 7 ca mới cho hậu kiểm, 4/4 kiểm thử Deno SC-005 và 126/126 kiểm thử Deno của bốn nhóm common-questions, knowledge, handler và provider. Giữ riêng kết quả [42 lượt qua handler đã đo](evidence/v23/sc005-final.md). Không tạo mẫu Gemini mới.

**T052 còn mở.** Đã xác nhận thêm một lượt sinh ở máy chủ. Chưa kết luận sự cố đã phục hồi. Còn thiếu dữ liệu 022 cùng khoảng, bằng chứng người dùng nhận kết quả 023 trên ứng dụng và nghiệm thu SC-007 của T051.
