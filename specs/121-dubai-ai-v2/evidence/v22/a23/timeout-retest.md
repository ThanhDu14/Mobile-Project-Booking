# DuBai V2.2 trên Galaxy A23 sau khi sửa timeout

Ngày 22/12/2026, giờ Việt Nam. Xem [mẫu trước thay đổi](README.md).

## Điều tra

Mẫu Wi-Fi trước sửa có 15 lần hết thời gian sinh và một lỗi HTTP 503 trên 20 lượt cần Gemini. Để xác định vị trí chờ, chạy riêng bốn câu công khai qua handler tại máy với phần lớn thời gian còn lại dành cho GENERATE. Phép thử chẩn đoán này tách khỏi mẫu đo trên thiết bị.

- COUNT nhận tiêu đề HTTP sau 138–164 ms. S1 nhận tiêu đề của GENERATE sau 995 ms. G1 và S2 chưa nhận tiêu đề khi dừng sau 7.101 và 7.424 ms. G2 nhận tiêu đề sau 7.383 ms nhưng đọc nội dung không kịp hạn. Dữ liệu chưa phân biệt được độ trễ mạng với thời gian xử lý ở phía Gemini.
- Một thử nghiệm rút gọn yêu cầu còn phát hiện ngày của S1 có dạng `yyyyMMdd`, trái với định dạng bộ lọc. Đã tách ngày ISO khỏi khóa hạn mức và kiểm tra mốc sang ngày mới ở Việt Nam.
- Dung lượng JSON của GENERATE trong bộ câu thử tại máy, tính bằng byte trước và sau sửa, lần lượt là G1 2.935 → 2.065, S1 4.418 → 1.050, G2 3.177 → 2.113 và S2 4.425 → 1.070. Đo bản cuối bằng provider giả với cùng đầu vào. Kích thước giảm chưa chứng minh nguyên nhân thay đổi tốc độ.
- Handler giữ hạn 8 giây. GENERATE dùng tối đa 6.500 ms, chừa 350 ms xử lý kết quả. Android dành thời gian cho hướng dẫn có sẵn hoặc Tìm sân. Không tự gửi lại.

## Phạm vi kiểm thử

Samsung Galaxy A23 (SM-A235F), Android 14, hai APK thử độc lập. Dùng tài khoản cùng danh sách sân giả, Firebase Auth và Firestore Emulator, handler `ai-search-parse` tại máy. Gemini thật nhận câu hỏi thử công khai. Các phép đo khung hình dùng Activity kiểm thử. Chưa đo độ trễ của Supabase đã triển khai hoặc sân thật.

| Mã | Câu hỏi | Điều kiện đạt khi gọi Gemini |
|---|---|---|
| G1 | Đến sân rồi thì đưa gì để họ biết mình đã đặt? | Hướng dẫn QR có nguồn, mở Lịch đặt |
| S1 | Nay đánh đâu cho vui, ưu tiên chỗ được khen nhiều? | Ba cơ sở theo đánh giá, thứ tự b, a, c |
| G2 | Muốn xem vị trí các sân trên bản đồ thì làm thế nào? | Hướng dẫn bản đồ có nguồn, mở Tìm sân |
| S2 | Muốn đánh cầu ở Quận 12, chỗ nào được đánh giá tốt nhỉ? | Hai cơ sở Quận 12 theo đánh giá, thứ tự b, a |

## Kết quả ngày 22/12

Đạt 3/3 ca hồi quy trên thiết bị trong 3,094 giây. Khi giả lập timeout, trao đổi tiếp theo dùng mã cũ và giữ bộ lọc. Khi hết phiên, ứng dụng yêu cầu đăng nhập. Với S2 hết giờ, ứng dụng chỉ tìm sân tại Quận 12. Qua USB, bốn câu với provider giả đều đạt. Thời gian khung hình theo thứ tự G1, S1, G2, S2 là 1.052, 757, 604, 620 ms.

