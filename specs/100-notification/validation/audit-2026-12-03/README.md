# Rà soát Feature 100 – Notification, 03/12/2026

## Môi trường và nguyên nhân

- Nhánh `fix-feat/100-notification`, điểm bắt đầu `dfe9817ea243aed390814c41ef657905cd9054e8`. Đợt kiểm thử dùng code sửa trong working tree.
- Vivo V2247, Android API 35. APK đang cài lúc bắt đầu là debug `com.example.booking_app` 1.0 (1), targetSdk 37, SHA-256 `8EC91FD96B2DE4116964D208A7E61E2C0E47E6F0188115CBCB21F657C0A27875`. APK chứa Firebase `mobile-22e6c`, sender `1069839133567` và Supabase `dbjzrpmtslncogipwpai`. Đối chiếu hash xác nhận token SDK của đúng sender trùng đăng ký trong `users/{uid}.fcmTokens`. Quyền thông báo của APK đang cài đã được cấp. APK QA dùng package `.adminlocal`, Auth/Firestore Emulator và fake FCM.
- Lúc `10:42:32Z`, Supabase hosted có cả hai migration `20261123220000`, `20261124100000`, `pg_cron` 1.6.4 và `pg_net` 0.20.4. `notification-delivery` và `booking-reminders` đều `active=false`, lịch mỗi phút, chưa có `job_run_details` và chưa có lượt chạy trong 24 giờ. `booking-timeout`, `complete-bookings` và `dropin-close` vẫn có lần chạy thành công gần đó. Đây là chặng đầu tiên bị đứt ở hosted đối với job đã ghi. Firestore đếm 64 `PENDING`, 13 outbox fan-out `PENDING` và 0 delivery `LEASED`/`SENT`/`FAILED`/`SKIPPED` trước triển khai.
- `notification-delivery` v4, `booking-reminders` v4, `chat-send` v5, `booking-payment-confirm` v5, `booking-payment-transfer` v3, `sepay-webhook` v4 và `booking-payment-simulate` v2 có source bundle khớp `dfe9817e` sau khi chuẩn hóa newline. Đối chiếu 24 bundle phát hiện phiên bản hosted của `admin-broadcast-notification` v8 thiếu kiểm tra lại ADMIN trong từng transaction chia trang. Các sai khác còn lại thuộc định dạng vé drop-in, helper kiểm tra trùng mã voucher và xử lý retry copy ảnh hồ sơ. Các producer tương ứng vẫn chứa hook notification.
- Rules đang phát hành ở Firebase có cùng phần inbox, token, delivery và chat presence với repo. Chênh lệch Rules nằm ở danh mục admin và venue/dailyStats. Bảy composite liên quan được kiểm tra riêng theo trạng thái Firestore, gồm ba index delivery, hai fan-out, booking reminder và lịch voucher. Firebase Cloud Messaging API v1 của `mobile-22e6c` ở `ENABLED`.
- Receiver Android trước sửa đọc `currentUid()` ngay khi `FirebaseSessionManager` có thể còn `Loading`. Bản sửa chờ bootstrap có sẵn tối đa 3 giây và yêu cầu đúng UID, quyền OS và channel khi đăng thông báo. Push chỉ mang `recipientUid` và `notificationId`. Notification tap vẫn tải inbox của UID đã xác thực, kiểm tra nguồn và quyền ở thời điểm mở.

## Theo dấu hai luồng ưu tiên

Các ID dưới đây là 12 ký tự đầu của SHA-256. Worker chạy qua cron Postgres và `pg_net` trên Supabase local cô lập. Firebase Auth Emulator cấp ID token. Hai producer được gọi qua HTTP cục bộ và ghi source, inbox và delivery trong transaction.

| Luồng | Source | Người nhận | Inbox | Delivery job | Cron, worker và provider |
|---|---|---|---|---|---|
| DIRECT A → B (`CHAT_MESSAGE`) | `96ca990fdb91` | `8c4868ed5ef5` | `4f0e48679839` | `8e402e163f76` | Pass. Replay HTTP 200 giữ một inbox/job. `PENDING` → `SENT`, một receipt có `acceptedAt` từ fake FCM. |
| HOLD → PENDING (`BOOKING_NEW`) | `459c39475534` | `8c4868ed5ef5` | `421d4d565f20` | `1d84fa44d540` | Pass. Checkout và replay thành công. `PENDING` → `SENT` dù fixture đặt preference type là `false`. |
| Reminder CONFIRMED | `bf7081207c31` | `897ac1b4887f` | `557a9bf2154d` | `0b4caeae81f8` | Pass. Booking còn 100 phút, cron tạo reminder. Quét lại báo `created=0`. |

