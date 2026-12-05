# Feature 100 · Nghiệm thu T056 ngày 2026-12-03

**T056 đạt ngày 04/12.** Ba DIRECT mới đều được FCM chấp nhận, hiện trong khay vivo và mở đúng chat với `isRead=true` sau khi người dùng chạm. [Kết quả lượt 04/12](#kiểm-chứng-lại-trên-vivo-ngày-2026-12-04)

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

## Ma trận ngày 2026-12-03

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

## Kiểm chứng lại trên vivo ngày 2026-12-04

- B dùng vivo V2247, API 35. A dùng `DatCau_F100_Player`, serial `emulator-5554`, API 37. Các lệnh thao tác thiết bị dùng `adb -s` với serial tương ứng. APK debug chính chứa các thay đổi OWNER đang có trong working tree. DEX của APK kéo từ vivo có retry đăng ký token, bộ điều phối sync và nhánh xử lý notification tap trong `MainActivity`.
- Cả hai APK đọc từ thiết bị có SHA-256 `468DA8B5300FABD3A1535AF318464C08C87919C19DF153AEFC30E4376D4AF54E`. Firebase project `mobile-22e6c`, sender `1069839133567`, Supabase `dbjzrpmtslncogipwpai` và `USE_EMULATOR=false`. Người dùng báo lần đầu chọn Google xong vivo vẫn ở màn đăng nhập. Truy vấn cấu hình Firebase xác nhận chứng thư debug của lần cài đầu chưa được đăng ký. Sau khi cài lại bằng khóa debug đã đăng ký, vivo vào màn Tổng quan OWNER.
- Vivo có `POST_NOTIFICATIONS=true`, app importance `DEFAULT` và channel `smashnow_notifications` importance 3. Tại `2026-12-04T01:15:34.428Z`, hash của token SDK khớp metadata đăng ký và `users/{uid}.fcmTokens` trả HTTP 200. UID đăng ký khớp phiên Firebase Auth hiện tại của B, hash `39fd252113c7`.
- Gradle `assembleDebug`, `testDebugUnitTest` và `lintDebug` đạt. JVM có 1.815 ca đạt và 2 ca bỏ qua, trong đó `NotificationTokenEngineTest` đạt 13/13. Lint có 921 cảnh báo. Deno fake đạt 69/69, Rules trên Firestore Emulator đạt 48/48 và tích hợp Deno trên Auth/Firestore Emulator đạt 20/20.
- Quan sát hosted lúc `01:05:27Z` thấy cả hai cron hoạt động, có header cutover và các lượt HTTP 200 gần nhất. Tiếp tục dùng cutover `2026-12-03T11:22:05.374Z`.

A và B có một chat DIRECT đang hoạt động, hash `1dde573a5a81`. Mỗi ca dùng một tin mới. Mốc bên dưới là UTC ngày 04/12. Cả ba inbox có `isRead=false` trước khi chạm. ID và toàn bộ mốc source, inbox, job, receipt, callback và SystemUI nằm trong [log đã lọc](vivo-owner-2026-12-04.log).

| Ca | Trạng thái trước gửi | FCM chấp nhận | Android nhận và hiện trong khay | Người dùng chạm, mở đúng chat và đọc | Ảnh tại máy nghiệm thu |
|---|---|---|---|---|---|
| Foreground | Ứng dụng ở foreground, ngoài chat A–B, B không có presence đang xem | `SENT`, `01:24:01.698Z` | Callback `01:24:01.840Z`, khay hiện `01:24:37.788Z` | Chạm `01:24:49.831Z`, đúng chat, `isRead=true` | [Khay](../../../../.gradle/t056-2026-12-04/foreground-shade.png) · [Chat](../../../../.gradle/t056-2026-12-04/foreground-chat.png) |
| Background | Launcher ở foreground, app còn PID, B không có presence đang xem | `SENT`, `01:27:01.444Z` | Callback `01:27:01.705Z`, khay hiện `01:27:05.183Z` | Chạm `01:27:11.656Z`, đúng chat, `isRead=true` | [Khay](../../../../.gradle/t056-2026-12-04/background-shade.png) · [Chat](../../../../.gradle/t056-2026-12-04/background-chat.png) |
| Cold-start | Vivo ở Home. `am kill --user 0` để lại `stopped=false` và không còn PID tại `01:29:01.464Z`, trước khi tin được tạo tại `01:29:01.860Z` | `SENT`, `01:30:04.059Z` | Tiến trình có lại trong mẫu `01:30:04.807Z`, callback `01:30:07.104Z`, khay hiện `01:30:09.114Z` | Chạm `01:30:13.802Z`, đúng chat, `isRead=true` | [Khay](../../../../.gradle/t056-2026-12-04/cold-start-shade.png) · [Chat](../../../../.gradle/t056-2026-12-04/cold-start-chat.png) |

Tin foreground đầu tiên có receipt `SKIPPED / CHAT_SUPPRESSED` vì cuộc chat đã mở trên vivo trước lượt worker chọn gửi. Lượt đạt dùng một tin và job mới sau khi B rời chat. Cả ba ca đạt đều chọn đúng token thiết bị ngay trong lần thử đầu tiên. Ảnh gốc nằm trong thư mục cục bộ `.gradle/t056-2026-12-04` vì màn chat chứa tên và lịch sử hội thoại.

## Kiểm chứng bản xem trước trên vivo

B vẫn dùng tài khoản OWNER và APK có bản xem trước. Lượt này quan sát các tin DIRECT mới do PLAYER gửi từ AVD sau cutover. Các mốc dùng UTC ngày 04/12/2026. Nội dung bản xem trước trong bản ghi Android khớp nguyên văn với tin gốc của từng ca bên dưới. [Log đã lọc](vivo-owner-2026-12-04.log)

| Ca | FCM và Android | Hiển thị | Chạm và mở | Ảnh tại máy nghiệm thu |
|---|---|---|---|---|
| B mở khóa, app chạy nền | Inbox `4a65ac123446`, FCM `SENT` lúc `02:08:01.205Z`, callback lúc `02:08:02.444Z` | Tiêu đề và nội dung tin gốc hiện trong khay | SystemUI ghi nhận chạm lúc `02:08:45.545Z`. Mở chat `1dde573a5a81` và inbox chuyển `isRead=true` | [Khay](../../../../.gradle/t056-2026-12-04/preview-shade.png) · [Chat](../../../../.gradle/t056-2026-12-04/preview-chat.png) |
| B khóa rồi mở khóa | Inbox `889d4ebf6221`, FCM `SENT` lúc `02:11:01.097Z`, callback lúc `02:11:02.346Z` | Bản ghi vẫn hoạt động với `visibility=SECRET`. Mục SmashNow vắng trên màn hình khóa bảo mật lúc `02:11:41.545Z` và hiện lại với nội dung gốc trong khay lúc `02:13:31.664Z` | SystemUI ghi nhận chạm lúc `02:13:32.364Z`. Mở chat `1dde573a5a81` và inbox chuyển `isRead=true` | [Màn hình khóa](../../../../.gradle/t056-2026-12-04/preview-locked.png) · [Khay sau mở khóa](../../../../.gradle/t056-2026-12-04/preview-after-unlock.png) · [Chat](../../../../.gradle/t056-2026-12-04/preview-lock-chat.png) |

Kiểm chứng FCM thật dành cho bản xem trước DIRECT đã đạt trên vivo. Các ảnh gốc được lưu cục bộ vì khay và màn chat chứa nội dung ngoài phạm vi nghiệm thu.
