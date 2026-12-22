# Nhóm 2 — Tìm kiếm sân

| Thuộc tính | Giá trị |
|---|---|
| Mã nhóm | `02` |
| Vai trò sử dụng | Người chơi |
| Thành viên phụ trách | A |
| App tham khảo | Alobo |
| Trạng thái | 🟨 Đang làm (020, 021, 022 có phần chính; 021 chờ thử trên máy) |
| Nhánh Git | `feature/020-021-022-complete` |
| Spec (Spec Kit) | [020 Tìm kiếm sân](../../../specs/020-court-search/spec.md) · [021 Bản đồ sân](../../../specs/021-court-map/spec.md) · [022 Tìm sân bằng AI](../../../specs/022-ai-court-search/spec.md) |

## Phạm vi chức năng

Lấy từ [Proposal](../../proposal/Proposal.html), mục 5.

Tình trạng ngày 2026-11-18 (chi tiết từng task: mục "Đối chiếu với code" trong tasks.md của 020 và 022).

- [x] Tìm theo tên sân, quận/huyện (020 US1)
- [x] Bộ lọc: khoảng giá, khung giờ còn trống, tiện ích (gửi xe, nước uống, phòng tắm, cho thuê vợt) (020 US2)
- [x] Tìm sân thông minh bằng AI (AI Assistant): nhập câu tự do hoặc giọng nói, tự trích xuất bộ lọc (quận, ngày/giờ, giá, tiện ích) (022 US1–US5); gợi ý nới điều kiện khi không có kết quả (022 US6); đề xuất theo đánh giá (022 US7)
- [x] Sắp xếp: gần nhất, giá, đánh giá (020 US3)
- [x] Gợi ý sân gần vị trí hiện tại (sắp xếp "Gần nhất" có khoảng cách, 020 US3)
- [x] Chế độ xem bản đồ: marker icon quả cầu lông, chạm vào marker để xem thẻ tóm tắt rồi vào chi tiết sân (021 US1–US4: cụm marker, vuốt thẻ, "Tìm ở khu vực này", "Vị trí của tôi", "Sân gần bạn", máy tính bảng hai cột; đã thử trên máy 2026-11-18)
- [x] Lưu lịch sử tìm kiếm (020 US4)

## Ảnh chụp tham khảo

Lưu ở [`screenshots/`](screenshots/) và đặt tên theo dạng `02_court-search_buocX_mo-ta.png`.

| Bước | Ảnh | Mô tả |
|---|---|---|
| 1 | | |

## Ghi chú thiết kế / quyết định

- Chi tiết thiết kế tính năng AI Assistant (workflow, JSON schema, chống prompt injection, xử lý câu lạc đề): xem tại [`docs/proposal/AI-feature.md`](../../proposal/AI-feature.md).

## Kiểm thử và minh chứng (Definition of Done)

- [ ] Có đủ các chức năng nhỏ ở trên và xử lý lỗi cơ bản
- [ ] AI trích xuất đúng bộ lọc trên bộ câu test mẫu và xử lý đúng các ngoại lệ (lạc đề, không rõ ý)
- [ ] Giao diện đúng thiết kế, hiển thị tốt trên ít nhất 2 kích thước màn hình
- [ ] Đã được review và merge vào `develop`
- [ ] Có kịch bản kiểm thử và ảnh/video minh chứng
- [ ] Có log AI (nếu dùng AI) trong [`docs/ai-log/`](../../ai-log/)

## Feature 023 — Trợ lý DuBai cho người chơi

Bản đầu đã tích hợp trên main. Xem [đặc tả](../../../specs/023-ai-chatbot/spec.md), [kế hoạch](../../../specs/023-ai-chatbot/plan.md), [điều hướng](../../../specs/023-ai-chatbot/contracts/navigation-and-ui.md), [công việc](../../../specs/023-ai-chatbot/tasks.md) và [kết quả kiểm chứng](../../../specs/023-ai-chatbot/validation.md).