Từ app Android, đích DIRECT là chat còn quyền. Đích `BOOKING_NEW` là chi tiết đã lưu theo quyết định ngày 26/11. Bằng chứng nhận payload trên Android, hiển thị theo OS và mở từ khay được theo dõi riêng bên dưới.

Trên hosted, truy vấn chỉ đọc cho tài khoản OWNER đang đăng ký token trên vivo đã đọc 22 inbox và 15 job. Mẫu lúc `11:26:31Z` có các chuỗi sau.

| Luồng hosted | Source | Người nhận | Inbox | Job và kết quả sau cutover |
|---|---|---|---|---|
| DIRECT | `17f200f62386`, message `NORMAL` | `39fd252113c7`, thành viên khác sender | `8223a287b0f4` | `648baa6604be`, `SKIPPED/BEFORE_PUSH_CUTOVER`, 0 attempt |
| BOOKING_NEW, checkout tại sân | `a10cd369a494`, sau đó `REJECTED`, `UNPAID` | `39fd252113c7`, đúng owner của venue | `16d3e370802e` | `6b2440c307d7`, `SKIPPED/BEFORE_PUSH_CUTOVER`, 0 attempt |
| BOOKING_NEW, checkout tại sân và sau đó đã trả | `d1335ac728c5`, hiện `COMPLETED`, `PAID`, `AT_VENUE` | `39fd252113c7`, đúng owner của venue | `6bf9607e8f0d` | `2336692ffc67`, `SKIPPED/BEFORE_PUSH_CUTOVER`, 0 attempt |

Các source ở bảng trên đã tạo inbox trước mốc. Tại lần lấy mẫu, 0 inbox của tài khoản phát sinh sau mốc, 0 receipt FCM được tạo cho những job trên và 0 bản ghi tương ứng trong danh sách notification đang hoạt động của Android. Các lượt đọc lại đến `11:40:02Z` kiểm tra thêm hai sân do tài khoản sở hữu và thấy 0 booking đang `PENDING`, 0 DIRECT đến sau mốc trong mẫu chat. Hai ca chuyển khoản trả đủ và đặt cọc được kiểm chứng bằng luồng SePay local trong bộ Deno. [Log đã lọc](evidence.log)

| Dấu hiệu | Cách đọc |
|---|---|
| Thiếu inbox | Xác minh source commit và UID bắt nguồn từ hợp đồng. Kiểm tra producer version và các điều kiện loại actor/profile. |
| Có inbox, thiếu job | Kiểm tra producer có ghi nguyên tử hay đây là inbox legacy hoặc job đã quá hạn lưu. Replay dùng đúng identity và giữ nguyên hàng inbox. |
| Job còn `PENDING`/`LEASED` | Đối chiếu `nextAttemptAt`, lease và số attempt với lịch cron và HTTP của đúng endpoint. |
| Job `SKIPPED` | Kiểm tra `lastErrorCode` ở parent/receipt để phân biệt trước mốc rollout, thiếu token, tắt preference, nguồn đã đổi và chat bị mute/đang xem. |
| Job `FAILED` hoặc receipt retry | Đọc mã provider đã chuẩn hóa. HTTP 404 kèm `UNREGISTERED` gỡ đúng token. Lỗi OAuth, sender mismatch, API bị tắt, quyền gửi và quota có mã riêng. |
| Receipt `SENT` | `acceptedAt` là mốc provider chấp nhận. Cần log callback Android và tình trạng NotificationManager/SystemUI để xác nhận thiết bị nhận và hiển thị. |

## Ma trận 19 loại

`Pass` trong cột bằng chứng áp dụng cho producer, inbox, policy fake FCM hoặc route theo ghi chú trong ô. `Blocked` ở cột cuối là bằng chứng FCM thật và hiển thị trên thiết bị theo sự kiện hosted đã được phép. Các đích dùng chi tiết đã lưu khi nguồn bị xóa, không còn quyền hoặc hợp đồng chọn đích này.

