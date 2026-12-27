# 021 · Đối chiếu 38 kịch bản ngày 28/12/2026

**T080 đã được nghiệm thu ngày 28/12/2026.** Hưng chấp nhận kết quả tự động của 16 ca K4, K6, K7, K8, K9, K15, K16, K19, K20, K21, K22, K24, K25, N1, N8, T2 thay cho việc chạy lại thủ công. Biên bản giữ nguyên phương pháp kiểm tra của từng ca. K18 theo T018, T3 đã được duyệt và T4 được miễn Scanner. Đã lưu đủ 5 ảnh bắt buộc của K3, K5, K17, N2 và T1.

Đối chiếu [quickstart §3](quickstart.md#3-kịch-bản-thủ-công-trên-máy-ảo) với thiết kế 020–021 hiện hành. Bằng chứng kết hợp quan sát giao diện, thao tác qua ADB, Espresso và xác nhận của người thử. Mỗi hàng phân loại theo bằng chứng chính. Các ca dùng tọa độ Hilt hoặc thao tác trên accessibility node không được tính là thao tác cấp quyền Android. Các ảnh không có số điện thoại trong poster và không dùng GPS thật.

| Ca | Mức kiểm tra | Bằng chứng hoặc phần cần làm |
|---|---|---|
| K1 | Thiết bị | Đã xem banner trung tâm TP.HCM trên AVD sáng và tối với khách. Cả hai máy có tâm trong phạm vi 100 m quanh tâm mặc định, mức 12, không hỏi quyền. |
| K2 | Thiết bị | Chọn Quận 10, đổi Bản đồ → Danh sách → Bản đồ, vẫn cùng vùng tám marker và một bộ lọc. |
| K3 | Thiết bị | Chạm [cụm 8 sân](../../docs/features/02-court-search/screenshots/021/K3.png) trên AVD, tách thành hai hàng bốn marker. Có thêm kiểm thử ACTION_CLICK trên node. |
| K4 | Tự động | Mức 19, kích hoạt cụm 2 sân cùng vị trí. Mức phóng giữ nguyên và pager có cả hai ID. |
| K5 | Thiết bị | [Chọn marker q10-1](../../docs/features/02-court-search/screenshots/021/K5.png) và mở thẻ. |
| K6 | Tự động | AVD điện thoại và tablet qua ba lần vuốt sang trái, một lần quay lại. So thứ tự ID, tâm từng sân và trạng thái nút tìm lại. |
| K7 | Tự động | Chạm vùng trống trên bản đồ điện thoại làm ẩn thẻ và bỏ chọn q10-1. |
| K8 | Tự động | Thẻ q10-2 và danh sách cùng 80.000 đồng/giờ cho 19–21 giờ ngày mai, trần 100.000 đồng. |
| K9 | Tự động | Mở chi tiết q10-2 với ngày mai, xác minh đối số 1900 và 2100, quay lại đúng ID. Riêng q10-1 xác minh quay lại đúng tâm, mức 17 và ID. |
| K10 | Thiết bị | Kéo liên tục trong 62 giây từ Quận 10 về Quận 3. Hiện nút tìm lại. Không phát sinh dòng MapReads nào trong thời gian kéo. Thu nhỏ để thấy trọn vùng Quận 3 trước khi bấm. |
| K11 | Thiết bị | Bấm Tìm ở khu vực này, thông báo bỏ quận và nút biến mất. Chạm marker thấy thẻ q3-3, Quận 3, 1/5. |
| K12 | Thiết bị | Chọn Quận 12 từ danh sách và mở bản đồ thấy đủ năm sân. Kiểm tra thêm tọa độ của cả năm nằm trong khung hiển thị. |
| K13 | Thiết bị | Từ Quận 12 kéo sang Gò Vấp, bấm tìm lại, có thông báo bỏ quận và mở đúng thẻ Sơn Tạ, Gò Vấp. Giữ trần giá được kiểm tra riêng qua ViewModel. |
| K14 | Thiết bị | Thu nhỏ rồi tìm lại khi đang lọc Quận 12. [Thông báo phóng gần hơn](../../docs/features/02-court-search/screenshots/021/K14.png), số dòng MapReads và quận giữ nguyên. Test JVM kiểm tra ngưỡng nửa đường chéo 15 km. |
| K15 | Tự động | Tablet lọc Quận 12 và Gửi xe, thấy trạng thái trống. Bấm Thu nhỏ giảm mức phóng. Xóa bộ lọc giữ 5 sân Quận 12 theo 020 FR-009. Bỏ quận trả đủ 25 sân. |
| K16 | Tự động | Bấm Vị trí của tôi, xác nhận rồi từ chối ở hộp quyền Android trên AVD. Hiện nút Cài đặt, vẫn ở mức 17. |
| K17 | Thiết bị | Chọn Gần đúng qua hộp quyền trên Android 14. Xác nhận chỉ có COARSE, ứng dụng vẽ vị trí và tính khoảng cách theo tọa độ Android làm tròn. Khi thử riêng với P1 chính xác, thẻ Nụ Cười hiện [550 m ở mức 15](../../docs/features/02-court-search/screenshots/021/K17.png). |
| K18 | Thay thế | Theo T018, vị trí lấy theo yêu cầu. Đổi P1 sang P3 trên AVD khi đang mở bản đồ, camera và MapReads giữ nguyên. Yêu cầu lại vị trí sau khi AVD cập nhật GPS thì bản đồ về cụm Quận 10. Chấm không tự theo dõi như kịch bản cũ. |
| K19 | Tự động | Dịch vụ vị trí AVD đã tắt, chỉ có quyền gần đúng. AndroidLocationProvider trả trạng thái không lấy được vị trí trong 10 giây. Mức phóng giữ nguyên. |
| K20 | Tự động | Lần đầu thiếu banner. Sau sửa, chuyển chế độ máy bay giữ marker, hiện thông báo offline. Bấm tìm lại thấy Thử lại, vẫn đủ 9 kết quả Quận 10, trong đó 8 sân có tọa độ. Kiểm tra kết nối trở lại. |
| K21 | Tự động | AVD mới chưa có tile. Tắt mạng, mở bản đồ với Quận 10 đã chọn. Sau 5.442 ms hiện [thông báo và danh sách](../../docs/features/02-court-search/screenshots/021/K21.png) với 9 kết quả, còn bộ lọc. |
| K22 | Tự động | Xoay ngang, đổi sáng sang tối, trả về sáng và dọc. Mức 17, tâm và lựa chọn q10-1 còn nguyên. Thử với bộ lọc mặc định. |
| K23 | Thiết bị | Đưa ứng dụng xuống nền, am kill, xác nhận PID 2352 biến mất. Mở lại từ Đa nhiệm thành PID 2605. [Đúng vùng, mức phóng và thẻ q10-1](../../docs/features/02-court-search/screenshots/021/K23.png). Log SearchTiming có một lần firstPageMs, MapReads cùng chuỗi 25 rồi 26. |
| K24 | Tự động | AVD tablet tối, bản đồ đang mở. Gửi “sân quận 3 tối mai” qua 022, còn đúng demo022-q3 và node marker Sân mẫu Quận 3. Dùng handler local và phản hồi mô hình cố định. |
| K25 | Tự động | Lọc no-location còn đúng một dòng mapdemo-no-location, không có tọa độ và bản đồ báo trống. |
| K26 | Thiết bị | Đổi mapdemo-q10-1 sang HIDDEN trong Firestore Emulator sau khi vẽ. Chạm marker và thẻ cũ, chi tiết báo [Sân tạm ngừng hoạt động](../../docs/features/02-court-search/screenshots/021/K26.png). Đã trả lại ACTIVE. |
| N1 | Tự động | Trên AVD mới cài, dải Sân gần bạn có nút Bật vị trí. Không tự xin quyền. Kiểm tra nội dung giải thích trong bài P2. |
| N2 | Thiết bị | [10 sân trong 5 km](../../docs/features/02-court-search/screenshots/021/N2.png), so ba ID đầu, hai ID bị loại và khoảng cách tăng dần. |
| N3 | Thiết bị | Mở chi tiết Nụ Cười từ dải sân. |
| N4 | Thiết bị | Mở bản đồ P1 mức 14 và không còn lọc. |
| N5 | Thiết bị | P2 với 10 cơ sở gốc. Báo không có sân. Tìm rộng hơn hiện ít nhất một sân, mức phóng xấp xỉ 12. |
| N6 | Thiết bị | AVD đã hiện dải khoảng cách với quyền gần đúng. Thu hồi COARSE qua pm revoke rồi mở lại từ Đa nhiệm. Dải biến mất, có giải thích, Bật vị trí và Tìm theo quận. Kiểm thử Hilt xác nhận xóa tọa độ và khoảng cách. |
| N7 | Thiết bị | Lần đầu chỉ chạm ô rỗng vẫn thấy dải. Sau khi xử lý nhận tiêu điểm, chạm ô ẩn dải, cả khi chưa cấp vị trí và khi có quyền gần đúng. Gõ Minh rồi xóa hiện lại dải. Chọn quận cũng làm dải thu gọn. |
| N8 | Tự động | Ba vòng mở chi tiết Nụ Cười rồi quay lại. Cùng mốc bắt đầu tìm, số dòng sharedSearchReads của MapReads trong tiến trình thử không tăng sau từng vòng. |
| T1 | Thiết bị | [Tablet 800 dp](../../docs/features/02-court-search/screenshots/021/T1.png), hai cột. |
| T2 | Tự động | Tablet chọn q10-2 từ marker, danh sách đánh dấu đúng ID. Chọn dòng khác trong danh sách, bản đồ đổi lựa chọn và lệnh di chuyển. |
| T3 | Đã duyệt | Hưng nghe và mở được marker Nụ Cười trên Galaxy A54. Đã duyệt TalkBack. Cụm 8 sân kiểm tra bằng ACTION_CLICK, không nghe lại riêng. |
| T4 | Miễn Scanner | Hưng miễn công cụ ngày 28/12. Chỉ ghi nhận các vùng chạm đã đo và giao diện tối đã xem. |

### Điều kiện chạy

- K1–K26 dùng seed 021 có 25 cơ sở hoạt động và một cơ sở ẩn, trừ K24 dùng dữ liệu của 022 với một sân Quận 3 có tọa độ và lịch trống. N5 dùng riêng 10 cơ sở gốc để P2 không có sân trong 5 km.
- K17, K18, K23, N6 và N7 được kiểm tra thêm trên AVD Android 14 bằng bản sao tạm. Launcher thử tạo NavHost trực tiếp ở Tìm sân với vai trò khách. Dùng nguyên mã feature/search, Auth và Firestore tại 127.0.0.1 của dự án demo-smashnow. Không đưa launcher vào bản phát hành. Không khởi động MainActivity và các observer production.
- Ở K23 dùng Home, `am kill com.example.booking_app.adminlocal` rồi mở lại từ Đa nhiệm. Không dùng force-stop. Lượt khôi phục chạy khi chưa cấp vị trí. K17 và N6 kiểm tra quyền riêng. Không lấy số 550 m làm kỳ vọng cho tọa độ gần đúng.
- Các ca hệ thống dùng AVD riêng. Không đổi mạng, quyền vị trí hoặc cài đặt điện thoại cá nhân. Bài T3 dùng kết quả nghe trên Galaxy A54 và thao tác tự động trên cụm. T4 không có số đo Scanner.

Bản đồ © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright).
