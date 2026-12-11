# Contract: UI, domain bridges và navigation

## 1. Host và hội thoại

MainActivity giữ host qua `core/assistant/AssistantHost` và navigator interface, nhận visibility theo NavDestination/mode. Icon DuBai rộng 56dp trong container trong suốt, thay cho dải nền toàn chiều ngang của dock cũ. Không dùng SYSTEM_ALERT_WINDOW hoặc thêm permission.

DuBai hiện tại các màn Player đã định nghĩa, màn chính của Owner đã duyệt và màn chính trong `nav_admin`. Ẩn tại auth/OTP/QR, xác nhận giao dịch, chi tiết hồ sơ và báo cáo, nội dung hội thoại khách hàng và khi dialog đang mở. Chạm icon để mở dialog toàn màn, kéo để di chuyển icon trong vùng nội dung. Dialog nằm trên NavHost; hệ thống Back đóng dialog trước. Nút DuBai kiểm tra lại quyền rồi đưa màn đích lên ngăn xếp để Back trả về cùng mục nguồn.

`AssistantViewModel` thuộc lifecycle phù hợp host hội thoại, StateFlow và Channel effect; không Firebase SDK. Session epoch tăng khi logout/mode change/clear; close/open giữ working context, logout xóa context nhưng giữ encrypted history. Guest chỉ chips/FAQ, không ô gửi tự do.

## 2. Actions allowlist

| Type | Required payload | Kiểm tra khi bấm |
|---|---|---|
| OPEN_SEARCH | validated criteria | Catalog/window/unit; không tự nới điều kiện |
| OPEN_VENUE | venueId, optional window | Public active venue và quyền xem |
| OPEN_BOOKING_GRID | venueId,courtId,date,startTime,endTime,actionId,priceConstraint? | Auth, court thuộc venue, toàn khoảng giờ/giá/slot |
| OPEN_RECURRING_BOOKING | venueId,actionId | Auth, venue active và đọc isRecurringAccepted thành công true |
| OPEN_MY_BOOKINGS | typed tab/range | Own uid, tab mapping, range còn hợp lệ |
| OPEN_BOOKING_DETAIL | bookingId, recurringGroupId? | Own booking, không tin ID trong text/AI |
| OPEN_GUIDE | guideTopic enum, version | Chủ đề có thật; không URL tùy ý |

ActionId UUID tạo bởi app sau resolve dữ liệu thật, không do model. Không xử lý URI `intent:`, Javascript, web hoặc destination string tùy ý. Policy mở hủy/thanh toán từ chi tiết đơn hiện có; không action mới gọi trực tiếp transaction. Model không được gọi API gửi chat091.

## 3. Booking grid 040

Mở rộng Safe Args của bookingSlotGridFragment bằng `courtId:String?` và `assistantActionId:String?`; giữ venueId/date/startTime/endTime hiện có (yyyyMMdd/HHmm). Caller cũ không truyền field mới vẫn giữ hành vi chọn ngày/cuộn giờ, không tự preselect sân bất kỳ.

Ví dụ typed action: venue A thực, court1 thuộc A, date 20261210, start0600,end0700. “6h” không rõ sáng/tối phải hỏi, không mặc định0600. Cả action và args đều là đề nghị, không chứng minh còn trống.

Thứ tự VM:

1. Validate auth/date≤30ngày/giờ chưa bắt đầu, step30phút, 2–8 slot/sân, court hoạt động thuộc venue và operating hours.
2. Tải đủ active courts, giá/ngày và snapshot busy slots của ngày yêu cầu. Loading hoặc cache chưa đủ không được coi available; cần nguồn cập nhật hợp lệ.
3. Resolve đúng slot IDs từ dữ liệu hiện có; xác minh toàn khoảng liên tục. Nếu bất kỳ slot không available, không preselect phần còn lại và không tự đổi court/time. Hiện conflict và để người chơi chọn lại.
4. Trước mọi thay đổi selection hoặc consumed marker, nếu đang có selection/hold khác thì hỏi giữ luồng hiện tại hay chuyển; không giải phóng hold ngầm hoặc reset timer. Nếu từ chối chuyển, giữ nguyên dữ liệu; nếu đồng ý thì kiểm tra lại slot/giá sau quyết định.
5. Khi toàn khoảng hợp lệ và đã giải quyết xung đột, apply qua selection use case để tính tổng/deposit, gắn consumed actionId trong SavedStateHandle, cuộn tới đúng hàng/cột. Không gọi holdSlotsAtomic tại bước này.
6. Realtime cập nhật sau chọn vẫn theo cơ chế 040 bỏ slot bị mất/báo conflict; chỉ nút tiếp tục gốc mới giữ chỗ transaction. Lúc đó requestId booking mới, không reuse chatbot requestId.