| Loại | Sự kiện và người nhận | Điều kiện push bổ sung | Đích khi chạm | Bằng chứng local | FCM thật và Android |
|---|---|---|---|---|---|---|
| `BOOKING_NEW` | Checkout/webhook chuyển PENDING, chủ sân ACTIVE, OWNER APPROVED | Luôn đủ điều kiện theo preference, còn hạn duyệt lúc enqueue | Chi tiết đã lưu | Pass · B1 checkout đồng thời, SePay/simulate và trace cron | Blocked |
| `BOOKING_CONFIRMED` | Owner duyệt đơn, người đặt | Preference type | Chi tiết booking | Pass · owner-approve, worker và route | Blocked |
| `BOOKING_REJECTED` | Owner từ chối hoặc timeout, người đặt | Preference type | Chi tiết booking | Pass · owner-reject/timeout, lý do và hoàn tiền | Blocked |
| `BOOKING_CANCELLED` | Owner/hệ thống hủy, người đặt | Preference, bỏ ca người đặt tự hủy | Chi tiết booking | Pass · owner-cancel và bộ W1 | Blocked |
| `BOOKING_REMINDER` | Booking CONFIRMED trong cửa sổ 2 giờ trước slot sớm nhất, người đặt | Preference và kiểm tra lại giờ/trạng thái trước send | Chi tiết booking | Pass · B2 và trace Supabase cron | Blocked |
| `DROPIN_REGISTERED` | Đăng ký thành công, người đăng ký | Preference. Đây là xác nhận cho chính người đăng ký | Chi tiết session | Pass · D3, rejoin/replay, self-action suppression áp dụng cho các lệnh khác | Blocked |
| `DROPIN_SPOT_OPENED` | Promote từ waitlist, người được nhận chỗ | Preference | Chi tiết session | Pass · waitlist promote, trùng giờ và sức chứa | Blocked |
| `DROPIN_CHANGED` | Owner đổi giờ/hủy, snapshot REGISTERED trừ actor | Preference | Chi tiết session | Pass · D4 giao dịch, snapshot và fan-out | Blocked |
| `DROPIN_WAITLIST_CLOSED` | Đóng hàng hoặc hủy session, người còn WAITLISTED | Preference | Chi tiết session hoặc chi tiết đã lưu | Pass · close/cancel, replay | Blocked |
| `PROMOTION` | Voucher sân phát hành, follower PLAYER ACTIVE đủ điều kiện tại thời điểm xét | Mặc định tắt, quota tổng và mỗi UID | Chi tiết đã lưu | Pass · P2, RESERVED/USED, thời điểm follow và phát hành | Blocked |
| `OWNER_APPROVED` | Admin duyệt hồ sơ, người nộp | Preference | Chi tiết đã lưu | Pass · source transaction, Timestamp và replay | Blocked |
| `OWNER_REJECTED` | Admin từ chối hồ sơ, người nộp | Preference | Chi tiết đã lưu | Pass · source transaction, Timestamp và replay | Blocked |
| `OWNER_REVOKED` | Admin thu hồi quyền, tài khoản bị thu hồi | Preference, UID còn active tại source | Chi tiết đã lưu | Pass · O2, replay sau khi duyệt lại | Blocked |
| `REVIEW_REPLIED` | Owner trả lời lần đầu, tác giả review | Preference, bỏ actor | Tab đánh giá sân nếu review còn hợp lệ | Pass · R1, alias legacy và route | Blocked |
| `REVIEW_NEW` | Tạo review, chủ sân | Preference, bỏ actor | Chi tiết đã lưu | Pass · R1, generation khi xóa/tạo lại | Blocked |
| `REVIEW_REMINDER` | Booking COMPLETED, người đặt còn đủ điều kiện review | Preference, một lần theo booking | Màn viết review | Pass · RR1, complete-bookings và route | Blocked |
| `GROUP_ACTIVITY` | Join/duyệt/từ chối/remove hoặc tạo/sửa/xóa event, người liên quan theo subtype | Preference, bỏ actor, kiểm tra membership/role khi áp dụng | Yêu cầu tham gia, chi tiết nhóm, feed hoặc chi tiết đã lưu | Pass · F1 đủ bảy subtype, fan-out phân trang và membership | Blocked |
| `CHAT_MESSAGE` | Tin DIRECT hoặc GROUP, thành viên nhận trừ sender | Preference, bỏ người mute hoặc đang xem đúng chat trên bất kỳ máy đã ghi presence | Chat còn quyền | Pass · H1/F1, trace, replay và suppression | Blocked |
| `SYSTEM` | Admin được ủy quyền phát tin, mọi tài khoản ACTIVE không chờ xóa | Preference, kiểm tra lại ADMIN theo chunk | Chi tiết đã lưu | Pass · S1, fan-out nhiều trang, rollback/retry trên Emulator | Blocked |

