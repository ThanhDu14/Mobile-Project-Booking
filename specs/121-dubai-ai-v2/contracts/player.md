# Hợp đồng giao diện người chơi

## US2 và US3 — Chọn cách xử lý

Kiểm tra phiên và phạm vi trước khi gửi. Khách chỉ dùng hướng dẫn. Ẩn trợ lý ở vai trò quản lý. Giữ giới hạn ngoài phạm vi của 023. Chỉ lấy phần liên quan nếu tách an toàn.

| Ví dụ | Kết quả khi dịch vụ hoạt động | Khi Gemini lỗi |
|---|---|---|
| “Đề xuất 1 sân cho tôi đánh” có hoặc không thêm “đi” | Một thẻ xếp theo đánh giá hiện có, xử lý trực tiếp | Giống khi hoạt động nếu có dữ liệu |
| “Tìm sân Quận 12 dưới 100k/giờ” | Lọc trực tiếp cả hai điều kiện, giá nhỏ hơn 100.000 | Cùng điều kiện, không tự bỏ giá |
| “Muốn đánh cầu ở Quận 12, chỗ nào được đánh giá tốt nhỉ?” | Xếp hạng theo đánh giá tại Quận 12 | Thử đọc dữ liệu Tìm sân đúng quận, cho mở Tìm sân nếu không xác định được quận hoặc đọc quá hạn |
| “Nay đánh đâu cho vui, ưu tiên chỗ được khen nhiều?” | Xếp hạng theo đánh giá với ngày hiện tại ở Việt Nam | Dùng Tìm sân với cùng ngày, không suy đoán còn chỗ |
| “Dưới 100k” | Hỏi lại đơn vị khi chưa rõ | Hỏi lại bằng lựa chọn có sẵn |
| “Sân 1 cơ sở A ngày 20/12/2026 từ 6h sáng đến 7h sáng còn trống không?” | Kiểm tra đầy đủ từng slot theo ngày hợp lệ | Cùng phép đọc khi có mạng |
| “Tôi đặt sân nào rồi?” | Đọc trực tiếp đơn cá nhân, nêu phạm vi | Cùng quyền và phạm vi |
| “Hướng dẫn check-in”, “Mở lịch đặt” | Hướng dẫn cố định hoặc mở đúng màn hình | Không gọi AI |
| “Rẻ hơn sân vừa rồi?” | Gemini diễn giải theo ngữ cảnh, so sánh trên máy cùng đơn vị | Giữ tiêu chí đã hiểu, hỏi lại nếu thiếu |
| “Giải bài tập” | Từ chối trước khi gọi model | Từ chối |

Không dựa riêng vào so khớp cả câu. Ưu tiên dữ liệu mới hợp lệ, hỏi lại khi mơ hồ. Tuân theo [hạn chờ và dự phòng](gemini.md#hạn-chờ-và-dự-phòng). Có đường đi thủ công cho mọi lỗi. Mất mạng chỉ dùng hướng dẫn sẵn hoặc mở chức năng có thể truy cập, không khẳng định giá và lịch trống.

### So sánh giá

Giá là số nguyên Long đơn vị VND. “Dưới X” dùng giá nhỏ hơn X, “tối đa X” dùng giá nhỏ hơn hoặc bằng X. “Trên X” dùng giá lớn hơn X, “từ X” dùng giá lớn hơn hoặc bằng X. Với miền tìm kiếm 020 dùng biên đóng, đổi biên mở thành X−1 hoặc X+1 trong phạm vi hợp lệ trước khi lọc. Không làm tròn theo bước giá lưu lịch sử. Biên vượt miền hoặc khoảng rỗng thì báo không có giá phù hợp, không tràn số hay bỏ bộ lọc. Lọc trước khi giới hạn số thẻ. Giữ toán tử khi xử lý trực tiếp, khi diễn giải bằng Gemini và khi đổi tiêu chí khác. Nếu không rõ toán tử hoặc đơn vị, hỏi lại.

| Giá theo giờ | Dưới 100k | Tối đa 100k | Trên 100k | Từ 100k |
|---|---|---|---|---|
| 99.999 | Có | Có | Không | Không |
| 100.000 | Không | Có | Không | Có |
| 100.001 | Không | Không | Có | Có |
| Chưa biết | Không | Không | Không | Không |

Không lấy giá theo giờ để kết luận tổng tiền cả buổi. Không đổi hành vi bộ lọc gốc 020.

## US4 — Bấm thẻ

Chỉ dùng danh sách hành động trong core/assistant. Kiểm tra lại phiên, chủ đơn hoặc cơ sở đang hoạt động, sân, toàn bộ khoảng giờ và báo giá. Thẻ thiếu mã sân hoặc trùng tên phải hỏi lại, không chọn theo tên gần đúng. Không tự ghi đè lựa chọn hay hủy giữ chỗ. Nếu có thay đổi báo người dùng chọn lại hoặc chấp thuận giá mới qua màn hình gốc. Điền sẵn chỉ là đề xuất trên lưới, không tạo giữ chỗ, đơn, thanh toán hoặc hủy. Từ chối phản hồi muộn khi chuyển phiên.

## US5 — Hướng dẫn

Tra cứu theo chủ đề và cách diễn đạt. Kiểm tra bằng chứng thuộc bộ đoạn vừa chọn, không hiển thị mã nguồn kỹ thuật. Chỉ mở màn hình được phép. Khi không có căn cứ, nói rõ thông tin chưa xác minh và gợi ý chức năng kiểm tra thay vì suy đoán chính sách.
