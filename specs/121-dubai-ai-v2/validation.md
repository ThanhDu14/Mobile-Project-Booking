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
