# Log AI · T056 và bản xem trước thông báo

| Trường | Nội dung |
|---|---|
| Ngày | 2026-12-04 |
| Người thực hiện | Codex |
| Tính năng | 100 – Notification |
| Mục đích | Nghiệm thu FCM thật trên vivo và bổ sung bản xem trước khi mở khóa |

## Yêu cầu

Kiểm chứng ba tin DIRECT mới từ AVD PLAYER đến vivo OWNER ở foreground, background và cold-start. Giữ các thay đổi OWNER hiện có, chạy test trên local hoặc emulator và quan sát thao tác nghiệp vụ được phép trên hosted. Sau khi ba hành trình đạt, người dùng yêu cầu bản xem trước cho mọi loại thông báo khi đã mở khóa và chọn ẩn mục có nội dung xem trước trên màn hình khóa bảo mật.

## Thay đổi

- Ma trận T056 ghi riêng FCM chấp nhận, Android nhận và hiển thị, thao tác chạm SystemUI, đích mở và `isRead`. [Ma trận](../../specs/100-notification/validation/t056-2026-12-03/README.md)
- Android dùng payload hai ID để tải bản xem trước từ inbox đúng phiên. Với tin chat, Android đọc tin gốc qua Firestore và chỉ lấy nội dung nguồn còn hiển thị. Câu chung vẫn được dùng nếu lần tải vượt thời hạn hoặc thất bại.
- Android đặt `VISIBILITY_SECRET` cho mục có bản xem trước và xóa mục cũ khỏi khay khi tài khoản thay đổi. [Quyết định sản phẩm](../../specs/100-notification/research.md#bản-xem-trước-thông-báo-ngày-04122026)

## Kiểm tra bản xem trước

- `assembleDebug`, `lintDebug` và 61 ca JVM của Feature 100 đạt. Bộ test JVM kiểm tra nội dung inbox của 18 loại ngoài chat, tin chat đúng nguồn, ảnh đính kèm và các trạng thái thu hồi, ẩn hoặc xóa nguồn.
- AVD `emulator-5554` chạy 13 ca instrumentation của channel, renderer, handler và quyền OS. Ca DIRECT qua Auth/Firestore Emulator và handler `chat-send` cục bộ đạt, gồm đọc nội dung gốc, giữ `isRead=false` trước khi mở và ẩn nội dung khi chat bị xóa.
- Cấu hình `.adminlocal` đầy đủ gặp lỗi binding ở một số test OWNER cũ. Bản kiểm tra dùng cấu hình test cô lập có sẵn và `NotificationTestRunner` để chạy các ca Feature 100.
- APK chính trên vivo được cập nhật tại chỗ. SHA-256 đọc từ thiết bị là `06F22B957C7A2FA8D539574AF0FD556BA8AA26AB2C15BB8FBC1E72B2D59508ED`. Sau khi cập nhật, phiên OWNER và token SDK vẫn khớp đăng ký Firestore.
- Lượt tiếp theo kiểm chứng FCM thật cho bản xem trước DIRECT trên vivo. Nội dung hiện trong khay khi mở khóa khớp tin gốc. Cùng một mục có `VISIBILITY_SECRET` vắng trên màn hình khóa bảo mật và hiện lại sau mở khóa. Chạm từ khay mở đúng chat và chuyển inbox sang `isRead=true`. [Ma trận và ảnh](../../specs/100-notification/validation/t056-2026-12-03/README.md#kiểm-chứng-bản-xem-trước-trên-vivo)
