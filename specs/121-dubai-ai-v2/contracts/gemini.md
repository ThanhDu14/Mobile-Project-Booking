# Giao tiếp 023 v2 và phục hồi

Kế thừa [hợp đồng 023](../../023-ai-chatbot/contracts/assistant-api.md). Giữ đường gọi ai-search-parse và dạng payload cũ. Không thay đổi yêu cầu tìm kiếm 022. Tất cả phần mở rộng dưới đây là thiết kế dự kiến.

## Người chơi

- ASSISTANT_PARSE giữ requestId, conversationId, contextRevision, text và context đã giới hạn. Chỉ lấy người dùng từ xác thực. Phản hồi thành công giữ intent, patch, usage và các trường tương quan của 023. Không tin cậy ID, giá, quyền hay đích điều hướng do model tạo.
- ASSISTANT_USAGE trả tình trạng cá nhân, không gọi model. Không suy ra kết nối khỏe chỉ từ serviceAvailable. Làm mới khi người chơi chủ động thử lại sau gián đoạn. Không để kết quả cũ ghi đè phiên mới.
- Lỗi giữ error.code tương thích, thêm trường tùy chọn trong error gồm supportId là mã đối chiếu, reason thuộc AUTH_REQUIRED, PERSONAL_LIMIT, SERVICE_LIMIT, BUSY, UNAVAILABLE, TIMEOUT hoặc UNKNOWN và retryAfterSeconds là số nguyên dương khi biết chắc. Ví dụ giả lập:

```json
{"error":{"code":"MODEL_UNAVAILABLE","reason":"BUSY","retryAfterSeconds":30,"supportId":"ac12ef50-5f40-4bdd-a02f-fbeaa9e20251"}}
```

Ứng dụng cũ bỏ qua trường mới. Ứng dụng mới đọc được phản hồi cũ, bỏ trường lạ, không trình bày lỗi thô. Mất mạng thiết bị do máy xác định, không suy ra từ mọi lỗi 503.

## Điều phối tại ai-search-parse

Giữ các action của 022, ASSISTANT_PARSE, ASSISTANT_USAGE và ASSISTANT_ADMIN. ASSISTANT_OPERATIONS và ASSISTANT_OPEN kiểm tra lại quyền Chủ sân hoặc Admin ở mỗi lần đọc hay mở màn hình. Người chơi không được dùng hai action quản lý này.

Câu ngoài phạm vi được ghi nhận trước khi xét địa điểm cá nhân. Với câu tìm sân gần nhà, trường hoặc nơi làm việc chưa biết, hỏi khu vực qua missingField=location trước khi truy xuất hướng dẫn, đếm token và giữ ngân sách. Câu tìm sân dùng bộ lọc nghiệp vụ, không dùng lược đồ trả lời hướng dẫn.

## Đối chiếu từng lượt

- Giữ requestId làm định danh chống xử lý trùng. Server tạo supportId dạng UUID v4 độc lập cho mỗi lần tiếp nhận, kể cả khi từ chối trước xác thực. Không dùng mã này để cấp quyền hay truy vấn công khai. Không ghi requestId, uid hoặc nội dung riêng vào nhật ký.
- Với ASSISTANT_PARSE thành công, thêm supportId và source ở cấp ngoài cùng. Với lỗi, đặt cả hai trong error. Giá trị source do server gán, gồm GENERATED khi có kết quả sinh mới hợp lệ, CACHE khi tái sử dụng, FIXED khi xử lý cố định, REPLAY khi phát lại kết quả cùng lượt và FAILED khi lỗi. Không sao chép nhãn GENERATED hay mã cũ khi trả từ cache hoặc phát lại.
- Ứng dụng tạo localId ngẫu nhiên cho mỗi lần gửi, ghép với supportId khi có phản hồi. Tách nguồn server khỏi kết quả hiển thị DIRECT, MODEL, CACHED, FALLBACK hoặc ERROR. Ví dụ khi server sinh thành công nhưng đọc sân thất bại, lưu GENERATED và FALLBACK hoặc ERROR. Lượt chỉ xử lý trên máy, mất phản hồi hoặc server cũ thiếu mã thì để supportId trống, không tạo bằng chứng thay thế. Không hiển thị các nhãn này trong hội thoại.
- Trong bản thử, đối chiếu bằng localId và supportId với sự kiện server cùng mã, giai đoạn, số lần đếm và sinh, kết quả xác thực và trạng thái hiển thị cuối. Không đưa metadata vào prompt, lịch sử chat hay dữ liệu cache. Chỉ trả phần mở rộng cho client v2 qua tiêu đề X-Assistant-Version bằng 2. Client v2 gửi tiêu đề này cho 023, không sửa body 022. Client thiếu tiêu đề luôn nhận đúng hợp đồng cũ.