Mỗi loại áp dụng chung điều kiện tài khoản hoạt động, token hợp lệ và quyền thông báo của Android. Bộ fake kiểm tra đủ 19 loại với key preference thiếu, `false` và `true`. [Contract sự kiện](../../contracts/event-integration.md) · [Contract quyền](../../contracts/firestore-security.md)

## Thay đổi đã phát hành và xác minh hosted

| Thành phần | Môi trường | Kết quả |
|---|---|---|
| Index `notificationFanouts(family,state,createdAt)` | Firebase `mobile-22e6c` | Tạo riêng index, xác minh `READY` cùng sáu composite index đã có |
| `admin-broadcast-notification` | Supabase `dbjzrpmtslncogipwpai` | v9 `ACTIVE`. Kiểm tra lại ADMIN trong từng transaction fan-out theo code repo |
| `booking-reminders` | Supabase `dbjzrpmtslncogipwpai` | v5 `ACTIVE`. Lọc reminder đã đến hạn trước mốc rollout, giữ kiểm tra lại source ở transaction |
| `notification-delivery` | Supabase `dbjzrpmtslncogipwpai` | v5 `ACTIVE`. Bỏ qua push trước mốc, giữ inbox đã lưu, thêm mã lỗi FCM và kiểm tra cấu hình qua IAM |
| Hai lịch `pg_cron` | Supabase `dbjzrpmtslncogipwpai` | Kích hoạt mốc `2026-12-03T11:22:05.374Z`, mỗi phút. Lúc `11:27:46Z` mỗi job đã có năm lần chạy SQL thành công và năm phản hồi HTTP 200. |

