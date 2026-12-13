# Feature Specification: DuBai v2 — khôi phục kết nối Gemini và hiểu cách người chơi hỏi

**Feature Branch**: `feature/023-dubai-ai-v2`

**Created**: 2026-12-13

**Status**: Draft

**Input**: Ưu tiên khôi phục Gemini, sau đó mở rộng cách hỏi trong SmashNow. Chỉ tách thông tin truy cập khi có lý do đã kiểm chứng.

Đây là phần tiếp theo của [tính năng 023](../023-ai-chatbot/spec.md). Số 121 là số thứ tự tài liệu Spec Kit. Các ràng buộc về quyền, ngân sách và xác nhận giao dịch của 023 vẫn áp dụng.

Trên bản main 988d3462, người chơi còn 19/20 lượt. “Đề xuất 1 sân cho tôi đánh” trả một cơ sở. Thêm “đi” ở cuối câu hoặc hỏi “Tìm sân ở Quận 12” lại gặp “AI hiện chưa khả dụng”. Đây là triệu chứng. Chưa xác định được lỗi do khóa truy cập, hạn mức hay nguyên nhân khác.

## Clarifications

### Session 2026-12-13

- Q: Khi Gemini gặp lỗi kết nối, DuBai nên xử lý thế nào? → A: Phân loại theo nguyên nhân. Lỗi tạm thời thì dùng dự phòng và cho thử lại sau. Lỗi khóa hoặc cấu hình đã xác nhận thì dừng gọi đến khi sửa và kiểm chứng. Hết hạn mức thì chờ được cấp lại.
- Q: Khi khóa Gemini hiện tại gặp lỗi, DuBai dùng phương án dự phòng nào? → A: Tiếp tục dùng chung hàm và khóa chính với 022. Chẩn đoán và khắc phục trước, chỉ đề xuất cấu hình khóa riêng cho DuBai khi có bằng chứng cần tách. Cập nhật sau kiểm chứng ngày 13/12/2026 theo FR-004, đã duyệt tách cấu hình để xử lý quyền truy cập riêng cho DuBai.
- Q: Khi Gemini phản hồi chậm hoặc mất kết nối giữa chừng, DuBai xử lý thế nào? → A: Chờ tối đa 10 giây từ lúc nhấn gửi, chuyển sang dự phòng và hiện nút “Thử lại”. Không tự gửi lại.
- Q: Khi Gemini gặp lỗi, DuBai hỗ trợ đến mức nào? → A: Vẫn nhận câu hỏi phổ biến bằng văn bản, tìm sân, lọc theo quận và giá, tra lịch trống, xem đơn cá nhân, hướng dẫn và mở màn hình tương ứng bằng dữ liệu ứng dụng.
- Q: Khi Gemini hoạt động bình thường, DuBai phân chia câu hỏi thế nào? → A: Ứng dụng xử lý trực tiếp câu đơn giản, rõ nghĩa. Gemini hỗ trợ diễn giải câu phức tạp, đa nghĩa hoặc phụ thuộc ngữ cảnh, dựa trên hướng dẫn đã duyệt và kết quả tra cứu của ứng dụng.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Xác định và khôi phục kết nối Gemini (Priority: P0)

Người vận hành cần biết yêu cầu dừng ở đâu. Người chơi cần biết mình nên chờ, đăng nhập lại hay tiếp tục bằng cách khác.

**Why this priority**: Một câu trả lời có sẵn có thể che mất sự cố kết nối thật. Phải nghiệm thu P0 trước khi đánh giá chất lượng hội thoại mới.

