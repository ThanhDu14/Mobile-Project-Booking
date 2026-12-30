# Biểu mẫu nghiệm thu Tìm bằng AI 022

Chưa có số liệu thực tế. Sao chép từng phần sang báo cáo có ngày chạy. Ghi phiên bản app, phiên bản ai-search-parse, loại thiết bị, loại mạng và người điều phối. Dùng mã ẩn danh, không ghi UID, tên hoặc câu tự do vào báo cáo.

## T113 · SC-003

Năm người ngoài nhóm, mỗi người thử cả hai cách. Đề bài chung là Quận 10, ngày mai 19–21 giờ, dưới 100.000 đồng/giờ, có gửi xe. Bắt đầu ở Trang chủ, dừng khi đúng cả bốn điều kiện và thấy danh sách kết quả. Xóa bộ lọc giữa hai lần. Ghi rõ nếu sai hoặc bỏ cuộc. Đạt khi tối thiểu bốn người tìm đúng bằng AI nhanh hơn thủ công.

| Mã | Thứ tự | Thủ công (s) | Đúng | AI (s) | Đúng | AI nhanh hơn |
|---|---|---:|---|---:|---|---|
| P1 | AI trước | | | | | |
| P2 | Thủ công trước | | | | | |
| P3 | AI trước | | | | | |
| P4 | Thủ công trước | | | | | |
| P5 | AI trước | | | | | |

## T112 · SC-004

Dùng máy thật 4G và function đã phát hành. Chọn 20 câu tìm khác nhau từ [bộ mẫu](../../../scripts/ai-eval/cases.json), ghi mã câu. Đo từ lúc gửi đến khi chip xuất hiện. Không loại lượt lỗi hoặc timeout. Ghi độ trễ backend nếu đối chiếu được, để trống nếu không khớp được một cách chắc chắn. Đạt khi ít nhất 18/20 lượt đúng trong 4.000 ms. Đo riêng ba lần khởi động nguội, mỗi lần sau ít nhất 15 phút không dùng function. Không trộn các lượt của 023.

| Lượt | Mã câu | Giờ VN | App (ms) | latencyMs | llmLatencyMs | Cache | Kết quả |
|---|---|---|---:|---:|---:|---|---|
| 01 | | | | | | | |
| 02 | | | | | | | |
| 03 | | | | | | | |
| 04 | | | | | | | |
| 05 | | | | | | | |
| 06 | | | | | | | |
| 07 | | | | | | | |
| 08 | | | | | | | |
| 09 | | | | | | | |
| 10 | | | | | | | |
| 11 | | | | | | | |
| 12 | | | | | | | |
| 13 | | | | | | | |
| 14 | | | | | | | |
| 15 | | | | | | | |
| 16 | | | | | | | |
| 17 | | | | | | | |
| 18 | | | | | | | |
| 19 | | | | | | | |
| 20 | | | | | | | |
| Cold1 | | | | | | | |
| Cold2 | | | | | | | |
| Cold3 | | | | | | | |
