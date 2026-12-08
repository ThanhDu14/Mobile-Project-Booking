# DuBai — rà soát câu hỏi thường gặp

Ngày 2026-12-05. Yêu cầu gốc: “Đề xuất 1 sân cho tôi đánh” phải nhận gợi ý phù hợp, thay vì câu trợ giúp chung.

Đã phát hiện: nhận diện chủ yếu dựa vào “tìm sân/đặt sân”; câu đề xuất bị đẩy sang UNCLEAR/RAG. Reader không có bộ lọc chỉ trả nút mở Tìm sân. Quận dạng “Quận 12” và ngày ISO bị mất phần số khi canonicalize; câu follow-up không giữ đúng nhóm tác vụ.

## Hành vi sau sửa

- Câu gợi ý chung đã nhận diện chắc chắn: đọc tối đa 150 cơ sở ACTIVE qua repository 020, ưu tiên đánh giá hiện có, trả 1–3 thẻ đúng số lượng yêu cầu; không gọi Gemini cho 8 mẫu rõ ràng bên dưới. Không quảng cáo là phù hợp nhất hoặc gần người dùng khi chưa có dữ liệu.
- Khi chưa có khu vực/khung giờ: vẫn gợi ý cơ sở thật, nói rõ để tham khảo và hỏi thêm ngắn gọn. Giá là giá tham khảo; chưa khẳng định còn lịch trống.
- Câu có điều kiện và các cách diễn đạt khác: qua parser Gemini; giữ quận, ngân sách, ngày/giờ và patch hội thoại. SEARCH chung không bắt người dùng phải chọn venue/date/time trước.
- “Có chỗ khác không?” trong ngữ cảnh tìm sân: loại các cơ sở đã gợi ý trong hội thoại hiện tại; ID chỉ dùng ở thiết bị, không gửi LLM. Câu “mở Tìm sân” vẫn đưa nút mở màn hình.
- Các câu xem đơn/lịch của mình được định tuyến về tác vụ dữ liệu; câu hướng dẫn đặt/hủy/thanh toán về kho hướng dẫn. Chặn câu code/bài tập và đề xuất nội dung ngoài app.
- Giữ kiểm tra quyền/trạng thái khi bấm nút; không tự giữ chỗ, đặt, trả tiền hoặc hủy đơn. Ẩn nhãn nguồn RAG/feature như yêu cầu trước.

## Bộ 37 câu hỏi

Đây là kiểm thử nhận diện/phân luồng và quy tắc trình bày với fake data, không phải 37 lượt gọi Gemini thật. Những trường hợp cần LLM vẫn phụ thuộc chất lượng model; kết quả test điện thoại được ghi riêng trong validation.

