# Kiểm chứng tìm sân 020 ngày 26/12/2026

## Phạm vi

Mốc đầu có 79/114 task đã đánh dấu trong thư mục làm việc, gồm T005, T033, T104 được đánh dấu trước đợt này. Đối chiếu từng yêu cầu với mã đang chạy. Tên lớp trong kế hoạch ban đầu có thể khác lớp thực tế.

| Task | Mã đã có và phần bổ sung |
|---|---|
| T003, T004, T010, T017 | Tách chuẩn từ khóa của hàm duyệt đơn, dùng cùng vector cho TypeScript và Kotlin. Kiểm tra 30 tên mẫu với chính hàm duyệt. |
| T020, T031, T032 | Thêm V1–V12 và bốn biến thể cho pha chưa có giá. Dùng lại S1 của 040. Ghi từ khóa khi tạo hoặc đổi tên, kiểm tra kiểu và số phần tử trong Rules, khởi tạo số điểm và giá. |
| T022, T023 | Dữ liệu ngày tương đối cho 30 cơ sở, 12 đáp án có thứ tự và tùy chọn thêm 151 cơ sở. |
| T038, T039 | Tái sử dụng gateway yêu thích 070, điểm số từ review và màn quản lý danh mục 120. Thêm trái tim theo phiên và nút ẩn/hiện danh mục. |
| T041, T042, T045, T047 | `SearchVenues` chuyển tiếp Flow của `FirestoreCourtSearchRepository`. `VenueQueryBuilderTest` và `FirestoreVenueSearchEngineTest` kiểm tra điều kiện truy vấn, con trỏ, trang thiếu, hàng chờ và cờ cache. |
| T057, T058, T062, T070, T071 | Dùng lại lưới giờ, khoảng cách và tính giá của 040, 021 và DuBai. Bổ sung khớp đủ tiện ích, giá theo khung, thứ tự theo cận dưới, giới hạn 150, hai pha giá và cache 10 phút cho sân con/bảng giá. Đọc mới slot từng lần. Truy vấn có giới hạn riêng của DuBai bỏ qua cache này. |
| T059, T069 | Đã có truyền ngày/giờ sang chi tiết và giá khung. Bổ sung số sân trống liên tục, giới hạn ngày/giờ, xử lý giá và đếm sau 400 ms. Kiểm tra trong `CourtSearchFiltersViewModelTest`. |
| T093–T095 | Hai cột ở độ rộng từ 600 dp, một cột khi bản đồ chiếm phần còn lại. Kiểm tra bố cục bằng cấu hình tài nguyên trên điện thoại. Ảnh render không thay cho kiểm tra trên tablet hay nghe TalkBack. |
| T096 | Log debug `SearchTiming` đến khi ViewModel phát kết quả đầu hoặc xác nhận rỗng, kể cả debounce. `SearchReads` đếm snapshot truy vấn chính, tối thiểu một lần mỗi truy vấn. Không gồm danh mục, aggregate hoặc chi phí index. |
| T099, T100 | Xem lệnh và kết quả bên dưới. |
| T102, T103 | Cập nhật thiết kế database, chốt ISO theo `DayConvention`, đối chiếu R15 và mô tả UI. |

## Chạy lại trên máy riêng

Cần JDK 21, Android SDK, Firebase CLI, phụ thuộc Node của scripts/seed, ADB chỉ thấy một thiết bị đã cho phép gỡ lỗi. Kiểm tra CPU và RAM trước Gradle. Chạy từ gốc repo với cấu hình mặc định `USE_EMULATOR=false` của bản build. Manifest thử loại bỏ FirebaseInitProvider và MainActivity. Các test tự tạo FirebaseApp demo rồi chuyển Firestore tới loopback qua ADB trước khi đọc. Không đăng nhập tài khoản thật.

```bash
free -m
vmstat 1 3
./gradlew --max-workers=1 -PadminLocalAppId=true -PassistantStorageDeviceTest=true \
  -PadminTestRunner=com.example.booking_app.feature.notification.NotificationTestRunner \
  -PsearchIndexed=true :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest
adb install -r -t app/build/outputs/apk/debug/app-debug.apk
adb install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
scripts/qa/search-emulator.sh
scripts/qa/search-emulator.sh --stress
scripts/qa/search-emulator.sh --home
```

Chỉ dùng hai APK thử `com.example.booking_app.adminlocal` và `com.example.booking_app.assistantstorage.test`. Script yêu cầu cổng 18744 chưa dùng, thiết lập và gỡ chuyển tiếp riêng. Mỗi lần chạy tạo Firestore Emulator mới, project `demo-smashnow`. Bộ stress kiểm tra phân trang và giới hạn ứng viên, không dùng để suy ra tốc độ 4G.

## Trước khi bật trên môi trường thật

Cờ `searchIndexed` mặc định tắt. Trước khi bật cần kiểm tra dữ liệu cũ có đủ từ khóa, điểm, số lượt và giá nullable, triển khai Rules và index rồi xác minh các truy vấn trên cloud. Emulator không kiểm tra đầy đủ composite index. T098 chưa được phép thực hiện. Không ghi dữ liệu mẫu lên production.

