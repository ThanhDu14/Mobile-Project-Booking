# Feature 100 · Nghiệm thu T056 ngày 2026-12-03

**T056 còn mở.** Thao tác chạm tay từ khay trên vivo mở đúng chi tiết demo và fixture chuyển sang `isRead=true`. Hai cron hosted trả HTTP 200 và APK nhận đã có bản sửa cold-start. Đợt quan sát chưa có sự kiện DIRECT hoặc `BOOKING_NEW` hợp lệ sau cutover cho tài khoản trên thiết bị.

## Môi trường

- Nhánh `fix-feat/100-notification`, commit nền `399f97e1c12100ebd56a1627e5d091e34e1e535f`. APK ứng dụng được xây từ commit này. APK instrumentation mới dùng thay đổi harness trong lượt nghiệm thu.
- Thiết bị vivo V2247, Android API 35. APK debug chính và APK debug `.adminlocal` có version 1.0 (1), targetSdk 37. Ca demo dùng fixture `SYSTEM` của `.adminlocal` và NotificationManager trên máy.
- APK chính trỏ Firebase `mobile-22e6c`, sender `1069839133567` và Supabase `dbjzrpmtslncogipwpai`. Sau khi người dùng cho phép, cập nhật tại chỗ bằng APK cùng chữ ký. Đọc lại APK trên thiết bị để đối chiếu SHA-256. Cache Firebase Auth có một tài khoản khớp UID đăng ký. Token SDK của sender khớp đăng ký Firestore, `POST_NOTIFICATIONS` đã cấp và channel `smashnow_notifications` có importance 3.
- Hosted được quan sát bằng truy vấn chỉ đọc. Hai cron giữ mốc `2026-12-03T11:22:05.374Z` và gọi endpoint đúng mỗi phút. Tại `12:17:14Z`, mỗi cron đã có 55 lượt SQL trong 24 giờ. Hai phản hồi gần nhất đều HTTP 200. Delivery ghi `claims=0, requests=0` trong lượt đó. [Log đã lọc](evidence.log)

| APK | SHA-256 |
|---|---|
| Debug chính trước cập nhật | `8EC91FD96B2DE4116964D208A7E61E2C0E47E6F0188115CBCB21F657C0A27875` |
| Debug chính đã cài sau cập nhật | `A6E0C84748677F9BE3557FDE8C0EED0D130A375395DDB768661EF172451199E9` |
| Demo `.adminlocal` | `B49C905AD856D283E2DB71BA2DB6B3E134B09CD9941E34ECF300D9D145FDD716` |
| Instrumentation demo | `AB4F5058579F45AB76629FCE65DC4E20994BFA0F8247096F0C890274A8553DF0` |

## Ma trận

