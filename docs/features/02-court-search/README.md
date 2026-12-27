# Nhóm 2 — Tìm kiếm sân

| Thuộc tính | Giá trị |
|---|---|
| Mã nhóm | `02` |
| Vai trò sử dụng | Người chơi |
| Thành viên phụ trách | A |
| App tham khảo | Alobo |
| Trạng thái | 🟨 Đang làm (020, 021, 022 có phần chính; 021 đã thử trên Galaxy A54, còn nghiệm thu thủ công) |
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

## Bản đồ 021 · 26/12/2026

[Đặc tả](../../../specs/021-court-map/spec.md) · [Kế hoạch](../../../specs/021-court-map/plan.md) · [Task](../../../specs/021-court-map/tasks.md) · [Cách kiểm thử](../../../specs/021-court-map/validation.md)

Danh sách, bản đồ và sân gần bạn dùng chung kết quả của 020. Khi cần hiển thị toàn vùng hoặc tìm sân gần nhất, ứng dụng tiếp tục đọc các trang sau 20 sân đầu. Sân ẩn bị loại ở truy vấn, sân thiếu tọa độ vẫn có thể xuất hiện trong danh sách. Khi thu hồi quyền vị trí, màn hình xóa tọa độ và khoảng cách khi quay lại.

Galaxy A54, Android 14, giao diện tối, dữ liệu giả lập tại Quận 10. [Cụm 8 sân ở mức 12](screenshots/021/K3.png) · [Marker đã chọn và thẻ giá](screenshots/021/K5.png). Ảnh minh họa trạng thái hiển thị. Bài kiểm thử chuyển sang mức 17 bằng mã, thao tác chọn sân qua nút trợ năng rồi kiểm tra camera khi quay lại từ chi tiết.

[Tablet hai cột, chế độ sáng](screenshots/021/T1.png)

Ngày 28/12/2026 trên Galaxy A54, vị trí mẫu P1 do bộ thử cung cấp. [N2 · Sân gần bạn](screenshots/021/N2.png) hiển thị Nụ Cười cách 550 m và K3 cách 1,1 km. [K17 · Vị trí của tôi](screenshots/021/K17.png) hiển thị marker và thẻ Nụ Cười ở mức phóng 15. Bản sao trên Emulator bỏ các áp phích chứa số điện thoại. Dữ liệu bản đồ © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright).

[Biên bản 38 kịch bản](../../../specs/021-court-map/device-review.md) tách kết quả trên thiết bị, kiểm thử tự động và các bước thủ công còn thiếu.

### SC-001 · 20 lượt mỗi kịch bản

Máy ảo API 34 dùng LTE giả lập (173/58 Mbps, trễ bổ sung 0 ms), Wi-Fi tắt, Firestore Emulator qua 10.0.2.2. Đo từ lúc gọi repository tới lần đầu có sân và tới khi xử lý hết kết quả, gồm tạo overlay, không tải tile. Kịch bản 6 đo bộ chọn sân gần P1. P95 là mẫu thứ 19 khi sắp tăng dần. [Dữ liệu đo](../../../specs/021-court-map/sc001.txt) chỉ gồm số vòng, kịch bản từ 0 đến 5, số đọc tích lũy và thời gian. Đây là số đo cục bộ, chưa phản ánh độ trễ cloud hoặc thời gian vẽ đủ bản đồ trên 4G thật.

| Kịch bản | Đầu p50/p95 (ms) | Cuối p50/p95 (ms) | Đọc min–max |
|---|---:|---:|---:|
| 1. Q10 | 100.5/337 | 141/379 | 26–26 |
| 2. Q10 có giờ | 1522.5/3111 | 1563/3157 | 237–237 |
| 3. Q10 có cache | 492.5/1019 | 540/1078 | 51–51 |
| 4. Q3 | 141/197 | 177/262 | 26–26 |
| 5. Q12 | 56/126 | 56/126 | 5–5 |
| 6. Gần P1 | 252.5/490 | 285/553 | 26–26 |

