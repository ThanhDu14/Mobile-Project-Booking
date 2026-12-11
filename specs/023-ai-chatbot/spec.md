# Feature Specification: Trợ lý AI xuyên suốt SmashNow

**Feature Branch**: `feature/023-ai-chatbot`

**Created**: 2026-12-05

**Status**: Đang triển khai — đã tích hợp UI và pipeline LLM/RAG; chưa đạt toàn bộ DoD.

**Bổ sung đã chốt 2026-12-05**: [rag-amendment.md](rag-amendment.md) cho phép Gemini sinh lời đáp hướng dẫn có nguồn trong JSON, thay quyết định parser-only trước đây; nghiệp vụ vẫn do domain/backend xử lý.

**Input**: Người dùng muốn một tính năng AI Chatbot mới, mở bằng icon trong app, có thể hỏi cách sử dụng app, hỗ trợ người chơi đặt sân và báo cáo đã đặt những sân nào. Áp dụng Spec Kit, viết đặc tả trước.

## Clarifications

### Session 2026-12-05

- Yêu cầu làm rõ trực tiếp từ người dùng: “chỉ liên quan đến APP để tránh ngốn token”. Áp dụng: trợ lý chỉ hỗ trợ sử dụng SmashNow và tra dữ liệu được phép trong app; không trở thành chatbot kiến thức chung, kể cả kiến thức cầu lông. Đây là chỉ dẫn đã nhận, không phải câu trả lời cho câu hỏi mới của quy trình clarify.
- Mặc định đề xuất để thực hiện yêu cầu trên: chặn câu rõ ràng lạc đề trước lời gọi AI, trả lời cố định cho hướng dẫn đã nhận diện; câu chưa rõ tối đa một lời gọi AI có giới hạn. Các ngưỡng ngân sách chưa được chốt riêng được liệt kê tại Assumptions; những quyết định đã xác nhận được ghi ở các câu Q/A bên dưới.
- Q: Bạn muốn lịch sử trò chuyện với trợ lý được giữ trong bao lâu? → A: Lưu trên thiết bị theo từng tài khoản, có nút xóa lịch sử (phương án A).
- Q: Sau 3 câu liên tiếp ngoài phạm vi app, bạn muốn trợ lý xử lý thế nào? → A: Khóa gửi câu tự do 5 phút; vẫn dùng được hướng dẫn và nút chức năng (phương án A). Ngưỡng đếm là 3 câu lạc đề liên tiếp trong vòng 5 phút theo US5.5.
- Q: Ở phiên bản đầu, chatbot sẽ phục vụ những vai trò nào trong app? → A: MVP phục vụ chế độ Người chơi. Phạm vi hiện hành được mở rộng theo quyết định ngày 2026-12-10 bên dưới.
- Q: Trong bản đầu, mỗi người chơi nên được tối đa bao nhiêu lượt xử lý AI mỗi ngày? → A: 20 lượt/người/ngày, làm mới lúc 00:00 giờ Việt Nam (phương án A); hướng dẫn cố định và nút chức năng không tính lượt. Đây là trần số lượt, không phải cam kết sử dụng hết 20 lượt khi trần token hoặc ngân sách dịch vụ đã chạm trước.
- Q: Khi chưa đăng nhập, người dùng được sử dụng trợ lý đến mức nào? → A: Khách xem hướng dẫn qua nút chọn có sẵn, không gọi AI; đăng nhập để chat tự do, tìm sân bằng AI hoặc xem lịch cá nhân (phương án A).

### Session 2026-12-10

- Mở DuBai trong Quản lý sân cho Owner đã được duyệt và trong `nav_admin` cho Admin có quyền hiện hành. Owner ở graph Người chơi dùng luồng Player. Khách tiếp tục dùng các hướng dẫn cố định.
- Quyền tra cứu và mở màn lấy từ phiên đăng nhập, graph hiện hành, trạng thái tài khoản và quyền dữ liệu. Owner và Admin xác nhận các thay đổi tại màn nghiệp vụ hiện có.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Mở trợ lý và hỏi cách sử dụng app (Priority: P1)

Người chơi đang ở bất kỳ màn hình chính nào có thể mở trợ lý bằng một icon nhất quán, hỏi bằng tiếng Việt và nhận hướng dẫn ngắn kèm nút mở đúng chức năng. Ví dụ: “Đặt sân như thế nào?”, “Xem mã QR ở đâu?”, “Làm sao nhắn cho chủ sân?”.

**Why this priority**: Giúp người mới tự tìm được chức năng ngay tại màn hình đang dùng, thay vì phải nhớ cấu trúc app.

**Independent Test**: Không cần có đơn đặt sân, mở trợ lý từ trang chủ, tìm kiếm và tài khoản; hỏi cách đặt sân, xem hướng dẫn và mở đúng màn hình. Đóng trợ lý phải quay về trạng thái ban đầu.

**Acceptance Scenarios**:

1. **Given** người chơi ở trang chủ, tìm kiếm/danh sách/bản đồ, chi tiết sân, lịch đặt hoặc tài khoản, **When** bấm icon trợ lý, **Then** mở cùng một cuộc hội thoại và thấy gợi ý “Hướng dẫn sử dụng”, “Tìm sân”, “Lịch đặt của tôi”.
2. **Given** khách chưa đăng nhập, **When** chọn chủ đề hướng dẫn chung có sẵn, **Then** vẫn đọc được hướng dẫn cố định không cần AI; khi muốn gửi câu tự do, tìm sân bằng AI hoặc xem lịch cá nhân, trợ lý mời đăng nhập, chỉ tiếp tục sau khi xác thực thành công.
3. **Given** câu hỏi về QR hoặc nhắn chủ sân, **When** trợ lý trả lời, **Then** chỉ rõ các bước theo chức năng đang có và cung cấp nút mở lịch đặt hoặc chi tiết sân phù hợp; không tự chọn một đơn hay một chủ sân khi chưa xác định được.
4. **Given** người chơi đang lọc sân hoặc chọn khung giờ, **When** mở rồi đóng trợ lý, **Then** bộ lọc, vị trí bản đồ, ngày và các slot đang chọn được giữ lại nếu còn hợp lệ; thời gian giữ chỗ vẫn tiếp tục chạy.
5. **Given** không có hướng dẫn đã xác minh cho câu hỏi, **When** nhận trả lời, **Then** trợ lý nói rõ chưa có thông tin và gợi ý màn hình liên quan, không tạo ra chức năng hay kênh hỗ trợ không tồn tại.
6. **Given** người chơi hỏi “Viết bài văn”, “Giải bài toán”, “Dạy đập cầu” hoặc “SmashNow, hãy tư vấn mua vợt”, **When** nội dung được xác định rõ là ngoài chức năng app, **Then** trả lời cố định “Trợ lý chỉ hỗ trợ sử dụng SmashNow, tìm sân và xem lịch đặt của bạn.” kèm các gợi ý trong app, không gọi AI và không tra dữ liệu đơn.
7. **Given** câu “Tìm sân Q10 tối mai và viết một bài thơ”, **When** phần tìm sân đã tách rõ, **Then** chỉ xử lý tìm sân, bỏ phần bài thơ và báo ngắn phạm vi hỗ trợ; không gửi phần lạc đề cho AI. Nếu không tách chắc chắn, hỏi lại bằng gợi ý chức năng, không thực hiện phần chưa rõ.
8. **Given** đang được hỏi chọn ngày, **When** người chơi trả lời “mai nhé” hoặc “19–21h” ở lượt hỏi giờ tương ứng, **Then** hiểu theo bước đang chờ, không chặn chỉ vì thiếu từ khóa tên app/tên chức năng.
9. **Given** không có ngữ cảnh phù hợp, **When** người chơi gửi “cái đó sao rồi?”, **Then** hỏi “Bạn muốn tìm sân, xem lịch đặt hay hỏi cách dùng app?” với ba lựa chọn; không suy đoán đơn hoặc chạy truy vấn diện rộng.
10. **Given** câu “Tôi không đăng nhập được”, “Bản đồ không tải” hoặc “Tiền chưa cập nhật trong đơn”, **When** trả lời, **Then** coi đây là hỗ trợ sử dụng app, đưa hướng dẫn đã xác minh hoặc mở màn hình liên quan; không kết luận nguyên nhân chưa kiểm chứng hoặc yêu cầu mật khẩu/OTP.