## Chẩn đoán chỉ cho vận hành

| Bằng chứng | Phân loại nội bộ | Hành động |
|---|---|---|
| Phiên hết hạn, tài khoản bị giới hạn | AUTH | Xử lý trong phiên, không khóa AI chung |
| Cờ tắt, thiếu cấu hình, sai model đã duyệt | CONFIG_OFF, CONFIG_MISSING, MODEL_MISMATCH | Dừng 023, phân biệt tắt chủ động với lỗi |
| Sổ cá nhân hết lượt hoặc token, sổ chung thiếu | USER_TURNS, USER_TOKENS, GLOBAL_BUDGET | Chặn đúng phạm vi trước khi đếm, nêu thời điểm đặt lại nếu biết |
| Nhà cung cấp xác nhận khóa bị từ chối hoặc model không hỗ trợ | PROVIDER_AUTH, MODEL_UNSUPPORTED | Chặn riêng 023 theo phiên bản cấu hình và yêu cầu kiểm chứng |
| HTTP 429 RESOURCE_EXHAUSTED, QuotaFailure chỉ chứa giới hạn số lần sinh mỗi ngày theo dự án và model | DAILY_QUOTA | Khi đã cấu hình hai khóa riêng khác nhau, ghi ngày theo giờ Thái Bình Dương vào assistantRuntime/providerQuota cho vị trí vừa dùng. Lượt mới dùng dự phòng. Nếu cả hai đã hết thì dừng trước bước giữ ngân sách. Qua nửa đêm ưu tiên lại khóa chính. |
| Tín hiệu giới hạn ngắn hoặc hết quota đã xác nhận | RATE, PROVIDER_QUOTA | Tôn trọng thời gian chờ hoặc mốc cấp lại, không chuyển khóa |
| Hết thời gian, mất kết nối phía dịch vụ, dịch vụ gián đoạn | TIMEOUT, TRANSPORT, SERVICE_DOWN | Dự phòng ngay, không tự thử lại |
| Sai phiên bản hoặc quy tắc tính token, sai cấu trúc kết quả | CAPABILITY_CHANGED, INVALID_RESULT | Chặn khả năng đã thay đổi. Loại riêng kết quả sai cấu trúc |
| Đọc dữ liệu sân hoặc đơn thất bại | READ_FAILED | Không coi là kết quả rỗng hay lỗi khóa |
| Không đủ tín hiệu | UNKNOWN | Ghi bước lỗi và bước kiểm tra kế tiếp, giữ nguyên trạng thái chung |

Chỉ ánh xạ tín hiệu nằm trong danh sách cho phép, đọc phản hồi có giới hạn và loại bỏ nội dung ngay sau phân loại. Riêng HTTP 403 không chứng minh khóa hỏng, 429 không xác định thời gian hết quota. Không tiết lộ chẩn đoán nội bộ qua error.reason. Không tính lần đếm thành lần sinh.

### Phân loại lỗi ở COUNT và GENERATE