**Kịch bản 2 chưa đạt**. Khung ngày mai 19–21 giờ có 17/20 lượt xong trong 3 giây. Kết quả lên theo trang, nhưng cả hai lượt chậm nhất đều vượt 3 giây ngay từ trang đầu. Nên đo lại với trang đầu nhỏ hơn khi kiểm tra khung giờ, giữ nguyên thứ tự và đối chiếu kết quả với danh sách. Tái sử dụng cache sân con và bảng giá giảm từ 237 xuống 51 lượt đọc.

**Kịch bản 6 vượt mục tiêu 15 lượt**. Đếm toàn bộ snapshot của lần tìm chung 020, tính ít nhất 1 cho truy vấn rỗng. Phép chọn gần P1 trên dữ liệu có sẵn không gọi thêm Firestore. Cần đo riêng khi mở màn hình lần đầu và khi chỉ đổi vị trí trên danh sách đã tải. Không cắt 15 sân đầu vì có thể bỏ qua sân gần hơn ở trang sau.

## Ảnh chụp tham khảo

### Tìm bằng AI 022 · Android 14 · 27–28/12/2026

Ảnh từ AVD tạm, tài khoản demo và phản hồi AI cố định. [Cách chạy lại](../../../specs/022-ai-court-search/quickstart.md) và [phạm vi đã kiểm tra](../../../specs/022-ai-court-search/validation.md).

| Kịch bản | Kết quả trên giao diện |
|---|---|
| [K2](screenshots/022-K2.png) | Quận 10, mai 19–21 giờ, tối đa 100.000 đ/giờ, có gửi xe. Dữ liệu mẫu không có sân thỏa cả bốn điều kiện. |
| [K9](screenshots/022-K9.png) | Hỏi giờ chơi và đưa ra bốn lựa chọn. |
| [K13](screenshots/022-K13.png) | Hộp thoại hủy sân và liên kết tới điều khoản. |
| [K18](screenshots/022-K18.png) | Khóa 5 phút sau ba câu lạc đề, vẫn có thể mở bộ lọc. |
| [K25](screenshots/022-K25.png) | Đã dùng 10 lượt, nút Tìm sân bị khóa, có nút Dùng bộ lọc. |
| [K26](screenshots/022-K26.png) | Khách có thể tìm tên sân và đăng nhập để dùng AI. |

[K30 trên tablet 800 dp ở chế độ tối](screenshots/022-K30.png) cho thấy hộp thoại 560 dp với bốn lựa chọn thời gian. Khi đóng rồi mở lại, câu nháp vẫn còn. [Ảnh K18 trước khi đổi giao diện](screenshots/022-tablet-dark-K18.png) ghi lại phiên bản cũ với ô nhập bên trái. Dữ liệu bản đồ © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright).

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

### DuBai V2.1