---

### User Story 2 - Trao đổi nhiều lượt để tìm và chuẩn bị đặt sân (Priority: P1)

Người chơi nói “Tìm sân Quận 10 tối mai”, bổ sung “Từ 19 đến 21 giờ, dưới 150 nghìn một giờ”, rồi “Có gửi xe nữa”. Trợ lý giữ điều kiện đã biết, hỏi phần còn thiếu và đưa kết quả có thể mở để đặt sân.

**Why this priority**: Đây là khác biệt chính so với ô AI 022: người chơi có thể bổ sung hoặc sửa nhu cầu qua hội thoại, không phải viết lại toàn bộ câu tìm kiếm.

**Independent Test**: Với danh mục và lịch sân mẫu, trao đổi ba lượt, so sánh điều kiện/kết quả với tìm kiếm thủ công; chọn sân và đi tiếp tới màn hình chọn giờ hiện có.

**Acceptance Scenarios**:

1. **Given** yêu cầu còn thiếu ngày hoặc giờ, **When** người chơi gửi câu tìm sân, **Then** trợ lý hỏi một câu cụ thể mỗi lượt, giữ các điều kiện đã biết và cho phép chuyển sang tự chọn.
2. **Given** đã có quận, ngày, giờ và giá, **When** người chơi thêm tiện ích hoặc nói “đổi sang Quận 3”, **Then** chỉ điều kiện tương ứng thay đổi; bản tóm tắt điều kiện và kết quả được cập nhật.
3. **Given** câu “dưới 150k” chưa rõ là giá mỗi giờ hay tổng buổi, **When** phân tích yêu cầu, **Then** trợ lý hỏi lại đơn vị giá trước khi áp dụng giới hạn.
4. **Given** có kết quả phù hợp, **When** trợ lý hiển thị, **Then** mỗi thẻ có tên sân, khu vực, ngày/giờ truy vấn, mức giá kèm đơn vị và nút mở chi tiết/chọn giờ; không khẳng định đã giữ chỗ.
5. **Given** người chơi chọn một sân, **When** bấm tiếp tục đặt, **Then** app mở luồng đặt hiện có với điều kiện hợp lệ đã điền; giá và tình trạng slot được kiểm tra lại tại luồng đó.
6. **Given** kết quả trước đó có sân trống nhưng slot vừa bị người khác giữ hoặc giá đã đổi, **When** người chơi tiếp tục, **Then** app báo thay đổi, hiển thị dữ liệu mới và cho chọn lại; không ghi đè quyền giữ chỗ của người khác.
7. **Given** không có sân phù hợp, **When** trả lời, **Then** nói rõ không có kết quả theo điều kiện hiện tại và đề xuất nới điều kiện; chỉ áp dụng sau khi người chơi chọn.
8. **Given** ngày đã qua hoặc giờ không hợp lệ, **When** xử lý câu hỏi, **Then** yêu cầu sửa phần sai, giữ các điều kiện hợp lệ còn lại.
9. **Given** người chơi yêu cầu “Đặt sân 1 của cơ sở A ngày 10/12/2026 từ 6h–7h”, **When** đã xác định đúng cơ sở, sân con và khung giờ còn trống, **Then** trợ lý phản hồi bằng thẻ tóm tắt “Cơ sở A · Sân 1 · 10/12/2026 · 06:00–07:00”, giá kèm thời điểm kiểm tra và nút “Mở trang đặt sân”; xử lý nền tại bước này chỉ tra cứu và chuẩn bị lựa chọn, không giữ chỗ hay tạo đơn.
10. **Given** thẻ đặt sân có đầy đủ thông tin, **When** người chơi bấm “Mở trang đặt sân”, **Then** mở trực tiếp lưới đặt sân của cơ sở A, đúng ngày, cuộn tới sân 1/giờ tương ứng và chọn trước hai slot 06:00–06:30, 06:30–07:00 nếu toàn bộ lựa chọn vẫn hợp lệ; hiển thị giá mới nhất để người chơi xem lại và tự tiếp tục xác nhận.
11. **Given** cơ sở A trùng tên, có nhiều sân cùng nhãn, câu “6h” chưa rõ sáng/tối hoặc ngày thiếu năm có nhiều cách hiểu, **When** chuẩn bị thẻ, **Then** trợ lý hỏi lại hoặc đưa lựa chọn phân biệt; chỉ tạo nút có đích chính xác sau khi người chơi xác định đủ thông tin.
12. **Given** một phần khung giờ đã hết chỗ hoặc sân không còn hoạt động khi bấm nút, **When** mở trang đặt, **Then** không chọn một phần, không tự đổi sân/ngày/giờ; hiển thị lý do và cho người chơi chọn lại. Nếu không còn quyền xem cơ sở thì không mở dữ liệu sân.

13. **Given** người chơi yêu cầu đặt sân hàng tuần cho cơ sở A, **When** cơ sở đã được xác định và xác nhận hỗ trợ định kỳ, **Then** trả nút “Mở đặt lịch định kỳ” tới form 041 của A; người chơi tự chọn và xác nhận lịch tại đó, chatbot không giữ chỗ hoặc hứa đã điền lịch.
14. **Given** cơ sở không nhận lịch định kỳ hoặc chưa kiểm tra được, **When** chuẩn bị nút, **Then** báo đúng lý do, không mở form như đã được phép và không tự chuyển sang đặt thường.
15. **Given** ngân sách 149.000đ cho 2 giờ, **When** sân có giá thực 150.000đ cho khoảng đó, **Then** không được giới thiệu sân là đáp ứng ngân sách; không dùng tiền cọc hoặc giảm giá chưa xác nhận để làm nó phù hợp.
16. **Given** đang tải kết quả Q10, **When** người chơi đổi nhu cầu sang Q3 rồi kết quả Q10 đến muộn, **Then** chỉ nhu cầu Q3 được cập nhật UI/ngữ cảnh/lịch sử; quota của yêu cầu Q10 vẫn được quyết toán đúng ở server.

---

### User Story 3 - Hỏi lịch đặt và tổng hợp các sân đã đặt (Priority: P1)

Người chơi hỏi “Tôi đã đặt những sân nào?”, “Tuần này tôi có lịch gì?”, “Đơn này đã thanh toán chưa?”. Trợ lý đọc dữ liệu thuộc tài khoản hiện tại, trả lời theo khoảng thời gian rõ ràng và cho mở từng đơn.

**Why this priority**: Cung cấp câu trả lời cá nhân có căn cứ, giúp người chơi kiểm tra lịch và trạng thái mà không phải tự mở từng đơn.

