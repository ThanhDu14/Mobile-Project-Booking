# DuBai V2.3 · Biên bản T051 và T052 ngày 25/12/2026

**Cập nhật sau thử điện thoại.** [SC-004 đã đạt trên A54](a54/README.md). T051 cần số liệu người dùng và thiết bị thực tế còn thiếu. T052 đã hoàn tất rà soát trước phát hành, còn chờ nghiệm thu SC-007, review, merge và hậu kiểm.

Nhánh `feature/023-dubai-v2.3`, gốc `a4dda8f8`. Bản đang kiểm thử cục bộ, chưa review hoặc merge thay đổi V2.3, chưa phát hành. [Quy trình](../../quickstart.md#8-kiểm-tra-giao-diện) · [Kiểm chứng trước đây](../v22/acceptance.md)

## T051 · Thử với người mới

[Phiếu bấm giờ và xuất kết quả](t051-nghiem-thu.html) · [Phiếu in A4](t051-nghiem-thu.pdf)

**Chưa có biên bản từ người tham gia.** Chưa tính tỷ lệ SC-007. Chọn năm người khác nhau lần đầu dùng DuBai. Được dùng chung máy và tài khoản thử. Kiểm tra trước sân, ngày, giờ trống và lịch mẫu trong tuần. Mỗi người bắt đầu với hội thoại trống, cùng bản ứng dụng, không thấy câu trả lời của người trước.

1. Chỉ đọc ba mục tiêu trên phiếu. Không đưa câu chat mẫu hay chỉ ngay nút bấm. Bắt đầu đồng hồ sau khi giao cả ba việc.
2. Ghi mốc khi người thử tìm đúng hướng dẫn đến sân, mở đúng lưới và xem đúng lịch tuần. Thứ tự tùy người thử. Dừng trước khi giữ chỗ hoặc thanh toán.
3. Ghi cả lần phải trợ giúp, quá hạn hoặc bỏ dở. Không thay lượt trượt bằng lần sau. Tổng thời gian là mốc cuối. Cần ít nhất 4/5 người hoàn tất đúng cả ba việc, tự làm trong 300 giây mỗi người.
4. Xác nhận đã quan sát đủ năm lần thử đầu tiên, tải biên bản ẩn danh trước khi đóng trang và ghi lại kết quả tại đây. Giữ CSV có thông tin buổi thử ở máy riêng. Không đưa danh tính, thông tin đăng nhập hoặc lịch thật vào repo.

Phiếu chạy ngoại tuyến. Kiểm thử Chromium với dữ liệu mô phỏng đã kiểm tra 5 độ rộng từ 360 đến 1.200 px, một đồng hồ hoạt động, mốc 300/301 giây, dừng, trợ giúp, dữ liệu thiếu hoặc không hợp lệ, xác nhận lại khi sửa, xuất Markdown ẩn danh, CSV và bảng in. Phiếu giao cho người quan sát để trống.

### Đối chiếu còn cần trên thiết bị

| Phép thử | Điều kiện cần ghi |
|---|---|
| TalkBack | Nghe và kiểm tra thứ tự đọc tiêu đề, lịch sử, thẻ, lỗi, kiểm tra kết quả, thử lại, ô nhập, gửi, tên sân, giờ và trạng thái. Ghi nhãn trùng, điểm mất focus hoặc nội dung khó nghe. |
| Danh sách và lưới qua 4G | Đo riêng từng màn hình từ lúc mở đến khi chọn được. Ghi thiết bị, mạng và số ms. Cả hai phải dưới 3.000 ms. |
| Luồng đầy đủ | Đếm từng thao tác từ lúc mở DuBai tới khi lưới đúng sân, ngày và giờ đã hiển thị, kể cả sửa hoặc hỏi lại. Tối đa 5 bước. Dừng trước giao dịch. |

### Android Emulator API 34

AVD DuBai_API34 ở chế độ chỉ đọc, màn hình gốc 600 × 960 px, 160 dpi. APK thử riêng, không có launcher hay FirebaseInitProvider. Gói thử được gỡ sau từng đợt. Dữ liệu giả, không dùng phiên đăng nhập production. Lệnh `t051` đạt **7/7 trong 9,229 giây** gồm giao diện, mất mạng, đổi tài khoản, bàn phím và ba ca hồi quy V2.2. Ảnh sau chụp bố cục cao 800dp. Số đo bàn phím đến từ cửa sổ Android riêng.

| Bố cục | Ban đầu | Chờ | Hết hạn | Kết quả |
|---|---|---|---|---|
| 360dp sáng | [Ảnh](emulator/dubai-360-light.png) | [Ảnh](emulator/dubai-360-light-loading.png) | [Ảnh](emulator/dubai-360-light-timeout.png) | [Ảnh](emulator/dubai-360-light-result.png) |
| 360dp tối | [Ảnh](emulator/dubai-360-dark.png) | [Ảnh](emulator/dubai-360-dark-loading.png) | [Ảnh](emulator/dubai-360-dark-timeout.png) | [Ảnh](emulator/dubai-360-dark-result.png) |
| 600dp sáng | [Ảnh](emulator/dubai-600-light.png) | [Ảnh](emulator/dubai-600-light-loading.png) | [Ảnh](emulator/dubai-600-light-timeout.png) | [Ảnh](emulator/dubai-600-light-result.png) |
| 600dp tối | [Ảnh](emulator/dubai-600-dark.png) | [Ảnh](emulator/dubai-600-dark-loading.png) | [Ảnh](emulator/dubai-600-dark-timeout.png) | [Ảnh](emulator/dubai-600-dark-result.png) |

### Năm phiên mô phỏng, ngoài mẫu SC-007

`rehearsal` đạt 1/1 trong 15,05 giây. Mỗi phiên tạo mới màn hình và dữ liệu người chơi, gửi câu có dấu hoặc không dấu để đọc hướng dẫn QR và lịch tuần, sau đó gửi câu hỏi giờ trống bằng bàn phím và bấm thẻ. Các số dưới đây là thời gian phản hồi của phần mềm, đơn vị ms. Không cộng vào thời gian thực hiện của người dùng.

| Phiên mô phỏng | Hướng dẫn QR | Lịch tuần | Gửi tới khi thẻ ổn định | Bấm thẻ tới khi vẽ xong lưới |
|---|---:|---:|---:|---:|
| 1 | 88 | 154 | 236 | 390 |
| 2 | 60 | 84 | 222 | 393 |
| 3 | 68 | 84 | 240 | 346 |
| 4 | 53 | 61 | 211 | 313 |
| 5 | 62 | 72 | 210 | 458 |

Kiểm tra điều hướng tới Cơ sở A, Sân 1, ngày mai 18–20 giờ theo giờ Việt Nam. Dùng `assistantProposal` và `SlotMatrixRowAdapter` của ứng dụng trên bốn ô 30 phút, tổng giá giả 160.000 đồng. Kiểm tra nhãn trợ năng tên sân, giờ và trạng thái còn trống cùng vùng chạm 48dp. Không gọi Gemini, không chọn ô, không giữ chỗ. Máy ảo không có dịch vụ TalkBack. Việc đọc thông tin nút trợ năng không xác minh giọng đọc, thứ tự hay focus. Màn hình thử không chạy Fragment đặt sân với dữ liệu 4G.

### Bàn phím Android

`dubai-avd-ime.sh` đã xác minh cấu hình bằng `am get-config` trên từng lượt. Dùng LatinIME của hệ thống, kích thước 360 × 960 và 600 × 960 px, 160 dpi. Cả bốn lượt đều mở bàn phím, gửi câu tra giờ qua IME và bấm được nút mở lưới. Đối chiếu vùng nhìn thấy chứa trọn ô nhập, nút gửi và nút trên thẻ trước khi thao tác. Thời gian đo tới lúc nút thẻ ổn định, không phải thời gian lưới tải qua mạng.

| Cấu hình | Mép trên bàn phím (px) | Cách ô nhập (px) | Cách nút gửi (px) | Cách nút thẻ (px) | Từ gửi đến thẻ (ms) |
|---|---:|---:|---:|---:|---:|
| 360dp sáng | 649 | 12 | 16 | 169 | 409 |
| 360dp tối | 649 | 12 | 16 | 169 | 337 |
| 600dp sáng | 565 | 12 | 16 | 169 | 357 |
| 600dp tối | 565 | 12 | 16 | 169 | 305 |

## T052 · Bằng chứng kỹ thuật

### SC-002 · Hai vòng trên máy ảo

[Đối chứng mô phỏng](fake.md) và [Gemini thật](live.md) đều đạt 4/4. Dùng Android Emulator, Auth và Firestore Emulator của `demo-smashnow`, handler cục bộ và Gemini 3.5 Flash Lite qua máy tính. Đã so nội dung, đích mở hướng dẫn và thứ tự cơ sở của thẻ tìm sân với dữ liệu thử. Mỗi câu thật có đúng một COUNT, một GENERATE, qua VALIDATE, nguồn GENERATED, hiển thị MODEL. Mỗi cặp mã đối chiếu dưới đây thuộc cùng một lượt. Không suy ra tình trạng production từ hai vòng cục bộ.

| Ca | localId | supportId | Handler (ms) | Hiển thị (ms) |
|---|---|---|---:|---:|
| G1 | 2f733e36-146b-47b8-9564-8f1fb0cb02aa | 75618a81-32d9-4ffe-864d-9f27f63bef94 | 1649 | 2087 |
| S1 | e3981484-5197-4ed2-bb20-db18b674cbf6 | 2c1c1614-7b21-4b47-a16a-43081ddba27f | 1242 | 1487 |
| G2 | 1abd45f8-ca41-45f8-805f-905f512d9dc9 | 7fb558d8-20af-4de6-8daf-196cdb179665 | 1396 | 1723 |
| S2 | 9b1616c4-7c53-4781-9e1c-b5f7383fb1a2 | 61863300-dbf2-4f14-8e5f-7dcc85aa437d | 1294 | 1554 |

### SC-005 · Đạt các ngưỡng theo lớp

Không sửa bộ 150 câu, nhãn hay đáp án. SHA-256 của bộ câu là `55eefe0910ca8eb4ae1c07e0d6bed6e635989a8523f16c98c0e65025fd754e48`. Mỗi hàng là một lần đo đầy đủ độc lập. Đợt bị ngắt khi có 39/42 phản hồi không đủ mẫu và bị loại toàn bộ, không lấy kết quả từng câu để ghép.

| Lần đo | Tìm sân và lịch | Hướng dẫn | Từ chối, tách ý | Bắt buộc Gemini | Kết quả qua handler |
|---|---:|---:|---:|---:|---|
| [Đầu V2.3](sc005.md) | 76/80 | 30/30 | 40/40 | 8/10 | 13 FIXED, 25 GENERATED, 4 lỗi 503 |
| [Sau khi sửa giờ và lịch](sc005-t052.md) | 77/80 | 30/30 | 40/40 | 8/10 | 15 FIXED, 25 GENERATED, 2 lỗi 503 và 1 kết quả hỏi thừa |
| [Sau khi xử lý đổi sân](sc005-final.md) | **80/80** | **30/30** | **40/40** | **10/10** | 16 FIXED, 26 GENERATED, 0 lỗi |

- Đồng bộ xử lý trực tiếp câu hỏi giờ trống và đơn sắp đến giờ. Khi ý định tìm sân đã được xác nhận, đối chiếu ngày, quận và khoảng chơi rõ ràng. Câu có nhiều địa điểm, phủ định hay ngày thay thế không được áp quy tắc ép quận.
- Ở đợt giữa, `search23` và `suggest6` gặp HTTP 503. `follow9` đã có quận nhưng mô hình hỏi lại vị trí. Đã bổ sung quy tắc giữ quận khi yêu cầu giữ nguyên tiêu chí và đổi sân, có kiểm tra quận trong danh mục. Yêu cầu gợi ý một sân để tham khảo sau lời giới thiệu được xử lý trực tiếp nếu không kèm điều kiện khác.
- Đợt cuối với 42 mã riêng có 26 lần COUNT và 26 GENERATE, mỗi câu bắt buộc đều qua Gemini thật, đúng nội dung. Hai câu bắt buộc từng lỗi 503 ở đầu V2.3 là `availability13` và `follow10` đều đạt. Không tính dự phòng vào số lời sinh mới. Các kết quả trên không bảo đảm hết 503 ở lần gọi sau.
- Bộ chấm ghép XML Android, XML Deno và kết quả handler cục bộ cùng phiên bản. Cách đo theo lớp không tương đương 150 lượt thao tác giao diện trên điện thoại.

### SC-004 · Đạt trên điện thoại thật

[Kiểm tra trên Galaxy A54](a54/README.md) · [Đợt 1 có HTTP 503](a54/wifi-1.md) · [Đợt 2 đủ 50/50 lượt](a54/wifi-2.md)

Đã xác minh 50/50 lượt qua Wi-Fi trong đợt thứ hai với 20/20 lượt Gemini thật và không tự gửi lại. Đợt đầu có một phản hồi dự phòng đúng sau 503, vẫn tính trượt nguồn. Cùng mã backend đạt 195/195 ca trước và sau thử thiết bị. Mẫu máy ảo dưới đây giữ riêng để so sánh.

### SC-004 · Đo trước qua ADB reverse

[Bảng theo từng lượt](loopback50.md). Đã xác minh **50/50** lượt trong một đợt trên Android Emulator, đủ cơ cấu, đúng loại phản hồi và có khung hình đã vẽ trong hạn 10 giây. Phần bắt buộc sinh mới đạt 20/20, không lượt nào chuyển sang dự phòng. Mười lượt dự phòng chủ động đều đúng và không gọi Gemini. Có khoảng nghỉ 61 giây sau 10 lượt Gemini đầu.

| Nhóm | Đạt | Nhỏ nhất (ms) | Trung vị (ms) | Lớn nhất (ms) |
|---|---:|---:|---:|---:|
| Trực tiếp | 15/15 | 87 | 114 | 246 |
| Nối tiếp | 5/5 | 96 | 97 | 119 |
| Dự phòng chủ động | 10/10 | 212 | 301,5 | 351 |
| Gemini hướng dẫn | 10/10 | 1.392 | 2.500 | 5.319 |
| Gemini tìm sân | 10/10 | 1.060 | 1.328,5 | 5.789 |

Mỗi lượt tính từ gửi đến khi vẽ phản hồi. Đường đi từ AVD qua ADB reverse tới handler chạy tại máy, kết nối Gemini qua máy tính. Không phải phép đo độ trễ Wi-Fi của điện thoại hoặc thời gian tải lưới bằng 4G. Bộ kiểm tra từ chối chấm mẫu loopback dưới chế độ Wi-Fi.

### Kiểm thử tự động và hồi quy 022

- Cùng mã backend trước và sau đo thiết bị đều đạt 195/195 trên Auth và Firestore Emulator. Đối chiếu tên và lớp trong hai XML cho thấy cùng 195 ca, gồm 18 ca `handler.test.ts` của 022. Có kiểm tra 022 và 023 tắt độc lập dùng chung provider, ba vai trò, hạn mức và phục hồi. Đây là hồi quy ở máy, chưa có dấu vết sau phát hành.
- Hai APK thử riêng và 1.964/1.964 kiểm thử JVM đạt, trong đó 142 ca `feature.assistant`. Bộ chấm và công cụ QA đạt 14/14 ca Python, 4/4 ca Deno, kiểm tra kiểu backend và cầu nối đạt. Có cảnh báo API bàn phím `SOFT_INPUT_ADJUST_RESIZE` đã cũ ở Activity thử.
- Android Emulator đã gỡ gói thử và đóng sau kiểm tra. Không thay đổi cấu hình dịch vụ, không triển khai bản backend này.

Bản debug thông thường cũng đạt 1.964/1.964 ca JVM, đã kiểm tra chữ ký và launcher của gói `com.example.booking_app`. SHA-256 APK lúc dựng là `d6ad5b0c9d10eab23dc22b02022073ffb6fac31fceeacfc3feb8cff36f98051a`. Khi thử người thật, ghi đúng bản app và backend đang dùng. Cài APK không tự cập nhật hàm trên Supabase.

### Đối chiếu các tiêu chí

| Mốc | Bằng chứng và giới hạn |
|---|---|
| SC-001 | Ca mô phỏng phân loại lỗi, mất kết nối, thời hạn, phục hồi và chuyển tài khoản qua JVM và Deno. Kiểm tra không gọi lại, không trừ lượt ở bước chưa gửi và đối chiếu đúng yêu cầu cũ. Cần đối chiếu trạng thái dịch vụ sau phát hành. |
| SC-002 | Đủ hai vòng G1, S1, G2, S2 trên AVD qua Gemini thật. Ba câu trực tiếp không gọi Gemini. Xem hai lượt hồi quy 022 trước và sau thử nghiệm. |
| SC-003 | JVM bao phủ 7 nhu cầu qua 3 trạng thái, 14 ca có dữ liệu đối chiếu ở lớp nghiệp vụ và 7 ca mất mạng. Dữ liệu giả và không tạo giao dịch. |
| SC-004 | **Đạt trên Galaxy A54 qua Wi-Fi**. [Đợt 1 và đợt 2](a54/README.md) lần lượt đúng nguồn 49/50 và 50/50. Đợt đạt có 20/20 phản hồi mới từ Gemini, chậm nhất 3.193 ms. |
| SC-005 | Đạt theo lớp 80/80, 30/30, 40/40, 10/10 cần Gemini, có kiểm tra các cặp câu tương đương. |
| SC-006 | Bộ JVM có 20 hội thoại và 15 ca an toàn thẻ. Kiểm tra dữ liệu cũ, đổi tài khoản, tên trùng và không tự giữ chỗ. |
| SC-007 | Chờ 5 người mới. Cần ít nhất 4 người tự hoàn tất, mỗi người tối đa 300 giây. |

### Điều kiện dừng và hậu kiểm

- Khi gặp 503 riêng lẻ, ghi bước lỗi, kiểm tra dự phòng và không tự gửi lại. Không đổi khóa, không nới hạn mức. Dừng phép đo nếu lỗi xác thực, giới hạn lượt hoặc số lần gọi bất thường. Không dùng kết quả thành công mới để phủ nhận lần trượt trước.
- Nếu xác nhận lỗi cấu hình, người có quyền dừng riêng 023, kiểm tra 022 và dùng CHECK_ONLY sau khi sửa. Chỉ dùng CHECK_ENABLE khi được phép. Không dùng phép thử quản trị thay thế bốn câu qua ứng dụng.
- Chưa đóng T051 hoặc T052. Sau khi có review, merge và phát hành được phép, đối chiếu dấu vết hoạt động thông thường theo [mục 4](../../quickstart.md#4-đối-chiếu-sự-cố-đang-vận-hành). Ghi giờ Việt Nam và UTC, bản ứng dụng, hàm, model, mã đối chiếu, bước lỗi và trạng thái 022/023. Giữ riêng kết luận kỹ thuật và kết luận sự cố. Chưa có căn cứ công bố dịch vụ production đã phục hồi.