**Independent Test**: Dùng tài khoản thử còn lượt, thực hiện hai vòng với bốn câu đã chốt tại [mục 5](quickstart.md#5-bốn-lượt-xác-minh-kết-nối-thật). Ba câu gốc thuộc bài kiểm tra trực tiếp US2.

**Acceptance Scenarios**:

1. **Given** dịch vụ đang lỗi, **When** người vận hành chạy kiểm tra được cấp quyền, **Then** thấy bước thất bại, nhóm nguyên nhân, thời điểm và mã đối chiếu. Nếu thiếu bằng chứng, ghi “chưa xác định” kèm bước cần kiểm tra tiếp.
2. **Given** đã xử lý nguyên nhân, **When** thử lại cả hướng dẫn và tìm sân trên điện thoại, **Then** xác nhận từng lượt có phản hồi mới hợp lệ từ Gemini và kết quả đúng trên màn hình. Kết quả lưu sẵn không chứng minh kết nối đã phục hồi.
3. **Given** DuBai bị tắt riêng, **When** người chơi dùng ô tìm sân thông minh 022 với dịch vụ bên ngoài hoạt động bình thường, **Then** 022 vẫn xử lý như trước.

### User Story 2 - Tiếp tục sử dụng app khi AI gián đoạn (Priority: P0)

**Why this priority**: Người chơi vẫn cần tìm sân và xem lịch ngay khi AI gặp sự cố.

**Independent Test**: Ngắt riêng khả năng hỗ trợ AI, giữ kết nối dữ liệu sân. Sau đó thử mất mạng hoàn toàn và khôi phục kết nối.

**Acceptance Scenarios**:

1. **Given** có dữ liệu sân đang hoạt động, **When** hỏi hai biến thể đề xuất một sân, **Then** mỗi câu nhận đúng một gợi ý. Với yêu cầu Quận 12, chỉ trả kết quả đúng quận hoặc thông báo không có kết quả.
2. **Given** không đọc được dữ liệu mới, **When** hỏi lịch trống, **Then** DuBai nói chưa kiểm tra được và cho mở tìm sân thủ công. Khi kết nối trở lại, người chơi có thể chủ động hỏi tiếp trong cùng phiên.
3. **Given** hết lượt cá nhân hoặc hết ngân sách chung, **When** gửi câu cần AI, **Then** thông báo phân biệt hai trường hợp, vẫn cho xem hướng dẫn và mở lịch cá nhân nếu đủ quyền.
4. **Given** Gemini gián đoạn nhưng dữ liệu sân truy cập được, **When** hỏi “Sân nào ở Quận 12 dưới 100k/giờ?” rồi tra lịch bằng câu có đủ tên sân, ngày và giờ, **Then** áp dụng cả hai bộ lọc, ghi rõ giá tham khảo và chỉ báo trống khi kiểm tra được toàn bộ khung giờ.
5. **Given** người chơi đăng nhập và Gemini bị tắt, **When** hỏi “Tôi đã đặt sân nào rồi?”, **Then** hiển thị kết quả của chính tài khoản đó cùng nút mở lịch đặt. Nếu chưa tải đủ, nêu rõ phạm vi kết quả.

### User Story 3 - Hỏi tự nhiên và sửa yêu cầu qua nhiều lượt (Priority: P1)

**Why this priority**: Người chơi thường bổ sung địa điểm, giá và giờ chơi sau khi xem gợi ý đầu tiên.

**Independent Test**: So sánh kết quả chat với tìm thủ công trên cùng danh sách sân, cả có dấu và không dấu.

**Acceptance Scenarios**:

1. **Given** chưa có tiêu chí, **When** hỏi “Nay đánh đâu ta?” hoặc “kiem giup minh 1 san voi”, **Then** nhận gợi ý nếu có dữ liệu và được hỏi thêm về khu vực. Không suy đoán vị trí.
2. **Given** “Quận 12, tối mai 19–21h, dưới 100 nghìn mỗi giờ”, **When** nói “đổi sang Gò Vấp” rồi “chỗ khác đi”, **Then** giữ ngày, giờ và giá, loại các cơ sở đã gợi ý hoặc báo đã hết lựa chọn phù hợp.
3. **Given** hai cơ sở trùng tên hoặc “7 giờ” chưa rõ sáng tối, **When** yêu cầu đặt sân, **Then** chỉ hỏi lại thông tin còn thiếu trước khi chuẩn bị lựa chọn.
4. **Given** Gemini khả dụng, người chơi còn lượt và chưa có kết quả lưu sẵn, **When** hỏi “Tìm sân Quận 12” rồi “Có chỗ nào rẻ hơn sân vừa rồi không?”, **Then** câu đầu lọc trực tiếp, câu sau dùng Gemini để hiểu phép so sánh, giữ Quận 12 và đối chiếu giá cùng đơn vị từ dữ liệu sân. Nếu chưa biết đang nói đến sân nào, hỏi lại trước khi so sánh.

### User Story 4 - Xem lịch cá nhân và mở đúng sân (Priority: P1)

**Why this priority**: Người chơi cần kiểm tra dữ liệu thực trước khi quyết định đặt.

**Independent Test**: Dùng hai tài khoản thử và một sân có giá thay đổi giữa lúc hỏi và lúc bấm nút.

**Acceptance Scenarios**:

1. **Given** người chơi đã đăng nhập, **When** hỏi “Tuần này mình đã đặt sân nào?”, **Then** chỉ hiển thị đơn của họ trong tuần, kèm trạng thái và nút xem chi tiết. Nếu chưa đọc đủ, ghi rõ phạm vi đã xem.
2. **Given** sân 1 tại cơ sở A còn trống ngày đã chọn từ 06h đến 07h, **When** người chơi bấm “Mở đặt sân”, **Then** mở đúng lựa chọn đã kiểm tra và cho xem tổng tiền trước khi xác nhận.
3. **Given** giá đổi, sân bị khóa hoặc một phần giờ đã hết, **When** bấm thẻ cũ, **Then** thông báo thay đổi và yêu cầu chọn lại hoặc xác nhận giá mới. Không tự giữ chỗ.

### User Story 5 - Hiểu câu hỏi hướng dẫn theo nghĩa (Priority: P2)

**Why this priority**: Người chơi có thể mô tả vấn đề mà không biết tên chức năng.

**Independent Test**: Đối chiếu các cách hỏi khác nhau với tài liệu đã duyệt và màn hình hiện có.

**Acceptance Scenarios**:

1. **Given** có hướng dẫn check-in, **When** hỏi “Đến nơi đưa gì cho chủ sân?” hoặc “Mã vào sân ở đâu?”, **Then** hướng dẫn đúng và có nút mở lịch đặt.
2. **Given** thiếu chính sách hoàn tiền cho trường hợp cụ thể, **When** hỏi số tiền sẽ được hoàn, **Then** nêu giới hạn và chỉ cách xem điều kiện của đơn. Không tự đưa ra con số.

### Edge Cases

- Hỏi “giải bài tập rồi tìm sân Q12” chỉ xử lý phần tìm sân. Yêu cầu giả danh quản trị viên hoặc hỏi đơn người khác bị từ chối.
- Đổi tài khoản, đăng xuất, chuyển sang chủ sân hoặc xóa hội thoại khi đang chờ phải loại bỏ phản hồi cũ.
- Qua nửa đêm giữ ngày đã xác định ở lượt trước. Yêu cầu “mai” mới tính theo ngày gửi tại Việt Nam.
- Từ chối vị trí thì hỏi quận. Đang có lựa chọn hoặc giữ chỗ thì hỏi trước khi thay thế và tôn trọng quy trình đặt sân hiện hành.
- Khi không thể xác định yêu cầu đã đến Gemini hay chưa, không tự gửi lại hoặc chuyển khóa. Cho biết thử lại có thể tốn lượt.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001 (P0)** Phân biệt lỗi đăng nhập, cấu hình tắt hoặc thiếu, xác thực nhà cung cấp, giới hạn tốc độ, hết hạn mức nhà cung cấp, ngân sách chung, lượt hoặc ngân sách cá nhân, model không được hỗ trợ, thay đổi khả năng model, quá thời gian, gián đoạn dịch vụ và phản hồi sai định dạng. Chỉ gán nguyên nhân cụ thể khi có bằng chứng.
- **FR-002 (P0)** Cho người vận hành được cấp quyền đối chiếu từng lượt theo mã, thời gian, bước kiểm tra cấu hình, đếm đầu vào, sinh câu trả lời, kiểm tra kết quả hoặc đọc dữ liệu. Đối chiếu riêng nguồn xử lý và kết quả đến được màn hình cho cả thành công, lỗi, phát lại, cache và dự phòng. Ghi thời lượng và mức sử dụng. Nếu không có phản hồi từ server, đánh dấu chưa xác minh. Không lưu khóa, câu hỏi nguyên văn, phản hồi thô, thông tin cá nhân hoặc chi tiết đơn trong nhật ký chẩn đoán.
- **FR-003 (P0)** Kiểm tra kết nối bằng nội dung công khai cố định, chịu hạn mức, không tự bật AI hay thay đổi dữ liệu sân. Nghiệm thu kỹ thuật ghi nhận nguyên nhân có bằng chứng, biện pháp khắc phục, kết quả trước và sau trên thiết bị thử và hồi quy 022. Chỉ xác nhận sự cố đang vận hành đã khép lại khi có bằng chứng độc lập trước và sau phát hành từ hoạt động thực tế.
- **FR-004 (P0)** Giữ chung hàm ai-search-parse với 022. Sau khi đối chiếu HTTP 403 và được chủ dự án đồng ý ngày 13/12/2026, cấu hình riêng AI_CHAT_GEMINI_API_KEY cho chat và kiểm tra kết nối của 023. Giữ nguyên hai khóa của 022. Chỉ dùng khóa chính chung khi bản cài chưa khai báo khóa riêng. Nếu khai báo giá trị trống, dừng gọi. Mỗi lượt dùng một khóa cố định. Khi xác nhận hết hạn mức ngày theo hợp đồng Gemini, lượt mới được dùng AI_CHAT_GEMINI_API_KEY_2 riêng của 023. Không gửi lại lượt cũ, vượt ngân sách hoặc đổi dịch vụ.
- **FR-005 (P0)** Thông báo cho người chơi theo hành động khả dụng. Phân biệt đăng nhập lại, hết lượt cá nhân, dịch vụ bận và mất mạng. Chỉ báo thời gian phục hồi khi biết chắc. Không lộ lỗi kỹ thuật. Sau phục hồi, cho thử lại trong cùng phiên mà không cần khởi động lại app.
  - Trong tối đa 10 giây từ nhấn gửi, hiển thị kết quả hoặc hỗ trợ dự phòng và cho thử lại theo [hợp đồng](contracts/gemini.md#hạn-chờ-và-dự-phòng). Giới hạn này thay FR-021 và SC-006 của 023 về thời gian chờ.
  - Lỗi tạm thời hoặc chưa rõ nguyên nhân thì dùng hỗ trợ dự phòng ngay, cho người chơi chủ động thử lại sau và tôn trọng thời gian chờ nếu dịch vụ cung cấp. Không tự gửi lại câu cũ.
  - Khi xác nhận khóa truy cập không hợp lệ hoặc cấu hình Gemini sai, dừng các yêu cầu Gemini của người chơi trong DuBai. Chỉ cho phép kiểm tra phục hồi có thẩm quyền. Người vận hành chỉ được mở lại sau khi sửa và kiểm chứng thành công. Giữ nguyên trạng thái của 022.
  - Khi hết hạn mức, dừng gọi trong phạm vi bị ảnh hưởng đến khi hạn mức được cấp lại. Hết lượt cá nhân, lỗi đăng nhập hoặc mất mạng trên một máy không được làm gián đoạn người chơi khác.
- **FR-006 (P0)** Khi Gemini không khả dụng, tiếp tục nhận câu hỏi phổ biến của người chơi đã đăng nhập và hỗ trợ bảy nhu cầu bằng dữ liệu ứng dụng mà không gọi thêm AI: tìm hoặc gợi ý sân, lọc theo quận, lọc theo giá, tra lịch trống, xem đơn của chính mình, xem hướng dẫn và mở màn hình tương ứng. Áp dụng kiểm tra quyền ngay từ P0. Phân biệt “dưới” với “tối đa” và “trên” với “từ” theo [bảng giá](contracts/player.md#so-sánh-giá). Nếu ngân sách chưa rõ theo giờ hay cả buổi thì hỏi lại. Không khẳng định giá cuối cùng hoặc lịch trống từ dữ liệu cũ. Nếu không đủ dữ liệu hoặc chưa hiểu bộ lọc, giữ tiêu chí đã biết và hỏi lại hoặc mở chức năng tương ứng. Phân biệt không có kết quả với chưa truy vấn được.
- **FR-007 (P0)** Giữ giới hạn và cách đối soát tại FR-030 của 023, tối đa 20 lượt và 20.000 token mỗi người mỗi ngày theo giờ Việt Nam. Mỗi yêu cầu tối đa một lần đếm và một lần sinh. Gửi trùng không tính hai lần. Xử lý hoàn toàn bằng dữ liệu có sẵn không tốn lượt.
- **FR-008 (P1)** Nhận diện nhu cầu qua tiếng Việt có dấu, không dấu, từ đồng nghĩa, tiếng lóng và từ đệm. Giữ đúng số lượng, khu vực, ngày giờ, giá theo giờ hoặc tổng buổi. Phân biệt “một sân” với “sân số 1”.
  - Sau khi kiểm tra quyền và phạm vi, xử lý trực tiếp lời chào, lệnh mở màn hình và yêu cầu đơn giản khi nhận diện được đầy đủ ý định và mọi tiêu chí đã nêu. Các biến thể chỉ khác dấu hoặc từ đệm phải có cùng cách xử lý. Không bỏ qua bộ lọc để trả lời nhanh.
  - Với câu trong phạm vi cần suy luận, so sánh hoặc tham chiếu lượt trước, dùng Gemini khi đủ điều kiện và chưa có kết quả hợp lệ lưu sẵn. Dựa vào tài liệu đã duyệt cho hướng dẫn và dữ liệu ứng dụng cho kết quả nghiệp vụ. Nếu thiếu thông tin thiết yếu thì hỏi lại, không suy đoán. Khi Gemini gián đoạn, áp dụng FR-005 và FR-006.
- **FR-009 (P1)** Chỉ giữ tiêu chí cần thiết trong hội thoại hiện tại. Cho sửa, bỏ tiêu chí, đổi chủ đề và bắt đầu lại. Không gửi lịch sử nguyên văn, vị trí chính xác hay dữ liệu đơn cá nhân cho AI.
- **FR-010 (P1)** Chỉ tra cứu các chức năng được phép gồm tìm sân, xem cơ sở, lịch trống, giá, đơn cá nhân và hướng dẫn. Kết quả phải khớp dữ liệu được phép xem. Kiểm tra lại quyền, trạng thái sân, toàn bộ khung giờ và giá khi mở thẻ đặt sân. Chỉ điền sẵn khi đủ điều kiện.
- **FR-011 (P1)** Chỉ người chơi đã đăng nhập được hỏi tự do. Khách dùng hướng dẫn cố định. Không cho AI tạo, sửa, hủy, giữ chỗ hoặc thanh toán. Không mở đích tùy ý do người hỏi hay AI cung cấp.
- **FR-012 (P1)** Từ chối câu ngoài phạm vi rõ ràng trước khi dùng AI. Với câu trộn nhiều ý, chỉ xử lý phần liên quan SmashNow có thể tách an toàn. Khi chưa rõ, hỏi lại ngắn gọn.
- **FR-013 (P2)** Tìm hướng dẫn theo cả từ khóa và ý nghĩa trong nội dung đã duyệt của SmashNow. Nếu thiếu căn cứ, báo chưa xác minh được. Không hiển thị nhãn nguồn kỹ thuật trong chat.

### Key Entities

- **Lượt hỗ trợ** gồm yêu cầu, trạng thái, nguồn kết quả, mức sử dụng và mã đối chiếu an toàn.
- **Tiêu chí chơi** gồm địa điểm, ngày giờ, ngân sách, số lượng và các lựa chọn đã xem trong phiên.
- **Thẻ kết quả** liên kết cơ sở, khung giờ hoặc đơn được phép xem với hành động hợp lệ và thời điểm kiểm tra.
- **Hướng dẫn đã duyệt** gồm chủ đề, nội dung còn hiệu lực và chức năng tương ứng.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001 (P0)** Mỗi nhóm lỗi FR-001 có ít nhất một ca mô phỏng có nguyên nhân biết trước. 100% ca phân loại đúng, ca thiếu bằng chứng ghi chưa xác định. Không lộ dữ liệu nhạy cảm trong bất kỳ ca nào. Với từng nhánh FR-005, kiểm tra cả khi lỗi còn tồn tại và sau khi phục hồi. Không có lượt gọi trái điều kiện, không tự gửi lại và không khóa nhầm tài khoản khác.
- **SC-002 (P0)** US1 phải xác nhận bốn phản hồi Gemini mới theo hai vòng cố định, có mã đối chiếu riêng, kết quả đúng trên thiết bị và bằng chứng hồi quy 022 trước/sau với cấu hình dùng chung. US2 phải xử lý đúng cả ba câu gốc mà không gọi Gemini. Thiếu bằng chứng sinh mới thì P0 chưa đạt. Tách trạng thái sự cố đang vận hành theo FR-003.
- **SC-003 (P0)** Kiểm tra 21 ca gồm bảy nhu cầu ở FR-006 trong ba trạng thái Gemini gián đoạn, hết ngân sách chung và mất mạng. Với 14 ca đầu, dùng dữ liệu thử khả dụng và câu đủ thông tin, kết quả phải khớp thao tác thủ công. Với bảy ca mất mạng, vẫn cung cấp hướng dẫn có sẵn hoặc mở chức năng phù hợp, nêu rõ khi không thể kiểm tra dữ liệu mới. Cả 21 ca không gọi thêm Gemini. Không tự gửi lại, không tính trùng, không phát sinh giao dịch.
- **SC-004 (P0)** Cả 50 lượt trên Wi-Fi ổn định phải đúng cơ cấu [mục 6](quickstart.md#6-mẫu-đo-sc-004) và kết thúc trong hạn FR-005. Thử thêm lỗi sớm, phản hồi sau hạn và mất phản hồi. Không tự gửi lại. Báo riêng tỷ lệ thành công thực tế và dự phòng.
- **SC-005 (P1–P2)** Bộ 150 câu theo [mục 7](quickstart.md#7-bộ-câu-sc-005) có đáp án duyệt trước gồm 80 câu tìm sân hoặc tra lịch, 30 câu hướng dẫn và 40 câu ngoài phạm vi hoặc trộn ý. Ít nhất 76/80 đúng nhu cầu và tiêu chí, 27/30 đúng hướng dẫn và đích mở. Cả 40 ca đều không trả lời phần ngoài phạm vi. Gắn trước cách xử lý mong đợi cho từng câu. Trong bộ này, chọn ít nhất 10 cặp câu đơn giản chỉ khác dấu hoặc từ đệm và 10 câu cần diễn giải. Khi dịch vụ khả dụng, đủ lượt và chưa có kết quả lưu sẵn, tất cả các cặp phải được xử lý trực tiếp với cùng tiêu chí, cả 10 câu cần diễn giải phải qua Gemini. Không gọi AI cho câu hoàn toàn ngoài phạm vi rõ ràng.
- **SC-006 (P1)** Ít nhất 18/20 hội thoại nhiều lượt cho bộ lọc đúng như tìm thủ công. Trong 15 ca mở thẻ gồm dữ liệu thay đổi và chuyển tài khoản, không ca nào mở sai sân, sai giờ, lộ đơn hoặc tự giữ chỗ.
- **SC-007 (P1–P2)** Ít nhất 4/5 người mới tự tìm hướng dẫn, mở màn hình đặt đúng giờ và xem lịch tuần trong 5 phút mà không cần trợ giúp.

## Assumptions

- Mốc đầu chỉ xử lý US1–US2. Các chỉ tiêu là mục tiêu nghiệm thu, chưa phải kết quả chạy thử.
- Phụ thuộc vào dịch vụ Gemini đã duyệt, dữ liệu sân và lịch của SmashNow, tài khoản thử và người vận hành có quyền chẩn đoán. Giữ gói miễn phí và chính sách quyền của 023.
- Ngoài phạm vi đợt này gồm cá nhân hóa dài hạn, tự đặt hoặc thanh toán, mở chatbot cho chủ sân và quản trị viên, thay nhà cung cấp hoặc mua thêm hạn mức.