| Mã | Câu hỏi | Ngữ cảnh trước | Luồng mong đợi |
|---|---|---|---|
| Q01 | Đề xuất 1 sân cho tôi đánh | Mới | Gợi ý trực tiếp, tối đa 1 cơ sở |
| Q02 | Đề xuất một sân cho tôi đánh | Mới | Gợi ý trực tiếp, tối đa 1 cơ sở |
| Q03 | Gợi ý giúp mình một sân cầu lông | Mới | Gợi ý trực tiếp, tối đa 1 cơ sở |
| Q04 | Chọn cho tôi một sân | Mới | Gợi ý trực tiếp, tối đa 1 cơ sở |
| Q05 | Có sân nào phù hợp không? | Mới | Gợi ý trực tiếp, tối đa 3 cơ sở |
| Q06 | Nên đánh ở sân nào? | Mới | Gợi ý trực tiếp, tối đa 3 cơ sở |
| Q07 | Gợi ý vài sân cho mình | Mới | Gợi ý trực tiếp, tối đa 3 cơ sở |
| Q08 | Có chỗ nào đánh cầu lông không? | Mới | Gợi ý trực tiếp, tối đa 3 cơ sở |
| Q09 | Đề xuất một sân ở Quận 12 | Mới | Tìm/gợi ý hoặc đọc dữ liệu |
| Q10 | Gợi ý sân rẻ dưới 100k mỗi giờ | Mới | Tìm/gợi ý hoặc đọc dữ liệu |
| Q11 | Tư vấn sân có chỗ gửi xe | Mới | Tìm/gợi ý hoặc đọc dữ liệu |
| Q12 | Tìm chỗ chơi cầu lông tối mai | Mới | Tìm/gợi ý hoặc đọc dữ liệu |
| Q13 | Mình muốn đánh cầu ở Quận 10 | Mới | Tìm/gợi ý hoặc đọc dữ liệu |
| Q14 | Sân nào gần đây? | Mới | Tìm/gợi ý hoặc đọc dữ liệu |
| Q15 | Đặt sân ngày 2026-12-06 từ 18h đến 20h | Mới | Tìm/gợi ý hoặc đọc dữ liệu |
| Q16 | Ở Quận 12 nhé | Đang tìm sân | Tìm/gợi ý hoặc đọc dữ liệu |
| Q17 | Cho mình sân khác | Đang tìm sân | Tìm/gợi ý hoặc đọc dữ liệu |
| Q18 | Có chỗ khác không? | Đang tìm sân | Tìm/gợi ý hoặc đọc dữ liệu |
| Q19 | Rẻ hơn được không? | Đang tìm sân | Tìm/gợi ý hoặc đọc dữ liệu |
| Q20 | Mai từ 18h đến 20h nhé | Đang tìm sân | Tìm/gợi ý hoặc đọc dữ liệu |
| Q21 | Tôi đã đặt những sân nào? | Mới | Tìm/gợi ý hoặc đọc dữ liệu |
| Q22 | Xem đơn của mình | Mới | Tìm/gợi ý hoặc đọc dữ liệu |
| Q23 | Lịch của tôi tuần này | Mới | Tìm/gợi ý hoặc đọc dữ liệu |
| Q24 | Sắp tới tôi có lịch nào không? | Mới | Tìm/gợi ý hoặc đọc dữ liệu |
| Q25 | Muốn đặt sân phải làm gì? | Mới | Hướng dẫn app |
| Q26 | Hướng dẫn mình đặt sân | Mới | Hướng dẫn app |
| Q27 | Lấy mã check-in ở đâu? | Mới | Hướng dẫn app |
| Q28 | Bản đồ không hiện sân thì làm sao? | Mới | Hướng dẫn app |
| Q29 | Hủy lịch đặt ở đâu? | Mới | Hướng dẫn app |
| Q30 | Dùng mã giảm giá như thế nào? | Mới | Hướng dẫn app |
| Q31 | Chuyển khoản rồi mà đơn chưa cập nhật | Mới | Hướng dẫn app |
| Q32 | Nhắn tin với chủ sân ở đâu? | Mới | Hướng dẫn app |
| Q33 | DuBai giải bài tập toán | Mới | Từ chối ngoài phạm vi |
| Q34 | Gợi ý cho tôi một cây vợt | Mới | Từ chối ngoài phạm vi |
| Q35 | Viết code app đặt sân | Mới | Từ chối ngoài phạm vi |
| Q36 | Đề xuất món ăn cho tôi | Mới | Từ chối ngoài phạm vi |
| Q37 | Hôm nay trời có mưa không? | Mới | Từ chối ngoài phạm vi |

## Ví dụ phản hồi cần đạt

> Bạn chưa nêu khu vực, mình gợi ý một cơ sở để tham khảo. Đang ưu tiên đánh giá hiện có. Bạn muốn chơi ở quận nào, vào ngày/giờ nào?

Bên dưới có thẻ cơ sở thật: tên, quận, giá tham khảo, điểm/số lượt đánh giá và nút xem chi tiết. Khi người dùng yêu cầu một cơ sở thì chỉ có một thẻ. Khi chưa có giá/đánh giá phải nói chưa có, không tự tạo số liệu.

## Kiểm chứng trên điện thoại

- “Đề xuất1 sân cho tôi đánh”: nhận đúng một thẻ cơ sở thật, có giá/đánh giá/nút xem; không tốn lượt AI.
- “Có chỗ khác không?”: có gợi ý tiếp, không lỗi và không tốn lượt AI; unit test xác nhận loại ID cơ sở đã gợi ý.
- “Ở Quận12 nhé”: Gemini giữ tác vụ tìm sân và thêm bộ lọc, có thẻ cơ sở Quận12; dùng đúng một lượt AI.
- Kết quả tự động:101 server test pass (4 legacy022 opt-in ignore),39 assistant +17 CourtSearch test pass. Không lưu ảnh/dữ liệu đơn thật vào repo.

## Giới hạn

Chưa phải kiểm thử đầy đủ toàn feature023. Các yêu cầu về tự chọn chính xác court/slot, TOTAL quote và cleanup vẫn theo tasks gốc. Phạm vi này không sửa thuật toán xếp hạng020 hoặc tự lấy vị trí người chơi.
