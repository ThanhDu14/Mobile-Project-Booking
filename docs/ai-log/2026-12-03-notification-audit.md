# Log AI – Rà soát Feature 100 Notification

| Trường | Nội dung |
|---|---|
| Ngày | 2026-12-03 |
| Người thực hiện | Codex theo yêu cầu chủ workspace |
| Nhóm tính năng liên quan | 100 – Notification |
| Công cụ AI | Codex |
| Mục đích | Tìm chặng dừng push, sửa code, chạy hồi quy và khôi phục lịch hosted có giới hạn |

## Prompt đã dùng

Rà soát toàn bộ Feature 100 trong datcau. Theo dấu DIRECT A → B và BOOKING_NEW sau thanh toán hợp lệ, kiểm tra hosted, sửa lỗi, chạy ma trận 19 loại bằng local/emulator/fake và báo cáo bằng chứng. Giữ xác thực và tránh phát lại hàng loạt dữ liệu cũ. Chỉ đóng T056 khi đạt các ca áp dụng.

## Tóm tắt phản hồi của AI

Đối chiếu APK, đăng ký token, Rules, index và source bundle đang chạy. Hai cron hosted bị tạm dừng. Worker có mốc kích hoạt để giữ hàng cũ ngoài lượt phát. Receiver Android chờ phiên khôi phục trong giới hạn khi máy khởi tạo tiến trình. Bộ kiểm thử chạy theo ranh giới constitution của repo.

| Phần | Quyết định | Lý do |
|---|---|---|
| Kích hoạt cron | Dùng mốc UTC trong lịch và bí mật ở Vault hiện có | Điều kiện chống phát lại được giữ ngay trong hai lời gọi xác thực |
| FCM | Kiểm tra config qua IAM và chạy fixture qua fake sender | Phân biệt IAM, provider acceptance và bằng chứng từ Android |
| Android | APK `.adminlocal` và Emulator với cùng demo project | Cô lập dữ liệu QA và kiểm tra đúng entry point |

## Cách kiểm chứng

Ma trận, lệnh đã chạy, lỗi còn mở và log đã che ID được lưu cùng spec. [Báo cáo Feature 100](../../specs/100-notification/validation/audit-2026-12-03/README.md)
