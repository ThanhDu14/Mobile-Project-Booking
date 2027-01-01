# 2026-12-26 · Kiểm thử bàn giao trên Vivo

**Công cụ** Codex

**Phạm vi** Feature 100, 110, 111, 112 và 120

## Yêu cầu

Đối chiếu checklist bàn giao thông báo và Admin, bổ sung dọn tệp staging cho hồ sơ chủ sân, đo thời gian trên Vivo và kiểm chứng lại chạm thông báo khi tiến trình đã dừng. Người dùng chọn dùng tài khoản và người tham gia ảo cho lượt mô phỏng.

## Kết quả đã kiểm chứng

- Bản thông báo đã được duyệt và tích hợp vào `main`. Ma trận 19 loại, 52 ca UI và T056 được gắn vào từng mục bàn giao. [Checklist Feature 10](../features/10-notification/README.md)
- Job 30 ngày giữ tệp còn tham chiếu và tích hợp bước `deleteOwnerData` của Feature 011. Mười lượt UI mô phỏng đều xác nhận `PENDING`. [Log staging](../../specs/110-owner-onboarding/validation/2026-12-26/storage-test.log) · [Thời gian từng mẫu](../../specs/110-owner-onboarding/usability-evaluation.md#lượt-mô-phỏng-ngày-26122026)
- Trên Vivo, FCM xác nhận `SENT`, chạm từ khay mở đúng chat OWNER và inbox chuyển `isRead=true`. Các ca đọc 4G đạt ngưỡng. Thêm sân và khóa giờ phản hồi trong một giây nhưng vượt ngưỡng ba giây để hoàn tất. [T078 và T020](../../specs/112-owner-operations/quickstart.md) · [T038](../../specs/111-owner-venue-setup/quickstart.md#đo-t038-trên-vivo-ngày-26122026)
- Thống kê Admin hiển thị fixture và ngày trống, rồi đọc snapshot do Supabase local tự chạy lịch và ghi vào Firestore Emulator. Ca sửa voucher đã kiểm tra mã, lượt dùng và hai mốc hiệu lực. [Minh chứng Admin](../../specs/120-admin/quickstart.md#fr-013-và-voucher-trên-vivo-ngày-26122026)

## Các mục đang mở

T035 và T058 chờ kết quả từ người dùng mục tiêu thực tế. T038 và T020 chờ ca ghi đạt ngưỡng hoàn tất. Feature 120 chờ mẫu thiết kế hợp lệ cho bước 8 và review phần thay đổi mới.