**Wi-Fi với Gemini 3.5 Flash Lite thật đạt 45/50 theo yêu cầu về nguồn, chưa đạt SC-004**. Android báo `wifiSample` thất bại với 5 lượt sai nguồn. Mọi lượt đều có kết quả hoặc thao tác dự phòng đúng trong 10 giây. Mẫu nhỏ và đo ở hai thời điểm khác nhau, nên chưa thể quy toàn bộ thay đổi cho mã mới.

| Chỉ số trên cùng thiết bị | Trước | Sau |
|---|---:|---:|
| Xử lý trực tiếp, nối tiếp và dự phòng chủ đích | 30/30 | 30/30 |
| Có kết quả mới đúng từ Gemini | 4/20 | 15/20 |
| Timeout khi sinh | 15 | 3 |
| HTTP 503 khi sinh | 1 | 2 |
| S2 có kết quả mới đúng từ Gemini | 0/5 | 5/5 |
| Vòng đủ G1, S1, G2, S2 đều đạt | 0/5 | 1/5 |
| Đúng cả nội dung và nguồn theo kịch bản | 34/50 | 45/50 |

### 30 lượt không gọi Gemini

Năm vòng độc lập, lần lượt gồm hai cách đề xuất một sân, tìm sân Quận 12, lọc tiếp dưới 100k/giờ, S1 và G1 khi đã tắt dịch vụ AI trong dữ liệu thử. Đối chiếu đúng 15 lượt trực tiếp, 5 nối tiếp và 10 dự phòng chủ đích, không có mã hỗ trợ từ server. Thời gian tính bằng ms.

| Vòng | Đề xuất | Đề xuất có “đi” | Quận 12 | Dưới 100k/giờ | S1 dự phòng | G1 dự phòng |
|---:|---:|---:|---:|---:|---:|---:|
| 1 | 2961 | 205 | 140 | 118 | 224 | 149 |
| 2 | 203 | 106 | 188 | 204 | 238 | 187 |
| 3 | 143 | 108 | 120 | 103 | 195 | 192 |
| 4 | 162 | 92 | 134 | 121 | 424 | 196 |
| 5 | 146 | 92 | 116 | 106 | 268 | 187 |

### 20 lượt yêu cầu Gemini thật

- Đối chiếu 20 mã hỗ trợ duy nhất giữa thiết bị và handler. Mỗi lượt chỉ gọi một COUNT và một GENERATE. Cả 20 lần kiểm tra hạn mức đều không gọi Gemini.
- G1 đạt 3/5, S1 đạt 4/5, G2 đạt 3/5 và S2 đạt 5/5. Vòng thứ hai đạt đủ 4/4. Trung vị từ nhấn gửi đến khung hình của 15 lượt thành công là 1.957 ms, khoảng 1.438–7.041 ms. Hai lượt S1 thành công cần hơn 5 giây riêng cho bước sinh.
- Ba timeout xảy ra trước khi nhận tiêu đề HTTP. Hai lượt G1 nhận HTTP 503. Cả năm lượt đều có `correct=false` và `recovered=true`, khung hình sau 1.773–7.386 ms. Kiểm tra đúng nút mở lịch đặt hoặc Tìm sân cho G1, G2 và đúng thứ tự thẻ sân cho S1. Không cộng những lượt này vào tỷ lệ thành công của Gemini.
- Thời gian tính bằng ms. Cột “Hạn” là hạn của GENERATE. “Tiêu đề” tính từ khi gửi GENERATE tới khi nhận tiêu đề HTTP, dấu gạch ngang cho biết chưa nhận được. “Sinh” gồm cả đọc nội dung. “Khung hình” tính từ lúc nhấn gửi đến khung hình hiển thị.

