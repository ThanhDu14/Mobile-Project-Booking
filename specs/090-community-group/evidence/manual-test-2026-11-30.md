# Kiểm thử thủ công spec 090 (2026-11-30)

Máy ảo Pixel_9_Pro (1280x2856, 480 dpi, 3 GB RAM), app debug cài lại bằng `adb install -r -g` (app bị gỡ trước đó, có thể do chạy instrumentation test), Firebase Emulator `mobile-22e6c` + router Edge Function `:8787`. Một máy: đổi tài khoản bằng `pm clear` + đăng nhập lại; "máy khác" giả lập bằng curl gọi Edge Function với ID token của Auth Emulator (ghi rõ bên dưới). Ảnh trong `evidence/2026-11-30/`. Thứ tự thực hiện khác bảng: Q1-Q9, rồi 091 Q7, rồi Q11, Q14 cuối.

| # | Kết quả | Quan sát | Ảnh |
|---|---|---|---|
| Q1 | Đạt | player6 tạo nhóm "CLB QA Player6" (Quận 7, công khai) có ảnh chọn từ thư viện: vào trang nhóm, ảnh nhóm hiển thị, "Công khai · 1 thành viên", nút chủ nhóm ("Sửa nhóm", "Yêu cầu tham gia (0)"), bảng tin trống "Hãy là người đầu tiên đăng bài". Thao tác bằng script ~25 s (< 1 phút). | Q1-01..06 |
| Q2 | Một phần | Bật máy bay rồi bấm "Tạo nhóm": nút đổi "Đang lưu" rồi snackbar "Không có kết nối mạng. Kiểm tra mạng rồi thử lại.", form và ảnh được giữ nguyên. Chưa kiểm được đúng kịch bản "mất mạng giữa lúc tải ảnh" (nhóm đã tạo, ảnh lỗi, nút "Tạo không có ảnh"): cần ngắt mạng đúng khoảnh khắc giữa hai bước. | Q2-05 |
| Q3 | Đạt | player5 (đang chủ 5 nhóm) tạo nhóm thứ 6: snackbar "Bạn đã làm chủ tối đa 5 nhóm", form giữ nguyên. | Q3-01 |
| Q4 | Đạt một phần | "Khám phá" có ô tìm kiếm + chip khu vực. Tìm "cau long" lọc Quận 10: màn trống "Không tìm thấy nhóm phù hợp"; lọc Bình Thạnh: thấy G2 "CLB Cầu Lông Bình Thạnh" nhãn "Riêng tư". G3 (khóa) không hiện ở Quận 10. Không đo < 30 s và player7 đã vào G1 trước khi tìm (do thứ tự thử cùng 091 Q6) nên chưa có ảnh "thấy G1 trong kết quả". | Q4-01..05 |
| Q5 | Đạt | player7 mở G2 (riêng tư, chưa là thành viên): chỉ có tiêu đề, "Riêng tư · 1 thành viên", "Xin tham gia", phần giới thiệu; không có bài. | Q5-01 |
| Q6 | Đạt một phần | player7 "Xin tham gia" -> "Yêu cầu của bạn đang chờ chủ nhóm duyệt" + "Hủy yêu cầu"; player1 mở danh sách yêu cầu, "Duyệt" -> memberCount 1 thành 2 (Firestore), player7 thấy "Riêng tư · 2 thành viên", "Chat nhóm", "Rời nhóm". Thông báo cho player7: KHÔNG thấy ("Bạn chưa có thông báo", 0 bản ghi trong Firestore `users/.../notifications`); chưa rõ do local không chạy `notification-delivery` hay lỗi, nên ghi Chưa kiểm được. | Q6-01..05 |
| Q7 | Đạt | player3 đăng bài có 2 ảnh qua UI: bài hiện đầu bảng tin với 2 ảnh. Live: player4 đang mở G1, curl `group-post create` bằng token player3 (API trả sau ~0,1 s), bài "QA live post tu player3" hiện trên máy player4 sau chưa tới 3 s (không cần tải lại). Chưa kiểm thứ tự 2 ảnh đủ chặt. | Q7-01..06 |
| Q8 | Chưa kiểm được | Cần ngắt mạng/ép lỗi đúng khi ảnh thứ 2 tải lên, không làm được ổn định bằng adb. | không |
| Q9 | Đạt (có LỖI-1 với dữ liệu seed) | Sự kiện mới (tạo qua curl bằng token player3, id UUID): player4 "Tham gia sự kiện" 0/8 -> 1/8 và "Bạn đã tham gia"/"Bỏ tham gia"; bỏ -> 0/8; danh sách "Người tham gia" hiện "Người chơi 4". Với sự kiện seed (id `demo090-g1-p02`, không phải UUID) bấm "Bỏ tham gia" báo "Thông tin chưa hợp lệ, vui lòng kiểm tra lại" (server `requireUuid(postId)`). | Q9-02..06 |
| Q10 | Đạt | UI: player2 (QTV) xem danh sách thành viên: dòng chủ nhóm (Người chơi 1) không có menu "⋮", các thành viên thường có. Server: curl `group-manage` action `remove` bằng token player2 với `userId` của chủ nhóm: HTTP 403 `FORBIDDEN` "Quản trị viên chỉ được mời thành viên thường ra khỏi nhóm"; chủ nhóm vẫn là OWNER trong Firestore. | Q10-01 |
| Q11 | Đạt | player1 mở "Thành viên" -> menu người khác có "Phong quản trị viên", "Chuyển quyền chủ nhóm", "Mời ra khỏi nhóm"; chuyển quyền cho player2 (hộp thoại xác nhận "Bạn sẽ trở thành quản trị viên"): `ownerId` = player2, danh sách hiện player2 "Chủ nhóm", player1 "Quản trị viên". Rồi player1 "Rời nhóm" (xác nhận): thành viên player1 bị xóa, G1 còn 3 thành viên. | Q11-01..06 |
| Q12 | Đạt | player4 báo cáo bài của player3 hai lần: lần 1 "Đã gửi báo cáo", lần 2 "Bạn đã báo cáo bài này". Collection `reports` có 1 bản ghi. | Q12-01..04 |
| Q13 | Đạt một phần | player2 (QTV) "Ẩn bài" (hộp thoại xác nhận) bài sự kiện của player3: player2 thấy nhãn "Đã bị ẩn"; player4 không thấy bài; player3 thấy "Đã bị ẩn". Phần "bài SYSTEM thì QTV không Hiện lại" chưa kiểm (các bài seed id không phải UUID, xem LỖI-1). | Q13-01..04 |
| Q14 | Đạt (người xóa là player2) | Vì Q11 đã chuyển quyền nên player2 (chủ nhóm mới) xóa G1. Hộp thoại "Xóa nhóm?" yêu cầu gõ đúng tên: gõ không dấu "CLB Cau Long Quan 7" -> "Tên nhóm không khớp"; dán đúng tên -> xóa: `groups/demo090-g1.status = DELETED` (xóa mềm; nội dung chờ sweeper). player3 mở tab Cộng đồng thấy "Bạn chưa tham gia nhóm nào"; tìm "cau long" khu vực Quận 7 không còn G1. Sau xóa màn "Sửa nhóm" vẫn mở (không tự quay lại), xem LỖI-3. | Q14-01..07 |
| Q15 | Một phần | Tối: danh sách "Nhóm của tôi" (có nhãn "Riêng tư"), chi tiết nhóm đọc được, tương phản ổn. w600dp (1600x2560, 420 dpi): chi tiết nhóm dàn hết bề ngang, không vỡ. Chưa chụp được tối/w600 cho form tạo nhóm, đăng bài, danh sách yêu cầu. | Q15-01..05 |

