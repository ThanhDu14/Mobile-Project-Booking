# Kiểm chứng ADMIN và OWNER ngày 30/11/2026

Kiểm thử thiết bị trên Vivo V2247, Android 15. Bản OWNER dùng phiên kiểm thử AUDIT151126 và Firestore của ứng dụng. Bản ADMIN dùng package `.adminlocal`, Auth và Firestore Emulator cùng handler Edge Function cục bộ.

| Hạng mục | Trước khi sửa | Sau khi sửa | Kiểm chứng |
| --- | --- | --- | --- |
| Hàng đợi ADMIN | Khởi động lại listener với cùng trạng thái và giới hạn khi quay lại màn hình | Tái sử dụng listener đang chạy. Đổi bộ lọc, tăng giới hạn hoặc thử lại tạo truy vấn phù hợp | Đo cùng chuỗi thao tác trên ViewModel gốc ở `5f770028` và bản sửa. Kết quả 4 → 1 lần đăng ký [log số lượt](admin-queue-request-count.txt) |
| Danh mục và voucher ADMIN, danh sách cơ sở OWNER | Các màn hình lặp lượt đọc khi khởi tạo hoặc quay lại | Snapshot trong RAM tối đa 30 giây, gộp lượt đọc cùng khóa, tách phiên theo tài khoản/vai trò và tách loại danh mục. Thao tác lưu thành công vô hiệu hóa snapshot liên quan. Duyệt hồ sơ, quản lý đơn và cập nhật slot tiếp tục kiểm tra server | JVM kiểm tra tải đồng thời, tách phiên, thử lại và dữ liệu sau ghi. Trên Vivo, địa chỉ QA đã xuất hiện khi quay lại danh sách cơ sở [ảnh sau lưu](owner-fresh-after-save.png). Đã khôi phục địa chỉ demo `AUDIT151126 2` |
| Thông báo hủy | Hộp thoại hủy đặt sân và phản hồi hủy của OWNER dùng các cách hiển thị khác nhau | Dùng icon X với màu `sn_danger` theo giao diện sáng/tối và nội dung nêu đối tượng đã hủy | Kiểm thử giao diện mở hộp thoại dùng chung và kiểm tra màu pixel của icon trên Vivo [sáng](booking-cancelled-light.png) · [tối](booking-cancelled-dark.png) |
| Khu vực của ghim | Form giữ mã khu vực và ghim độc lập | Đối chiếu tên, mã và bí danh trong danh mục khi đổi ghim, chọn lại khu vực hoặc mở bản ghi cũ. Trường hợp lệch hiển thị hai khu vực và cho người dùng quyết định trước khi lưu. Nếu dữ liệu bản đồ thiếu, hiển thị chưa thể đối chiếu | JVM kiểm tra khớp, lệch, tên cũ và thiếu dữ liệu. Vivo kiểm tra cơ sở cũ, di chuyển ghim và địa chỉ 93 Bình Thung [ảnh cơ sở cũ](owner-legacy-pin-unavailable.png) |
| Ngày và giờ | Voucher dùng ngày ISO hoặc thời điểm ISO. Màn khóa giờ chỉ hỗ trợ picker | Form ADMIN và OWNER dùng `dd/MM/yyyy` và `HH:mm` với nhập tay, picker và lỗi tại trường. Giữ quy tắc nửa giờ, giờ đóng cửa 24:00 theo hợp đồng và thời điểm ISO UTC ở API Admin | Vivo mở picker voucher OWNER tại ngày đã gõ và đổi 02/12 thành 03/12 [picker](owner-voucher-picker-typed-date.png) · [giá trị đã cập nhật](owner-voucher-picker-updated.png). Tạo voucher ADMIN và đọc lại cả hai thời điểm từ server [picker giờ](admin-voucher-time-picker.png) · [voucher đã lưu](admin-voucher-saved.png) |
| Icon trùng | Icon trang trí đầu ô Khóa giờ/Bảng giá cùng xuất hiện với icon picker | Mỗi ô có một icon bấm được ở cuối. Icon vẫn bấm được khi có lỗi nhập | Vivo kiểm tra ba ô ngày/giờ và một nút dropdown lý do [ảnh](owner-slot-single-picker-icon.png) · [log cây giao diện](owner-slot-icon-check.txt) |