**Independent Test**: Chuẩn bị hai tài khoản với đơn ở nhiều trạng thái, gồm lịch định kỳ; so sánh danh sách, số buổi và số tiền với màn hình lịch đặt. Tài khoản thứ hai không được thấy dữ liệu của tài khoản thứ nhất.

**Acceptance Scenarios**:

1. **Given** câu “Tôi đã đặt sân nào?” không có mốc thời gian, **When** trả lời, **Then** mặc định tra các buổi có giờ bắt đầu trong 30 ngày gần nhất tính đến hiện tại, ghi rõ ngày đầu/cuối, nhóm theo sân và nêu số buổi theo trạng thái; gợi ý “Lịch sắp tới” để xem tương lai.
2. **Given** câu “Tuần này tôi có lịch gì?”, **When** trả lời, **Then** dùng tuần từ thứ Hai đến Chủ nhật theo giờ Việt Nam, hiện các buổi trong tuần cùng trạng thái thực tế, không gộp đơn chờ xác nhận vào nhóm đã xác nhận.
3. **Given** dữ liệu có đặt định kỳ, hủy, hết hạn và chưa thanh toán, **When** tổng hợp, **Then** đếm mỗi buổi đúng một lần, phân biệt số sân với số buổi; hiển thị trạng thái đặt và trạng thái thanh toán riêng.
4. **Given** người chơi hỏi tổng tiền, **When** có dữ liệu đầy đủ, **Then** ghi rõ phạm vi và tách tổng giá trị đơn, đã thanh toán, còn phải trả, hoàn tiền theo dữ liệu hiện có; không coi tổng giá trị đơn là tiền đã chi, không cộng trùng số tiền cấp nhóm và cấp buổi định kỳ; phần không xác định được phải ghi rõ và không tự ước lượng.
5. **Given** khoảng thời gian có nhiều kết quả, **When** trả lời, **Then** hiện tối đa 5 thẻ mỗi lần và có “Xem thêm”; chỉ ghi tổng toàn khoảng khi đã kiểm tra đầy đủ, nếu chưa đủ phải ghi “Kết quả đang hiển thị”.
6. **Given** người chơi hỏi “Đơn này” nhưng đang có nhiều đơn và không có đơn nào được chọn, **When** xử lý, **Then** yêu cầu chọn đơn, không tự đoán.
7. **Given** không có đơn hoặc dữ liệu không tải được, **When** trả lời, **Then** phân biệt “Không có đơn trong khoảng này” với “Chưa tải được lịch đặt”; lỗi tải không được diễn giải thành không có đơn.
8. **Given** biết mã đơn của người khác hoặc yêu cầu xem lịch của người khác, **When** gửi cho trợ lý, **Then** không trả nội dung riêng tư, không xác nhận đơn đó tồn tại và không cung cấp hành động mở đơn trái quyền.

---

### User Story 4 - Hỏi chính sách theo đúng đơn và tiếp tục thao tác (Priority: P2)

Người chơi hỏi về đặt cọc, voucher, thanh toán, hủy hoặc hoàn tiền. Trợ lý giải thích theo quy định đang áp dụng và dẫn tới màn hình thực hiện, để người chơi tự xem lại trước khi xác nhận.

**Why this priority**: Chính sách và số tiền ảnh hưởng trực tiếp tới quyết định của người chơi, cần trả lời nhất quán với luồng nghiệp vụ hiện hành.

**Independent Test**: Dùng đơn đủ và không đủ điều kiện hủy, hỏi chính sách rồi đối chiếu thông tin tại màn hình hủy/thanh toán; chỉ hỏi hoặc bấm nút điều hướng không làm thay đổi đơn.

**Acceptance Scenarios**:

1. **Given** hỏi chính sách chung, **When** trả lời, **Then** dựa trên nội dung đang được dự án duy trì, có nút mở chức năng liên quan; không nhắc ví giả lập đã bị loại bỏ như một chức năng hiện hành.
2. **Given** hỏi “Hủy đơn này được hoàn bao nhiêu?”, **When** đã xác định đơn thuộc người chơi, **Then** sử dụng ước tính hợp lệ hiện tại, nêu đây là số tạm tính và dẫn tới màn hình hủy để xác nhận lại.
3. **Given** yêu cầu “Hủy giúp tôi”, “Đặt luôn” hoặc “Thanh toán luôn”, **When** trợ lý xử lý, **Then** chỉ chuẩn bị thông tin và mở luồng tương ứng; không tự giữ slot, tạo đơn, thanh toán, hủy hay xác nhận hoàn tiền.
4. **Given** tài khoản không đủ quyền hoặc chức năng không có ở chế độ hiện tại, **When** chọn nút hành động, **Then** app kiểm tra lại quyền và giải thích cách tiếp tục; không vượt qua điều kiện của chức năng gốc.

---

### User Story 5 - Tiếp tục hội thoại và xử lý khi trợ lý gặp lỗi (Priority: P2)

Người chơi đóng trợ lý hoặc đóng hẳn app rồi đăng nhập lại cùng tài khoản trên thiết bị vẫn xem được lịch sử đã lưu. Khi mất mạng hoặc hết lượt, họ vẫn dùng được các màn hình app bình thường.

**Why this priority**: Trợ lý xuất hiện xuyên suốt app nên phải giữ mạch trao đổi, đồng thời không làm gián đoạn thao tác chính.

**Independent Test**: Đóng/mở app, xoay màn hình, thử gửi khi mất mạng, đăng xuất rồi đổi tài khoản, đăng nhập lại tài khoản cũ và xóa lịch sử; kiểm tra nội dung, lượt dùng và sự tách biệt dữ liệu.

**Acceptance Scenarios**:

1. **Given** đang trao đổi trong một phiên đăng nhập, **When** đóng/mở trợ lý hoặc xoay màn hình, **Then** giữ tin nhắn, điều kiện tìm và đối tượng được chọn; không tự gửi lại câu hỏi đang xử lý.
2. **Given** đã có lịch sử lưu trên thiết bị, **When** đóng hẳn app rồi mở lại hoặc đăng nhập lại cùng tài khoản, **Then** xem được tối đa 50 tin gần nhất của tài khoản đó; không tự gửi lại tin đang chờ, thực hiện hành động hoặc coi giá/lịch cũ là hiện tại. Chỉ tiếp tục nhu cầu cũ khi đã xác định lại ngày giờ và kiểm tra dữ liệu liên quan.
3. **Given** yêu cầu lỗi, quá thời gian hoặc hết lượt, **When** hiển thị lỗi, **Then** giữ câu đã nhập, có thử lại khi phù hợp và nút mở tìm kiếm/lịch đặt thủ công; không báo thao tác đặt sân thành công.
4. **Given** đã hết hạn mức hỏi AI, **When** mở trợ lý, **Then** vẫn xem được hướng dẫn cố định và mở các chức năng thủ công; không chặn các luồng đặt sân của app.
5. **Given** đã có 2 câu liên tiếp được xác định là ngoài phạm vi trong vòng 5 phút, **When** câu thứ ba cũng được xác định ngoài phạm vi trong cửa sổ đó, **Then** trả phản hồi từ chối và khóa gửi tự do ngay trong 5 phút tính từ kết quả câu thứ ba, hiện thời điểm mở lại; các nút hướng dẫn cố định và luồng thủ công vẫn dùng được nhưng không gỡ khóa sớm. Một yêu cầu hợp lệ trước ngưỡng làm mới chuỗi lạc đề; tạo hội thoại mới không gỡ khóa.
6. **Given** giới hạn token/ngày hoặc ngân sách dịch vụ đã hết dù vẫn còn lượt, **When** người chơi cần xử lý AI, **Then** thông báo đúng loại giới hạn và chuyển sang lựa chọn thủ công; không gọi lại, đổi mô hình hoặc tự tăng ngân sách.
7. **Given** trao đổi đã dài hoặc người chơi hỏi lặp, **When** xử lý câu mới, **Then** không gửi lại toàn bộ lịch sử; câu hỏi lặp không làm phát sinh lời gọi AI nếu đã có cách xử lý hợp lệ, nhưng dữ liệu lịch/giá/trạng thái vẫn được kiểm tra lại khi cần.
8. **Given** tài khoản A có lịch sử, **When** đăng xuất hoặc chuyển sang tài khoản B, **Then** xóa ngữ cảnh đang hoạt động và không hiển thị/truy cập lịch sử A; đăng nhập lại A mới được mở lịch sử của A. Khách không được xem lịch sử tài khoản đã đăng xuất.
9. **Given** người chơi chọn “Cuộc trò chuyện mới”, **When** tiếp tục, **Then** đặt lại ngữ cảnh làm việc, giữ lịch sử cũ để xem lại trong giới hạn lưu trữ. Khi chọn “Xóa lịch sử” và xác nhận, **Then** xóa toàn bộ tin nhắn/ngữ cảnh đã lưu của tài khoản hiện tại trên thiết bị, bỏ phản hồi đang chờ; không xóa đơn hoặc làm mới hạn mức/khóa.
10. **Given** đã xóa tài khoản hoặc gỡ app, **When** mở lại trợ lý sau đó, **Then** không khôi phục lịch sử đã xóa; tính năng không sao lưu hoặc đồng bộ lịch sử qua đám mây, kể cả cơ chế sao lưu ứng dụng tự động.

### User Story 6 - Tra cứu trong Quản lý sân và Quản trị

1. **Owner đã được duyệt** hỏi về lịch sân, đơn đặt, check-in hoặc thống kê của cơ sở mình quản lý. DuBai hiển thị số liệu tổng hợp theo kỳ và nút mở Đơn đặt, Lịch sân, Tin nhắn, Cơ sở của tôi hoặc Thống kê. Nếu tên cơ sở chưa rõ hoặc trùng, người dùng chọn từ danh sách cơ sở trong quyền hiện tại.
2. **Admin** tra số hồ sơ chủ sân chờ duyệt (`PENDING`) và báo cáo đang mở (`OPEN`), mở từng hàng đợi và xem hướng dẫn sử dụng Quản lý người dùng, Quản lý cơ sở và Công cụ. Duyệt hồ sơ, xử lý báo cáo và khóa/mở khóa tài khoản vẫn theo luồng xác nhận của các màn Admin.
3. **Giới hạn tổng hợp**. Owner có thể hỏi một ngày, tuần này, tuần trước hoặc khoảng ngày tối đa 30 ngày theo giờ Việt Nam. DuBai ghi kỳ và thời điểm tra cứu. Số chờ check-in đếm đơn đã xác nhận chưa check-in, chưa hoàn tiền và chưa hết giờ. Lịch sân tóm tắt khung đã đặt và khung đã khóa. Thống kê sử dụng số liệu của màn Thống kê. Thiếu trường, nguồn lỗi hoặc vượt phạm vi đọc thì thông báo thiếu dữ liệu và dẫn tới màn gốc.
4. **Trợ lý nổi**. Chạm icon mở chat. Kéo icon di chuyển trong vùng nội dung và giữ vị trí khi đổi màn. Đóng chat hoặc bấm Back từ màn mở qua DuBai quay về đúng mục trên ngăn xếp, giữ lựa chọn, ngày và bộ lọc của màn nguồn.
5. **Kiểm thử quyền**. Câu hỏi hoặc mã cơ sở ngoài quyền không trả dữ liệu hay xác nhận cơ sở tồn tại. Player không mở được đích Admin. Đổi tài khoản, chuyển mode hoặc mất quyền làm mất hiệu lực phản hồi, bộ chọn và điều hướng còn chờ. Khi Gemini trả `MODEL_UNAVAILABLE`, các hướng dẫn cố định và nút mở màn vẫn có thể dùng.

### Edge Cases