Rotate/recollect/onResume/back không apply actionId đã consumed. Nếu user cố ý bấm lại thẻ cũ, navigator revalidate; không ghi đè lựa chọn hiện có mà chưa hỏi. Giá mới khác thẻ phải hiển thị và người chơi xem lại trước tiếp tục.

## 4. Domain bridge interfaces

AssistantSearchReader gọi `feature.search.domain.CourtSearchRepository`; AssistantBookingReader gọi `feature.booking.domain.repository.BookingRepository`; AssistantMyBookingsReader gọi `feature.booking_management.domain.BookingManagementRepository`. Bridge nằm assistant data, chỉ import domain cross-feature, không khởi tạo Firestore data implementation khác feature.

Thêm read-only date-range method ở domain060 nếu getPage(tab,cursor) chưa đáp ứng range. Ownership luôn current session uid ở datasource, không userId từ question. DTO report có cursor/complete/partialReason. Khung giờ, price unit và địa điểm phải khớp tìm kiếm thủ công020. Nếu sắp xếp gần cần vị trí, theo permission hiện có, không ngầm xin/truyền vị trí sang AI.

Cập nhật quote hủy bằng estimateQuote của060, không gọi cancelBooking. Tiền Long VND; room/group tài chính không phân bổ thì ghi không xác định. Business data chỉ ở app/domain, không đưa vào prompt ngay cả khi lời hỏi có tham chiếu “đơn này”.

## 5. Knowledge và source

GuideTopic/resources có version + updatedAt + source feature. Dùng nội dung hiện hành của050/060, không copy FAQ ví giả lập cũ trong022. Câu support login/map/payment chỉ hướng dẫn và mở màn liên quan, không khẳng định root cause hoặc yêu cầu OTP/password. Scope không dựa keyword tên app đơn lẻ.

Tối đa600 ký tự văn bản,5 thẻ,3 action; nguồn/time/completeness hiển thị với dữ liệu động. Các nút “chọn ngày/giờ/tác vụ” là chip typed, không bắt buộc generation; nếu tạo request server thì có budget/rate gate tương ứng. Không cần AI để viết refusal hoặc summary tài chính.

Read contract khoảng ngày060 dùng query userId==currentUid, startAt≥from, startAt<to, orderBy(startAt,documentId) và cursor cùng chiều; composite index trong firestore.indexes.json được kiểm tra trên Emulator. Thiếu index/network không fallback đọc toàn bộ dữ liệu rồi lọc; trả lỗi hoặc partial rõ ràng. Mỗi page tối đa50, cap tổng200buổi, recurring rows vẫn deduplicate theo bookingId. Search020 có complete/capped: không render kết quả đang tải hoặc capped như danh sách đầy đủ.

## 6. Mở form lịch định kỳ 041

RECURRING → resolve venue có quyền → đọc RecurringBookingRepository.isRecurringAccepted(forceRefresh=true). Chỉ true đã xác minh mới tạo OPEN_RECURRING_BOOKING. false báo không hỗ trợ; lỗi/mất mạng báo chưa kiểm tra được, không mở bằng fallback true. Bấm nút kiểm tra lại rồi vào bookingRecurringConfigFragment bằng venueId. Dùng route global/player graph, không phụ thuộc action chỉ có ở grid040. Không truyền courtId/date/weekdays/weeks vào form hiện chỉ nhận venueId; không tự chọn, tính chuỗi, giữ lịch hoặc xác nhận. Muốn mở rộng prefill041 cần cập nhật spec/contract sau, không làm ngầm.

Kiểm thử bắt buộc: cơ sở hỗ trợ, không hỗ trợ, lỗi lookup, đổi hỗ trợ trước khi bấm, venue mơ hồ/khóa, bảo toàn route thường040 và không phát sinh recurring hold.

## 7. Guard yêu cầu hiện tại và TOTAL