## Kết quả

- Build debug và AndroidTest thành công. Báo cáo XML có 2.021/2.021 unit test đạt, gồm 82 ca search và 3 ca core/text. Không có ca bỏ qua.
- `:app:lintDebug` hoàn tất với 0 lỗi, 941 cảnh báo trên toàn app. Trong CourtSearchFragment còn cảnh báo về API 30, tài nguyên Material riêng và định dạng chuỗi. Chưa có kết quả lint release hoặc ktlint.
- Firestore Emulator đạt 382/382 ca Rules. Deno đạt 17/17 ca chuẩn hóa, đối chiếu mẫu và duyệt cơ sở.
- T099 trên Galaxy A54 (SM-A546E, Android 14) qua ADB và Firestore Emulator. Đúng 12/12 danh sách ID có thứ tự, kiểm tra thêm số sân trống sau khi hết hạn giữ chỗ, số đếm Q10, trường hợp không thể đếm và khoảng cách của 27 sân đang hoạt động. Bộ stress 181 cơ sở có 151 kết quả khớp từ khóa. Gần nhất trả đúng 150 ID riêng và báo giới hạn, đánh giá trả đủ 151 ID riêng.
- T100 trên cùng máy. Espresso nhập “trung tam”, chọn Quận 10, cuộn tới vị trí 3, mở màn chi tiết, quay lại và kiểm tra vị trí, tên, từ khóa cùng chip.
- T204 với `--home` dùng thêm Auth Emulator trên cổng 18745 và 10 cơ sở mẫu của dự án (80 sân con, 61 dòng giá). Khách thấy 10 cơ sở, sắp giá tăng dần, xem chi tiết, bấm Đặt sân và nhận lời mời đăng nhập. Test đăng nhập PLAYER qua SDK trên Emulator, bấm Đặt sân và kiểm tra lưới có cột sân. Không tạo giao dịch.
- T093, T094. 12 [ảnh bố cục](ui/README.md) tại 360 và 600 dp, sáng và tối. Nút áp dụng và yêu thích có vùng chạm ít nhất 48 dp trong test. AVD riêng Android 14, 800×1280 mdpi, xác nhận `sw800dp`. Espresso kiểm tra tài nguyên hai cột, mở bảng lọc và bấm áp dụng. Không đo trải nghiệm bản đồ trên tablet.

### T101 · Bước 14 của quickstart · 27/12/2026

[Kiểm thử xóa tài khoản](../../supabase/functions/delete-account/handler.test.ts) trên Firebase Auth và Firestore Emulator đạt 31/31 ca. Ca mới tạo hai mục searchHistory và một mục aiUsage dưới UID thử, xác nhận xóa qua handler, kiểm tra trạng thái DELETED và cả hai tập con rỗng. Bản ghi trùng ID dưới UID khác vẫn nguyên vẹn. Storage được giả lập. Đây là kiểm thử backend, chưa bao gồm thao tác xóa từ giao diện.

<a id="t095"></a>

### T095 · TalkBack trên Galaxy A54 · 28/12/2026