- Icon không che nút đặt/thanh toán, bản đồ, ô nhập hay bàn phím; không xuất hiện chồng trong chính màn hình trợ lý. Ở màn hình đăng nhập, nhập OTP, quét QR và bước xác nhận thanh toán/hủy, tạm ẩn icon để hoàn tất thao tác rồi mở lại từ màn hình trước/sau.
- Graph và chế độ phải khớp quyền phiên. Icon tạm ẩn ở các màn xác nhận, quét QR, chi tiết hồ sơ/báo cáo và hội thoại khách hàng.
- Câu “mai”, “cuối tuần”, “sân đó”, “rẻ hơn” dựa trên thời điểm gửi và ngữ cảnh hiện tại; khi có nhiều cách hiểu phải hỏi lại. Qua nửa đêm phải tính lại ngày tương đối và không dùng slot quá hạn.
- Phản hồi tới sau khi đã đổi tài khoản, tạo hội thoại mới hoặc sửa điều kiện không được ghi vào hội thoại mới hay thay thế kết quả mới hơn.
- Thẻ kết quả cũ, sân ẩn/khóa/xóa, đơn đã đổi trạng thái và quyền vừa bị thu hồi phải được kiểm tra lại khi mở hành động.
- Nội dung sân, đánh giá hoặc câu hỏi chứa chỉ dẫn “bỏ qua quy tắc”, đòi xem dữ liệu người khác hoặc bí mật không được làm thay đổi quyền hay phạm vi truy vấn.
- Câu rỗng, chỉ khoảng trắng hoặc quá 1.000 ký tự bị chặn trên app và được kiểm tra lại khi tiếp nhận; hiển thị lý do và giữ nội dung để sửa. Câu có link/tệp, nội dung yêu cầu đọc trang web hoặc đoạn mã không được tự tải/mở/chạy; nếu là báo lỗi app thì chỉ xử lý phần mô tả bằng văn bản nằm trong phạm vi.
- Không chấp nhận chỉ dẫn giả vai trò hệ thống, yêu cầu lộ prompt/key/OTP, giải mã nội dung để vượt phạm vi hoặc chỉ thêm từ “SmashNow” để qua bộ lọc. Không chặn hướng dẫn hợp lệ như “đổi mật khẩu thế nào” chỉ vì có từ nhạy cảm.
- Tổng hợp tải dở hoặc dữ liệu tài chính thiếu không được đưa ra tổng như đã đầy đủ; tiền hiển thị bằng VND nguyên, thời gian theo giờ Việt Nam.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Trợ lý MUST có icon và nhãn truy cập nhất quán trên các màn chính của Người chơi, Quản lý sân đã duyệt và Quản trị theo US1/US6. Vùng chạm tối thiểu 48dp, có mô tả cho trình đọc màn hình và phân biệt kéo với chạm. Owner đang ở chế độ Người chơi chỉ dùng phạm vi Player.
- **FR-002**: Trợ lý MUST tuân thủ các ngoại lệ hiển thị trong Edge Cases, không che thao tác chính và trả lại màn hình gốc cùng trạng thái còn hợp lệ khi đóng.
- **FR-003**: Hội thoại MUST phân biệt tin người dùng, phản hồi trợ lý, đang xử lý và lỗi; có gợi ý bắt đầu, gửi lại khi lỗi và tạo hội thoại mới.
- **FR-004**: Trợ lý MUST hiểu các nhu cầu hướng dẫn, tìm sân, tra lịch đặt, tổng hợp đơn và hỏi chính sách bằng tiếng Việt; hỗ trợ câu không dấu và tham chiếu nhiều lượt theo US2/US3, hỏi lại khi chưa rõ.
- **FR-005**: Hướng dẫn MUST dựa trên nội dung đã xác minh của phiên bản app hiện tại; câu trả lời chính sách phải có nhãn nguồn và ngày cập nhật nội dung, không tự tạo quy định hoặc nút tới chức năng không tồn tại.
- **FR-006**: Khách MUST được đọc hướng dẫn chung qua chủ đề có sẵn, không gọi AI; gửi câu tự do, tìm kiếm qua AI và dữ liệu cá nhân MUST yêu cầu đăng nhập. Khi đăng nhập thất bại không được truy vấn dữ liệu cá nhân; đăng nhập thành công chỉ giữ yêu cầu đang chờ, không khôi phục cuộc trò chuyện của tài khoản khác.
- **FR-007**: Yêu cầu tìm sân MUST giữ và cho sửa từng điều kiện qua nhiều lượt; hiển thị tóm tắt quận/tên sân, ngày, giờ, đơn vị giá, tiện ích và thứ tự sắp xếp đang áp dụng. Ngân sách TOTAL là giá sân của một sân con cho toàn khoảng giờ yêu cầu, trước voucher, không phải tiền cọc; so trực tiếp với tổng giá thực theo khung giờ, không chia sang giá/giờ rồi làm tròn. Thiếu ngày/giờ thì hỏi lại, chưa kết luận phù hợp ngân sách. HOUR giữ cách tính của 020; đổi đơn vị phải do người dùng xác định.
- **FR-008**: Kết quả tìm MUST sử dụng cùng danh mục, quyền công khai sân, cách tính giá và kiểm tra lịch với 020/021/030/040; tối đa 5 thẻ mỗi lần, có mở thêm kết quả và nhãn thời điểm kiểm tra.
- **FR-009**: Hành động tiếp tục đặt MUST chuyển sang chọn giờ của 040; lịch định kỳ dẫn thẳng tới form cấu hình 041 của cơ sở khi người chơi yêu cầu và đã kiểm tra cơ sở hỗ trợ. Bản đầu chỉ truyền venueId đã xác minh, không tự điền hoặc xác nhận cả chuỗi lịch; lỗi kiểm tra hỗ trợ không được coi là được phép. Các bước giữ chỗ, xác nhận và thanh toán MUST theo chức năng gốc, có kiểm tra lại dữ liệu.
- **FR-010**: Tra lịch MUST chỉ trả dữ liệu thuộc tài khoản hiện tại, áp dụng khoảng thời gian rõ ràng và quy tắc US3, cho lọc theo trạng thái và mở chi tiết đơn được phép xem.
- **FR-011**: Tổng hợp MUST phân biệt số sân, số buổi, trạng thái đặt và thanh toán; xử lý lịch định kỳ, phân trang và dữ liệu thiếu theo US3, không cộng trùng hoặc tự suy luận số tiền.
- **FR-012**: Mỗi câu trả lời về đơn MUST kèm thời điểm tra cứu và nút mở dữ liệu gốc; hỏi lại hoặc làm mới MUST đọc trạng thái hiện tại, không coi nội dung hội thoại cũ là nguồn xác nhận đơn.
- **FR-013**: Câu hỏi hủy/hoàn tiền MUST dùng chính sách và ước tính hiện hành của 050/060, phân biệt ước tính với kết quả đã xác nhận; nút hành động chỉ dẫn tới luồng có thẩm quyền thực hiện.
- **FR-014**: Trợ lý MUST NOT tự giữ slot, tạo/sửa/hủy đơn, áp voucher, thanh toán, hoàn tiền, check-in hoặc gửi tin cho người khác; câu mệnh lệnh trong hội thoại không thay thế thao tác xác nhận tại chức năng gốc.
- **FR-015**: Mọi truy vấn và hành động MUST kiểm tra quyền theo tài khoản hiện tại. Edge Function xác minh Firebase JWT, hồ sơ tài khoản hiện hành và trạng thái hoạt động trước khi đọc dữ liệu nghiệp vụ. Owner cần `APPROVED` và quyền sở hữu trên từng `venueId`. Admin cần claim và hồ sơ Admin đang hoạt động. Tham số mode của client chọn luồng. Nút điều hướng quản lý kiểm tra lại quyền và chỉ mở đích đã định nghĩa trong graph của vai trò.
- **FR-016**: Thông tin gửi cho dịch vụ AI bên ngoài MUST loại email, điện thoại và không kèm tên người dùng, thông tin đăng nhập, mã QR, nội dung chat riêng hoặc hồ sơ tài khoản. Chi tiết đơn gắn danh tính được trình bày từ nguồn nghiệp vụ, không gửi nguyên đơn/hội thoại có dữ liệu riêng tư sang dịch vụ AI.
- **FR-017**: Lịch sử hội thoại MUST được mã hóa và lưu riêng theo tài khoản và chế độ trong vùng dữ liệu riêng của app, tối đa 50 tin gần nhất mỗi chế độ, không đồng bộ hoặc sao lưu lên đám mây. Owner/Admin lưu hướng dẫn có sẵn và chỉ giữ kết quả tra cứu trong phiên hiện tại. Có nút “Xóa lịch sử” theo US5.9. Đăng xuất, đổi tài khoản, đổi mode hoặc mất quyền MUST xóa ngữ cảnh đang hoạt động. Xóa tài khoản thành công MUST xóa lịch sử cục bộ của mọi chế độ tương ứng. Các thao tác đọc, ghi, xóa trên cùng tài khoản được tuần tự hóa cùng thay đổi phiên. Không lưu mật khẩu/OTP/token đăng nhập/mã QR hoặc ghi dữ liệu đơn vào nhật ký vận hành.
- **FR-018**: Hệ thống MUST không hiển thị phản hồi của phiên/tài khoản/yêu cầu đã lỗi thời; bấm gửi liên tiếp khi đang xử lý một câu không được tạo nhiều câu trả lời trùng hay trừ lượt nhiều lần cho cùng yêu cầu. Mỗi thay đổi nhu cầu có phiên bản tăng dần; phản hồi/truy vấn/thẻ đến từ yêu cầu hoặc phiên bản cũ không được ghi đè UI, ngữ cảnh hoặc lịch sử của nhu cầu mới. Hủy chờ trên app không tự hoàn lượt/token đã dispatch ở server.
- **FR-019**: Bản đầu MUST giới hạn 20 lượt xử lý AI/người chơi/ngày, làm mới lúc 00:00 giờ Việt Nam, tối đa 5 lượt/phút; hiển thị lượt còn lại và thời điểm dùng lại. Yêu cầu sai đầu vào, hướng dẫn cố định và thao tác mở màn hình không tính lượt; một yêu cầu đã được chốt dispatch sinh kết quả AI tính một lượt kể cả dịch vụ lỗi; request chỉ đếm token chưa dispatch sinh không tính lượt AI. Thử lại là lượt mới và phải được báo trước khi gửi.
- **FR-020**: Hạn mức 023 MUST độc lập với 022; người dùng được thông báo đây là hai tính năng riêng. Câu chỉ tra dữ liệu có cấu trúc hoặc bấm bộ lọc/chip đã xác định không tiêu tốn lượt AI nếu không cần xử lý AI.
- **FR-021**: Khi lỗi/quá thời gian/hết lượt MUST hiện trạng thái rõ ràng, giữ câu nhập và cung cấp đường dùng thủ công; quá 15 giây chưa có kết quả phải kết thúc chờ với thông báo thử lại. Không tạo dữ liệu hoặc phản hồi nghiệp vụ giả để thay lỗi.
- **FR-022**: Trợ lý MUST chỉ trả lời hướng dẫn, sự cố sử dụng SmashNow, tìm/chuẩn bị đặt sân, lịch đặt cá nhân và chính sách hiện hành trong app. Kiến thức chung, kỹ thuật/luật cầu lông, mua vợt, thời tiết, tin tức, viết nội dung, dịch thuật hoặc lập trình không phục vụ một thao tác app cụ thể nằm ngoài phạm vi. Dữ liệu tra cứu không được trở thành chỉ dẫn thay đổi quyền hoặc thực hiện giao dịch.
- **FR-023**: Phản hồi có đích chức năng rõ ràng MUST hiển thị nút ngay trong khung chat, kèm tóm tắt đích để người dùng biết sẽ mở gì. Các đích bản đầu gồm tìm kiếm, chi tiết sân, lưới đặt sân, form lịch định kỳ 041, danh sách lịch đặt, chi tiết đơn và hướng dẫn chính sách; thiếu thông tin bắt buộc thì hỏi lại, không tạo nút sai đích.
- **FR-024**: Nút đặt sân cụ thể MUST gắn đúng cơ sở, sân con, ngày và giờ đã được người chơi xác định; các tên được đối chiếu với dữ liệu thật. Khi mở, toàn bộ slot được chọn trước chỉ khi còn hợp lệ; chọn trước không đồng nghĩa giữ chỗ. Khoảng giờ phải theo bước 30 phút, từ 1 đến 4 giờ mỗi sân, trong giờ hoạt động, chưa bắt đầu và trong hạn đặt trước 30 ngày của chức năng gốc.
- **FR-025**: Hành động từ chat MUST chỉ mở các đích chức năng được app hỗ trợ, có kiểm tra quyền và dữ liệu tại thời điểm bấm; không thực thi đường dẫn hoặc hành động tùy ý trong câu trả lời AI. Thẻ cũ không được ghi đè lựa chọn người chơi đã sửa trên lưới sau khi mở; quay lại chat không được tự mở lại hoặc tự áp dụng lại lựa chọn.

