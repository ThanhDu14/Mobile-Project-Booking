# DuBai V2.2 trên Galaxy A23 ngày 22/12/2026

Xem [lần đo sau khi sửa timeout và bổ sung dự phòng](timeout-retest.md). Các số liệu dưới đây ghi nhận thời điểm trước khi sửa.

Thiết bị Samsung SM-A235F, Android 14 (API 34), kết nối ADB qua USB. Dùng hai APK cô lập, tài khoản và sân giả. Handler ai-search-parse chạy tại máy với Firebase Auth Emulator và Firestore Emulator. Chỉ câu thử công khai được gửi tới Gemini 3.5 Flash Lite. Số đo khung hình tính bằng mili giây từ nhấn nút đến khi Android xác nhận kết quả đã hiển thị trong Activity thử.

## Hồi quy V2.2

Hai kiểm thử `AssistantV22DeviceTest` đạt trong 1,711 giây trên A23. Phản hồi lỗi được tạo trong transport thử. Không trừ hạn mức Gemini.

- Sau MODEL_TIMEOUT, nhập lại cùng câu “Tìm sân Q12 có chỗ giữ xe, dưới 100k” chỉ phát ASSISTANT_USAGE với requestId cũ. Kết quả REPLAY hỏi đơn vị, “Theo giờ” áp dụng Q12, parking, tối đa 99.999 đồng. Chỉ một ASSISTANT_PARSE.
- Khi nhận NotSignedIn, trạng thái màn hình yêu cầu đăng nhập, ẩn thử lại và không cho kiểm tra lượt chờ.

## Bốn câu qua USB

| Câu | Mục tiêu | Provider giả, khung hình (ms) |
|---|---|---:|
| G1 | Hướng dẫn mã nhận sân, mở lịch đặt | 1.008 |
| S1 | Xếp hạng cơ sở theo đánh giá | 676 |
| G2 | Hướng dẫn bản đồ, mở tìm sân | 538 |
| S2 | Quận 12, đúng thứ tự đánh giá | 538 |

Đối chiếu log và khung hình với provider giả đạt 4/4. Hai lần chạy Gemini thật dừng ngay khi G1 không trả kết quả mới. Cả hai đều hiện nội dung dự phòng. S1, G2 và S2 chưa chạy trong hai phiên USB này.

| Lần | Giai đoạn | Kết quả | Handler (ms) | Khung hình (ms) | supportId |
|---|---|---|---:|---:|---|
| 1 | GENERATE | MODEL_TIMEOUT | 6.265 | 6.560 | 36be4eb4-5143-41e0-9f69-f6d4b4e3977a |
| 2 | GENERATE | HTTP 503 | 2.597 | 2.822 | 6528d606-96c9-4840-a3f0-117a93b8cd5e |

## Mẫu 50 lượt qua Wi-Fi

**Không đạt SC-004.** Có 34/50 lượt đạt đúng nguồn, kết quả và hạn chờ. Bộ kiểm tra chính thức trả về lỗi do 16 lượt thiếu kết quả mới. Bảng bên dưới ghi nhận cả ca trượt, đối chiếu qua supportId và log Android của đúng phiên, không thay thế báo cáo đạt.

| Nhóm | Đạt | Nhận xét |
|---|---:|---|
| Xử lý trực tiếp | 15/15 | Không gọi Gemini |
| Câu nối tiếp | 5/5 | Quận 12, sau đó dưới 100k/giờ |
| Dự phòng chủ đích | 10/10 | Chặn trước khi gọi Gemini |
| Hướng dẫn Gemini | 2/10 | G1 đạt 1/5, G2 đạt 1/5. Cả 8 lượt còn lại hiện hướng dẫn có sẵn |
| Tìm sân Gemini | 2/10 | S1 đạt 2/5, S2 đạt 0/5. Cả 8 lượt còn lại ghi nhận trạng thái lỗi |

- 30 lượt xử lý tại máy có khung hình đúng sau 94–490 ms. Bốn lượt có kết quả Gemini đúng hiển thị sau 1.745–2.636 ms, trung vị 2.392 ms. Không suy rộng trung vị này cho toàn bộ mẫu.
- 20 lượt Gemini đều gọi COUNT và GENERATE đúng một lần. Có 15 lượt hết hạn tại GENERATE sau 5.001–5.014 ms, trong đó COUNT mất 143–250 ms. Một lượt S1 nhận HTTP 503 ở GENERATE. Không đủ dữ liệu để quy nguyên nhân cho mạng hay nhà cung cấp.
- Không có vòng nào đủ 4/4. Cả 5 lần S2 đều hết hạn trước kết quả, nên chưa xác minh được bộ lọc S2 với Gemini trên A23. Tám dòng ERROR không có thời gian khung hình. Bộ đo hiện chỉ ghi khung hình khi lấy được tin nhắn trả lời, không đo lúc hiển thị thông báo lỗi hoặc nút kiểm tra kết quả.
- Tách riêng 2 lần USB lỗi. Tổng hai đường thử trên thiết bị ghi nhận 4/22 lượt có kết quả mới đúng yêu cầu, 16 lần hết hạn và 2 lần HTTP 503.

