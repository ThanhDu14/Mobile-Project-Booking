# Kiểm tra tiếp tin nhắn OWNER (091/112), 30/11/2026

Baseline `9b2fdacc` trên `fix-feat/120-admin`. Báo cáo ngày 21/11 phản ánh thời điểm trước khi feature 100 được tích hợp. Nhánh hiện tại đã có H1 cho thông báo DIRECT trong giao dịch tạo tin, F1 cho nhóm, worker delivery và receiver FCM Android.

| Yêu cầu | Phát hiện và xử lý |
|---|---|
| Lịch sử nhiều trang | Cursor cũ chỉ có `createdAt`, bỏ sót các tin có cùng timestamp tại ranh giới trang. Dùng thứ tự `createdAt DESC, documentId DESC` và cursor hai trường. Các trang cũ đọc từ server để cache không đầy đủ khi offline không làm dừng phân trang vĩnh viễn. |
| Realtime khi có tin mới | Listener `limit(30)` trượt ranh giới mỗi khi có tin mới. Khởi tạo vẫn đọc 30 tin. Sau snapshot server đầu tiên có tin, listener giữ mốc tin cũ nhất của trang đầu cho đến khi mở lại chat. Khoảng realtime có thể tăng trong phiên đọc để giữ mọi tin đến trong lúc mất kết nối. Trang cũ vẫn đọc từng 30 tin. |
| Đang đọc lịch sử | Giữ vị trí nếu đang đọc xa cuối danh sách khi có tin mới. Chỉ gửi tín hiệu đã đọc khi dòng cuối hiển thị. Hủy trang tải dở khi tạo lại subscription và xóa dữ liệu hiển thị khi mất quyền hoặc phiên kết thúc. |
| Định tuyến thông báo DIRECT | Tiếp tục dùng inbox, worker và receiver feature 100. Resolver đọc nguồn từ server, kiểm tra UID và membership, và rơi về chi tiết thông báo đã lưu nếu chat đã `DELETED`. |
| Tài khoản LOCKED/đang xóa | Thêm test Deno với dữ liệu demo. Cả hai trạng thái bị từ chối và không tạo tin, tăng unread hoặc tạo inbox. |

Backend tiếp tục dùng Firestore cho chat/inbox và Supabase cho Edge Functions và media private. Không có thay đổi Rules, RLS, schema hay triển khai hosted.

## Nguồn dữ liệu của APK thông thường

- APK `com.example.booking_app` đã build từ code hiện tại với Firebase project `mobile-22e6c`, `USE_EMULATOR=false` và endpoint Supabase cloud. Module chat gắn `FirestoreChatRepository`, `SupabaseChatMediaRepository` và các API Edge Functions. Cấu hình, hash APK và metadata kiểm thử được lưu ở [cloud-source.json](cloud-source.json).
- Truy vấn độc lập vào Firestore cloud ngày 30/11 trả về đúng 1 chat kiểm thử AUDIT151126 và 4 tin đã lưu, trong đó 1 tin có ảnh. Chỉ đọc metadata của fixture đã được phép dùng. [Build APK thông thường](cloud-build.log)
- Cài APK thông thường lên vivo, giữ phiên OWNER AUDIT151126 và mở từ tab Tin nhắn. Màn chat hiển thị đủ 4 tin TEST và ảnh. Truy vấn từ máy phát triển xác nhận Firestore cloud có **1** presence OWNER đang hoạt động khi mở chat và **0** sau Back. Như vậy bản cài đang kết nối với cloud và ghi nhận trạng thái phiên xem trên server. [Ảnh chat TEST](cloud-owner-audit.png) · [UI log đã lọc](cloud-device-filtered.log) · [Metadata cloud](cloud-source.json)
- APK `com.example.booking_app.adminlocal` dùng cho instrumentation local là package riêng. Việc chạy test trên Emulator không thay đổi cấu hình cloud của APK thông thường.

## Kiểm tra tự động local

- Deno **50/50** với Auth/Firestore Emulator, có type check. Bao gồm một chat mỗi cặp và đổi cơ sở gần nhất, venue khóa/thu hồi OWNER với chat đã tồn tại, gửi lặp, quyền truy cập media, recall/report/block, trạng thái tài khoản và suppression của worker. [Log Deno](deno.log)
- Firestore Rules **23/23** ở `chats.test.ts` và `notification-security.test.ts`. [Log Rules](rules.log)
- JVM **160/160**, 0 bỏ qua, với bộ lọc chat, notification và SignedUrlCache. Có các ca timeout 60 giây, tạo lại outbox, thử lại cùng ID, đổi tài khoản khi upload và xóa state khi đăng xuất. [Tổng hợp JVM](jvm-results.json)
- Build APK app và APK instrumentation chạy được trên vivo. Lint debug mặc định **0 lỗi, 884 cảnh báo**. [Build thiết bị](device-build.log) · [JVM và lint](jvm-lint.log)
- Worker được kiểm tra với bộ gửi FCM của test. Không đo truyền FCM thật qua Google.