Phân biệt mã HTTP từ Gemini với lỗi đăng nhập ứng dụng. Dùng danh sách mã lý do được duyệt từ phản hồi có giới hạn, không so khớp văn bản tự do. Bảng dưới là quy ước xử lý của DuBai, đối chiếu [hướng dẫn xử lý lỗi Gemini](https://ai.google.dev/gemini-api/docs/troubleshooting).

| Tín hiệu từ nhà cung cấp | Khi đủ căn cứ | Khi thiếu căn cứ |
|---|---|---|
| 400 | API_KEY_INVALID → PROVIDER_AUTH. INVALID_ARGUMENT kèm lỗi trường đầu vào → INVALID_PAYLOAD | UNKNOWN, rà cấu trúc yêu cầu |
| 401 hoặc 403 | Xác nhận khóa sai hoặc bị thu hồi → PROVIDER_AUTH. Từ chối quyền đã xác nhận → PROVIDER_PERMISSION | UNKNOWN, kiểm tra quyền dự án và giới hạn khóa, không đăng xuất người chơi |
| 404 | Model hoặc phương thức không hỗ trợ đã được xác nhận → MODEL_UNSUPPORTED | UNKNOWN, rà đường dẫn và phiên bản |
| 429 | Giới hạn theo phút → RATE. Hết ngân sách nhà cung cấp theo ngày → PROVIDER_QUOTA | UNKNOWN, báo BUSY và chỉ dùng thời gian chờ hợp lệ nếu có |
| 500 hoặc 503 | SERVICE_DOWN khi xác nhận nguồn lỗi là Gemini | Nếu chưa biết nguồn, ghi UNKNOWN kèm giai đoạn |
| Không có phản hồi | TIMEOUT khi hết hạn, TRANSPORT khi kết nối bị ngắt rõ ràng | UNKNOWN |
| 2xx nhưng dữ liệu sai | INVALID_RESULT nếu sai cấu trúc. CAPABILITY_CHANGED chỉ khi xác nhận khác phiên bản hoặc vi phạm quy tắc đếm đã duyệt | Không xem là sinh thành công |

Chỉ PROVIDER_AUTH, PROVIDER_PERMISSION có bằng chứng mất quyền cấu hình, MODEL_UNSUPPORTED và CAPABILITY_CHANGED đã xác nhận mới được chặn lâu dài ở bước gọi nhà cung cấp. Cấu hình thiếu hoặc tắt tuân theo cổng cấu hình riêng. Các lỗi tạm thời dùng dự phòng, giữ nguyên trạng thái chung. Nếu nhiều dấu hiệu mâu thuẫn, chọn UNKNOWN và giữ bước kiểm tra tiếp theo. Không dùng một mã HTTP đơn lẻ làm lý do đổi khóa. Tất cả mã nội bộ được thu gọn về reason công khai theo hành động người chơi, không trả chi tiết của nhà cung cấp.

## Vận hành

ASSISTANT_ADMIN chỉ nhận quyền vận hành riêng. STATUS chỉ đọc. CHECK_FLOW dùng câu công khai cố định khi đang bật. Không dùng CHECK_FLOW để chứng minh hai luồng của SC-002. DISABLE thắng mọi kết quả kiểm chứng bắt đầu trước nó.

1. CHECK_ONLY chạy được khi cờ phục vụ người chơi trong assistantRuntime/config đang tắt. Kiểm tra quyền trước khi đọc cấu hình. Từ chối khi cờ môi trường AI_CHAT_ENABLED tắt, thiếu khóa hoặc cấu hình bắt buộc, model chưa được duyệt, thiếu ngân sách hoặc lệnh kiểm tra khác đang chạy. Không nhận model, câu hỏi, uid hoặc tham số bỏ qua kiểm soát từ client.
2. Tạo cấu hình kiểm chứng riêng chỉ tồn tại trong lần gọi quản trị, dựa trên model được duyệt và mức trần thấp nhất. Không sửa cờ enabled hoặc capability đang lưu, không gọi luồng parse dành cho người chơi, không bỏ kiểm tra enabled trong provider thông thường. Dùng đúng một câu công khai cố định, tối đa một lần đếm và một lần sinh. Ghi riêng số liệu kiểm tra và đối soát ngân sách kể cả khi lỗi.
3. CHECK_ONLY, CHECK_FLOW và CHECK_ENABLE chia sẻ giới hạn tối thiểu 60 giây giữa hai lần kiểm tra và trần chung. Đặt chỗ kiểm tra nguyên tử trước khi gọi. Chỉ trả mã đối chiếu, trạng thái, bước, lý do đã lọc và số liệu sử dụng cho người vận hành. Kết quả cũ mất hiệu lực khi phiên bản cấu hình thay đổi.
4. CHECK_ONLY thành công vẫn để dịch vụ tắt. Chỉ lệnh CHECK_ENABLE riêng có quyền mới được kiểm chứng lại rồi bật nếu cùng phiên bản và không có DISABLE xen giữa. Không tự bật, tự thử lại hoặc chuyển khóa.

## Hạn chờ và dự phòng

Android giữ hạn hiển thị 10 giây. Lượt xử lý có tối đa 9 giây. Nếu có hướng dẫn ngoại tuyến hoặc nhận diện chắc chắn câu hỏi xếp hạng, Android chờ ASSISTANT_PARSE tối đa 7.850 ms trong hạn này. Khi AI bận, hết hạn, hết hạn mức hoặc mất kết nối, ứng dụng có thể dùng hướng dẫn có sẵn hoặc đọc dữ liệu Tìm sân trong tối đa 1 giây. Chỉ áp dụng xếp hạng khi nhận diện được toàn bộ câu, xác minh quận đang hoạt động nếu có và dùng ngày Việt Nam cho “nay”. Nếu không xác minh được quận, không mở rộng tìm kiếm. Khi không đọc được dữ liệu, cho mở Tìm sân. Nếu hết phiên, yêu cầu đăng nhập lại.

Handler có 8 giây từ lúc nhận, tối đa 2 giây cho COUNT. Sau COUNT và ghi nhận ngân sách, nếu còn tối đa 700 ms thì dừng trước khi phát lệnh sinh và giải phóng phần giữ chỗ. GENERATE dùng tối đa 6.500 ms và chừa 350 ms trong thời gian còn lại để xử lý kết quả. Không tự gửi lại. Sau khi phát lệnh sinh, server đối soát kết quả muộn trên cùng requestId. Ứng dụng chỉ hiển thị kết quả khớp với tài khoản, hội thoại và phiên bản ngữ cảnh hiện tại.

Với câu xếp hạng độc lập, chỉ gửi trường cần cho phân loại, ngày và quận nếu có. Những câu có bộ lọc khác hoặc ngữ cảnh nối tiếp vẫn dùng lược đồ đầy đủ. Ngày bộ lọc dùng `yyyy-MM-dd` theo giờ Việt Nam, khóa hạn mức tiếp tục dùng `yyyyMMdd`.

Với 023, sau khi xác thực, kiểm tra cache, cấu hình và giữ ngân sách, handler có thể chuẩn bị kết nối HTTPS nếu chưa có phản hồi trong 45 giây. Dùng một HEAD đến đường dẫn gốc của máy chủ Gemini, không chuyển hướng, không khóa, cookie, nội dung hay đường dẫn model. Các lượt đồng thời dùng chung thao tác này trong cùng tiến trình. Không dùng mã HTTP của HEAD để đánh giá trạng thái model. Chờ tối đa 2,5 giây trong tổng 8 giây và bỏ qua nếu còn tối đa 5 giây. Đây là bước tùy chọn trước COUNT. Chỉ gửi tối đa một COUNT và một GENERATE. Log nội bộ ghi connectMs, countMs, generateMs, hạn thực tế generateBudgetMs và thời gian tới khi nhận tiêu đề HTTP generateHeadersMs. Không có generateHeadersMs nếu yêu cầu dừng trước khi nhận tiêu đề.

Khi có lỗi sớm, chuyển ngay sang [hỗ trợ trực tiếp](player.md). Khi ASSISTANT_PARSE đã bắt đầu và kết quả chưa rõ do hết giờ, mất kết nối hoặc thiếu phản hồi hợp lệ từ cổng dịch vụ, giữ mã lượt trong bộ nhớ và cho “Kiểm tra kết quả”. Cũng giữ mã khi đã nhận tiêu chí nhưng mất kết nối lúc đọc sân hoặc lịch. Nếu chỉ đọc dữ liệu tại máy mà chưa gọi ASSISTANT_PARSE thì không có lượt AI để tra cứu. Nhập lại cùng câu khi lượt đó còn chờ cũng chỉ tra cứu. ASSISTANT_USAGE gửi requestId cũ, không kèm câu hỏi và không gọi Gemini. Mỗi giây chỉ kiểm tra một lần.

- Nếu còn PENDING hoặc việc kiểm tra tạm thời thất bại, giữ nguyên lượt để kiểm tra sau. Nếu tiến trình dừng mà chưa ghi kết quả sau hạn 13 giây của sổ yêu cầu, lần kiểm tra sẽ kết thúc lượt bằng MODEL_TIMEOUT. Giải phóng phần giữ chỗ trước khi sinh. Sau khi đã phát lệnh sinh, vẫn tính đúng một lượt và đối soát theo hợp đồng 023.
- Nếu phát lại lỗi đã ghi, error.source là REPLAY. Nếu máy chủ trả thông tin hạn mức và serverNow nhưng không có requestId thì không tìm thấy lượt. Nếu chưa tìm thấy trong 9 giây đầu từ lúc bắt đầu phân tích, giữ mã để người dùng kiểm tra sau vì server có thể chưa ghi nhận yêu cầu. Khi đã có lỗi kết thúc được phát lại hoặc khi tra cứu sau khoảng chờ này vẫn không có mã, cho “Thử lại” kèm cảnh báo trước khi gửi lượt mới.
- Nếu hết phiên sau khi làm mới xác thực, yêu cầu đăng nhập lại và ẩn nút thử lại.
- Khi đổi tài khoản, chuyển hoặc xóa hội thoại, bỏ liên kết với lượt cũ.

Chỉ cho gửi khi đủ điều kiện, cảnh báo khả năng tốn lượt trước khi gửi. Không khởi động thêm truy vấn kéo dài quá hạn. Nếu chưa đủ dữ liệu, cung cấp lối đi thủ công.