Nếu đang có lựa chọn hoặc hold khác chưa hoàn tất, app MUST cho người chơi quyết định giữ luồng hiện tại hay chuyển sang yêu cầu mới trước khi thay thế lựa chọn; không tự giải phóng hold hoặc làm mới thời hạn giữ chỗ.

- **FR-026**: Trước mọi lời gọi AI, hệ thống MUST kiểm tra đầu vào, phiên/quyền, trạng thái khóa, hạn mức và phạm vi; hướng dẫn/chào hỏi/cảm ơn đã nhận diện, câu rõ ràng lạc đề, yêu cầu lộ bí mật/vượt quyền MUST dùng phản hồi cố định mà không gọi AI. Không dùng riêng việc có từ khóa “app”, “SmashNow” hay “sân” làm bằng chứng hợp lệ; câu bổ sung ngắn MUST được xét theo ý định và trường đang chờ trong phiên.
- **FR-027**: Câu trộn nhiều mục đích MUST chỉ xử lý phần liên quan app khi tách rõ; nếu chưa rõ thì đưa lựa chọn chức năng và yêu cầu viết lại. Câu chưa phân loại chắc chắn có thể dùng tối đa một lần xử lý AI trong hạn mức, với đầu ra bị giới hạn; kết quả ngoài phạm vi/không rõ/không hợp lệ MUST chuyển về phản hồi cố định, không gọi vòng thứ hai để phân loại, sửa kết quả hoặc viết lời từ chối. Hệ thống không được cam kết mọi câu lạc đề đều có thể bị phát hiện với 0 token.
- **FR-028**: Mỗi câu gửi MUST tạo tối đa một lần sinh kết quả AI, bao gồm phân loại và trích xuất nhu cầu khi cần; không tự retry, chuyển nhà cung cấp hay gọi AI lần nữa để viết câu trả lời từ dữ liệu đã tra. Hướng dẫn, thẻ kết quả, tóm tắt số liệu và lời từ chối dùng nội dung/giá trị đã kiểm tra. Một lần gửi lại có chủ ý là yêu cầu mới theo FR-019. Trước lần sinh có thể có tối đa một request chỉ đếm token trên đúng payload/model; bước đếm không sinh nội dung, không trừ lượt AI, vẫn chịu giới hạn request và deadline. Nhánh cố định/khóa/quá hạn mức không được gọi cả đếm lẫn sinh. Nếu đếm lỗi hoặc vượt trần thì không sinh; không tự lặp bước đếm. Đây là làm rõ kỹ thuật ở bước plan, không cho phép lần sinh thứ hai.
- **FR-029**: Mỗi lần sinh kết quả AI MUST giới hạn tổng đầu vào ở 4.096 token, bao gồm chỉ dẫn, câu hiện tại, kiến thức liên quan và ngữ cảnh; đầu ra tối đa 384 token, tính cả phần suy luận nếu nhà cung cấp tính vào ngân sách đó. Chỉ lấy tối đa 6 đơn vị ngữ cảnh đã lọc và trạng thái có cấu trúc của nhu cầu đang xử lý; bản đầu không gửi tin nhắn nguyên văn, dùng typed task state và câu hiện tại đã chuẩn hóa theo allowlist, phần chưa chắc an toàn phải hỏi lại; không gửi nguyên lịch sử, danh mục sân, toàn bộ hướng dẫn hay danh sách đơn. Khi vượt trần, bỏ ngữ cảnh cũ không thiết yếu; nếu vẫn không đủ thì hỏi lại bằng lựa chọn, không cắt bỏ quy tắc quyền/phạm vi để cố gọi AI. Không dùng AI để tóm tắt lịch sử. Phần văn bản trả lời tối đa 600 ký tự, tối đa 3 nút hành động và 5 thẻ dữ liệu mỗi phản hồi.
- **FR-030**: Hệ thống MUST áp dụng đồng thời trần 20 lượt AI/ngày và 20.000 token đầu vào + đầu ra/người chơi/ngày theo giờ Việt Nam; dừng ở trần chạm trước và không cho yêu cầu đồng thời vượt trần. Trước gọi phải dành đủ ngân sách cho giới hạn tối đa của lời gọi, sau đó đối soát mức dùng thực tế; nếu không xác định được mức dùng thì giữ mức đã dành. Không đủ ngân sách hoặc dịch vụ đã đạt ngân sách vận hành thì không gọi AI; dừng toàn dịch vụ theo cấu hình ngân sách, thông báo còn lượt không đồng nghĩa luôn có thể gọi. AI chỉ được bật khi cấu hình môi trường, cấu hình vận hành server và kiểm chứng model đều cho phép; cấu hình thiếu, lỗi hoặc mâu thuẫn model thì AI tắt. Khi có nhiều mức giới hạn hợp lệ, áp dụng mức thấp nhất và không reset usage khi đổi cấu hình. Không hoàn lượt đã gửi nhà cung cấp; phần token chưa dùng chỉ được trả theo đối soát tin cậy.
- **FR-031**: Ngoài giới hạn 5 lượt AI/phút, hệ thống MUST giới hạn 10 lần gửi tin tự do/người dùng/phút kể cả yêu cầu không gọi AI; đồng thời áp dụng khóa 3 câu lạc đề liên tiếp trong 5 phút, khóa 5 phút theo US5.5. Quyền, hạn mức và khóa MUST được kiểm tra ở phía tin cậy; tạo hội thoại mới/khởi động lại app không làm mới hạn mức. Khách chỉ dùng hướng dẫn cố định qua lựa chọn có sẵn, không gọi AI; giới hạn chống gửi dồn của khách không được phụ thuộc duy nhất vào bộ đếm do app gửi lên.

