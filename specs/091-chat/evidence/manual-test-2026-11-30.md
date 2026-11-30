# Kiểm thử thủ công spec 091 (chat) - 2026-11-30

Chỉ kiểm lại phần báo cáo 2026-11-20 chưa đạt/chưa kiểm và Q5-Q7 (cần G1 trước khi 090 Q14 xóa nhóm), cộng T055 trên bản debug hiện tại. Máy ảo Pixel_9_Pro, 1 máy; người gửi "máy khác" dùng curl `chat-send` với token Auth Emulator. Ảnh trong `evidence/2026-11-30/`.

## Quickstart

| # | Kết quả | Quan sát | Ảnh |
|---|---|---|---|
| Q5 | Đạt (1 máy) | Chat nhóm G1 (mở bằng deep link) hiện tin cũ đúng thứ tự có tên + avatar chữ ("Người chơi N", content-desc "Ảnh đại diện của ..."). Tin gửi từ player2 (curl) hiện trên máy player1 đang mở, không cần tải lại, có tên người gửi; player1 gõ + gửi từ app được; ô nhập nằm trên bàn phím (L1 cũ đã sửa). Chưa có "2 máy khác cùng mở". | Q5-01, Q5-02, Q5-03, Q5-04 |
| Q6 | Đạt | player7 mở G1: trước đó "Tham gia" -> chi tiết nhóm tự đổi ngay sang có "Chat nhóm"/"Thành viên"/"Rời nhóm" (L5 cũ đã sửa). Mở chat nhóm, cuộn lên đầu thấy "Tin nhóm số 1" đến số 35 (+ tin mới): đọc được tin cũ. Tab "Tin nhắn" không có huy hiệu số chưa đọc cho G1. | Q6-01..05 |
| Q7 | Đạt | player1 (chủ nhóm) "Mời ra khỏi nhóm" player4 (hộp thoại xác nhận): `members/player4` bị xóa, `removals/player4` được ghi. player4 đăng nhập: tab "Tin nhắn" = "Bạn chưa có cuộc trò chuyện nào"; mở deep link chat nhóm G1 không vào được chat (rơi về Trang chủ). Chưa đo SC-003 khi player4 đang mở sẵn chat. | Q7-01..04 |
| Q1-Q4, Q8-Q16 | Không kiểm lại | Giữ kết quả 20/11 + vòng 2 (L1, L2, L3, L4, L7, L9, L5 đã sửa và đạt). L6, L8, N1, N2 không sửa, không kiểm lại. | - |

## T055

| Mục | Kết quả | Ghi chú / ảnh |
|---|---|---|
| Danh sách trò chuyện: content, empty | Đạt | content: Q6-05 (cuộc nhóm + xem chú thích); empty: Q7-03. |
| Loading, error + "Thử lại" (danh sách, chat, sheet báo cáo) | Chưa kiểm được | Không chụp kịp loading; không ép được lỗi đọc Firestore. Phần đã đạt ở 20/11 và vòng 2 (chat error + Thử lại, sheet báo cáo offline có "Thử lại"). |
| Offline giữ nội dung | Đạt | Bật máy bay, gõ "nhap_offline" và gửi: banner "Đang mất kết nối mạng. Tin nhắn sẽ tự gửi khi có mạng lại.", tin hiện "Đang gửi"; tắt máy bay: tin được gửi, không thành tin trùng. Không crash (`adb logcat -b crash`: không có crash của app). Ảnh T055-07, T055-08. |
| Tối | Đạt | Chat nhóm (kể cả tin dài) và danh sách ở chế độ tối đọc được, tương phản ổn. Ảnh T055-05, T055-06 (danh sách tối có thể không phải màn "Tin nhắn", xem ảnh Q15-02 của 090). |
| w600dp (1600x2560) | Đạt | Tin dài: bong bóng 970 px / 1600 px = 61% < 70% (bounds [137,1744][1107,2229]); danh sách và chat không vỡ. Ảnh T055-02, T055-03, T055-04. |
| contentDescription | Đạt (một phần) | Có: "Gửi tin nhắn", "Gửi ảnh", "Quay lại", "Tùy chọn cuộc trò chuyện", "Ảnh đại diện của ...". |
| Vùng chạm >= 48dp | Đạt (nút) | Nút/thanh nhập/"⋮" ≥ 144 px; bong bóng tin nhắn một dòng cao 105 px (thao tác giữ lâu, không phải nút chính). |

## Lỗi
Không phát hiện lỗi mới ở 091. Nhận xét: tin nhắn ở chat nhóm gửi từ curl xuất hiện đúng thứ tự; bong bóng tin của chính mình ("QA_Q5_tu_player1") hiện bên trái khi xem bằng player7 (đúng, vì là người khác).

## Cần người/máy thật
FCM đẩy (Q9), SC-001 (2 máy, 4G), SC-007 (5 người).