## T071

| Hạng mục | Kết quả | Ghi chú |
|---|---|---|
| Content | Đạt | Q1-Q14. |
| Empty | Đạt | Bảng tin trống (Q1-06), "Không tìm thấy nhóm phù hợp" (Q4-03), "Bạn chưa tham gia nhóm nào" (Q14-06), "Bạn chưa có thông báo". |
| Loading / Error + "Thử lại" | Chưa kiểm được | Tải quá nhanh để chụp; không ép được lỗi đọc Firestore. |
| Offline | Đạt một phần | Tạo nhóm offline: snackbar lỗi + giữ form (Q2-05). Chi tiết nhóm offline vẫn hiện dữ liệu cache, không crash (T071-01/02). `adb logcat -b crash` không có crash của app trong cả phiên. |
| Tối / w600dp | Một phần | Xem Q15. |
| contentDescription | Một phần | Có: "Quay lại", "Tùy chọn bài đăng", "Tùy chọn cho Người chơi N", "Ảnh đại diện của ...", "Duyệt/Từ chối yêu cầu của ...". Ô tìm kiếm ở "Khám phá" không có gợi ý/nhãn khi trống. Nhãn do Material sinh ra là tiếng Anh ("Characters entered 0 of 50", "Show dropdown menu") vì máy để locale English. |
| Vùng chạm >= 48dp (144 px) | Đạt | Màn chi tiết nhóm và form tạo nhóm: mọi nút ≥ 144 px; "⋮" 144x144. Màn chat: bong bóng tin nhắn clickable cao 105 px nhưng không phải nút hành động. |

## Lỗi và nhận xét
1. (Vừa, dữ liệu seed) Mọi hành động tham gia/bỏ/ẩn bài lên bài seed (id dạng `demo090-g1-p02`) báo "Thông tin chưa hợp lệ" vì `group-post` yêu cầu `postId` là UUID. Bài tạo từ app luôn UUID nên không ảnh hưởng người dùng; nên sửa seed (UUID) để quickstart Q9/Q13 chạy trên dữ liệu seed. Ảnh Q9-02-seed-post-id-not-uuid-invalid.
2. (Thấp) Thời gian tương đối hiện tiếng Anh ("6 hours ago", "Yesterday", "In 0 minutes") trong app tiếng Việt; bài vừa đăng hiện "In 0 minutes" (lệch giờ máy ảo và server). Ảnh Q7-04.
3. (Thấp) Sau khi chủ nhóm xóa nhóm thành công, màn "Sửa nhóm" không tự đóng/điều hướng (còn nguyên form). Q14-05. Cũng có lần: sau "Mời ra khỏi nhóm" ảnh chụp 3 s sau vẫn thấy người bị mời trong danh sách (chưa chắc, có thể do chậm).
4. (Thấp) Ô tìm kiếm "Khám phá" không có placeholder khi trống (Q4-02).
5. Q6: không nhận được thông báo duyệt (chưa rõ nguyên nhân, xem Q6).

## Cần người/máy thật
SC-001, SC-002, SC-005 (đo trên 2 máy), SC-006 (4G), SC-008 (5 người), thông báo đẩy FCM.

## Việc phụ gây thay đổi môi trường
- App bị gỡ trước khi tôi bắt đầu; đã `adb install -r -g app/build/outputs/apk/debug/app-debug.apk` và cấp ACCESS_LOCAL_NETWORK, POST_NOTIFICATIONS.
- `uiautomator dump` bị `Killed` do tiến trình instrument của `com.microsoft.playwright.androiddriver` còn treo; tôi đã `am force-stop` gói này để dump chạy được.
