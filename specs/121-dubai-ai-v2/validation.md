# Nhật ký kiểm chứng DuBai v2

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
