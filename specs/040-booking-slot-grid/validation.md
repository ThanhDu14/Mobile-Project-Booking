# Nghiệm thu 040 trên Galaxy A54 và môi trường cục bộ

Ngày 26/12/2026 · [T041 và T042](tasks.md) · [Cách chạy](quickstart.md) · [Checklist](checklists/requirements.md)

Trong danh sách gốc có **hai dòng T042**, một dòng kiểm tra build, lint và Q1–Q13, một dòng kiểm tra 5 user story. Giữ nguyên hai dòng để đối chiếu với báo cáo cũ. Các mã dưới đây thuộc 040, độc lập với các task trùng số ở 023.

## Môi trường và phạm vi

- Samsung Galaxy A54 SM-A546E, Android 14, ADB. Cài riêng app `com.example.booking_app.adminlocal`, APK kiểm thử `com.example.booking_app.booking98.test` và `AdminLocalTestRunner`. Không thay app chính, không dùng tài khoản, dữ liệu đặt sân hay thanh toán thật.
- [BookingSlotGridFragmentTest](../../app/src/androidTest/java/com/example/booking_app/feature/booking/BookingSlotGridFragmentTest.kt) chạy Fragment, bộ điều hướng, ViewModel, use case, adapter, dialog và Snackbar thật. Phiên và repository giả cho kết quả xác định. Điểm đến 010 và 041 được thay bằng Fragment trống sau khi nạp graph thật. Kiểm tra đích và tham số, không kiểm tra nghiệp vụ của hai màn hình đích.
- Dữ liệu ngày mai theo giờ Việt Nam, 3 sân, 17–19 giờ, 120.000 đồng/giờ. Mô phỏng thời gian trong app thử bằng cách bù giờ máy chủ, không chỉnh đồng hồ điện thoại.
- [SingleHoldTransactionTest](../../app/src/test/java/com/example/booking_app/feature/booking/data/SingleHoldTransactionTest.kt) thực thi callback transaction với Firestore giả. [Kiểm thử Rules](../../firestore-tests/test/slots.test.ts) chạy riêng với nhiều phiên SDK trên Firestore Emulator. Không suy ra độ trễ mạng thật từ hai lớp này.

## T041 và 26 tình huống của T042

| Story và tiêu chí | Kiểm tra và kết quả mong đợi |
|---|---|
| US1, 1–3 | `GenerateDailySlotsUseCaseTest`, `SlotMatrixColumnsTest`, `BookingSlotGridViewModelTest` kiểm tra giờ mở cửa, ngày hôm nay, giờ máy chủ, ô quá giờ, khóa, đã đặt và đang giữ. Espresso kiểm tra dải ngày, hàng giờ, 3 tiêu đề và ô của sân C. |
| US1, 4–8 | Một ô 17:00 có giá 60.000 đồng, nút chưa bật. Thêm 17:30 được 120.000 đồng, tóm tắt 17:00–18:00, bật nút. Kiểm thử JVM kiểm tra bỏ ô, đổi ngày đến +30, hai cụm giờ, giờ vừa trôi qua và tổng tiền. |
| US2, 1–2 | `twoAdjacentSlotsShowTotalThenLoadingAndConfirmation` chặn phản hồi để kiểm tra loading, sau đó xác minh tên, tổng tiền và đồng hồ. `onProceedClicked_holdConflict_removesOnlyConflictedSlots` giữ các ô chưa mất. Transaction có xung đột không ghi một phần. |
| US2, 3–5 | Emulator gửi 10 yêu cầu đồng thời trên một ô và thử hai cặp ô chồng nhau. Đọc lại bằng phiên quan sát độc lập. JVM kiểm tra giữ hai lần, snapshot và thay đổi gia tăng, không kéo dài thời hạn khi mất phản hồi. |
| US3, 1–2 | Back từ xác nhận gọi nhả theo mã giữ. Hết hạn mở hộp thoại, quay về lưới và giữ lựa chọn còn hợp lệ. Nhả muộn không xóa lượt giữ mới của cùng khách. |
| US3, 3–4 | Có thể lấy lại ô quá hạn trên Emulator khi thiết bị cũ không dọn. Đưa Activity xuống nền và bù thêm 120 giây. Khi trở lại đồng hồ hiển thị khoảng 3 phút, không bắt đầu 5 phút mới. |
| US4, 1–5 | Khách vẫn chọn và xem giá. Espresso kiểm tra nút đăng nhập đến 010, quay lại không gửi giữ chỗ. JVM kiểm tra lưu ngày và ID, đăng nhập hoặc hủy, chờ dữ liệu và chỉ khôi phục ô còn trống khi người khác đã lấy một ô. |
| US5, 1–4 | JVM giả lập mất mạng, kiểm tra không gửi giao dịch, không chọn thêm ô, chặn bấm lặp và retry cũ. Espresso mô phỏng timeout, nút Thử lại trên Snackbar dùng lại đúng UUID, loading vô hiệu hóa nút. |