## Vivo V2247, Android 15

APK `com.example.booking_app.adminlocal`, Auth/Firestore Emulator `demo-admin-repair` và Edge Function Deno trên máy phát triển, qua USB reverse. Tài khoản và nội dung đều là fixture demo.

- **DIRECT PLAYER → OWNER**. Hai lời gọi thật tới handler `chat-send` trả 201 rồi 200 với cùng message ID. SDK của người gửi không thấy thông báo. SDK OWNER đã mute đọc đúng một inbox `CHAT_MESSAGE`, đúng `chatId`/`messageId`, resolve đúng deep link và lưu đã đọc. Khi chat đổi sang `DELETED`, resolver từ chối route và vẫn đọc được chi tiết đã lưu. [Instrumentation](direct-notification.log) · [Log handler](local-chat-send.log)
- **Vòng đời Android**. `PendingIntent` của thông báo local đã đăng mở Activity và đọc mục thông báo demo ở foreground, background và khi mở lại Activity. Ca này dùng fixture thông báo SYSTEM để kiểm tra dispatch của Android. Ca DIRECT phía trên dùng repository/handler thật trên Emulator. [Instrumentation](notification-lifecycle.log) · [Mốc logcat](device-notification-filtered.log) · [Foreground](notification-393dp-light-tap-foreground.png) · [Background](notification-393dp-light-tap-background.png) · [Mở lại Activity](notification-393dp-light-tap-reopened.png)
- **Lịch sử và realtime**. Repository Android đọc 65 tin chung timestamp qua các trang 30/30/5, trang tiếp theo rỗng. Khi SDK ngắt mạng, Emulator nhận thêm 35 tin. Kết nối lại giữ nguyên 30 tin của trang realtime đầu và nhận đủ 35 tin mới. Gộp với các trang đã tải có đúng 100 ID. Lượt đầu hết thời gian khi test SDK không có Activity foreground. Lượt sau giữ Activity demo mở, thêm mốc từng bước và đạt 1/1. [Lượt đầu](history.log) · [Lượt chốt](history-retry.log) · [Mốc logcat](device-history-filtered.log)

## Phần còn mở

- Chưa kiểm chứng một lượt liên tục nhận FCM thật, chạm khay hệ thống và mở chat OWNER khi tiến trình đã bị tắt. Lượt PendingIntent chỉ chứng minh vòng đời Activity. Chưa đo SLA realtime hai máy.
- Chưa bấm lại trên vivo ca từ chối camera, upload media, report/recall/block theo UI hoặc đổi tài khoản ngay trong lúc tải trang/gửi. Quyền media, report/recall/block, thay đổi quyền và hành vi outbox được kiểm tra tự động như trên. Ảnh gửi/nhận hosted đã có bằng chứng ngày 21/11.
- Timeout offline đủ 60 giây và restart outbox được kiểm tra ở JVM với thời gian ảo. Lượt thiết bị ngày 30/11 kiểm tra đứt kết nối và bắt kịp các tin đến, chưa lặp lại timeout 60 giây trên UI. Giữ vị trí khi cuộn lên đọc lịch sử được sửa ở lớp Fragment, ca thiết bị mới xác minh dữ liệu SDK qua các trang.
- Lượt build instrumentation gồm toàn bộ harness cũ lỗi tham chiếu ID layout từ các ca OWNER trước khi UI được chỉnh. Bản chạy thiết bị dùng cấu hình `adminFeature120Only` có sẵn để nạp module local và các ca thuộc `src/androidTest`. Lint debug chạy với cấu hình mặc định.

## File thay đổi

- `FirestoreChatRepository.kt`, `ChatRepository.kt`, `LoadOlderMessages.kt` dùng cursor hai trường và giữ phạm vi realtime theo phiên.
- `ChatViewModel.kt`, `ChatFragment.kt` quản lý tải trang, trạng thái khi mất quyền, vị trí đọc và mark-read.
- `FirestoreNotificationRouteResolver.kt` chặn route tới chat đã xóa.
- `ChatViewModelTest.kt`, `NotificationRouteTest.kt`, `OwnerChatHistoryDeviceTest.kt`, `NotificationEmulatorDeviceTest.kt`, `chat-send/index.test.ts` kiểm tra Android và backend.