### Chi tiết 20 lượt Gemini trong mẫu Wi-Fi

| Lượt | Câu | Kết quả | Hiển thị | Handler (ms) | Khung hình (ms) | supportId |
|---:|---|---|---|---:|---:|---|
| 1 | G1 | Đạt | MODEL | 2222 | 2545 | 72dae13d-5ebd-4ba8-b5ad-bab5b66bfc55 |
| 2 | S1 | Đạt | MODEL | 2334 | 2636 | 9aa8b19a-2ca4-4279-95b2-763b22f5c1f0 |
| 3 | G2 | TIMEOUT | FALLBACK | 5687 | 6026 | 0888f7fb-87d9-4e3a-8eb8-a900b6262ada |
| 4 | S2 | TIMEOUT | ERROR | 5478 | — | 462cade9-2dd3-45f8-ab88-4944310ed833 |
| 5 | G1 | TIMEOUT | FALLBACK | 5450 | 5785 | 4ea6d0ac-b1b7-49cf-bc21-826876b88079 |
| 6 | S1 | TIMEOUT | ERROR | 5544 | — | 6c264743-78e8-4815-8fde-fe83b476d1d0 |
| 7 | G2 | TIMEOUT | FALLBACK | 5564 | 5870 | f48ba183-fc6c-466a-94eb-c1ddc0711c8f |
| 8 | S2 | TIMEOUT | ERROR | 5403 | — | 20e7b73c-d9cd-4f7a-b271-7f2ecf833385 |
| 9 | G1 | TIMEOUT | FALLBACK | 5414 | 5639 | 080e8412-f566-4aff-8e7a-3b473ddd91e9 |
| 10 | S1 | TIMEOUT | ERROR | 5453 | — | b70ed053-a123-4a58-ab97-6d9b39e5fbba |
| 11 | G2 | TIMEOUT | FALLBACK | 5562 | 5798 | b5b3f6cd-1218-4cf3-90a9-1ae4558c438f |
| 12 | S2 | TIMEOUT | ERROR | 5349 | — | 07efc497-4e85-4700-ba8c-a4205011bcd9 |
| 13 | G1 | TIMEOUT | FALLBACK | 5362 | 5687 | daf49da6-a8de-4ac1-b76c-5cfece85ef1a |
| 14 | S1 | Đạt | MODEL | 1404 | 1745 | a71e3f30-9f6d-4d7d-8936-498ff1fb3deb |
| 15 | G2 | TIMEOUT | FALLBACK | 5475 | 5754 | 524fca6a-4265-41f0-8476-49888b357126 |
| 16 | S2 | TIMEOUT | ERROR | 5424 | — | a4fc97b7-d145-4476-a469-431430d16795 |
| 17 | G1 | TIMEOUT | FALLBACK | 5430 | 5690 | 576bc3b9-e54d-47ca-9ac2-56a96bb17730 |
| 18 | S1 | 503 | ERROR | 1488 | — | 7dfbbdf4-b575-48b2-b6d9-fa421c7bd358 |
| 19 | G2 | Đạt | MODEL | 1891 | 2239 | 5675c6a1-df57-4c9e-ba75-e32bf800cc85 |
| 20 | S2 | TIMEOUT | ERROR | 5319 | — | 0e514509-7584-4d54-80ad-e03c92603201 |

## Giao diện và chuyển tài khoản

Ba kiểm thử đạt trong 12,982 giây trên A23, gồm hiển thị giao diện, mất mạng giả lập rồi phục hồi, và chuyển tài khoản không đọc chéo đơn hay ghi dữ liệu nghiệp vụ. Ảnh được dựng từ dữ liệu giả ở hai chiều rộng mô phỏng trên cùng thiết bị. Ảnh hết giờ minh họa trạng thái có thể thử lại. Ca mới về yêu cầu đang chờ kiểm tra trạng thái ViewModel, chưa đo thao tác chạm nút “Kiểm tra kết quả” hoặc chạy TalkBack thủ công.

| Cấu hình | Trống | Đang tải | Hết giờ | Kết quả |
|---|---|---|---|---|
| 360dp sáng | [Xem](dubai-360-light.png) | [Xem](dubai-360-light-loading.png) | [Xem](dubai-360-light-timeout.png) | [Xem](dubai-360-light-result.png) |
| 360dp tối | [Xem](dubai-360-dark.png) | [Xem](dubai-360-dark-loading.png) | [Xem](dubai-360-dark-timeout.png) | [Xem](dubai-360-dark-result.png) |
| 600dp sáng | [Xem](dubai-600-light.png) | [Xem](dubai-600-light-loading.png) | [Xem](dubai-600-light-timeout.png) | [Xem](dubai-600-light-result.png) |
| 600dp tối | [Xem](dubai-600-dark.png) | [Xem](dubai-600-dark-loading.png) | [Xem](dubai-600-dark-timeout.png) | [Xem](dubai-600-dark-result.png) |