## Rà soát Q1–Q13

| Quyết định | Đối chiếu |
|---|---|
| Q1, Q2, Q9 | [Quy tắc cập nhật](spec.md) theo `0b9a41df`, `6136cd04` và `ValidateSlotSelectionUseCaseTest`. Từng sân có 2–8 ô. Chọn sân khác không làm mất sân trước. Giữ các cụm rời, xử lý riêng khoảng nghỉ 30 phút. Ca 05–06 và 07–08 hiển thị hai khoảng và tính đúng 160.000 đồng ở mức 80.000 đồng/giờ. |
| Q3, Q7 | Lưới hàng giờ, cột sân, dải ngày, tiêu đề, chú giải và header ghim. Rà layout, `SlotMatrixColumnsTest` và Espresso trên màn hình A54. |
| Q4, Q6 | Nút Giữ chỗ mở xác nhận thuộc 040 với chi tiết và đồng hồ. Luồng thanh toán tiếp theo thuộc 050. |
| Q5, Q11 | `CalculateTotalPriceUseCaseTest` và `GenerateDailySlotsUseCaseTest` kiểm tra giá theo ngày, giờ cao điểm, thiếu giá, VND và thời gian máy chủ. |
| Q8, Q10 | Chỉ loại ô bị mất. Kiểm tra khôi phục lựa chọn khách sau khi có snapshot. |
| Q12, Q13 | Thiếu venueId trả lỗi. Espresso kiểm tra đường đặt tuần truyền đúng venueId khác giá trị demo mặc định, không tạo lượt giữ đơn. |

## Kết quả thực thi

- Galaxy A54, Espresso lưới **5/5**, chạy lại độc lập **5/5**. Có kiểm tra đường 041, quay lại từ đăng nhập, hiển thị tổng tiền và giữ chỗ, thử lại sau timeout và hết hạn. Lần đầu hai nút cùng tên “Thử lại” gây lỗi định vị. Test đã chọn đúng nút của Snackbar.
- Firestore Emulator **50/50** ca cho `slots`, `bookings` và `assistant-bookings`. Với 10 phiên tranh một ô, 1 phiên giữ thành công và 9 phiên bị từ chối. Với hai lệnh giao nhau trên 3 ô, không còn ô mồ côi từ lệnh thua.
- `:app:assembleDebug`, `:app:assembleDebugAndroidTest`, `:app:testDebugUnitTest` và `:app:lintDebug` thành công trên cấu hình debug cô lập. **1.984/1.984** ca JVM, 0 bỏ qua. Trong đó `feature.booking` **147/147**, gồm 24 ca `BookingSlotGridViewModelTest` và 4 ca `SingleHoldTransactionTest`. Lint **0 lỗi, 940 cảnh báo**.

## Giới hạn

T042 là rà soát chức năng theo 5 story và bộ kiểm thử. Chưa đo SC-001 dưới 3 giây qua 4G, SC-007 dưới 1,5 giây qua mạng thật hoặc tỷ lệ đăng nhập thực tế. Các yêu cầu đồng thời có cùng mốc hết hạn và được gửi trong một đợt, không đo mili-giây đến máy chủ. Không kiểm tra TTL cloud, thanh toán, hai máy thật hay OTP.
