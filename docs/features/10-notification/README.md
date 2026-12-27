# Nhóm 10 — Thông báo

| Thuộc tính | Giá trị |
|---|---|
| Mã nhóm | `10` |
| Vai trò sử dụng | Người chơi, chủ sân |
| Thành viên phụ trách | D |
| App tham khảo | Alobo |
| Trạng thái | ✅ Hoàn thành |
| Nhánh triển khai | `feat/100-notification`, `fix-feat/100-notification` |
| Nhánh tích hợp | `main` |
| Spec | [100 — Thông báo](../../../specs/100-notification/spec.md) |

## Phạm vi chức năng

- [x] Xác nhận đặt sân thành công hoặc bị từ chối, thông báo hủy và báo đơn mới cho chủ sân. [US1](../../../specs/100-notification/spec.md#user-story-1---nhận-thông-báo-đặt-sân-và-nhắc-lịch-priority-p1) · [Kết quả theo loại](../../../specs/100-notification/validation/audit-2026-12-03/README.md#ma-trận-19-loại)
- [x] Nhắc người đặt trước giờ chơi 2 giờ khi đơn đã xác nhận. Ca cron dùng đơn còn 100 phút và xác nhận chạy lại không sinh mục trùng. [FR-010](../../../specs/100-notification/spec.md#functional-requirements) · [Trace nhắc lịch](../../../specs/100-notification/validation/audit-2026-12-03/README.md#theo-dấu-hai-luồng-ưu-tiên)
- [x] Thông báo đăng ký, có chỗ từ hàng chờ, đổi giờ, hủy buổi và đóng hàng chờ vãng lai. [US2](../../../specs/100-notification/spec.md#user-story-2---nhận-cập-nhật-buổi-vãng-lai-và-khuyến-mãi-priority-p1) · [Các dòng DROPIN](../../../specs/100-notification/validation/audit-2026-12-03/README.md#ma-trận-19-loại)
- [x] Gửi khuyến mãi của sân theo dõi cho người đủ điều kiện sử dụng voucher. [FR-011 và FR-012](../../../specs/100-notification/spec.md#functional-requirements) · [Dòng PROMOTION](../../../specs/100-notification/validation/audit-2026-12-03/README.md#ma-trận-19-loại)
- [x] Trung tâm thông báo, phân trang, đọc từng mục hoặc đọc hết và cài đặt push theo loại. Khi tắt push vẫn đọc được inbox. [FR-003 đến FR-009](../../../specs/100-notification/spec.md#functional-requirements) · [52 ca UI và các hành trình qua SDK](../../../specs/100-notification/validation/audit-2026-12-03/README.md#bộ-kiểm-thử-đã-chạy)
- [x] Thông báo hồ sơ chủ sân, đánh giá, hoạt động nhóm, tin nhắn và thông báo hệ thống. [Ma trận 19 loại](../../../specs/100-notification/validation/audit-2026-12-03/README.md#ma-trận-19-loại) · [DIRECT qua FCM thật ngày 04/12](../../../specs/100-notification/validation/t056-2026-12-03/vivo-owner-2026-12-04.log)

## Ảnh kiểm thử

| Màn | Minh chứng |
|---|---|
| Hộp thư | [393 dp sáng](../../../specs/100-notification/validation/source-device-2026-11-24/phone-light/notification-393dp-light-inbox.png) · [720 dp sáng](../../../specs/100-notification/validation/qa-2026-11-26/tablet-light/notification-720dp-light-inbox.png) |
| Cài đặt | [393 dp tối](../../../specs/100-notification/validation/f1-2026-11-26/phone-dark/notification-393dp-dark-settings.png) · [720 dp tối](../../../specs/100-notification/validation/f1-2026-11-26/tablet-dark/notification-720dp-dark-settings.png) |
| Chạm từ khay | [Khay demo Vivo](../../../specs/100-notification/validation/t056-2026-12-03/shade-demo.png) · [Log khay và chat OWNER ngày 04/12](../../../specs/100-notification/validation/t056-2026-12-03/vivo-owner-2026-12-04.log) |

## Kiểm thử và minh chứng (Definition of Done)

- [x] Đủ chức năng và xử lý lỗi cơ bản. Ma trận 19/19 đạt với producer, Emulator và FCM giả. Biên bản T056 xác nhận FCM thật cho DIRECT trên Vivo ở foreground, background và cold start. [Ma trận và các ca lỗi](../../../specs/100-notification/validation/audit-2026-12-03/README.md#bộ-kiểm-thử-đã-chạy) · [Biên bản T056](../../../specs/100-notification/validation/t056-2026-12-03/README.md#kiểm-chứng-lại-trên-vivo-ngày-2026-12-04)
- [x] Giao diện inbox và cài đặt đạt 52/52 ca ở hai kích thước, sáng và tối. Lượt `w600dp` dùng cấu hình mật độ trên Vivo. [Kết quả UI](../../../specs/100-notification/validation/audit-2026-12-03/README.md#bộ-kiểm-thử-đã-chạy) · [Lượt chạy lại T056](../../../specs/100-notification/validation/t056-2026-12-03/README.md#ma-trận-ngày-2026-12-03)
- [x] LqHung06 duyệt và merge triển khai vào nhánh tích hợp `main`, lần lượt tại `24822a3` và `b1a3a28`. [PR #74](https://github.com/ThanhDu14/Mobile-Project-Booking/pull/74) · [PR #88](https://github.com/ThanhDu14/Mobile-Project-Booking/pull/88)
- [x] Có kịch bản, ảnh và log kiểm thử. [Quickstart](../../../specs/100-notification/quickstart.md) · [Biên bản và ảnh T056](../../../specs/100-notification/validation/t056-2026-12-03/README.md) · [Log FCM Vivo](../../../specs/100-notification/validation/t056-2026-12-03/vivo-owner-2026-12-04.log)
- [x] Có log AI cho lượt audit 03/12 và kiểm chứng 04/12. [Audit 03/12](../../ai-log/2026-12-03-notification-audit.md) · [Nghiệm thu 04/12](../../ai-log/2026-12-04-notification-preview.md)