[DuBai v2](../../../specs/121-dubai-ai-v2/spec.md) trên nhánh `feature/023-dubai-ai-v2` đã hoàn thiện [kế hoạch](../../../specs/121-dubai-ai-v2/plan.md), [danh sách công việc](../../../specs/121-dubai-ai-v2/tasks.md) và [hướng dẫn kiểm chứng](../../../specs/121-dubai-ai-v2/quickstart.md). Ngày 18/12/2026 đã triển khai riêng ai-search-parse v46, giữ nguyên cấu hình khóa. [Sáu câu kiểm tra trên Galaxy A54](../../../specs/121-dubai-ai-v2/validation.md#v46) gồm diễn giải thời lượng, hỏi lại giờ, đổi ngày, ưu tiên đánh giá, kiểm tra cơ sở thứ hai và yêu cầu đặt sân. Kết quả 80/80 câu người chơi, 40/40 câu ngoài phạm vi hoặc trộn ý và 30/30 hướng dẫn ngày 13/12 được tổng hợp từ nhiều lớp kiểm thử. Xem [lịch sử kiểm thử](../../../specs/121-dubai-ai-v2/validation.md).

### DuBai V2.1 trên nhánh phát triển

[Kiểm tra ngày 19/12](../../../specs/121-dubai-ai-v2/validation.md#v21-1912) xác nhận bốn phản hồi Gemini mới trên A54 với dữ liệu thử (T020). [T030](../../../specs/121-dubai-ai-v2/validation.md#t030-1912) đạt 21/21 ca dự phòng và 50/50 lượt Wi-Fi trên backend thử sau khi bổ sung bước chuẩn bị kết nối. Một phiên trước gặp lỗi 503 tại S2. Bản sửa chưa triển khai lên Supabase. Cần kiểm tra TalkBack, 4G và năm người mới. [PR #92](https://github.com/ThanhDu14/Mobile-Project-Booking/pull/92) đang chờ review. Chưa xác nhận sự cố trên hệ thống vận hành đã phục hồi.

DuBai có thể hỏi tiếp ngày, giờ và đơn vị giá, kiểm tra tổng tiền theo khung, so giá với một thẻ và đổi giờ 30 phút. Ví dụ, thử “Tìm sân Q12” → “Tối mai” → “6 tới 8” → “Sớm hơn 30 phút”. Nút **Kiểm tra kết quả** dùng lại mã của yêu cầu đang chờ. Hướng dẫn mới về đặt cố định, đánh giá và đặt lại đã có trong app. Ngày 19/12 đã triển khai `ai-search-parse` v47 và kiểm tra mã 20/20 tệp. Bản sửa S1 nằm ở Android. Xem [kịch bản và giới hạn kiểm chứng V2.1](../../../specs/121-dubai-ai-v2/validation.md#v21).

### DuBai V2.2 trên nhánh phát triển

- Khi chờ AI quá lâu hoặc mất mạng trong lúc gửi, chọn **Kiểm tra kết quả** sau khi có mạng. Nhập lại đúng câu đang chờ cũng chỉ tra cứu mã cũ. Cơ chế này áp dụng cho lượt hiện tại trong cùng phiên. Nếu không tìm thấy kết quả hoặc lượt đó đã thất bại, ứng dụng cảnh báo trước khi gửi một lượt mới.
- Thử “Muốn đánh cầu ở Quận 12, chỗ nào được đánh giá tốt nhỉ?”. Nếu Gemini hết giờ, DuBai dùng Tìm sân để xếp hạng trong Quận 12. Nếu chưa xác minh được quận hoặc chưa tải được dữ liệu, DuBai cho mở Tìm sân.
- Thử “Tìm sân Q12 có chỗ giữ xe, dưới 100k” rồi chọn “Mỗi giờ”. DuBai giữ quận, chỗ giữ xe và giới hạn dưới 100.000 đồng. “18h-20h, tổng dưới 300k” dùng ngân sách cả buổi.
- Với “Kiếm sân gần trường”, DuBai hỏi khu vực. Khi mở thẻ đặt sân có khung giờ, ứng dụng kiểm tra lại còn sân trống suốt khung giờ đó.

Xem [kết quả kiểm thử V2.2](../../../specs/121-dubai-ai-v2/validation.md#v22) và [đối chiếu ba vai trò](../../../specs/121-dubai-ai-v2/validation.md#net-roles-2212). Bản v47 tải về thiếu hai thao tác quản lý. Mã nhánh đã xử lý cả hai trên emulator, còn chờ triển khai và xác nhận vận hành.

### Kiểm tra T051 và T052

[Biên bản kỹ thuật](../../../specs/121-dubai-ai-v2/validation.md#t051-t052) · [Kết quả bộ 150 câu](../../../specs/121-dubai-ai-v2/evidence/v22/sc005.md) · [Phiếu cho năm người mới](../../../specs/121-dubai-ai-v2/evidence/v22/t051-nghiem-thu.html)

Nút mở sân có nhãn gồm thao tác và tên trên thẻ. Khi đang chờ, phím gửi không gửi thêm hoặc xóa phần đang soạn. Chưa nghiệm thu người dùng mới, TalkBack, tải qua 4G hay số bước đặt sân trọn luồng.
