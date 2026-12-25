# Kiểm tra T052 trên Galaxy A54 · 25/12/2026

Nhánh `feature/023-dubai-v2.3`, gốc `a4dda8f8` cùng các thay đổi V2.3 tại máy. Samsung SM-A546E, Android 14 (API 34), 1.080 × 2.340 px, 450 dpi. Dùng APK kiểm thử riêng. Giữ nguyên ứng dụng chính và tài khoản trên điện thoại.

## Cách đo SC-004

- [Quy trình Wi-Fi](../../../quickstart.md#6-mẫu-đo-sc-004). Điện thoại dùng `wlan0` tới máy tính trong cùng mạng nội bộ qua HTTPS với chứng chỉ riêng của từng phiên. ADB qua USB dùng để điều khiển và lấy chỉ số. Không chuyển tiếp lưu lượng bằng ADB reverse. Chỉ nhận kết nối từ máy thử.
- Handler chạy tại máy với Auth và Firestore Emulator của `demo-smashnow`, hai tài khoản thử, dữ liệu sân giả và Gemini 3.5 Flash Lite thật. Không gửi thông tin người dùng, không tạo đơn hoặc giữ chỗ. Đây là đo trên điện thoại với backend thử, chưa phản ánh độ trễ qua Supabase production.
- Cơ cấu cố định gồm 15 câu trực tiếp, 5 câu nối tiếp, 10 ca mô phỏng dịch vụ bị tắt và 20 lượt yêu cầu sinh mới. Bốn câu G1, S1, G2, S2 lặp lại năm vòng với khoảng nghỉ 61 giây sau lượt Gemini thứ 10. Đo từ lúc nhấn gửi đến khi có khung hình cuối trong Activity thử. Thời gian này không đo thao tác nhập hay chuyển Fragment.
- Mỗi lượt cần đúng nguồn, đúng nội dung hoặc thẻ và thời gian tối đa 10.000 ms. Câu bắt buộc dùng Gemini cần đúng một COUNT, một GENERATE, VALIDATE và hiển thị MODEL. Ghi riêng lượt trượt dù dự phòng đúng. Đối chiếu PID, mã lượt, mã hỗ trợ, loại kết nối và thứ tự từng đợt.

## Kết quả theo đợt

[Đợt 1](wifi-1.md) đạt **49/50 đúng nguồn**, 50/50 trong hạn. G2 gặp HTTP 503 ở lượt 33, hiển thị đúng hướng dẫn dự phòng sau 3.719 ms. Đã giữ nguyên đợt trượt. Sau khi 17 lượt còn lại sinh mới thành công, chờ hơn một phút rồi đo lại toàn bộ với cùng cặp APK, backend, bộ câu và ngưỡng. Không đổi khóa, không nới hạn mức và không ghép các lần đo.

[Đợt 2](wifi-2.md) **đạt SC-004 với 50/50 lượt**. Trong 20 lượt Gemini có đúng 20 COUNT, 20 GENERATE, tất cả đều qua VALIDATE và hiển thị MODEL. Không có lượt đọc cache hoặc dùng dự phòng thay cho Gemini. Mười lượt dự phòng chủ động không gọi mô hình. Hai đợt có tổng cộng 40 mã hỗ trợ riêng biệt.

| Nhóm | Đúng nguồn | Nhỏ nhất (ms) | Trung vị (ms) | Lớn nhất (ms) |
|---|---:|---:|---:|---:|
| Trực tiếp | 15/15 | 82 | 109 | 208 |
| Nối tiếp | 5/5 | 90 | 124 | 136 |
| Dự phòng chủ động | 10/10 | 78 | 126,5 | 197 |
| Hướng dẫn qua Gemini | 10/10 | 1.435 | 1.710,5 | 2.789 |
| Tìm sân qua Gemini | 10/10 | 1.224 | 1.814,5 | 3.193 |

Trung vị 20 lượt Gemini là 1.788,5 ms. Trong toàn bộ 50 lượt, trung vị là 143,5 ms và phân vị 95 là 2.868 ms (vị trí 48 khi xếp tăng dần). Số đo của khung hình đã bao gồm thời gian handler. Không cộng các cột thời gian với nhau.

Đã đối chiếu thêm kết quả JVM của `AssistantViewModelGuideTest` tại 9.999, 10.000 và 10.001 ms. Khi hết hạn, trạng thái đã kết thúc và số lần phân tích vẫn là một. Có kiểm tra riêng lỗi sớm, mất phản hồi, gửi trùng, hoàn thành muộn và phục hồi bằng mã yêu cầu cũ.

### Đối chiếu môi trường

- Giờ Việt Nam ngày 25/12/2026, đợt 1 từ 01:55 đến 01:58, đợt 2 từ 01:59 đến 02:02. Tương ứng 18:55–18:58 và 18:59–19:02 UTC ngày 24/12/2026. Đây là thời gian chạy thử, không dùng để quy kết sự cố production.
- Nhiệt độ do cảm biến bề mặt báo ban đầu là 42,7 °C, Android báo mức 3. Bắt đầu kiểm tra khi máy xuống mức 2. Không can thiệp giới hạn nhiệt. Đã gỡ hai gói thử và kiểm tra đường dẫn ứng dụng cài sẵn không đổi.
- SHA-256 của APK ứng dụng thử là `1366b78e517ddd23b2c6182404308cd5163ff9b5260da9c79f04f2307f501d48`. APK instrumentation là `5d33c29b4fa930f9a413bbddbd9a85cad5cbc8fcac1ad14692c46cf872c75f76`. Cặp APK này được dựng trong thư mục tạm riêng.

## Bổ sung cho T051

Lệnh `dubai-device.sh t051` trên cùng điện thoại đạt 7/7 trong 8,723 giây. Cả 16 ảnh trên dữ liệu giả giống từng byte với [bộ ảnh A54 đã lưu](../../v21/a54/README.md). Gồm hai cỡ bố cục 360dp và 600dp, hai chế độ sáng và tối và bốn trạng thái giao diện. Hai cỡ bố cục được dựng trong bài thử, không thay đổi kích thước vật lý của điện thoại.

Với bàn phím hệ thống đang mở ở cấu hình thực của điện thoại, cạnh trên bàn phím ở y = 1.332 px. Ô nhập, nút gửi và nút mở lưới cách bàn phím lần lượt 34, 45 và 465 px. Nút trên thẻ cao 135 px, tương đương 48dp. Từ gửi tới khi nút thẻ ổn định là 196 ms. Bài thử xác nhận lệnh điều hướng đúng cơ sở, sân, ngày và giờ. Chưa đo danh sách và lưới qua 4G, số bước trọn luồng, nghe TalkBack hoặc quan sát người mới.

## Hồi quy trước và sau đo

Trên cùng mã nguồn, trước và sau các bài thử điện thoại, `ai-search-parse` đạt 195/195 ca mỗi lần với Firebase Auth và Firestore Emulator. Hai tệp XML có cùng danh sách kiểm thử, không lỗi hoặc bỏ qua, gồm 18 ca `handler.test.ts` của 022. Đã đối chiếu lại [SC-005](../sc005-final.md) bằng XML của cả hai lần cùng bộ JVM và mẫu 42 lượt đã lưu. Hai báo cáo trùng khớp. Không gọi lại 150 câu.

[Biên bản SC-001 đến SC-007](../acceptance.md) · [Trạng thái T052](../../../validation.md#t052-a54-v23)
