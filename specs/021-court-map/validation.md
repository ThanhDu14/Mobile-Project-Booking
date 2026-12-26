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
- T030 cần Duy review thay đổi seed. T076 thiếu nghe TalkBack và chạy Accessibility Scanner. T080 chưa có biên bản đủ 38 ca, còn thiếu ảnh K17 và N2. T084 đã bổ sung bằng chứng PR bên dưới. Không sửa production.
- T078 hoàn thành phép đo 120 lượt, chưa đạt toàn bộ chỉ tiêu SC-001. Kịch bản 2 có p95 đầu/cuối 3.111/3.157 ms, kịch bản 6 có 26 lượt đọc chung. Chạy lại bảng từ thư mục gốc bằng `python3 scripts/qa/map-metrics.py < specs/021-court-map/sc001.txt`.

## Đối chiếu ngày 27/12/2026

T084 đã đủ bằng chứng. [PR #98](https://github.com/ThanhDu14/Mobile-Project-Booking/pull/98) có mục 021 tại 5330fd0d ghi kết quả build, lint, JVM, Firestore Emulator và seed nêu trên. [GitHub Actions tại 6dfa9bb9](https://github.com/ThanhDu14/Mobile-Project-Booking/actions/runs/51998816698) đạt cả 3 job, bao gồm Android lint, testDebugUnitTest, assembleDebug và Firestore Rules. Chạy lại npm run check trong scripts/seed đạt 14 vector, dữ liệu hợp lệ. Chưa có review T030 từ Duy. Hai chỉ tiêu SC-001 nêu trên vẫn chưa đạt.
