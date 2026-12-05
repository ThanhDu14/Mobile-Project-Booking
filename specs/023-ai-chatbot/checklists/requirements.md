# Specification Quality Checklist: Trợ lý AI xuyên suốt SmashNow

**Purpose**: Rà soát độ đầy đủ của đặc tả trước bước lập kế hoạch.
**Created**: 2026-12-05
**Feature**: [spec.md](../spec.md)

## Content Quality

- [x] Không quy định ngôn ngữ, framework, API hoặc cấu trúc triển khai.
- [x] Tập trung vào nhu cầu và giá trị của người chơi.
- [x] Nội dung nghiệp vụ có thể đọc độc lập với mã nguồn.
- [x] Hoàn thành các phần bắt buộc của mẫu Spec Kit.

## Requirement Completeness

- [x] Không còn câu hỏi bắt buộc chưa giải quyết; các mặc định được công khai trong Assumptions.
- [x] Yêu cầu có thể kiểm tra, có giới hạn rõ ràng.
- [x] Tiêu chí thành công đo được.
- [x] Tiêu chí thành công không phụ thuộc công nghệ triển khai.
- [x] Có kịch bản nghiệm thu cho từng user story.
- [x] Có ngoại lệ về phân quyền, dữ liệu thiếu, thời gian, lỗi mạng và phản hồi cũ.
- [x] Phạm vi bản đầu và các phần ngoài phạm vi được ghi rõ.
- [x] Xác định phụ thuộc và giả định.

## Feature Readiness

- [x] FR-001–006 được kiểm tra qua US1, US5 và ngoại lệ hiển thị.
- [x] FR-007–009 được kiểm tra qua US2, gồm TOTAL trước voucher, route041 và ngoại lệ kết quả cũ.
- [x] FR-010–012 được kiểm tra qua US3, gồm phân trang và không cộng trùng lịch định kỳ.
- [x] FR-013–016 được kiểm tra qua US3/US4 và tình huống vượt quyền.
- [x] FR-017–022 được kiểm tra qua US5, giới hạn đầu vào và các tình huống lỗi/hết lượt.
- [x] FR-026–033 có hợp đồng guard/budget và ma trận 44 tình huống trong báo cáo clarify.
- [x] FR-023–025 được kiểm tra qua US2.9–12, ngoại lệ quyền và xung đột lựa chọn đang có.
- [x] Các luồng chính có tiêu chí đo tại SC-001–011; đây là mục tiêu nghiệm thu, chưa phải kết quả đã chạy.
- [x] Đã phân biệt 023 với tìm kiếm 022 và chat 091.

## Notes

Rà soát tài liệu hoàn tất; trạng thái spec vẫn là Draft để người dùng xem xét. Không chạy build hoặc test ứng dụng vì chưa có thay đổi mã thực thi. Không có `.specify/extensions.yml`, nên không có hook trước/sau specify cần chạy. Skill trong repo có dấu merge conflict ở các ví dụ cú pháp lệnh; phần yêu cầu chung nhất quán đã được áp dụng, không sửa skill trong phạm vi này.

### Điểm phải xử lý trong bước plan

- Constitution v1.2.0, bảng “AI Assistant (LLM)”, hiện giới hạn lời gọi ở `ai-search-parse`, đầu ra JSON theo schema và không gửi tên/email/điện thoại. Plan chọn tái sử dụng endpoint này với action parser riêng, giữ JSON intent/patch và không đưa dữ liệu nghiệp vụ sang AI; app dựng phản hồi theo mẫu. Vì vậy không cần sửa constitution cho thiết kế hiện tại. Endpoint LLM mới hoặc free-form answer vẫn cần amendment riêng.
- Giữ nguyên cấm AI tự ghi dữ liệu nghiệp vụ/đặt sân. Các hành động có thay đổi trạng thái vẫn dùng luồng nghiệp vụ hiện có và thao tác xác nhận của người dùng.
- Đối chiếu nguồn hướng dẫn với code hiện tại, đặc biệt thanh toán và voucher; không tái sử dụng nội dung ví giả lập cũ từ spec 022.
- Clarify đã chốt 20 lượt/ngày và lưu lịch sử cục bộ theo tài khoản có nút xóa; 5 lượt/phút, 1.000 ký tự và tra cứu 30 ngày là mặc định kỹ thuật. Plan ghi cấu hình ngân sách/model và release gate, chưa có cấu hình thật hoặc kết quả hiệu năng đã triển khai.

### Kết quả rà soát

- Bổ sung làm rõ đơn vị giá trước khi lọc, thời điểm kiểm tra, giới hạn tổng hợp khi tải chưa đầy đủ và cách xử lý số tiền định kỳ chưa phân bổ.
- Bổ sung chính sách icon cho màn hình nhạy cảm, vai trò chủ sân/admin và ngăn phản hồi cũ sau khi đổi tài khoản.
- Đã có plan và các tài liệu thiết kế; ràng buộc AI được giải quyết bằng kiến trúc tuân thủ, không thay constitution. Có thể chuyển sang speckit-tasks; capability model vẫn là release gate phải kiểm chứng.
- Bổ sung yêu cầu nút trực tiếp trong chat tới đúng cơ sở/sân con/ngày/giờ; ghi nhận khả thi và phần cần thay đổi trong [feasibility.md](../feasibility.md). Chọn trước toàn bộ slot sau kiểm tra không tạo hold, không đổi ngầm điều kiện và không thay lựa chọn đang có khi chưa hỏi người dùng.

### Sau remediation analyze

Đã bổ sung route041, tuple revision/currentRequestId, quy tắc config AND/min/fail-closed và TOTAL đúng court/window. Các yêu cầu đều có task/test tương ứng; xem [analysis-review.md](../analysis-review.md). Đây là rà soát thiết kế và độ phủ, không phải kết quả test ứng dụng.

### Làm rõ cache và history A4/A5

FR032 được đối chiếu với hai khóa identity/semantic và response envelope mới (T008/T012/T015/T017). FR017–018 có per-uid operation gate, clear barrier và kiểm thử ghi/xóa đồng thời (T062/T063/T066–069/T074). Checklist vẫn21/21 ở mức tài liệu; chưa có kết quả runtime.
