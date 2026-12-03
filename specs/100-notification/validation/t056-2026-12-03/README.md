# Feature 100 · Nghiệm thu T056 ngày 2026-12-03

**T056 còn mở.** Demo trên vivo và AVD đều mở đúng chi tiết từ khay và chuyển fixture sang `isRead=true`. Một DIRECT sau cutover đã có inbox và job hosted, rồi worker bỏ qua vì `NO_TOKEN`. Vivo hiện có token khớp đăng ký Firestore. Cần sự kiện mới từ tài khoản A đã được phép để kiểm chứng ba ca FCM thật.

## Môi trường

- Nhánh `fix-feat/100-notification`, commit nền `399f97e1c12100ebd56a1627e5d091e34e1e535f`. APK ứng dụng được xây từ commit này. APK instrumentation mới dùng thay đổi harness trong lượt nghiệm thu.
- Thiết bị vivo V2247, Android API 35. APK debug chính và APK debug `.adminlocal` có version 1.0 (1), targetSdk 37. Ca demo dùng fixture `SYSTEM` của `.adminlocal` và NotificationManager trên máy.
- APK chính trỏ Firebase `mobile-22e6c`, sender `1069839133567` và Supabase `dbjzrpmtslncogipwpai`. Sau khi người dùng cho phép, cập nhật tại chỗ bằng APK cùng chữ ký. Đọc lại APK trên thiết bị để đối chiếu SHA-256. Cache Firebase Auth có một tài khoản khớp UID đăng ký. Token SDK của sender khớp đăng ký Firestore, `POST_NOTIFICATIONS` đã cấp và channel `smashnow_notifications` có importance 3.
- Hosted được quan sát bằng truy vấn chỉ đọc. Hai cron giữ mốc `2026-12-03T11:22:05.374Z` và gọi endpoint đúng mỗi phút. Tại `12:17:14Z`, mỗi cron đã có 55 lượt SQL trong 24 giờ. Hai phản hồi gần nhất đều HTTP 200. Delivery ghi `claims=0, requests=0` trong lượt đó. [Log đã lọc](evidence.log)
- Lượt tiếp theo tại commit `d6606b83` tạo AVD `DatCau_T056_A` vì máy chưa có AVD. Máy A dùng serial `emulator-5554`, image Android 37.2 Google APIs x86_64 và báo API 37. APK chính trên A và vivo B cùng khớp SHA-256 của bản sửa cold-start. Vivo vẫn khớp tài khoản đăng ký, token, quyền thông báo và channel. Theo yêu cầu, AVD đã được tắt và xóa sau khi lưu ảnh và log nghiệm thu. [Log AVD và hosted đã lọc](avd-evidence.log)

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
| Chuẩn bị AVD gửi A | Pass | AVD khởi động, APK chính cài thành công và mã băm đọc từ thiết bị khớp bản trên vivo. |
| DIRECT trên AVD và Firebase Emulator | Pass | Tạo hai tài khoản demo, gửi DIRECT qua producer local, kiểm tra inbox đúng người nhận, resolve đúng chat, ghi `isRead=true` và fallback khi nguồn bị xóa. Kiểm tra idempotency chỉ dùng dữ liệu demo. |
| Gửi DIRECT từ giao diện chat | Pass | `PlayerOwnerChatFlowTest` nhập và bấm Gửi trên AVD. `chat-send` trả HTTP 201 cho tin `4fc53f615377`. Sau khi đổi sang tài khoản chủ sân demo, tin xuất hiện trong **Tin nhắn khách hàng**. [Ảnh bên nhận](avd-direct-ui-receiver.png) |
| Hồi quy fake backend và UI AVD | Pass | 69/69 ca fake và 13/13 ca UI đạt. [Log AVD](avd-evidence.log) |
| Tìm và bấm mục demo qua accessibility | Fail | Harness đã đăng mục foreground vào NotificationManager. Cả vivo và AVD đều hết thời gian tìm mục trong cây accessibility. |
| Chạm trực tiếp từ khay SystemUI | Pass | Người dùng chạm tay trên vivo. Lượt làm lại dùng `adb input tap` ở tọa độ mục demo đang hiện trên AVD. Cả hai mở chi tiết demo và ghi `isRead=true`. [Khay vivo](shade-demo.png) · [Khay AVD](avd-shade-rerun.png) · [Chi tiết mở trên AVD](avd-shade-detail-rerun.png) |
| Gọi `PendingIntent` trong instrumentation | Pass | Vivo và AVD đều mở chi tiết lưu và chuyển fixture sang `isRead=true`. Ảnh AVD ghi riêng [foreground](avd-pending-intent-foreground.png), [background](avd-pending-intent-background.png) và [tạo lại Activity trong tiến trình instrumentation](avd-pending-intent-reopened.png). |
| Hai cron hosted | Pass | Truy vấn lúc `12:51:32Z` xác nhận hai lịch hoạt động, giữ cutover và trả HTTP 200 qua `pg_net`. |
| Receiver trước và sau cập nhật | Fail → Pass | APK cũ thiếu `awaitPushUid` và log callback mới. APK đã cập nhật chứa cả hai dấu hiệu, khớp SHA-256 và vẫn có quyền, channel và token đúng tài khoản. |
| Cặp tài khoản A–B trên hosted | Blocked | Trong lượt AVD chưa có phiên tài khoản A được phép có DIRECT với B. Cặp demo được tạo trong Firebase Auth Emulator. |
| Truy vết DIRECT sau cutover | Pass | Tài khoản B của lượt làm lại có source `09c65028adff`, inbox `07de8764fa46` và job `360c82a74af9`. Job chuyển `SKIPPED / NO_TOKEN` trước khi gọi FCM. [Log AVD và hosted](avd-evidence.log) |
| FCM thật chấp nhận | Blocked | Ca quan sát `NO_TOKEN` chưa có receipt `SENT` hoặc `acceptedAt`. Cần DIRECT mới cho B sau lần đăng ký token đã xác minh. |
| Android nhận, hiển thị, chạm ở foreground | Blocked | Cần một DIRECT mới khi ứng dụng B ở foreground ngoài cuộc chat A–B. |
| Android nhận, hiển thị, chạm ở background | Blocked | Cần một DIRECT mới sau khi B về Home. |
| Android nhận, hiển thị, chạm ở cold-start | Blocked | Lượt trước từng ghi PID vắng và `stopped=false`. Cần đo lại trên tài khoản B hiện tại sát trước một DIRECT mới, rồi đối chiếu callback, mục khay, chat mở ra và `isRead=true`. |
| Force-stop `.adminlocal` | Pass phần trạng thái OS | `am force-stop` đặt `stopped=true` và PID vắng. Mở lại bằng instrumentation đặt `stopped=false` và 3/3 ca channel đạt. |

