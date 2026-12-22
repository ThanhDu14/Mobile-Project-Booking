# Nghiệm thu kỹ thuật DuBai V2.2 · 22/12/2026

T051 và T052 còn mở. Mã gốc là [b14f2af5](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/b14f2af5fd09726054f459a55d9a5e1c71553b93) trên nhánh `feature/023-dubai-ai-v2`. [Cách chạy lại](../../quickstart.md#8-kiểm-tra-giao-diện) · [Kết quả 150 câu](sc005.md) · [Mẫu Wi-Fi V2.2](a23/timeout-retest.md).

## T051 · Quan sát người dùng

[Phiếu bấm giờ ngoại tuyến](t051-nghiem-thu.html) · [Phiếu trắng in A4](t051-nghiem-thu.pdf)

Chưa có người tham gia, chưa tính tỷ lệ thành công. Người quan sát chuẩn bị trước tài khoản thử, sân trống và lịch mẫu, kiểm tra lịch tuần đúng với tài khoản thử. Giữ cùng một bản ứng dụng cho năm người. Mỗi người bắt đầu với hội thoại trống. Chỉ nêu yêu cầu trên phiếu, không hướng dẫn thao tác. Dừng trước giữ chỗ và thanh toán. Ghi các mốc từ lúc giao đủ ba việc, đánh dấu trợ giúp và lưu kết quả ẩn danh. Không gửi dữ liệu người dùng thật vào repo.

- Mỗi người có tổng cộng 300 giây. Ba mốc có thể theo bất kỳ thứ tự nào. Chỉ mốc cuối cùng quyết định thời gian hoàn thành.
- Trường hợp có trợ giúp hoặc chưa hoàn thành vẫn được ghi nhận. Không thay người hoặc bỏ lượt trượt khỏi mẫu. Cần ít nhất 4/5 người tự hoàn tất đúng cả ba việc.
- Kiểm thử bằng Chromium trên dữ liệu mô phỏng gồm năm độ rộng 360, 600, 900, 1.024 và 1.200 px, một đồng hồ hoạt động, mốc 300/301 giây, trợ giúp, dừng sớm, mốc không hợp lệ, kết quả thiếu người, xuất CSV và bảng in. Dữ liệu mô phỏng không được ghi vào phiếu giao cho người thử.

## T051 · Đối chiếu trên thiết bị

Galaxy A23 (SM-A235F) Android 14, 1.080 × 2.408 px, mật độ 450 dpi. Dùng APK thử độc lập, không cài đè ứng dụng chính.

**Bàn phím hệ thống**. Đạt 1/1 trong 3,505 giây. Trong Activity kiểm thử, gọi hành động gửi của trình soạn thảo, đọc thẻ kết quả, nhấn mở lưới. Xác minh đúng cơ sở thử A, sân 1, ngày mai theo giờ Việt Nam, 18h–20h, không gọi Gemini. Hai thao tác được tự động hóa sau khi điền câu hỏi là gửi và nhấn thẻ. Đây là lệnh điều hướng đã được ViewModel xác nhận, chưa mở trang lưới thực.

| Thành phần | Biên dọc thực (px) | Biên dọc nhìn thấy (px) | Khoảng cách tới bàn phím |
|---|---:|---:|---:|
| Ô nhập | 1.090–1.366 | 1.074–1.366 | 34 px |
| Nút gửi | 1.209–1.355 | 1.209–1.355 | 45 px |
| Nút trên thẻ | 794–929 | 794–929 | 471 px |

Mép trên bàn phím ở y = 1.400 px. Lần đầu kiểm tra đòi vùng nhìn thấy bằng chính xác hình chữ nhật ô nhập. Android trả về vùng lớn hơn 16 px ở mép trên. Kiểm tra lại yêu cầu vùng nhìn thấy chứa trọn từng điều khiển trong nhiều lần đo ổn định, không có phần nào lấn vào bàn phím. Nút mở lưới cao 135 px, tương ứng 48dp, có nhãn thao tác kèm tên cơ sở trong nút trợ năng.

**Bố cục và vùng chạm.** Ca hai thẻ trong một tin nhắn ngắn cho thấy nút thao tác chỉ cao 106 px, rồi 128 px sau lần sửa đầu. Yêu cầu tối thiểu ở mật độ này là 135 px. Đã sửa cách tính chiều rộng cho cả khung thẻ và nhóm thao tác, cho phép nhãn xuống dòng, kiểm tra cả chiều rộng và chiều cao khi hiển thị. Thử ở 360dp và 600dp, mỗi cỡ gồm sáng và tối, cả khi mô phỏng vùng hiển thị cao 480dp. Mô phỏng không thay phép đo bàn phím thực ở từng cấu hình.

**Lần chạy cuối.** Đạt 7/7 trong 17,63 giây với `dubai-device.sh t051`, gồm giao diện, mất mạng, chuyển tài khoản, gửi qua bàn phím và ba ca hồi quy V2.2. Số đo bàn phím trùng lần chạy riêng ở trên. Đối chiếu từng byte của 16 ảnh PNG với [bộ ảnh A23 đã lưu](a23/README.md#giao-diện-và-chuyển-tài-khoản) cho kết quả giống hệt. Ca hai thẻ được kiểm tra bằng số đo riêng, không suy ra từ ảnh. Đã gỡ hai gói thử.

**Tài nguyên và Gradle.** Ba lần kiểm tra trước khi chạy lần lượt ghi nhận CPU rảnh 80%, 80%, 78% và RAM khả dụng 7.454, 7.702, 7.560 MiB, không ghi ra swap trong cửa sổ đo. Chạy tuần tự một worker. Hai lần chạy JVM đầy đủ đều đạt 1.953/1.953, trong đó 131 ca DuBai. Lần dựng cuối sau khi sửa XML dùng lại kết quả JVM, sau đó kiểm thử lại APK trên A23.

### Kiểm tra thủ công chưa thực hiện

| Mục | Cách đo | Ghi nhận |
|---|---|---|
| TalkBack | Đọc tuần tự đầu trang, lịch sử, thẻ, lỗi, kiểm tra kết quả, thử lại, ô nhập và gửi. Ghi thứ tự, nhãn trùng, điểm mất focus. | Chờ nghe thử thực tế |
| Bàn phím | Kiểm tra màn hình thật ở bốn tổ hợp kích thước và nền sáng/tối. Ghi cấu hình, IME và nội dung bị che nếu có. | Cần đủ bốn tổ hợp |
| Danh sách qua 4G | Từ lúc mở tới khi chọn được sân. Ghi mạng, thiết bị và thời gian thực. | Chờ đo, cần dưới 3.000 ms |
| Lưới giờ qua 4G | Từ lúc mở tới khi chọn được khung giờ. Ghi riêng với danh sách. | Chờ đo, cần dưới 3.000 ms |
| Số bước | Ghi từng thao tác từ lúc mở DuBai đến khi lưới hiện đúng ngày và giờ, gồm cả lần cần hỏi lại hoặc sửa. Dừng trước khi giữ chỗ. | Cần kiểm tra toàn luồng tối đa 5 bước |

## T052 · Rà soát trước phát hành

| Tiêu chí | Bằng chứng và giới hạn |
|---|---|
| SC-001 | Kiểm thử lỗi, phục hồi, hết phiên, cách ly tài khoản và không gửi lại. Cần xác nhận lại các nhánh vận hành trên phiên bản triển khai. |
| SC-002 | [Mẫu A23 trước đợt này](a23/timeout-retest.md) có một vòng đủ G1, S1, G2, S2. Chưa đối chiếu đủ 022 trước và sau trên môi trường triển khai V2.2. |
| SC-003 | Kiểm thử bảy nhu cầu trong ba trạng thái, đối chiếu riêng 14 ca có dữ liệu ở tầng nghiệp vụ. Dữ liệu giả, không thay mốc T030 của V2.1. |
| SC-004 | Chưa đạt. Mẫu Wi-Fi A23 gần nhất là 45/50 đúng nguồn. Năm lượt dự phòng vẫn trượt tiêu chí Gemini. Không cộng mẫu SC-005 vào mẫu Wi-Fi. |
| SC-005 | Chưa đạt. Xem [bảng nhóm, nhãn và 42 mã đối chiếu](sc005.md). |
| SC-006 | Kiểm thử JVM với 20 hội thoại và 15 ca thẻ, gồm thẻ cũ, chuyển tài khoản và thay đổi dữ liệu. Không tạo giao dịch. |
| SC-007 | Chưa có dữ liệu từ năm người mới. Thử phiếu bằng dữ liệu mô phỏng không đủ để đóng tiêu chí. |

### SC-005 · Phân tích các lượt trượt

Giữ nguyên 150 câu đã chốt. Dùng kiểm thử Android, Deno và một đợt đo riêng qua handler tại máy với dữ liệu thử, phiên bản `gemini-3.5-flash-lite`. Trong 42 yêu cầu có một lượt xử lý cố định hỏi khu vực và 41 lượt thực sự gọi Gemini. Mỗi lượt gọi đúng một COUNT và một GENERATE. Không bỏ mẫu hoặc gửi lại khi trượt. 33 lượt nhận kết quả sinh mới, trong đó 30 lượt khớp tiêu chí của handler. Không coi đây là 42 lượt thao tác trực tiếp trên điện thoại.

| Vấn đề | Mã câu | Việc cần đối chiếu |
|---|---|---|
| Hết giờ khi sinh | search3, search26, suggest13, availability3, follow5 | Đo bước sinh và dự phòng trên thiết bị, tách khỏi lỗi hiểu câu. |
| HTTP 503 | availability2, availability12, bookings2 | Kiểm tra tình trạng dịch vụ và đối chiếu 022 cùng thời điểm khi được phép. |
| Hỏi thêm cơ sở | search6 | Câu dài có Quận 12 và giá dưới 100k/giờ. Handler hỏi lại cơ sở. |
| Từ chối nhầm | suggest15 | “Gợi ý hai sân cho mình” trả OFF_TOPIC ở handler. Kiểm tra thêm đường xử lý trực tiếp trên Android. |
| Hỏi sai điều kiện | availability15 | Câu “Tìm sân trống từ 18h đến 20h” thiếu ngày nhưng handler hỏi địa điểm. |

### Điều kiện dừng và phục hồi

- Chưa kết luận sẵn sàng phát hành. Rà lại SC-004, SC-005, thu bằng chứng SC-007 và hoàn tất kiểm tra thiết bị còn thiếu. Không tự đổi câu, đổi khóa hoặc nới hạn mức.
- Với 503 đơn lẻ, giữ cấu hình và kiểm tra dự phòng. Khi xác nhận lỗi khóa hoặc cấu hình, người có quyền dừng riêng 023, đối chiếu 022, kiểm tra bằng CHECK_ONLY sau sửa và chỉ dùng CHECK_ENABLE khi được phép. Hạn mức hoặc đăng nhập chỉ ảnh hưởng đúng phạm vi tương ứng. Không tự phát sinh thêm lượt.
- [CI của b14f2af5](https://github.com/ThanhDu14/Mobile-Project-Booking/actions/runs/51092672224) đã đạt Android, Edge Functions và Firestore Rules. Theo dõi [CI của commit mới nhất](https://github.com/ThanhDu14/Mobile-Project-Booking/pull/92/checks) riêng với kết quả cục bộ trong biên bản này. [PR #92](https://github.com/ThanhDu14/Mobile-Project-Booking/pull/92) còn yêu cầu thay đổi và chưa merge.
- Chưa phát hành bản V2.2. Sau khi triển khai được phép, ghi phiên bản app, phiên bản hàm, model, giờ Việt Nam và UTC. Đối chiếu dấu vết thông thường của 023 theo từng bước với 022 cùng thời điểm. Chỉ dùng mã hỗ trợ và số liệu đã lọc. Chưa có bằng chứng để xác nhận phục hồi trên môi trường vận hành.
