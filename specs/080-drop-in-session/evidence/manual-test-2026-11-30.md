# Kiểm thử thủ công spec 080 (2026-11-30)

Máy ảo Pixel_9_Pro (1280x2856, 480 dpi), app debug, Firebase Emulator `mobile-22e6c`. Báo cáo viết sau khi người kiểm thử trước hết giới hạn sử dụng; kết luận dựa trên việc xem lại từng ảnh trong `evidence/2026-11-30/`. Kịch bản nào không có ảnh chứng minh thì ghi "Chưa kiểm được".

| # | Kết quả | Quan sát | Ảnh |
|---|---|---|---|
| Q1 | Đạt | player1 mở "Vãng lai": chip "Quận 10" chọn sẵn, "10 buổi phù hợp · gần nhất trước", sắp theo giờ (30/11 12:29, 01/12 05:30, 01/12 18:00...). Buổi FULL có nhãn "Đã đủ người". Không thấy buổi quá khứ trong ảnh. Việc ẩn buổi bị hủy/cơ sở HIDDEN không thể thấy qua ảnh (cần đối chiếu dữ liệu). | Q1-01, Q1-02 |
| Q2 | Đạt | Lọc T7 05/12 + Tối + Trung bình + giá: còn 1 buổi (75.000 đ, 18:30-20:30, còn 2/12). Bỏ bớt chip: 7 buổi. Lọc ≤ 1.000 đ: màn trống "Không có buổi nào khớp bộ lọc" + nút "Bỏ bớt bộ lọc". | Q2-01..05 |
| Q3 | Đạt một phần | Có ảnh trước (còn 3) và sau (Chi tiết buổi "Còn 2 chỗ ... cập nhật trực tiếp"). Chỉ 1 máy, người B đăng ký bằng giả lập; không đo được thời gian ≤ 5 s. | Q3-01, Q3-02 |
| Q4 | Đạt | Đăng ký 2 người: ô số người tối đa 2 ("Buổi còn 2 chỗ, bạn chọn được tối đa 2 người"), vé hiện "Đăng ký thành công", QR nền trắng, mã DI-JD6GE4BM, 2 người, 120.000 đ, "Đã thanh toán". Dòng "Thanh toán giả lập" có ở màn xác nhận. Chưa có ảnh danh sách thấy buổi chuyển "Đã đủ người" sau đó. | Q4-01..03 |
| Q5 | Đạt một phần | Ngoại tuyến + xác nhận: snackbar "Không có kết nối mạng. Lựa chọn của bạn vẫn được giữ, hãy thử lại." + "Thử lại", số người vẫn 2. Không có ảnh/chứng cứ phần "bấm lại 3 lần, chỉ 1 đăng ký trên Emulator UI" (chỉ thấy vé cuối là 1 vé). | Q5-01, Q4-02 |
| Q6 | Chưa kiểm được | Không có ảnh chi tiết buổi đã đăng ký với nút "Xem vé của bạn". | không |
| Q7 | Chưa kiểm được | Không có ảnh mở vé offline sau khi đóng/mở app. | không |
| Q8 | Chưa kiểm được | Không có ảnh hủy buổi > 4 giờ (100%). Sheet 100% chỉ thấy ở Q13 (do sessionChanged). | không |
| Q9 | Đạt | Sheet "Không được hoàn tiền: Buổi bắt đầu sau chưa tới 4 giờ. Bạn vẫn có thể hủy..." với "Giữ lượt" / "Xác nhận hủy". Sau xác nhận: vé hiện "Lượt này không còn hiệu lực.", QR biến mất. | Q9-01, Q9-02 |
| Q10 | Đạt | owner1 mở buổi của cơ sở mình: không có nút "Đăng ký", thay bằng "Đây là buổi do bạn mở". | Q10-01 |
| Q11 | Đạt (sau khi sửa lỗi) | Lần đầu: bấm "Đánh giá buổi chơi" làm app crash `IllegalArgumentException: navigation destination writeReviewFragment not found` (Q11-01). Đã sửa trong nhánh (deep link `smashnow://review/write/session/{sessionId}`). Sau sửa: màn đánh giá mở, lưu 5/5/5, nút thành "Xem đánh giá của bạn", danh sách đánh giá cơ sở có nhãn "Buổi vãng lai". Do lead chạy lại. | Q11-01..03 |
| Q12 | Đạt | Tab "Đã qua": lượt REGISTERED quá giờ hiện "Không đến", không có nút đánh giá; lượt "Đã tham gia" có "Đánh giá buổi chơi". | Q12-01 |
| Q13 | Đạt | Sheet hủy: "Bạn được hoàn 100% (100.000 đ) - Chủ sân đã thay đổi buổi nên bạn được hoàn đủ dù hủy muộn." (buổi 15:00 hôm nay, còn < 4 giờ). Ảnh Q13-01 là vé với nhãn thay đổi. | Q13-01, Q13-02 |
| Q14 | Đạt | Khách (chưa đăng nhập) xem được danh sách + chi tiết; bấm "Đăng ký" chuyển tới đăng nhập; sau đăng nhập quay lại màn "Xác nhận đăng ký" đúng buổi 02/12 06:00. | Q14-01..04 |
| Q15 | Chưa kiểm được | Không có ảnh chế độ tối / w600dp cho 080. (081 M8 đã chụp tối + w600 cho màn hàng chờ, xem báo cáo 081.) | không |

## Lỗi
1. (Cao, đã sửa) Crash khi bấm "Đánh giá buổi chơi" ở "Lượt vãng lai của tôi" (Q11-01). Đã fix trong nhánh, Q11-02/03 xác nhận.

## Ghi chú
- Q1: giờ buổi "12:29-13:59" hôm nay là buổi đã bắt đầu nhưng chưa kết thúc, vẫn hiện (đúng).
- Cần người/máy thật: SC-001 (ảnh SC001 chỉ chứng minh tới được vé), SC-006, SC-008.