[Kiểm tra ngày 19/12](../../../specs/121-dubai-ai-v2/validation.md#v21-1912) xác nhận bốn phản hồi Gemini mới trên A54 với dữ liệu thử (T020). [T030](../../../specs/121-dubai-ai-v2/validation.md#t030-1912) đạt 21/21 ca dự phòng và 50/50 lượt Wi-Fi trên backend thử sau khi bổ sung bước chuẩn bị kết nối. Một phiên trước gặp lỗi 503 tại S2. Cần kiểm tra TalkBack, 4G và năm người mới. [PR #92](https://github.com/ThanhDu14/Mobile-Project-Booking/pull/92) đã merge vào `main`. Chưa xác nhận sự cố trên hệ thống vận hành đã phục hồi.

DuBai có thể hỏi tiếp ngày, giờ và đơn vị giá, kiểm tra tổng tiền theo khung, so giá với một thẻ và đổi giờ 30 phút. Ví dụ, thử “Tìm sân Q12” → “Tối mai” → “6 tới 8” → “Sớm hơn 30 phút”. Nút **Kiểm tra kết quả** dùng lại mã của yêu cầu đang chờ. Hướng dẫn mới về đặt cố định, đánh giá và đặt lại đã có trong app. Ngày 19/12 đã triển khai `ai-search-parse` v47 và kiểm tra mã 20/20 tệp. Bản sửa S1 nằm ở Android. Xem [kịch bản và giới hạn kiểm chứng V2.1](../../../specs/121-dubai-ai-v2/validation.md#v21).

### DuBai V2.2

- Khi chờ AI quá lâu hoặc mất mạng trong lúc gửi, chọn **Kiểm tra kết quả** sau khi có mạng. Nhập lại đúng câu đang chờ cũng chỉ tra cứu mã cũ. Cơ chế này áp dụng cho lượt hiện tại trong cùng phiên. Nếu không tìm thấy kết quả hoặc lượt đó đã thất bại, ứng dụng cảnh báo trước khi gửi một lượt mới.
- Thử “Muốn đánh cầu ở Quận 12, chỗ nào được đánh giá tốt nhỉ?”. Nếu Gemini hết giờ, DuBai dùng Tìm sân để xếp hạng trong Quận 12. Nếu chưa xác minh được quận hoặc chưa tải được dữ liệu, DuBai cho mở Tìm sân.
- Thử “Tìm sân Q12 có chỗ giữ xe, dưới 100k” rồi chọn “Mỗi giờ”. DuBai giữ quận, chỗ giữ xe và giới hạn dưới 100.000 đồng. “18h-20h, tổng dưới 300k” dùng ngân sách cả buổi.
- Với “Kiếm sân gần trường”, DuBai hỏi khu vực. Khi mở thẻ đặt sân có khung giờ, ứng dụng kiểm tra lại còn sân trống suốt khung giờ đó.

Xem [kết quả kiểm thử V2.2](../../../specs/121-dubai-ai-v2/validation.md#v22) và [đối chiếu ba vai trò](../../../specs/121-dubai-ai-v2/validation.md#net-roles-2212). Bản v47 tải về thiếu hai thao tác quản lý. Bản v50 tải lại đã xử lý cả hai trên Emulator. Cần xác nhận qua hoạt động thường ngày.

### DuBai V2.3

| Câu nên thử | Kết quả mong đợi |
|---|---|
| “Tôi mới dùng app lần đầu. Kiếm sân Q8 dưới 85k/h” | Lọc Quận 8 với giá tối đa 84.999 đồng mỗi giờ. |
| “Tìm sâan ở Quận 3” rồi “Giữ location, dưới 90k/h” | Giữ Quận 3, đổi trần giá thành 89.999 đồng mỗi giờ. |
| “Gợi ý hai sân cho mình” | Đưa tối đa hai gợi ý, không chọn sân số 2. |
| “Tìm sân trống từ 18h đến 20h” rồi “Mai” | Hỏi ngày, sau đó tra lại khoảng 18–20 giờ ngày mai. |
| “Mai còn sân trốg từ 19h đến 20h không?” | Kiểm tra đúng giờ và ngày. Không tự đặt sân. |
| “Tìm sân trống 6h–7h có gửi xe” | Không tự chọn sáng hoặc tối hay bỏ điều kiện gửi xe. |

Khi Gemini bận, thử “Mai muốn đánh cầu ở Quận 12 hai tiếng, xong lúc chín giờ tối”. Nếu xác định được quận, DuBai có thể dùng Tìm sân để tra 19–21 giờ. Sau khi lọc quận và giá, thử “Vẫn ở khu đó nhưng chọn nơi được đánh giá cao hơn” để kiểm tra việc giữ tiêu chí. Kết quả dự phòng lấy từ ứng dụng và vẫn cần mạng để đọc dữ liệu mới.

Xem [kết quả và giới hạn của V2.3](../../../specs/121-dubai-ai-v2/validation.md#v23-acceptance) và [bảng SC-005 mới nhất](../../../specs/121-dubai-ai-v2/evidence/v23/sc005-final.md).

### Kiểm tra T051 và T052 ở V2.2

[Biên bản kỹ thuật](../../../specs/121-dubai-ai-v2/validation.md#t051-t052) · [Kết quả bộ 150 câu](../../../specs/121-dubai-ai-v2/evidence/v22/sc005.md) · [Phiếu cho năm người mới](../../../specs/121-dubai-ai-v2/evidence/v22/t051-nghiem-thu.html)

Nút mở sân có nhãn gồm thao tác và tên trên thẻ. Khi đang chờ, phím gửi không gửi thêm hoặc xóa phần đang soạn. Chưa nghiệm thu người dùng mới, TalkBack, tải qua 4G hay số bước đặt sân trọn luồng.

### DuBai V2.3 · Vòng kiểm tra T051 và T052 ngày 25/12

[Biên bản và ảnh](../../../specs/121-dubai-ai-v2/evidence/v23/acceptance.md) · [Điểm SC-005](../../../specs/121-dubai-ai-v2/evidence/v23/sc005-final.md) · [Phiếu cho 5 người mới](../../../specs/121-dubai-ai-v2/evidence/v23/t051-nghiem-thu.html)

- DuBai nhận câu hỏi trống giờ, đơn sắp đến và yêu cầu gợi ý một sân đơn giản. Với câu “giữ nguyên tiêu chí, tìm sân khác”, trợ lý giữ quận đã xác minh. Khi người chơi nói rõ ngày, quận và khoảng chơi, ứng dụng và backend có kiểm tra để tránh đổi giờ hay quận ngoài yêu cầu.
- Ô giờ cao 48dp, có mô tả tên sân, giờ và trạng thái. Bàn phím hệ thống đã qua bốn cấu hình sáng/tối trên máy ảo. Năm phiên mô phỏng kiểm tra hướng dẫn, lịch tuần và lưới giờ với dữ liệu thử.
- SC-005 đạt theo lớp với 80/80 câu người chơi, 30/30 hướng dẫn, 40/40 giới hạn và 10/10 câu cần Gemini thật.
- [SC-004 đạt 50/50 trên Galaxy A54 qua Wi-Fi](../../../specs/121-dubai-ai-v2/evidence/v23/a54/README.md). Đợt đầu 49/50 do một lỗi 503. Đợt 2 có 20/20 phản hồi Gemini mới, lâu nhất 3.193 ms. Dùng handler cục bộ và dữ liệu thử. Cả 7 ca giao diện và hồi quy điện thoại đều đạt.
- T051 còn 5 người mới, TalkBack, tốc độ 4G và số bước trọn luồng. [Hậu kiểm T052](../../../specs/121-dubai-ai-v2/validation.md#t052-v50) sau khi merge #96 và triển khai riêng backend v50 ghi nhận 023 đọc hạn mức thành công. Chưa có lượt sinh Gemini hoặc lượt 022 để so sánh tuyến chính và dự phòng.

### Đối chiếu DuBai V1 với V2.3 · 26/12/2026

Xem [các yêu cầu 023 được V2.3 đáp ứng](../../../specs/023-ai-chatbot/validation.md#v23-023) và [cách kiểm tra](../../../specs/023-ai-chatbot/quickstart.md). Giá cả buổi lấy từ các ô thực tế trước giảm giá và đặt cọc. Khi mất phản hồi, dùng mã yêu cầu cũ để kiểm tra trạng thái. Lượt tìm sân 022 và lượt trợ lý 023 được tính riêng. Chỉ nút giữ chỗ trên lưới mới bắt đầu giao dịch 040.

Lịch theo các trang đã tải chưa đủ để lập báo cáo tài chính tùy khoảng ngày. Hướng dẫn chính sách cũng chưa thay được báo giá hủy riêng cho từng đơn.