**Đạt.** Tổng 110/114 task. Dùng [phiên nghe trên thiết bị](../021-court-map/validation.md#nghe-kiem-tra) với Firebase Emulator, giao diện tối, mật độ 450 dpi, vị trí P1 do bộ thử cung cấp. Hưng bật TalkBack trên máy và xác nhận đã nghe đủ chip, nút sắp xếp và thẻ đúng thứ tự, không đọc lặp.

- Hai chip Tân Bình và Gửi xe có hành động xóa. Tiện ích được hiển thị bằng chữ trong giao diện hiện tại. Nút sắp xếp hiển thị Gần nhất. Thẻ Nụ Cười đọc tên, quận Tân Bình, khoảng cách 550 m, giá từ 60.000 đồng/giờ rồi trạng thái chưa có đánh giá.
- MapFlowTest kiểm tra nhãn của thẻ so với VenueCardFormatter, nhãn và vùng chạm của thẻ, nút sắp xếp, tiện ích và các chip đang áp dụng. Mỗi view thao tác được có chiều rộng và chiều cao tối thiểu 48 dp (135 px trên máy này). Các phần mô tả con được loại khỏi thứ tự đọc riêng. Nút yêu thích có kiểm tra vùng chạm ở SearchLayoutTest.
- Đây là một lượt nghe có người xác nhận. Không tính lượt này thành biên bản 5 người của T106.

### Chạy lại trên cùng điện thoại · 28/12/2026

Bản cuối qua 5/5 lượt instrumentation. Bộ cơ bản đạt VenueSearchEngineEmulatorTest (12 bộ ID theo thứ tự), SearchLayoutTest và SearchFlowTest. Lượt `--home` kiểm tra khách và người chơi tới lưới đặt sân. Lượt `--stress` xác nhận 150 ID riêng khi giới hạn gần nhất và 151 ID khi sắp xếp theo đánh giá. Dùng Auth và Firestore Emulator qua USB.

## Còn mở

| Task | Bằng chứng còn thiếu |
|---|---|
| T097 | Thiếu 6 kịch bản × 20 lượt trên 4G. USB reverse và Emulator không đo được độ trễ này. |
| T098 | Không triển khai index hoặc ghi 30 cơ sở lên production theo phạm vi đã xác nhận. |
| T101 | Chưa hoàn tất toàn bộ quickstart §1–§5a, bước 14 đã có kiểm thử backend. Cần hoàn tất biên bản, nghiệm thu người dùng và xử lý kết quả ktlint. Xem lần rà soát bên dưới. |
| T106 | Chưa có biên bản của 5 người dùng độc lập cho SC-002 và SC-007. |

## T101 · Rà soát ngày 28/12/2026

| Quickstart | Kết quả đối chiếu |
|---|---|
| §1–2 | [Lượt CI trước khi sửa layout](https://github.com/ThanhDu14/Mobile-Project-Booking/actions/runs/52157079241) đạt Firestore Rules và Edge Functions. Android dừng ở lintDebug. Xem job Android của commit sửa trên [PR #98](https://github.com/ThanhDu14/Mobile-Project-Booking/pull/98/checks) để kiểm tra `lint testDebugUnitTest assembleDebug`. |
| §3 | T099 có đủ 12 bộ điều kiện ở Emulator. T098 chưa có kết quả cloud. |
| §4 | Lượt stress kiểm chứng số ID và phân trang. Chưa có bảng thời gian và lượt đọc cho 6 × 20 lượt trên 4G hoặc LTE mô phỏng theo quickstart. |
| §5 | Có bằng chứng giao diện, bộ lọc, phân trang, TalkBack và backend bước 14 ở trên. Chưa có một biên bản bao phủ đủ các bước 1–15 và 14a. |
| §5a | Thiếu thời gian và kết quả của 5 người chưa dùng app theo T106. |

**Android Lint.** Lỗi MissingDefaultResource ở `layout-w600dp/fragment_ai_assistant.xml` trên ae12c7c7. Chuyển nguyên tệp về `layout/fragment_ai_assistant.xml`. Đã so khớp từng byte, kiểm tra ba ID ViewBinding và chiều rộng 560 dp. CourtSearchFragment vẫn chỉ mở hộp thoại khi có hai cột và cửa sổ rộng ít nhất 600 dp. Không tắt quy tắc lint.

**ktlint.** Repo chưa ghim phiên bản hoặc cấu hình riêng. Đã dùng ktlint CLI 1.7.1 mặc định ở chế độ chỉ đọc trên 73 tệp Kotlin của `feature/search` gồm cả 020–022, unit test và androidTest. Có 2.921 vi phạm, nhiều nhất là function-signature (602), multiline-expression-wrapping (389) và chain-method-continuation (370). Cả 73 tệp đều có cảnh báo package-name do dấu gạch dưới trong `booking_app`. Không tự đổi namespace hoặc định dạng hàng loạt các spec khác. Chưa đạt điều kiện ktlint.

```bash
git ls-files -z 'app/src/*/java/com/example/booking_app/feature/search/*.kt' |
  xargs -0 java -jar "$KTLINT_JAR" --relative --reporter=plain
```

## PR #98 · Tên sân dài với searchIndexed · 28/12/2026

Tên `Badminton International Celebration Championship Recreation Sports Victory` tạo 61 tiền tố duy nhất. Trước khi sửa, 60 phần tử đầu dừng ở `victor`, nên Firestore loại sân trước bước lọc trên máy. Sau khi sửa, cả ba nơi ghi từ khóa đều giữ giới hạn 60 và dùng dấu `~` khi tràn. [Hợp đồng](contracts/keyword-normalization.md) quy định cách đọc dữ liệu cũ và điều kiện bật truy vấn nhanh.

- Bộ kiểm thử JVM kiểm tra truy vấn tương thích và truy vấn có dấu, từ khóa nhiều từ, điều kiện quận, biên đúng 60 và phân trang khi cả lô không khớp. Không hiện số đếm máy chủ khi còn phải đối chiếu tên.
- `--stress` bổ sung hai tên kết thúc bằng Victory và Victorian vào 30 sân nền và 151 sân Stress. Cả hai tên dài đều bị cắt tiền tố. Tìm Victory trong Quận 10 phải chỉ trả về sân thứ nhất ở ba kiểu sắp xếp. Tìm Stress vẫn trả tối đa 150 ứng viên gần nhất và đủ 151 kết quả khi xếp theo đánh giá.
- Để chạy lại, kiểm tra CPU và RAM rồi build hai APK cô lập theo lệnh ở trên với `-PsearchIndexed=true`. Thêm `-PsearchKeywordOverflow=true` để thử nhánh dùng dấu trên seed mới. Chạy `bash scripts/qa/map-avd.sh --search` với Android SDK và ảnh AOSP API 34. Script dùng AVD tạm và hai lượt Firestore Emulator riêng cho stress và bộ cơ bản.
- Cờ tối ưu từ khóa mặc định tắt để mảng cũ thiếu dấu vẫn được tìm thấy. Chưa chuyển dữ liệu production. Kết quả Emulator không kiểm chứng các composite index của dự án thật.
