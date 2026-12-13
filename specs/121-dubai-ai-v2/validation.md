# Nhật ký kiểm chứng DuBai v2

## Mốc 988d3462, 13/12/2026

Galaxy A54, người chơi. “Đề xuất 1 sân cho tôi đánh” trả một thẻ. Thêm “đi” hoặc hỏi “Tìm sân ở Quận 12” báo AI chưa khả dụng. Màn hình hiển thị 19/20. Đây là quan sát cũ, chưa đo lại v2.

| Bằng chứng | Trước | Sau |
|---|---|---|
| 023 vận hành | Trong khoảng sự cố có USAGE và hai MODEL_UNAVAILABLE. Cả hai ghi countRequests=1, generations=1, 2959 và 2960 ms. Cấu hình đọc được enabled, verified, gemini-3.5-flash-lite | Chờ hậu kiểm sau phát hành |
| 022 vận hành | Chưa có mã liên kết cùng tuyến khóa | Chưa xác minh |
| Kỹ thuật local | deno test -A ai-search-parse có 102 đạt, 4 ca emulator bỏ qua | Theo kết quả bên dưới |

Lượt ghi nhận đã qua đếm và tới bước sinh. Bản cũ gộp lỗi HTTP trước khi ghi log, không có mã nối lượt của máy, chưa phân biệt được quota, xác thực, model hay lỗi khác. Không kết luận đã sửa sự cố. Cần đối chiếu mã an toàn và bước lỗi sau khi có phiên bản chẩn đoán được phép vận hành.