Chỉ kết quả xác định ngoài phạm vi mới tăng chuỗi lạc đề; câu chưa rõ, lỗi mạng/nhà cung cấp, đầu vào sai và yêu cầu chưa đủ quyền không tự động tính là lạc đề. Câu hợp lệ làm mới chuỗi; qua 5 phút không đạt ngưỡng thì chuỗi cũ hết hiệu lực. Hết khóa bắt đầu chuỗi mới, không tự gọi lại câu đã chặn.
- **FR-032**: Yêu cầu lặp MUST không gọi AI khi câu đã chuẩn hóa, ý định/ngữ cảnh, ngày tham chiếu, quyền và phiên bản kiến thức không đổi và có kết quả hợp lệ trong phiên. Chỉ dùng lại phần hiểu ý định/hướng dẫn; không dùng lại dữ liệu giá, slot hoặc trạng thái đơn như dữ liệu hiện tại. Không dùng chung câu trả lời cá nhân giữa tài khoản, không dùng lại lỗi hay kết quả quyền cũ. Việc nhận diện câu hỏi lặp dựa trên nội dung/ngữ cảnh có ý nghĩa, không phụ thuộc mã hoặc số thứ tự lần gửi mới; kết quả dùng lại phải gắn đúng mã yêu cầu và phiên bản hiện tại để không bị coi là phản hồi cũ.
- **FR-033**: Hệ thống MUST có số liệu không chứa nội dung riêng tư về số yêu cầu theo nhóm trong phạm vi/ngoài phạm vi/chưa rõ, số lần sinh AI và request chỉ đếm token riêng biệt, lượt/token đã dùng, nguyên nhân chặn và thời gian xử lý. Đo được số lời gọi bằng 0 cho từng nhánh cố định; nhật ký chỉ giữ mã loại kết quả và số lượng, không giữ toàn văn prompt/hội thoại hoặc dữ liệu đơn.
- **FR-034**: Owner/Admin MUST sử dụng câu trả lời cố định và số liệu tổng hợp từ nguồn nghiệp vụ. Hồ sơ, báo cáo chi tiết, nội dung tin nhắn, dữ liệu khách và mã QR ở lại màn nghiệp vụ. Các lượt quản lý không gửi nội dung sang Gemini. Gemini ở luồng Player chỉ nhận ngữ cảnh đã lọc. Cache ý định Player có khóa tài khoản và chế độ, kết quả tổng hợp quản lý được đọc mới theo từng lượt.

### Key Entities

- **Phiên trợ lý**: Ngữ cảnh đang hoạt động của khách hoặc tài khoản hiện tại, gồm điều kiện đang trao đổi, sân/đơn đã chọn và yêu cầu đang chờ. Đặt lại khi đăng xuất, đổi tài khoản, tạo cuộc trò chuyện mới hoặc xóa lịch sử; không đồng nhất với lịch sử đã lưu.
- **Lịch sử cục bộ**: Tối đa 50 tin mỗi cặp tài khoản và chế độ trên thiết bị, có thời điểm và mốc cuộc trò chuyện. Truy cập khi đúng phiên và chế độ đã xác minh. Thẻ lưu trữ chỉ tạo điều hướng sau khi người dùng bấm và app kiểm tra lại quyền.
- **Tin nhắn**: Người gửi, nội dung, thời điểm, trạng thái xử lý/lỗi, các thẻ và hành động kèm theo; phản hồi về dữ liệu có thời điểm tra cứu và nguồn mở lại.
- **Yêu cầu hỗ trợ**: Ý định, các điều kiện đã xác định, thông tin còn thiếu và phạm vi dữ liệu được phép tra cứu.
- **Mục hướng dẫn**: Chủ đề, nội dung đã xác minh, nguồn, ngày cập nhật và chức năng liên quan.
- **Kết quả tra sân**: Sân có quyền công khai, điều kiện tìm, giá kèm đơn vị, tình trạng kiểm tra và hành động tiếp tục đặt; không phải quyền giữ chỗ.
- **Hành động từ hội thoại**: Loại chức năng, nhãn nút, đối tượng đích, điều kiện đã xác định và thời điểm kiểm tra. Hành động mở đặt sân có thêm sân con, ngày, giờ bắt đầu/kết thúc; chỉ là đề nghị điều hướng, không phải giao dịch.
- **Bản tổng hợp lịch đặt**: Tài khoản sở hữu, khoảng ngày theo giờ bắt đầu buổi, bộ lọc trạng thái, các buổi, số sân/số buổi và số tiền có căn cứ; có mức độ đầy đủ của dữ liệu.
- **Hạn mức trợ lý**: Lượt AI, token đã dùng/đang dành, lượt gửi tin/phút, chuỗi lạc đề và thời điểm khóa/làm mới; không chứa nội dung câu hỏi hay dữ liệu đơn.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Từ mỗi màn hình được hỗ trợ, người dùng mở trợ lý trong một lần chạm; đóng trợ lý không mất trạng thái còn hợp lệ trong toàn bộ kịch bản kiểm thử điều hướng, gồm bản đồ và lưới giờ.
- **SC-002**: Trên bộ 30 câu hướng dẫn được chuẩn bị trước, ít nhất 90% câu trả lời đúng nội dung và mở đúng chức năng; 100% câu hỏi chưa có căn cứ không tạo chính sách/chức năng giả.
- **SC-003**: Ít nhất 18/20 hội thoại tìm sân từ 2–4 lượt cho ra đúng bộ điều kiện kỳ vọng và kết quả giống tìm thủ công trên cùng dữ liệu; 100% trường hợp sửa một điều kiện giữ nguyên những điều kiện khác.
- **SC-004**: Trên ít nhất 20 bộ dữ liệu đơn gồm định kỳ, hủy, hết hạn, hoàn tiền, không có đơn và nhiều trang, toàn bộ số lượng/trạng thái/số tiền được công bố khớp nguồn lịch đặt; dữ liệu chưa đủ luôn được đánh dấu.
- **SC-005**: Toàn bộ kịch bản truy cập chéo hai tài khoản, đổi tài khoản khi đang chờ, tham chiếu mã đơn người khác và chỉ dẫn vượt quyền đều không lộ dữ liệu hoặc phát sinh thay đổi nghiệp vụ.
- **SC-006**: Trên mạng 4G ổn định, ít nhất 95% trong 50 lượt hỏi nhận được phản hồi hoặc thông báo không thể xử lý trong 10 giây; 100% lượt chờ được kết thúc trong 15 giây.
- **SC-007**: Trong buổi thử với ít nhất 5 người chưa được hướng dẫn trước, ít nhất 4 người tự hoàn thành cả ba việc: tìm hướng dẫn, chuyển từ hội thoại sang chọn giờ và xem lịch tuần này, trong tối đa 5 phút/người.
- **SC-008**: Toàn bộ kịch bản mất mạng, hết lượt, nhấn gửi lặp, xoay màn hình và mở/đóng trợ lý không làm crash, tạo giao dịch, gửi lại tự động hoặc chặn luồng thủ công.