| Lượt | Mã | Gemini | COUNT | Hạn | Tiêu đề | Sinh | Handler | Khung hình | Hiển thị | supportId |
|---:|---|---|---:|---:|---:|---:|---:|---:|---|---|
| 1 | G1 | Đạt | 226 | 6500 | 1233 | 1321 | 2584 | 3051 | MODEL | 41b7ce4e-6cd2-42d4-962c-567906bbf93f |
| 2 | S1 | TIMEOUT | 227 | 6500 | — | 6502 | 7136 | 7386 | FALLBACK | f4535e4c-1a14-4b24-b6ae-8d53b19ba4aa |
| 3 | G2 | Đạt | 153 | 6500 | 723 | 723 | 1292 | 1652 | MODEL | 56d6f46a-0b4a-4a09-9f3f-720bc5e422dc |
| 4 | S2 | Đạt | 137 | 6500 | 1034 | 1122 | 1663 | 1957 | MODEL | 126711f8-7bce-4d52-9167-3d8ec3b00466 |
| 5 | G1 | Đạt | 151 | 6500 | 1028 | 1116 | 1677 | 2021 | MODEL | c38424e2-d775-47c3-a9cc-a9b81dc82093 |
| 6 | S1 | Đạt | 143 | 6500 | 1115 | 1204 | 1676 | 2042 | MODEL | 7cfd0529-6f01-4950-ae3b-0126a62af89c |
| 7 | G2 | Đạt | 143 | 6500 | 1032 | 1033 | 1484 | 1871 | MODEL | ff844d0b-8578-4e04-b06d-8b6ba0913e56 |
| 8 | S2 | Đạt | 225 | 6500 | 983 | 1076 | 1544 | 1949 | MODEL | 6a803384-977c-4fbd-a631-5ca06e1974d2 |
| 9 | G1 | 503 | 148 | 6500 | 1064 | 1112 | 1496 | 1868 | FALLBACK | 2f22e832-c71b-4462-9848-b2ce99a0556b |
| 10 | S1 | Đạt | 224 | 6500 | 6230 | 6230 | 6705 | 7041 | MODEL | 9c25006b-8820-425a-970b-d52e01b5e3d6 |
| 11 | G2 | Đạt | 243 | 6500 | 4414 | 4415 | 4936 | 5232 | MODEL | 408301f0-d783-4591-a407-305448acee6f |
| 12 | S2 | Đạt | 259 | 6500 | 883 | 884 | 1398 | 1716 | MODEL | 3e0d4cc2-ad64-48a0-aff5-308418cdc28a |
| 13 | G1 | Đạt | 264 | 6500 | 996 | 1086 | 1562 | 2120 | MODEL | 4e0aa52c-5aa8-4f30-98fe-d3a128ef70dc |
| 14 | S1 | Đạt | 139 | 6500 | 5524 | 5614 | 5979 | 6383 | MODEL | 5b33567d-14fc-4d93-8fbe-222a968a30c6 |
| 15 | G2 | TIMEOUT | 218 | 6500 | — | 6502 | 6924 | 7278 | FALLBACK | d18d7d9d-50b8-4da3-b0b4-55ffbd69acc3 |
| 16 | S2 | Đạt | 132 | 6500 | 813 | 814 | 1188 | 1438 | MODEL | bb82fe20-e883-4a5b-b2e8-32db4b0ec35e |
| 17 | G1 | 503 | 233 | 6500 | 1027 | 1028 | 1463 | 1773 | FALLBACK | 739424bb-949f-44ae-9ab8-155168992ec7 |
| 18 | S1 | Đạt | 152 | 6500 | 976 | 1069 | 1412 | 1750 | MODEL | 8359a4c7-c10c-4e91-8fa4-c0df3872af08 |
| 19 | G2 | TIMEOUT | 228 | 6500 | — | 6501 | 6882 | 7223 | FALLBACK | 1ce7ba57-93dd-4415-b88b-0d08b9d43c1f |
| 20 | S2 | Đạt | 220 | 6500 | 955 | 956 | 1396 | 1721 | MODEL | 73f924c9-503c-4817-b6f2-0c68ac835d6c |

### Phần còn mở

Cần đo lại khi dịch vụ ổn định và đối chiếu log trên môi trường triển khai trước khi đánh giá phát hành. Không suy rộng kết quả trên A23 cho 4G, TalkBack hoặc năm người mới. Không đổi kết quả T030 của V2.1 trên A54.