## Truy vết và phần còn thiếu

ID trong log là 12 ký tự đầu của SHA-256 và các mốc đều dùng UTC. Với demo `b736dc7758b5`, harness xác nhận đã đăng mục lúc `12:16:37.388Z`, SystemUI ghi mục hiển thị lúc `12:16:38.432Z`, ảnh khay được kiểm tra lúc `12:16:46Z` và instrumentation trả Pass trước `12:17:29Z`. Người dùng xác nhận đã chạm tay. Hai ảnh chỉ chứa vùng của fixture demo.

Lượt đọc sâu đến `12:29:57Z` kiểm tra 22 inbox, 15 job, các message sau mốc trong cả ba chat DIRECT của tài khoản nhận `39fd252113c7` và booking đang `PENDING` ở hai sân tài khoản sở hữu. Không có inbox mới sau mốc hoặc source đến phù hợp trong phạm vi đó. Hai mẫu cũ vẫn khớp source, inbox và job với `SKIPPED / BEFORE_PUSH_CUTOVER`, 0 lần thử và không có receipt. [Các ID, timestamp và lệnh đã chạy](evidence.log)

Lượt dùng AVD kiểm tra lại đến `12:50:17Z` và vẫn thấy 0 DIRECT hoặc inbox mới sau cutover cho B trong phạm vi quan sát. Khi có tài khoản A đã được phép và có chat DIRECT với B, dùng cấu hình trong log để tạo lại máy gửi. Với mỗi trạng thái, ghi cùng bộ ID băm và UTC ở source, inbox, job, receipt FCM, callback Android, khay, chat mở ra và `isRead=true`. Ảnh cho ba ca FCM thật sẽ được ghi khi có các sự kiện tương ứng. [Log lượt AVD](avd-evidence.log)

Ở lượt làm lại, vivo đăng nhập tài khoản `8bc7fce58202`. Worker ghi `NO_TOKEN` cho một DIRECT lúc `12:54:00.531Z`, tức không tìm thấy token khi chọn thiết bị đích. Tại `13:02:50Z`, tài khoản đang đăng nhập, token SDK và đăng ký Firestore đã khớp. Lượt đọc đến `13:11:30Z` vẫn chỉ có ca DIRECT đó sau mốc trong phạm vi quan sát. Cặp demo được dùng với Firebase Emulator. [Log lượt làm lại](avd-evidence.log)

Ca giao diện chat dùng một bản `.adminlocal` riêng, trỏ Auth/Firestore đến Firebase Emulator và hai handler chat đến loopback. Ca gửi và nhận trên AVD đạt, sau đó AVD được tắt và xóa lúc `13:25:59Z`. [Ảnh tin demo trong hộp thư](avd-direct-ui-receiver.png) · [Log chạy và dọn AVD](avd-evidence.log)

Để lặp lại ca demo chạm tay, chạy harness với `notificationTapFromShade=true` và `notificationManualShadeTap=true` trên APK `.adminlocal`. Chạm dòng demo khi `NotificationAcceptance` báo mục đã sẵn sàng. Lấy ảnh chi tiết trước khi chạy lượt mặc định gọi `PendingIntent`, vì hai lượt dùng cùng tên ảnh trên thiết bị. [Lệnh instrument](evidence.log)
