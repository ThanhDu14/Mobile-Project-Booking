# Kiểm chứng Feature 112

Dùng Firebase Emulator và Supabase local, không chạy fixture trên hosted. APK instrumentation riêng dùng project demo-admin-repair và applicationId com.example.booking_app.adminlocal.

## Lệnh CI

- Android: ./gradlew lint testDebugUnitTest assembleDebug --stacktrace
- Edge: deno check . và deno test -A --no-check trong supabase/functions, với Auth/Firestore Emulator và Supabase local theo .github/workflows/ci.yml.
- Rules: npm ci, SKIP_BLOCKED=1 npm test trong firestore-tests với Firestore Emulator.

Dọn fixture của suite trước mỗi lần chạy lại; owner-transactions.emulator.test.ts dùng namespace demo-owner-concurrency, không dùng lại dữ liệu lần trước. Không chạy Rules và Edge cùng namespace đồng thời.

## Điện thoại thật

Build adminLocalAndroidTest bằng AdminLocalTestRunner và -PadminLocalAppId=true; map các cổng Auth/Firestore/Supabase qua adb reverse. Nạp scripts/admin/seed-venue-addition-device.ts, seed-handoff-device.ts và scripts/owner/seed-feature11-device.ts trên namespace local sạch.

Chạy VenueAdditionDeviceTest (110 lần đầu và bổ sung), HandoffDeviceInteractionTest (081/admin tích hợp), OwnerFeature11DeviceTest (111/112) và OwnerMapDeviceTest (map như phần B). Truy cập màn theo graph OWNER, rồi thực hiện thao tác bằng view/action thật; ghi dữ liệu qua repository/backend production, không mock kết quả mutation. Sau đó force-stop APK local và chạy OwnerColdStartDeviceTest trong một instrumentation session mới, không đăng nhập lại.

1. Chọn cơ sở thứ hai: tạo drop-in hai sân, nhập draft, recreation, sửa sức chứa rồi mở roster/check-in bằng mã.
2. Tạo sân và bảng giá; đối chiếu courtCount/minPricePerHour cùng commit. Ngừng toàn bộ sân, sửa cơ sở ở courtCount=0 rồi kích hoạt lại; không mất lịch sử. Khóa/mở slot và xem lịch ngày/tuần.
3. Duyệt/từ chối booking, hủy hợp lệ và đối chiếu refund/wallet/slots; check-in AT_VENUE với xác nhận thu tiền, thử replay.
4. Tạo/sửa/toggle voucher tại đúng cơ sở, không đổi usedCount.
5. Mở custom range thống kê và đối chiếu fixture tính trước trong báo cáo kiểm chứng.
6. Mở lại ứng dụng và kiểm tra danh sách venue từ server; kiểm thử hồ sơ mới không đổi OWNER/APPROVED hoặc cơ sở cũ.
7. Chạm bản đồ thật chọn ghim, xoay dialog và giữ tọa độ; lưu rồi đọc lại GeoPoint từ server, hủy tọa độ ngoài Việt Nam không ghi thay đổi. Kiểm tra cold start, đổi OWNER/PLAYER, deep link và Back bằng APK local trong runner.

[Bằng chứng và phần chưa xác minh](../../docs/validation/feature11-2026-11-21/README.md). Phân biệt unit/Emulator, physical instrumentation, camera scan thật, process recreation và force-stop/cold start. Không dùng protocol usability thay kết quả khảo sát hoặc khẳng định SLA 4G khi chưa đo.

## T078 trên Vivo ngày 26/12/2026

Đối chiếu cold start ngày 04/12: PID vắng, `stopped=false`, khay mở đúng chat và `isRead=true`. Lượt 26/12 dùng Vivo V2247 Android 15, APK chính đã cài 1.0 (1), SHA-256 `E557065A156ACEA2AF65070D67CA276A9941AA7374165A17B95E121D3034D648`. Dùng cặp tài khoản QA và cơ sở ẩn trong hồ sơ Android thử nghiệm.

| Mốc 26/12 (UTC) | Quan sát |
|---|---|
| 16:33:13 | `am crash` làm PID vắng, package vẫn `stopped=false` |
| 16:33:14 | PLAYER gửi tin DIRECT mới, chat `ce57c466b999` |
| 16:34:01.880 | Receipt FCM `SENT`; lần kiểm tra trước chạm ghi `isRead=false` |
| 16:36:17 | Chạm mục SmashNow đang hiển thị trong khay SystemUI |
| 16:36:24 | Chat mở đúng người gửi, cơ sở và nội dung tin. Firestore xác nhận `isRead=true` |

[Log đối chiếu 04/12](../100-notification/validation/t056-2026-12-03/vivo-owner-2026-12-04.log) · [Log 26/12](validation/2026-12-26/fcm.log) · [Ảnh chat OWNER](validation/2026-12-26/owner-chat.png)

## T058 / SC-007

Cỡ mẫu cho lượt mô phỏng là **10 OWNER ảo**, 5 ca duyệt và 5 ca từ chối. Mỗi mẫu chỉ đạt nếu trạng thái booking đúng quyết định, drop-in thành `OPEN`, dữ liệu check-in lưu `checkedInAt` và voucher được tạo đúng cơ sở. Tỷ lệ là số mẫu hoàn tất cả bốn thao tác chia cho 10. Với khảo sát người dùng thật theo SC-007, ngưỡng tương ứng là 9/10 chủ sân tự hoàn tất.

Kết quả mô phỏng trên Firebase Emulator là **10/10 (100%)**. Ca check-in truyền giá trị QR đã giải mã đến handler. Phiên đánh giá người dùng thật vẫn cần quan sát thao tác quét camera cùng ba việc còn lại, ghi tỷ lệ theo người và chỉ tính ca tự hoàn tất. [Kết quả từng mẫu](validation/2026-12-26/virtual-operations.jsonl) · [Kịch bản mô phỏng](../../scripts/owner/validate-virtual-operations.ts) · [Bằng chứng quét camera riêng trước đây](../../docs/validation/owner-checkin-short-code-2026-11-30/camera-test.txt)

## T020 / SC-008 trên Vivo ngày 26/12/2026

Cùng APK và mạng LTE bình thường như T078, tắt Wi-Fi. Đo bằng UI Automator từ lúc chạm tới nội dung hiển thị. Với thao tác khóa một slot, mốc phản hồi là lúc nút gửi bị khóa và mốc hoàn tất là xác nhận thành công trên màn Khóa giờ Owner.

| Ca | Phản hồi UI | Tải xong hoặc xác nhận | Kết quả |
|---|---:|---:|---|
| Hàng đợi một đơn chờ duyệt | | 1,832 giây | Đạt <3 giây |
| Lịch ngày có slot bảo trì | | 1,322 giây | Đạt <3 giây |
| Lịch tuần có dữ liệu | | 1,127 giây | Đạt <3 giây |
| Khóa slot 10:00–10:30 cho sân QA ngày 27/12 | 0,253 giây | 3,519 giây | Đạt ≤1 giây, vượt ngưỡng hoàn tất ≤3 giây |

T020 còn mở ở ngưỡng hoàn tất ghi. [Log đo trên Vivo](../111-owner-venue-setup/validation/2026-12-26/vivo-perf.log)
