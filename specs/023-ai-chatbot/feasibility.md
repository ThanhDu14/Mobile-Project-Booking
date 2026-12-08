# Khả thi: nút hành động trong hội thoại 023

Ngày rà soát: 2026-12-05. Đây là ghi nhận từ code hiện tại để chuẩn bị plan, chưa phải thiết kế đã triển khai.

## Kết luận

Khả thi và có thể tận dụng luồng 040. Chatbot hiểu yêu cầu, đối chiếu dữ liệu thật, trả thẻ và nút; người chơi bấm để vào thẳng lưới với sân/ngày/giờ đã chọn trước. Chỉ khi tiếp tục theo luồng đặt hiện có mới giữ chỗ, xác nhận và thanh toán.

Ví dụ: “Cơ sở A, sân 1, ngày 10/12/2026, 06:00–07:00” → kiểm tra sân và lịch → thẻ tóm tắt + “Mở trang đặt sân” → lưới đúng ngày/sân, chọn hai slot 30 phút sau khi kiểm tra lại.

## Những gì repo đã có

| Thành phần | Hiện trạng |
|---|---|
| `app/src/main/res/navigation/nav_player.xml` | `bookingSlotGridFragment` nhận `venueId`, `date`, `startTime`, `endTime`; chưa nhận `courtId`. |
| `feature/booking/ui/BookingSlotGridViewModel.kt` | Đọc ngày/giờ từ tham số, chọn ngày và cung cấp `requestedStartFor`; chưa tự chọn đúng sân con và toàn bộ khoảng giờ từ yêu cầu điều hướng. |
| `feature/booking/ui/BookingSlotGridFragment.kt` | Dùng giờ được truyền để cuộn tới vùng cần xem. |
| `core/schedule/BookingSearchWindow.kt`, `BookingWindow.kt` | Kiểm tra ngày, bước giờ, thời điểm bắt đầu và giới hạn đặt trước 30 ngày. |
| `feature/booking/domain/usecase/ValidateSlotSelectionUseCase.kt` | Kiểm tra lựa chọn, giới hạn 2–8 slot mỗi sân, tương ứng 1–4 giờ. |
| `feature/booking/domain/repository/BookingRepository.kt` | Có lấy sân hoạt động, quy tắc giá, theo dõi slot realtime và giữ chỗ bằng giao dịch. |
| AI 022 | Có phân tích bộ lọc tự nhiên; chưa có hội thoại nhiều lượt, xác định sân con cụ thể và hợp đồng nút hành động cho 023. |

## Các phần cần bổ sung

1. **Nhận diện yêu cầu và đối tượng thật.** Tách ý định, tên cơ sở, sân con, ngày và giờ; giữ ngữ cảnh nhiều lượt. Tra tên sang ID thật, giới hạn sân con trong cơ sở đã chọn. Trùng tên, thiếu ngày/năm hoặc “6h” chưa rõ thì hỏi lại, không để mô hình tự tạo ID.
2. **Tra lịch và giá phía tin cậy.** Kiểm tra cơ sở/sân còn hoạt động, giờ mở cửa, toàn bộ slot và giá theo ngày. Không có quyền hoặc không tải được thì không trả lời là còn trống. Chỉ gửi dữ liệu tối thiểu đã loại thông tin riêng tư cho nhà cung cấp AI.
3. **Hợp đồng hành động có cấu trúc.** Ví dụ `OPEN_BOOKING_GRID` với `venueId`, `courtId`, `date`, `startTime`, `endTime`; nhãn và dữ liệu hiển thị lấy từ kết quả đã kiểm tra. App chỉ chấp nhận danh sách loại hành động cho phép; không chạy URL, tên màn hình hoặc mã tùy ý do mô hình sinh.
4. **Thẻ và nút trong giao diện chat.** Hiện tóm tắt, giá, thời điểm kiểm tra và nút mở. Có trạng thái đang xử lý, không đủ thông tin, lỗi, hết chỗ và thử lại; không hiển thị thông điệp “đặt thành công” khi mới chuẩn bị lựa chọn.
5. **Mở rộng đầu vào lưới 040.** Thêm `courtId` tùy chọn và dấu nhận diện yêu cầu để xử lý một lần; giữ tương thích với đường vào hiện tại không truyền sân con. Sau khi tải đủ sân, giá và slot, kiểm tra toàn khoảng rồi chọn trước một lần, tính lại tổng tiền, cuộn tới đúng vị trí. Không tự chọn một phần hoặc ghi đè thay đổi sau đó của người chơi.
6. **Điều hướng và phiên.** Kiểm tra đăng nhập/quyền trước khi mở, kiểm tra lại sau đăng nhập, bỏ yêu cầu cũ khi đổi tài khoản. Quay lại chat phải giữ hội thoại nhưng không mở lại trang hoặc áp lại lựa chọn tự động. Nếu đang có lựa chọn khác chưa hoàn tất, cho người dùng quyết định trước khi thay thế; không giải phóng hold ngầm.
7. **Kiểm thử tích hợp.** Bao gồm tên trùng, giờ sáng/tối, slot thay đổi giữa lúc hỏi và bấm, giá mới, một nửa khung giờ hết chỗ, sân không thuộc cơ sở, tham số giả mạo, lặp nút, xoay màn hình, đổi tài khoản và cạnh tranh giữ slot. Dùng fake/emulator/local cho kiểm thử tự động theo constitution.

## Thứ tự triển khai đề xuất sau khi chốt spec

- Plan: giải quyết ràng buộc constitution cho chatbot mới; chốt nguồn kiến thức, dữ liệu truy vấn và hợp đồng hành động.
- Làm trước nút điều hướng với phản hồi mẫu và chọn trước trên lưới 040 để kiểm chứng trọn đường đi, chưa cần mô hình AI.
- Bổ sung dịch vụ hội thoại, xác định đối tượng và truy vấn thật; nối thẻ kết quả vào hợp đồng đã kiểm chứng.
- Sau đó mở rộng các nút xem lịch, xem chi tiết đơn và hướng dẫn; kiểm thử quyền, dữ liệu thay đổi và thiết bị thật.

Chưa cần thay hệ thống đặt sân hoặc tạo cơ chế giữ chỗ riêng cho chatbot. Ngay cả khi đã tra thấy trống, giao dịch giữ chỗ của 040 vẫn là bước quyết định chống trùng lịch.

## Bổ sung sau rà soát

Nút lịch định kỳ có thể mở form041 hiện có bằng venueId; bản đầu không hứa prefill cả chuỗi. TOTAL cần quote đúng court/window trước voucher và đi cùng action để kiểm tra lại. Mọi phản hồi/effect phải khớp revision hiện tại; quyết định kỹ thuật chi tiết và task trong [plan.md](plan.md), [tasks.md](tasks.md).
