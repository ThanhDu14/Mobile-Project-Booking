# AI log — sửa câu hỏi phổ biến và gợi ý sân

- Ngày: 2026-12-05. Công cụ: OpenAI Codex. Nhánh: `feature/023-ai-chatbot`.
- Yêu cầu: rà câu hỏi phổ biến; “đề xuất 1 sân cho tôi đánh” đang không nhận phản hồi phù hợp.
- Nguyên nhân: thiếu các từ đồng nghĩa đề xuất/gợi ý/chọn/chơi cầu; query không bộ lọc trả navigation-only; canonicalizer bỏ số quận/ngày ISO; hội thoại tìm kiếm chưa nhận đủ các câu tiếp theo.
- Thay đổi: thêm routing và prompt cho recommendation, lịch đặt của mình và câu hướng dẫn; giữ q12/ngày/giờ/court đúng ngữ nghĩa. Gợi ý rõ xử lý trực tiếp, không dùng token model. Reader dùng dữ liệu ACTIVE thật từ 020, giới hạn150 candidates, trả đúng1–3 thẻ, giá tham khảo/đánh giá/nút xem cơ sở; không cam kết lịch trống. ID cơ sở đã gợi ý chỉ giữ tại thiết bị để loại khi hỏi “chỗ khác”.
- Sửa kèm: quota theo phiên tài khoản, không bị bỏ kết quả chỉ vì local request đổi revision; gom request usage đang chạy; phản hồi parse mới hơn thắng usage cũ. Vẫn chặn callback khác tài khoản.
- Kiểm thử trước sửa: bộ37 câu + canonicalizer ban đầu13 pass/25 fail; native test thiếu SearchOptions/Hints nên compile fail; test quota sau local suggestion fail. Sau sửa:101 Deno pass/4 test022 opt-in ignore,39 assistant +17 CourtSearch test pass, APK build thành công. Test fake không gọi provider thật.
- Thiết bị: cài cập nhật giữ đăng nhập. Câu ví dụ trả đúng một thẻ cơ sở có giá/đánh giá/nút, quota không giảm. “Có chỗ khác không?” không lỗi và không giảm quota. “Ở Quận12 nhé” qua Gemini, trả thẻ cơ sở Quận12 và giảm đúng một lượt. Không đặt/giữ chỗ/thanh toán/hủy đơn; không lưu screenshot hoặc thông tin đơn thật vào repo.
- Triển khai: cập nhật ai-search-parse và APK; không thêm key/provider/dependency, không đổi hạn mức, không deploy Rules hoặc index mới.
- Tài liệu: docs/qa/dubai-common-questions.md và fixture scripts/testdata/assistant/common-questions.json. Bộ37 là kiểm thử định tuyến và quy tắc, không tuyên bố37 ca đã được đánh giá bằng Gemini thật. DoD toàn feature023 vẫn còn các task gốc chưa làm.