## Địa chỉ 93 Bình Thung

Google Maps trên điện thoại tìm được **93 Đ Bình Thung, Đông Hòa, Hồ Chí Minh 75000**. Chọn **Dĩ an** trong danh mục của ứng dụng và dùng tọa độ tâm kết quả Maps `10.88698025, 106.78835315` để thử đặt ghim ở bản nháp. Địa chỉ và ghim đều được giữ. Dịch vụ trên máy trả thông tin nhận diện được ở cấp thành phố, nên app hiện **“Chưa thể đối chiếu với danh mục khu vực”**. Bản nháp được thoát sau khi thử. [Google Maps](https://maps.app.goo.gl/tiQ8WyW5MzpuFTQaA) · [Ảnh bản nháp chọn Dĩ An](owner-93-binh-thung-di-an.png)

Phường Đông Hòa hiện nay được lập từ các phường Bình An, Bình Thắng và Đông Hòa. Tên Dĩ An là ngữ cảnh hành chính cũ dùng để tìm và đối chiếu địa chỉ này. [Nghị quyết 1685/NQ-UBTVQH15](https://xaydungchinhsach.chinhphu.vn/toan-van-nghi-quyet-so-1685-nq-ubtvqh15-sap-xep-cac-dvhc-cap-xa-cua-thanh-pho-ho-chi-minh-nam-2025-119250616211341304.htm)

## Build và kiểm thử

- `:app:assembleDebug` thành công. 236 kiểm thử JVM liên quan ADMIN/OWNER, cache, ngày giờ và khu vực đều qua.
- `:app:lintDebug` thành công. Báo cáo tại `app/build/reports/lint-results-debug.html`.
- `:app:assembleDebugAndroidTest` cho bản `.adminlocal` thành công. Hai kiểm thử chạy trên Vivo đều qua. Handler `admin-manage-voucher` trả HTTP 200 và hai Firestore Timestamp đúng thời điểm đã nhập theo giờ Việt Nam. [Log Android và Edge Function](admin-device-tests.txt)
- Khóa giờ trên Vivo báo lỗi khi khoảng nhập tay là 08:30–08:00. Đổi giờ kết thúc thành 09:00 trong picker thì ô nhập cập nhật và màn hình tính đúng một khung 30 phút. [Lỗi tại trường](owner-slot-invalid-range.png) · [Kết quả sau khi sửa giờ](owner-slot-picker-preview.png)
- Ca đối chiếu khớp và lệch khu vực chạy bằng kiểm thử tự động. Trên Vivo, kết quả ghi được là nhánh thiếu dữ liệu của nhà cung cấp.
- Trên thiết bị, kiểm thử hủy xác minh hộp thoại dùng chung. Ca thực hiện lệnh hủy booking OWNER từ đầu đến cuối và sửa voucher ADMIN đã tồn tại còn chưa chạy trực tiếp với dữ liệu demo.

## Nhóm file đã sửa

- Cache và listener ở `core/session/SessionReadCache.kt`, `MainActivity.kt`, ViewModel hàng đợi ADMIN, repository công cụ ADMIN và repository cơ sở OWNER.
- Thành phần ngày giờ ở `core/ui/DateTimeInput.kt`, biểu mẫu voucher ADMIN/OWNER, form đăng ký và chỉnh cơ sở, Bảng giá, Khóa giờ, Lịch sân, Vãng lai và Thống kê.
- Đối chiếu ghim ở `core/location/DistrictComparison.kt`, `core/ui/VenueDistrictCheck.kt`, picker bản đồ, biểu mẫu OWNER và chi tiết hồ sơ ADMIN.
- Thông báo hủy ở `core/ui/CancellationNotice.kt`, luồng hủy đặt sân, đặt sân OWNER và hủy buổi vãng lai.
- Layout điện thoại/máy tính bảng, string resource và các test Android/JVM tương ứng. Danh sách đường dẫn đầy đủ có trong [changed-files.txt](changed-files.txt).
