# Đối chiếu 37 task bản đồ ngày 26/12/2026

## Cách đọc checklist

Trước đợt này có 47/84 ô đã tích. [Quyết định 18/11](spec.md#session-2026-11-18) chuyển từ các truy vấn vùng geohash sang dùng chung kết quả 020. Những dòng gắn **thay thế** chỉ đóng yêu cầu cũ theo quyết định này. Không hiểu là đã cài GeoFire, triển khai index hoặc chạy kiểm thử production.

| Task | Đối chiếu |
|---|---|
| T002, T006, T019, T025, T031, T038, T079 | Thay thế. Không dùng GeoFire Android, truy vấn nhiều khoảng, index vùng và deploy index vùng. Kiểm tra ACTIVE, quận và quyền đọc trong map.test.ts. Kiểm tra geohash của seed riêng bằng Deno. |
| T008, T010 | Thay thế. osmdroid chiếu điểm bằng projection.toPixels, dùng cùng phép chiếu cho overlay và điểm trợ năng. |
| T018 | Thay thế. Dùng LocationProvider.current theo yêu cầu, không đăng ký theo dõi nền. |
| T027 | Yêu cầu đồng bộ geohash để bản đồ hoạt động đã được thay thế. Bản đồ dùng location. Hàm duyệt và seed ghi geohash cùng thuật toán. Chủ sân sửa tọa độ có thể làm geohash cũ đi, không dùng trường này để truy vấn. Bổ sung kiểm tra vị trí khi đăng ký và chỉnh sửa trên Android. Chưa có ràng buộc tọa độ tương đương ở backend. |
| T033, T040, T063, T067 | Thay thế. Bộ lọc và phân trang từ 020, dùng CourtMap.visible và CourtMap.nearby trên máy. Sửa trường hợp 020 dừng sau 20 sân khiến dải gần bạn bỏ sót sân. Không truy vấn slots cho tìm kiếm không khung. Sắp giá có khung hoặc gần nhất vẫn có thể bị giới hạn bởi 150 ứng viên của 020. |
| T005, T020–T022 | 14 vector, 6 ca Rules M-1…M-6, 10 cơ sở thật trong bộ mẫu và 16 cơ sở chỉ dùng trên Emulator. M-3, M-4 đã kiểm tra từ chối thực tế theo Rules hiện tại. Không sửa firestore.rules. |
| T015, T017 | Tách kiểm tra quyền, giải thích trước khi xin, nhận vị trí gần đúng, lưu cờ từng hỏi trong DataStore, mở cài đặt sau khi bị từ chối vĩnh viễn. Xóa khoảng cách trong bộ nhớ khi phát hiện quyền đã bị thu hồi. |
| T023, T082, T083 | Đồng bộ liên kết 020/021, tài liệu CSDL, research R16 và tài liệu nhóm 02. |
| T026 | MapFixtures và MapFixtureTest đối chiếu 26 cơ sở, ba bộ slot bận, tám tổ hợp bộ lọc và ba tâm P1/P2/P3. |
| T035, T041 | VenueCardFormatter dùng lại HomeFormat, DistanceFormatter và tài nguyên Android cho danh sách, thẻ bản đồ và dải sân gần bạn. |
| T072, T073 | ExploreByTouchHelper với vùng chạm 48 dp, sắp theo khoảng cách tới tâm, dùng chung hành động mở sân hoặc phóng cụm. Nhãn theo điểm, khoảng cách và trạng thái chọn. Test tự động không thay thế việc nghe TalkBack. |
| T077 | MapTiming ghi từ lúc mở bản đồ hoặc bắt đầu yêu cầu tìm mới tới marker đầu và khi hoàn tất. MapReads đếm snapshot từng yêu cầu 020 có thể dùng chung với bản đồ, tối thiểu 1 mỗi truy vấn rỗng. Không cộng catalog, aggregate và chi phí index. Không ghi vị trí, từ khóa hay ID người dùng. |
| T081 | MapFlowTest nối với Firestore Emulator, chọn marker qua accessibility provider, chạm thẻ, quay lại kiểm tra ID và camera. |

## Chạy lại

Dùng hai APK debug cô lập theo [hướng dẫn 020](../020-court-search/validation.md). Kiểm tra CPU và RAM trước Gradle. Dùng JDK 21, Firebase CLI, Android SDK, ADB, Node và image Android 34 default x86_64.

```bash
(cd scripts/seed && npm run check)
scripts/qa/search-emulator.sh --map
scripts/qa/map-avd.sh
```

Không nạp dữ liệu demo lên cloud. Chỉ dùng test LTE với AVD dùng một lần. Camera và vị trí thiết bị không được lưu vào lịch sử.

## Kết quả ngày 26/12/2026

- Trước build lại, CPU rảnh 73–84%, RAM khả dụng 7.128 MiB. Một worker, giới hạn bộ nhớ scope 5.900 MiB. Lượt đầu có 2 test tọa độ thất bại khi build đang diễn ra. Lượt cuối cùng với thay đổi kiểm tra vị trí của chủ sân đã qua 2.029/2.029 JVM (87 ca feature.search), assembleDebug, assembleDebugAndroidTest và lint (0 lỗi, 943 cảnh báo toàn app).
- Firestore Emulator đạt 388/388 ca trong 37 file. Deno admin-review-application đạt 16/16. npm run check kiểm tra 14 vector. Demo gồm 26 cơ sở, 112 sân con, 77 dòng giá. Đã chạy nạp, reset và nạp lại trên demo-smashnow. Thiếu --emulator hoặc dùng cổng 65536 đều bị chặn.
- Galaxy A54 Android 14 chế độ tối và tablet API 34 sw800dp chế độ sáng cùng đạt VenueCardFormatterTest và MapFlowTest. Trên điện thoại đã đưa Activity kiểm thử về trước khi launcher chiếm màn hình. Trong 26 cơ sở có 25 ACTIVE, một sân thiếu tọa độ và một sân ẩn. Test xác nhận cụm 8 sân qua nhãn trợ năng, chọn q10-1, mở chi tiết và trở về đúng sân, tâm và zoom 17.
- [Ảnh và bảng SC-001](../../docs/features/02-court-search/README.md). Để xuất ảnh tablet, đặt MAP_OUTPUT_DIR vào một thư mục trống trước khi chạy map-avd.sh. Ghi stdout của script vào file, sau đó chạy `python3 scripts/qa/map-metrics.py < file.log`. Script yêu cầu đúng 120 cặp, có kết quả và số lượt đọc ở mỗi lần đo.
- T030 cần Duy review thay đổi seed. Trước ngày 28/12, T076 còn thiếu TalkBack và Scanner, T080 thiếu biên bản và ảnh K17, N2. Xem kết quả cập nhật bên dưới. T084 đã bổ sung bằng chứng PR bên dưới. Không sửa production.
- T078 hoàn thành phép đo 120 lượt, chưa đạt toàn bộ chỉ tiêu SC-001. Kịch bản 2 có p95 đầu/cuối 3.111/3.157 ms, kịch bản 6 có 26 lượt đọc chung. Chạy lại bảng từ thư mục gốc bằng `python3 scripts/qa/map-metrics.py < specs/021-court-map/sc001.txt`.

## Đối chiếu ngày 27/12/2026

T084 đã đủ bằng chứng. [PR #98](https://github.com/ThanhDu14/Mobile-Project-Booking/pull/98) có mục 021 tại 5330fd0d ghi kết quả build, lint, JVM, Firestore Emulator và seed nêu trên. [GitHub Actions tại 6dfa9bb9](https://github.com/ThanhDu14/Mobile-Project-Booking/actions/runs/51998816698) đạt cả 3 job, bao gồm Android lint, testDebugUnitTest, assembleDebug và Firestore Rules. Chạy lại npm run check trong scripts/seed đạt 14 vector, dữ liệu hợp lệ. Chưa có review T030 từ Duy. Hai chỉ tiêu SC-001 nêu trên vẫn chưa đạt.

## Galaxy A54 · Android 14 · 28/12/2026

Hai APK cô lập dùng Hilt cấp tọa độ giả. Gói thử không cần quyền vị trí trên điện thoại. Chạy lần lượt, với mỗi lệnh tạo Firestore Emulator riêng.

```bash
bash scripts/qa/search-emulator.sh --map
bash scripts/qa/search-emulator.sh --nearby-empty
```

- `--map` chạy VenueCardFormatterTest và MapFlowTest. N2 kiểm tra đủ 10 sân trong bán kính 5 km, tăng dần, bắt đầu bằng Nụ Cười, K3, Trường Chinh 909. Không có Quang Vinh và Minh Tâm CN2. N3, N8 mở chi tiết và quay lại ba lần, thời điểm bắt đầu truy vấn không đổi. Chưa kiểm đếm riêng từng dòng MapReads.
- N7 nhập từ khóa rồi xóa để kiểm tra thu gọn và hiện lại dải sân. N4 mở bản đồ đúng tâm P1 ở mức 14, không còn bộ lọc. K17 kiểm tra mức 15, nút trợ năng của marker Nụ Cười mở đúng thẻ cách 550 m. N6 thu hồi quyền trong provider thử, xóa tọa độ và khoảng cách, ẩn danh sách gần đó và mở chọn quận.
- `--nearby-empty` đạt trên seed 10 cơ sở, không thêm cụm Quận 10. N1 có lời giải thích và Bật vị trí. N5 tại P2 báo không có sân trong 5 km, ẩn dải sân và có Tìm theo quận, Tìm rộng hơn. Khi mở rộng, camera ở P2, mức phóng trong khoảng 11,5–12,5 do ứng dụng tính theo khoảng cách, có ít nhất một sân trong khung. Sau khi lọc Tân Bình và mô phỏng sự kiện di chuyển vùng, nút Tìm ở khu vực này đạt 48 dp, bấm xóa bộ lọc quận và ẩn nút.
- Kiểm tra nhãn và kích thước tối thiểu 48 dp cho nút chuyển chế độ, bộ lọc, vị trí, thẻ Sân gần bạn, thẻ tóm tắt và marker đã chọn. Kiểm tra tự động không thay thế Accessibility Scanner, thao tác cấp quyền hệ thống hoặc biên bản thủ công 38 ca.

**T080 · Đã nghiệm thu ngày 28/12/2026.** Đã bổ sung [N2](../../docs/features/02-court-search/screenshots/021/N2.png) và [K17](../../docs/features/02-court-search/screenshots/021/K17.png), đủ 5/5 ảnh. Hai ảnh mới dùng PixelCopy từ cửa sổ thử, ảnh quảng cáo của sân được bỏ khỏi bản sao Emulator. Bản đồ © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright). Xem [bảng theo dõi đủ 38 ca](device-review.md). Đã đối chiếu 19 ca qua thao tác thiết bị và 16 ca bằng kiểm thử tự động. K18 theo thiết kế định vị khi bấm, T3 đã được duyệt và T4 được miễn Scanner. Hưng đã chấp nhận kết quả 16 ca tự động thay cho thao tác thủ công tương ứng. Đã đóng T080 theo phạm vi này.

<a id="t076"></a>

**T076 · Đã nghiệm thu ngày 28/12/2026.** Hưng xác nhận TalkBack đọc đủ Vị trí của tôi, Bộ lọc, Danh sách và marker Nụ Cười cách 550 m, chạm hai lần mở đúng thẻ. Hưng xác nhận đạt phần TalkBack, miễn Accessibility Scanner và không yêu cầu nghe lại cụm sân. Không có kết quả quét tương phản, không tính lần thử tự động là người nghe.

<a id="nghe-kiem-tra"></a>

## Phiên nghe TalkBack trên điện thoại và Firebase Emulator

Dùng hai APK thử riêng như hướng dẫn trên, đặt ANDROID_SERIAL đúng với điện thoại đã mở khóa, chưa cấp quyền vị trí cho adminlocal. Không thay đổi quyền trên hệ thống. Nạp dữ liệu thử, đặt tiện ích Gửi xe cho cơ sở Nụ Cười trong Firestore Emulator và dùng vị trí P1 qua Hilt.

```bash
bash scripts/qa/search-emulator.sh --talkback
```

Ở terminal khác dùng cùng ANDROID_SERIAL. Mỗi màn chờ tối đa 5 phút. Khi thấy tệp ready, người thử nghe TalkBack và ghi nhận nhãn, thứ tự, phần thiếu hoặc lặp. Sau khi ghi nhận, cho chuyển bước bằng lệnh touch tương ứng.

```bash
# Chạy từng bước theo thứ tự list, map, ai.
stage=list
adb shell run-as com.example.booking_app.adminlocal ls "cache/listen-$stage.ready"
adb shell run-as com.example.booking_app.adminlocal touch "cache/listen-$stage.next"
```

- list · Nghe hai chip tiêu chí, nút sắp xếp và thẻ sân theo thứ tự tên, quận, khoảng cách, giá, điểm.
- map · Nghe nút định vị, marker của sân và hành động mở thẻ.
- ai · Nghe thẻ Tìm bằng AI, lượt còn lại, ô nhập, micro nếu có và bốn lựa chọn hỏi lại.

Script không bật hoặc tắt TalkBack. Việc chuyển bước chỉ xác nhận hoàn thành thao tác, kết luận cần dựa vào phản hồi của người nghe.


## Chạy lại nhóm bản đồ và AI trên AVD tạm

Dùng hai APK riêng đã build với cấu hình 020. Mỗi lệnh khởi tạo một AVD API 34 mới rồi dọn sau khi chạy. Chạy tuần tự để không tranh cổng với thiết bị khác.

```bash
AI_TABLET=true AI_NIGHT=yes AI_OUTPUT_DIR="$(mktemp -d)" bash scripts/qa/map-avd.sh --review
AI_TABLET=false AI_NIGHT=no AI_OUTPUT_DIR="$(mktemp -d)" bash scripts/qa/map-avd.sh --review
```

Có thể thay `--review` bằng `--audit` để chỉ chạy bản đồ. Trên AVD điện thoại ở chế độ sáng, script chạy thêm `--map-system` trên dữ liệu demo riêng. Bài thử xoay màn hình, đổi sáng/tối, từ chối quyền vị trí và kiểm tra trạng thái ngoại tuyến. Script đối chiếu serial và tên AVD tạm, còn instrumentation kiểm tra phần cứng giả lập trước thao tác hệ thống.

Với thiết bị thật dùng `--map-audit` của search-emulator.sh. Không dùng lệnh thay đổi kết nối của AVD trên điện thoại. `--cluster-phone` là điểm dừng tùy chọn để nghe và kích hoạt cụm rồi xác nhận bằng tệp listen-cluster.next. Kết quả kích hoạt tự động qua ACTION_CLICK được ghi riêng.

### Thử hệ thống và thao tác trực tiếp trên AVD tạm

Chạy `bash scripts/qa/map-avd.sh --system` với cấu hình mặc định để thử K21, K22, K7, K16, K20, K19 mà không cần mở cả bộ AI. Dùng `--manual` nếu muốn dừng thêm ở cụm Quận 10 trong một phiên Firestore Emulator mới. Bản đồ phải mở lần đầu ở K21 khi chưa có ô bản đồ lưu sẵn. Với K19, bài thử chỉ cấp quyền gần đúng trên AVD tạm sau khi đã tắt dịch vụ vị trí. Chỉ dùng serial của AVD SearchQa vừa được script tạo. Sau khi kiểm tra, quay về bản đồ, phóng vào trên mức 12,5 và kết thúc điểm dừng trong vòng 5 phút.

```bash
# Cổng mặc định của map-avd.sh. Đối chiếu với tên in sau Ready.
adb -s emulator-5582 emu avd name
adb -s emulator-5582 shell run-as com.example.booking_app.adminlocal test -f cache/listen-cluster.ready
adb -s emulator-5582 shell run-as com.example.booking_app.adminlocal touch cache/listen-cluster.next
```

Mã thoát thành công ở bước thủ công chỉ xác minh đã phóng vào và thoát điểm dừng. Ghi nhận từng quan sát trong [biên bản](device-review.md). Dùng dữ liệu của demo-smashnow trên 127.0.0.1:18744, không thay đổi dữ liệu thật.

## T030 · Đối chiếu review ngày 28/12/2026

[Thay đổi seed tại 5330fd0d](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/5330fd0d) giữ nguyên đến `ae12c7c7`. Chạy `npm run check` tại `scripts/seed` đạt 14/14 vector, 28 cơ sở, 152 sân con và 151 dòng giá với bộ mặc định. Đây là dry run, không ghi Firestore.

Đã kiểm tra review, bình luận chung, bình luận theo dòng của [PR #98](https://github.com/ThanhDu14/Mobile-Project-Booking/pull/98) và bình luận của commit. Chưa thấy DucDuyNguyen15-IT review T022. Yêu cầu sửa của lecongminhnhut thuộc một review khác. T030 vẫn mở cho đến khi Duy rà `scripts/seed/seed.mjs`.