Probe lúc `11:20:48Z` được gửi bằng URL và `cron_secret` từ Vault. Kết quả HTTP 200 xác nhận cùng Edge `CRON_SECRET`, `FIREBASE_PROJECT_ID=mobile-22e6c`, cấp được OAuth token theo scope messaging và service account có `cloudmessaging.messages.create` theo IAM HTTP 200. Kết hợp trạng thái FCM API `ENABLED` và sender/token đã đối chiếu trên vivo, cấu hình có đầy đủ các điều kiện này. [FCM HTTP v1 và quyền gửi](https://firebase.google.com/docs/reference/fcm/rest/v1/projects.messages/send) · [Google Cloud testIamPermissions](https://docs.cloud.google.com/resource-manager/reference/rest/v3/projects/testIamPermissions)

Hai lượt delivery đầu trả `skippedBeforeCutover=50` và `14`, `requests=0` ở cả hai lượt. Firestore lúc `11:26:31Z` đếm 0 `PENDING`, 64 `SKIPPED` và 13 outbox cũ được giữ nguyên. Hai migration đã có trong lịch sử. SQL vận hành gắn header mốc cùng xác thực Vault hiện tại. Rules phần Notification khớp với repo. Lượt audit giữ API nhận dạng JWT của các Edge Function như trước và dùng xác thực nội bộ theo contract. [Log HTTP và Firestore đã lọc](evidence.log)

## Bộ kiểm thử đã chạy

| Bộ kiểm thử | Kết quả |
|---|---|
| `validate-backend.ps1 -Suite Fake` | Pass · 69 ca, gồm đủ 19 type và các nhánh replay, retry, invalid token, nhiều token, mute/presence, bảo toàn inbox và lỗi FCM đã chuẩn hóa |
| Deno producer trên Auth/Firestore Emulator | Pass · 160 ca, gồm H1, F1, P2, D4, B1, B2, SePay, mô phỏng chuyển khoản, waitlist, owner và review |
| Deno quanh mốc rollout | Pass · 39 ca worker/reminder, gồm lịch có header xác thực, due trước mốc và đúng mốc |
| D1 và SYSTEM qua Emulator | Pass · 2 ca ở demo project riêng, tranh chấp lease và receipt retry từng token |
| Xóa tài khoản và công cụ Timestamp | Pass · 21 ca xóa tài khoản gồm 405 inbox và 205 receipt, 6 ca planner offline |
| Firestore Rules Emulator | Pass · 61 ca notification, delivery, users-profile, chats và reviews |
| Supabase local | Pass · Hai migration áp dụng trong stack cô lập cổng 29421/29422. `pg_cron → pg_net → Edge handler demo` trả HTTP 200. Cùng ID trace có một receipt fake cho mỗi ca. Kiểm tra SQL gắn mốc bằng transaction rollback. |

Các bộ có ca trùng nhau. Kết quả fake chỉ xác nhận hành vi worker khi mô phỏng phản hồi provider. [Các lệnh và mốc đã lọc](evidence.log)

| Nghiệm thu Android | Kết quả |
|---|---|
| Gradle unit test, lint, debug APK | Pass · 1.814 ca JVM, 2 bỏ qua, 0 lỗi, 56 ca Notification. Lint 0 lỗi và 915 cảnh báo. Build APK debug thường và APK `.adminlocal`/instrumentation đạt. |
| UI inbox và Settings | Pass · 52 ca qua phone/w600dp sáng/tối. Gồm chỉ báo chưa đọc, phân trang, đọc từng mục/đọc hết, preference mặc định, BOOKING_NEW khóa và tài khoản chuyển đổi. Lượt phone-light đầu gặp race khi gửi `PendingIntent` ngay sau HOME. Lượt chạy lại kiểm tra Activity đã sang nền và đạt 13/13. |
| Auth/Firestore SDK thật trên vivo, backend demo | Pass · 4/4 hành trình core, DIRECT, group và payment. Bao phủ 65 inbox 30/30/5, cache đọc Settings khi offline, kết nối lại, quyền nguồn, chat muted vẫn có inbox, replay và đổi UID. |
| Quyền OS, channel và đăng local | Pass · 9 ca cấp/từ chối quyền, channel, nội dung chung và từ chối UID khác/đã đăng xuất. `PendingIntent` của thông báo đã đăng mở đúng chi tiết trong foreground, background và khi tạo lại Activity. |
| Chạm trực tiếp trong khay SystemUI | Fail · Nội dung demo tồn tại trong `activeNotifications`. Harness mở SystemUI trên vivo nhưng không tìm thấy mục demo có thể chạm trong cây giao diện. Chưa có xác nhận bằng thao tác chạm trực tiếp. |
| Tiến trình bị hệ điều hành thu hồi | Blocked · Unit test kiểm tra receiver đến khi phiên còn `Loading`, sau đó khôi phục hoặc hết 3 giây. Ca thiết bị tạo lại Activity đã đạt. Thiếu một sự kiện mới có thể quan sát qua FCM để xác nhận receiver, hiển thị và tap sau khi tiến trình thực sự bị thu hồi. |
| Force-stop APK `.adminlocal` | Pass phần trạng thái OS · `stopped=true` sau `am force-stop`, `stopped=false` sau khởi động lại instrumentation và chạy 3 ca channel thành công. Ca này không chứa FCM gửi tới package đang force-stop. [Android 15 stopped state](https://developer.android.com/about/versions/15/behavior-changes-all#package-stopped-state) |
| Hosted FCM accepted và Android nhận/hiển thị | Blocked · Hai cron đang chạy, API và IAM hợp lệ. Chưa có DIRECT hoặc BOOKING_NEW mới cho thiết bị đăng ký trong mẫu đã đối chiếu, nên chưa có receipt thực và dấu vết hiển thị. |

Build debug thường cuối có SHA-256 `A6E0C84748677F9BE3557FDE8C0EED0D130A375395DDB768661EF172451199E9`. Mọi thay đổi app QA trên vivo dùng `.adminlocal`. Harness đã gỡ USB reverse và đặt density về 440. Stack Supabase local cô lập đã dừng. [Lệnh và log](evidence.log)

## File thay đổi và T056

- `NotificationMessagingService.kt` và `NotificationPushHandler.kt` xử lý phiên cold-start, điều kiện channel và log debug theo ID băm. Các test notification Android, unit cold-start và script thiết bị dùng đúng app demo, bổ sung phase DIRECT và kiểm tra vòng đời.
- `_shared/notification-fcm.ts`, `_shared/notification-worker.ts`, `_shared/notification-enqueue.ts`, các bộ xử lý fan-out và hai handler cron áp dụng mốc và mã chẩn đoán. Test backend bao phủ job cũ, fan-out/promotion cũ, biên reminder đúng mốc và quyền IAM.
- `firestore.indexes.json`, `scripts/notification/activate-cron.sql` và `scripts/notification/trace-local-cron.ts` lưu index, SQL kích hoạt có giới hạn và harness truy vết local.

T056 vẫn mở. Phần còn thiếu là một sự kiện hosted hợp lệ mới cho thiết bị nhận, cùng bằng chứng FCM chấp nhận, Android nhận/hiển thị và mở trực tiếp từ khay ở các trạng thái áp dụng. Với Vivo, người kiểm thử có thiết bị cần xác nhận thao tác chạm trực tiếp hoặc dùng một thiết bị Android khác có thể quan sát mục demo. [T056](../../tasks.md#phase-8-polish--cross-cutting-concerns)