| Ca | Kết quả | Bằng chứng |
|---|---|---|
| 19 loại, Gradle JVM/lint, Deno, Auth/Firestore Emulator, Supabase local | Pass | Dùng bằng chứng audit trước, gồm ma trận 19 loại và các ca SDK thật trên vivo với backend demo. [Audit 03/12](../audit-2026-12-03/README.md) |
| Fake FCM qua cron Supabase local | Pass | DIRECT, `BOOKING_NEW` và `BOOKING_REMINDER` có receipt `SENT` tại worker với provider giả. [Trace local](../audit-2026-12-03/README.md#theo-dấu-hai-luồng-ưu-tiên) |
| Build `.adminlocal` và instrumentation | Pass | Gradle `assembleDebug assembleDebugAndroidTest` thành công. |
| UI inbox, Settings và điều hướng | Pass | 52/52 ca chạy lại ở phone và w600dp, sáng và tối, với cùng bản harness. |
| Tìm và bấm mục demo qua accessibility | Fail | Mục foreground đã có trong NotificationManager. Harness hết thời gian tìm thấy mục trong cây accessibility của vivo. |
| Chạm tay trực tiếp từ khay SystemUI | Pass | Người dùng chạm mục demo foreground. Harness kiểm tra mở chi tiết lưu của đúng fixture và `isRead=true`. [Ảnh mục trong khay](shade-demo.png) · [Ảnh chi tiết đã mở](demo-detail.png) |
| Gọi `PendingIntent` trong instrumentation | Pass | Foreground, background và tạo lại Activity trong tiến trình instrumentation đều mở chi tiết lưu và chuyển fixture sang `isRead=true`. |
| Hai cron hosted | Pass | Đang hoạt động, migration có trong lịch sử, lệnh cron giữ cutover và phản hồi `pg_net` HTTP 200. |
| Receiver trước và sau cập nhật | Fail → Pass | APK cũ thiếu `awaitPushUid` và log callback mới. APK đã cập nhật chứa cả hai dấu hiệu, khớp SHA-256 và vẫn có quyền, channel và token đúng tài khoản. |
| FCM thật chấp nhận | Blocked | Chưa có source hợp lệ mới cho UID đang quan sát. Chưa có receipt `SENT` hoặc `acceptedAt` để đối chiếu trên thiết bị này. |
| Android nhận, hiển thị, chạm ở foreground | Blocked | Cần một DIRECT mới khi app ở foreground bên ngoài cuộc trò chuyện đích. |
| Android nhận, hiển thị, chạm ở background | Blocked | Cần một DIRECT mới sau khi app về nền. |
| Android nhận, hiển thị, chạm ở cold-start | Blocked | Lúc `12:20:39Z` kiểm tra APK đã sửa thấy PID vắng và `stopped=false`. Cần tái xác minh sát trước một DIRECT mới và tiếp tục đến khi chạm khay, mở đúng chat và inbox ghi đã đọc. |
| Force-stop `.adminlocal` | Pass phần trạng thái OS | `am force-stop` đặt `stopped=true` và PID vắng. Mở lại bằng instrumentation đặt `stopped=false` và 3/3 ca channel đạt. |

## Truy vết và phần còn thiếu

ID trong log là 12 ký tự đầu của SHA-256 và các mốc đều dùng UTC. Với demo `b736dc7758b5`, harness xác nhận đã đăng mục lúc `12:16:37.388Z`, SystemUI ghi mục hiển thị lúc `12:16:38.432Z`, ảnh khay được kiểm tra lúc `12:16:46Z` và instrumentation trả Pass trước `12:17:29Z`. Người dùng xác nhận đã chạm tay. Hai ảnh chỉ chứa vùng của fixture demo.

Lượt đọc sâu đến `12:29:57Z` kiểm tra 22 inbox, 15 job, các message sau mốc trong cả ba chat DIRECT của tài khoản nhận `39fd252113c7` và booking đang `PENDING` ở hai sân tài khoản sở hữu. Không có inbox mới sau mốc hoặc source đến phù hợp trong phạm vi đó. Hai mẫu cũ vẫn khớp source, inbox và job với `SKIPPED / BEFORE_PUSH_CUTOVER`, 0 lần thử và không có receipt. [Các ID, timestamp và lệnh đã chạy](evidence.log)

Cần một người gửi có tài khoản được phép và thiết bị gửi riêng để phối hợp ba sự kiện DIRECT, mỗi sự kiện ở một trạng thái nhận. Với mỗi sự kiện, ghi cùng bộ ID băm và UTC ở source, inbox, job, receipt FCM, callback Android, khay, chat mở ra và `isRead=true`. Đối chiếu `acceptedAt` của token thiết bị với callback và ảnh mục trên khay ở các cột riêng. Người dùng xác nhận hiện chưa có người gửi.

Để lặp lại ca demo chạm tay, chạy harness với `notificationTapFromShade=true` và `notificationManualShadeTap=true` trên APK `.adminlocal`. Chạm dòng demo khi `NotificationAcceptance` báo mục đã sẵn sàng. Lấy ảnh chi tiết trước khi chạy lượt mặc định gọi `PendingIntent`, vì hai lượt dùng cùng tên ảnh trên thiết bị. [Lệnh instrument](evidence.log)
