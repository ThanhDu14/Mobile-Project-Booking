# Mô hình dữ liệu và vòng đời

Mở rộng [mô hình 023](../023-ai-chatbot/data-model.md) tại chỗ. Không thêm bộ sưu tập hay cấp thêm quyền đọc cho ứng dụng.

## US1 — Lượt, ngân sách và chẩn đoán

- Lượt do người dùng sở hữu. Ràng buộc: **requestId và conversationId là UUID, contextRevision không âm, text từ 1 đến 1.000 ký tự Unicode**. Danh tính đến từ phiên đã xác thực. Cùng người và mã lượt chỉ có một lần phát sinh yêu cầu. Nội dung khác cùng mã trả xung đột. Không dùng mã lượt thô làm khóa tra cứu công khai.
- Giữ sổ lượt trong users/{uid}/assistantRequests/{requestId}. RECEIVED → RESERVED → COUNTING → COUNTED → DISPATCHED → kết quả cuối. Trả lời cố định hoặc trùng đã xử lý không đi qua sinh. Từ chối trước phát đi trả phần dành trước theo sổ. Sau phát đi vẫn tính lượt, nếu chưa rõ số token thì giữ mức dự phòng. Lệnh hoàn tất cũ không được ghi đè lượt đã kết thúc.
- Trần theo ngày Việt Nam: **20 lượt và 20.000 token cá nhân, 200 lượt và 200.000 token chung, tối đa 4.096 đầu vào và 384 đầu ra**. Dùng trần thấp hơn nếu cấu hình yêu cầu. Giao dịch rà đồng thời cả hai ngân sách. Giữ giới hạn tần suất, thời hạn sổ và quy trình xóa dữ liệu theo 023. Không thêm bản sao lịch sử.
- Sự kiện chẩn đoán tuân theo [hợp đồng đối chiếu](contracts/gemini.md#đối-chiếu-từng-lượt). Chỉ gồm mã ngẫu nhiên localId trên máy và supportId nếu có, kết quả hiển thị trên máy, mốc giờ, giai đoạn, loại lỗi, nguồn kết quả, thời lượng, số lần đếm và sinh, mức tiêu thụ nếu biết. Giai đoạn thuộc **AUTH, CONFIG, BUDGET, COUNT, GENERATE, VALIDATE hoặc READ**. Chỉ dùng nhật ký có giới hạn truy cập, không lưu thân yêu cầu, chuỗi lỗi tự do hoặc mã tài khoản. Giai đoạn READ trên máy chỉ dùng dấu vết thử nghiệm đã lọc.
- Trạng thái hiệu lực của 023 dựa trên assistantRuntime/config, cờ môi trường, phiên bản và kiểm chứng. Lỗi đã xác nhận → ngừng 023 → sửa → kiểm chứng thành công → người vận hành bật lại. Lỗi thoáng qua hay giới hạn cá nhân không ghi tắt toàn hệ thống. Kiểm tra lại phiên bản trước khi đổi trạng thái.

## US2 — Giao diện

Mỗi lần gửi có mã lượt, thế hệ phiên và mốc bắt đầu đơn điệu. Chờ → kết quả trực tiếp, kết quả Gemini đã xác minh, dự phòng hoặc hết hạn. **Hạn chờ 10.000 ms từ nhấn gửi** theo [hợp đồng thời gian](contracts/gemini.md#hạn-chờ-và-dự-phòng). Trạng thái cuối chỉ được xuất bản một lần. Khi đổi tài khoản, xóa chat hoặc đổi vai trò, bỏ mọi phản hồi cũ. Chỉ số lượt có thể đồng bộ riêng trong đúng phiên.

## US3 — Ngữ cảnh

Giữ bộ tiêu chí theo hội thoại và phiên. Gồm quận, cơ sở, sân, ngày tuyệt đối theo giờ Việt Nam, khung giờ, mức giá, tiện ích và lựa chọn trước. **priceUnit thuộc HOUR, TOTAL hoặc UNKNOWN, từ 1 đến 3 thẻ và tối đa 150 mã cơ sở loại trừ trên máy**. Lưu trên máy đơn vị VND và biên đóng đã chuẩn hóa theo [toán tử giá](contracts/player.md#so-sánh-giá). Không chuyển đổi lại khi kế thừa điều kiện. Chỉ cập nhật trường đã xác định, bỏ dữ liệu phụ thuộc khi đổi cơ sở, đặt lại khi đổi chủ đề. Không đưa ID riêng, vị trí hay lịch sử thô vào model.

## US4 — Thẻ và dữ liệu đọc

Thẻ có loại hành động ứng dụng cho phép, mã cơ sở hoặc mã đơn, thời điểm kiểm tra và thông tin hiển thị. Lựa chọn đề xuất có mã sân, ngày, giờ, giá tham khảo nếu có. **Giờ bắt đầu phải trước giờ kết thúc và tất cả slot thuộc cùng sân, cùng ngày**. Không coi thẻ là bằng chứng đã giữ chỗ. Đơn luôn đối chiếu chủ sở hữu hiện tại. Danh sách chưa đủ trang mang cờ complete=false.

## US5 — Hướng dẫn

Chủ đề và đoạn tài liệu có mã ổn định, phiên bản, nội dung công khai, nhóm diễn đạt và đích cho phép. **Tối đa 3 đoạn, từ 1 đến 3 mã bằng chứng thuộc các đoạn đã chọn khi trả lời bằng Gemini**. Đổi phiên bản kho hoặc quy tắc chuẩn hóa phải làm mất hiệu lực kết quả cũ. Không lưu kết quả đơn hoặc tình trạng sân trong cache hướng dẫn.