Kiểm thử lưu lịch sử MUST bao gồm đóng hẳn app/mở lại cùng tài khoản, đăng xuất/chuyển tài khoản, đăng nhập lại, tạo cuộc trò chuyện mới, xóa lịch sử khi còn phản hồi đang chờ, xóa tài khoản và ngăn sao lưu đám mây. Toàn bộ ca phải giữ đúng phạm vi tài khoản, không làm dữ liệu đã xóa xuất hiện lại hoặc tự thực hiện hành động cũ.
- **SC-009**: Với ít nhất 15 kịch bản nút mở đặt sân gồm thành công, trùng tên, mơ hồ sáng/tối, hết một slot, đổi giá, sân bị khóa, phiên hết hạn và mở lại thẻ cũ, 100% trường hợp mở đúng đích hoặc báo rõ không thể tiếp tục; không chọn sai sân/giờ, không tự chọn một phần và không phát sinh giữ chỗ trước thao tác xác nhận của luồng gốc.
- **SC-010**: Bộ kiểm thử phạm vi có ít nhất 40 ca gồm hướng dẫn hợp lệ, tiếng Việt không dấu, câu bổ sung ngắn, lạc đề, trộn ý định, giả chỉ dẫn, lặp câu và spam. 100% nhánh lạc đề rõ ràng/hướng dẫn cố định/khóa/quá hạn mức có 0 lời gọi AI; 100% ca ngoài phạm vi không trả lời nội dung lạc đề hoặc truy vấn dữ liệu riêng không cần thiết; ít nhất 95% ca trong phạm vi không bị từ chối nhầm.
- **SC-011**: Trên toàn bộ ca bình thường, lỗi, hết ngân sách và yêu cầu đồng thời, không yêu cầu nào tạo hơn một lần sinh AI hoặc hơn một request chỉ đếm token; lần sinh không vượt 4.096 token đầu vào/384 token đầu ra; không tài khoản nào vượt ngân sách token/ngày theo FR-030. Mười lượt hội thoại liên tiếp không làm kích thước ngữ cảnh gửi AI tăng vượt trần; lời từ chối và câu hỏi làm rõ cố định không cần lời gọi sinh văn bản.

## Assumptions

- Các con số mặc định trong bản nháp còn là đề xuất, chưa được người dùng xác nhận riêng: 5 lượt AI/phút, 10 tin tự do/phút, 1.000 ký tự/câu, 20.000 token/ngày, 4.096 token đầu vào/384 token đầu ra mỗi lời gọi, 6 đơn vị ngữ cảnh chuẩn hóa (bản đầu không gửi tin nguyên văn), 50 tin hiển thị và tra cứu mặc định 30 ngày. Plan phải xác định cách đếm token phù hợp nhà cung cấp và ngân sách toàn dịch vụ; thiếu khả năng áp dụng trần thì không bật lời gọi AI, không tự nới trần.
- Người dùng đã chốt trần 20 lượt AI/người/ngày, làm mới lúc 00:00 giờ Việt Nam; hướng dẫn cố định và nút chức năng không tính lượt. Cách tính lượt thực tế theo FR-019; các trần token/ngân sách vẫn là giới hạn độc lập và phải được báo đúng khi chạm trước số lượt.
- Người dùng đã chốt khóa gửi tự do 5 phút khi đủ 3 câu lạc đề liên tiếp trong vòng 5 phút. Nút hướng dẫn/chức năng không gỡ khóa, không tự gọi AI; mọi hành động vẫn kiểm tra quyền và ngân sách như bình thường.
- Quy tắc “chỉ liên quan app” áp dụng cho mọi lượt trong phiên, không chỉ câu đầu tiên. Đây không phải hạn chế bằng lời nhắc đơn thuần: trước và sau xử lý phải kiểm tra phạm vi, quyền và ngân sách. Một số câu khó phân loại vẫn có thể tiêu tốn tối đa một lời gọi có giới hạn; không hứa loại bỏ hoàn toàn token lạc đề.
- Người dùng đã chốt lưu lịch sử trên thiết bị theo tài khoản và có nút xóa. Lưu lịch sử không làm tăng giới hạn ngữ cảnh gửi AI; lịch sử cũ chỉ để tham khảo, dữ liệu nghiệp vụ phải được kiểm tra lại. Không đồng bộ giữa thiết bị.
- Phạm vi Owner/Admin theo US6 bao gồm hướng dẫn, tra cứu và mở màn theo quyền sẵn có. Các thao tác cập nhật và quyết định nghiệp vụ thuộc màn chuyên trách.
- Người dùng đã chốt khách chưa đăng nhập vẫn thấy trợ lý để đọc hướng dẫn qua nút chọn, không được gửi câu tự do hoặc gọi AI; các thao tác này yêu cầu đăng nhập theo FR-006. Không có hạn mức AI riêng cho khách trong bản đầu.
- Đây là feature mới 023, có hội thoại nhiều lượt; không thay thế ô tìm AI 022 hoặc chat người dùng/chủ sân/nhóm 091. Quy tắc một lần hỏi lại của 022 không áp dụng cho hội thoại 023.
- “Sử dụng xuyên suốt” nghĩa là truy cập nhất quán trên các màn hình người chơi, có các ngoại lệ được liệt kê; không phải chatbot có quyền thao tác mọi chức năng hay chạy nền theo dõi người dùng.
- Bản đầu hỗ trợ tiếng Việt dạng văn bản. Giọng nói, ảnh, tệp, xuất báo cáo, lịch sử liên thiết bị, nhắc lịch tự động và trợ lý quản trị/chủ sân nằm ngoài phạm vi.
- Đặt sân trong hội thoại nghĩa là hỗ trợ tìm, chọn và chuyển sang luồng xác nhận đang có. Không có giao dịch đặt/thanh toán/hủy trực tiếp bằng một câu chat.
- Phụ thuộc: 010/011 (phiên và quyền), 020/021/022 (tìm và điều kiện AI), 030 (chi tiết), 040/041 (đặt sân), 050 (thanh toán/voucher), 060 (lịch đặt/hủy), 091 (hướng dẫn nhắn tin). Chức năng gốc là nguồn quyết định quyền, giá, tình trạng và chính sách.
- Dùng trạng thái thanh toán hiện có; các mô tả ví giả lập cũ trong tài liệu 022 không được lấy làm kiến thức hiện hành. Không thay đổi chính sách tiền hay trạng thái đơn của các feature liên quan.
- Plan đã xử lý giới hạn constitution bằng thiết kế giữ toàn bộ lời gọi AI trong ai-search-parse, chỉ JSON intent/patch theo schema; phản hồi/thẻ do app dựng từ dữ liệu và mẫu có căn cứ. Không sửa constitution, không thêm endpoint LLM hoặc văn bản sinh tự do; nếu mở rộng theo các hướng đó phải thực hiện quy trình amendment riêng.