Mọi effect/render/history phải khớp tuple uid/epoch/conversationId/contextRevision/currentRequestId, cả khi response parser hoặc domain Flow tới muộn trong cùng hội thoại. Thay đổi nhu cầu tăng revision; không chỉ kiểm tra epoch. Callback cũ bị bỏ, server vẫn settle quota của UUID đã gửi.

TOTAL cần window rõ và quote của đúng court còn trống, cộng các slot bằng pricing hiện hành trước voucher. Không áp ngân sách tổng vào filter per-hour020, không chia/ceil ngân sách để quyết định hợp lệ. Ví dụ149.000đ/2giờ loại quote150.000đ dù threshold/giờ bị làm tròn lên75.000đ. HOUR giữ quy tắc020. Nếu giá mới vượt TOTAL khi bấm thẻ, không tự chọn sẵn và không tự tăng ngân sách; báo để người chơi điều chỉnh rõ ràng. Thẻ phải ghi đơn vị và giá trước voucher, không đồng nhất tổng với tiền cọc.

priceConstraint của action là snapshot typed `{unit:HOUR|TOTAL,minVnd?,maxVnd?}` do app lấy từ nhu cầu đã xác định, không từ URL/model ID. Action lịch sử giữ constraint này để revalidate đúng ngân sách khi bấm lại, không dùng nhầm budget của một nhu cầu khác đang mở. Bấm thẻ lịch sử có chủ ý bắt đầu revision/working context mới từ payload an toàn, revalidate dữ liệu rồi mới phát navigation effect gắn tuple hiện tại; không tự phát effect của tuple lúc thẻ được tạo.

## 8. History operation gate và phản hồi từ cache

ViewModel không tự ghép/xóa file. History repository và session coordinator dùng cùng per-uid operation gate Singleton; append/clear/load/key lifecycle và invalidation epoch/revision được tuyến tính hóa cùng file commit theo data-model §12. Khi đang xóa hiển thị trạng thái chờ, chặn submit/late effects; chỉ báo thành công sau file/sidecars/key đã xóa, writer cũ không thể ghi lại. Lỗi xóa giữ barrier và cho retry, không trình bày như đã xóa xong.

Cache semantic chỉ tái dùng intent; envelope trả về phải gắn UUID/revision hiện tại để coordinator chấp nhận. Request cũ giữ tuple cũ vẫn bị bỏ. Tái dùng intent không bỏ qua query nguồn, action revalidation hoặc bảo vệ giá/slot/own data.

## Đích Quản lý sân và Quản trị

| Chế độ | Đích mở |
|---|---|
| Owner | Đơn đặt, Lịch sân, Tin nhắn, Cơ sở của tôi, Thống kê |
| Admin | Hồ sơ chờ duyệt, Báo cáo đang mở, Quản lý người dùng, Quản lý cơ sở, Công cụ |

Tin nhắn Owner dùng route hiện hữu trong graph chat dùng chung. Các đích Owner còn lại dùng `nav_owner`. Chế độ và tài khoản tham gia kiểm tra trạng thái lịch sử, lựa chọn cơ sở và phản hồi, kể cả khi quãng chờ mạng kéo dài qua lúc chuyển graph.

Các nút mở màn và gợi ý nhanh của Owner và Admin nằm chung một hàng cuộn ngang ngay trên ô nhập, dùng cùng thanh gợi ý với Player.

Ở chế độ Owner và Admin, hàng dừng khi nhấc tay để lần chạm tiếp theo đến đúng nút. Nút tra cứu đưa câu hỏi vào hội thoại đang dùng. Khi tra cứu cần cơ sở, bộ chọn tiếp tục câu hỏi đó với cơ sở được chọn.

Nút mở màn chỉ đóng chat sau khi `ASSISTANT_OPEN` cho phép và NavHost chuyển đến đích. Lỗi mở màn xuất hiện trong chat. Khi backend từ chối quyền quản lý của phiên, DuBai xóa dữ liệu đang hiển thị và giữ thông báo quyền trong hộp thoại hiện tại.

Lối tắt hàng đợi của Admin mở mục Chờ duyệt hoặc Đang mở trên một mục NavHost mới. Mỗi mục giữ bộ lọc trạng thái riêng để Back phục hồi màn nguồn, kể cả khi hai mục cùng thuộc một hàng đợi.
