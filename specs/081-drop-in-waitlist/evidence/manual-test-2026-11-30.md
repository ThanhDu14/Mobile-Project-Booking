# Kiểm thử thủ công spec 081 (2026-11-30)

Máy ảo Pixel_9_Pro, app debug, Firebase Emulator + router. Chỉ 1 máy: "máy khác" giả lập bằng curl (không có ảnh cho các lần gọi curl). Kết luận dựa trên xem lại ảnh trong `evidence/2026-11-30/`.

| # | Kết quả | Quan sát | Ảnh |
|---|---|---|---|
| M1 | Đạt (giả lập một phần) | Màn "Vào hàng chờ": "Đã đủ người · 0 người đang chờ", ghi chú "Chưa giữ chỗ, chưa thanh toán...", "Số tiền sẽ ghi nhận khi được nhận: 60.000 đ". Sau vào hàng chờ: "Vị trí 1 / 3" (tự cập nhật khi người khác vào), nút "Rời hàng chờ". | M1-01..04 |
| M2 | Đạt (giả lập một phần) | Sau khi một người phía trước rời: màn "Lượt chờ" đổi "Vị trí 1 / 2". | M2-01 |
| M3 | Đạt (giả lập một phần) | Sau khi một lượt đăng ký hủy: vé "Được nhận từ hàng chờ", QR, 1 người, 60.000 đ, "Đã thanh toán". Thông báo đẩy không kiểm được (cần FCM thật). | M3-01 |
| M4 | Đạt | Lượt chờ ở buổi trùng giờ tự rời: tab "Đã qua" hiện "Đã rời hàng chờ (trùng giờ)"; tab "Sắp tới (2)" gồm "Đang chờ - vị trí 1" và "Đã đăng ký · 1 người · Được nhận từ hàng chờ". | M4-01, M4-02 |
| M5 | Chưa kiểm được | Cả hai ảnh (12:17, 12:18) chỉ cho thấy người chơi VẪN "Bạn đang ở vị trí thứ 1" và nút "Xem lượt chờ" - chưa thấy hàng chờ đóng ("Còn 0 chỗ"). Không có ảnh chứng minh `dropin-close` đã chạy hay màn kết quả "Không được nhận chỗ". Buổi W3 đã kết thúc lúc 14:29 nên không chạy lại được. Báo cáo 19/11 đã kiểm bằng cron thủ công. | M5-01 (x2) |
| M6 | Đạt | Buổi còn 8 chỗ: chỉ có nút "Đăng ký", không có "Vào hàng chờ". | M6-01 |
| M7 | Đạt | Màn "Vào hàng chờ" 2 người, bật máy bay, bấm xác nhận: snackbar "Không có kết nối mạng. Lựa chọn của bạn vẫn được giữ, hãy thử lại." + "Thử lại", số người vẫn 2; có thêm cảnh báo trùng giờ. Online bấm lại: "Vị trí 1 / 1", 2 người, 140.000 đ. | M7-01..03 |
| M8 | Đạt | Chế độ tối và w600dp: màn "Lượt chờ" căn giữa, đọc được, không vỡ. Đã xem ảnh tối w600 màn Lượt chờ; (ảnh vào hàng chờ / chi tiết / xác nhận w600 có tên tương ứng). | M8-01..04 |

## T050 (4 trạng thái)
| Hạng mục | Kết quả | Ghi chú |
|---|---|---|
| Content | Đạt | M1-M7. |
| Empty | Đạt | Sau rời: "Bạn đã rời hàng chờ. Không có khoản nào bị trừ." + "Tìm buổi khác"; chi tiết buổi không có ai chờ. |
| Error + "Thử lại" | Chưa kiểm được trên máy ảo | Chỉ có Thử lại của lỗi mạng khi xác nhận (M7). |
| Loading | Chưa kiểm được | Quá nhanh để chụp. |
| Offline | Đạt | M7, không crash. |
| Tối / w600dp | Đạt | M8. |
| Vùng chạm ≥ 48dp | Chưa kiểm được lần này | Báo cáo 19/11 đã đo. |

## Lỗi
Không phát hiện lỗi mới trong ảnh. Các lỗi nhỏ ghi ở báo cáo 19/11 (thẻ "Đang chờ - vị trí N" không realtime, ...) chưa kiểm lại lần này.

## Cần người/máy thật
SC-006, thông báo FCM (M3, M5).
