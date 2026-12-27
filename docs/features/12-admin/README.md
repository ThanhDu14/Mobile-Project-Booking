# Nhóm 12 — Quản trị (admin)

| Thuộc tính | Giá trị |
|---|---|
| Mã nhóm | `12` |
| Vai trò sử dụng | Admin |
| Thành viên phụ trách | D |
| App tham khảo | Tự thiết kế (app tham khảo không có / không cho dùng thử) |
| Trạng thái | 🟦 Đang review |
| Nhánh tích hợp | `main` |
| Spec | [120 — Quản trị](../../../specs/120-admin/spec.md) |

## Phạm vi chức năng

Lấy từ [Proposal](../../proposal/Proposal.html), mục 5.

- [x] Xem danh sách chờ, chi tiết hồ sơ và giấy tờ private qua URL có thời hạn. [Ca thiết bị 29/11](../../../specs/120-admin/validation/README.md#đợt-2829112026) · [Ảnh giấy tờ](../../../specs/120-admin/validation/screenshots/2026-11-29-admin-final/phone-light/03-documents.png)
- [x] Duyệt hồ sơ hoặc từ chối kèm lý do, đồng bộ vai trò và thông báo người nộp. [Ca duyệt, từ chối và nộp lại](../../../specs/120-admin/repair-validation.md) · [Ảnh hàng đợi đã duyệt](../../../specs/120-admin/validation/screenshots/2026-11-29-admin-final/phone-light/05-approved.png)
- [x] Thu hồi quyền chủ sân và khóa/mở khóa cơ sở vi phạm. [Kết quả kiểm thử Admin](../../../specs/120-admin/repair-validation.md) · [Ảnh mở khóa cơ sở](../../../specs/120-admin/validation/screenshots/2026-11-29-admin-final/phone-light/09-venue-unlock.png)
- [x] Tìm, xem chi tiết và khóa/mở khóa tài khoản. [Ca chức năng và quyền](../../../specs/120-admin/repair-validation.md) · [Ảnh hộp thoại người dùng](../../../specs/120-admin/validation/screenshots/2026-11-29-admin-final/phone-light/08-user-detail.png)
- [x] Xử lý báo cáo vi phạm theo loại đối tượng và thao tác trong spec. [Ca xử lý báo cáo](../../../specs/120-admin/validation/README.md#ca-hồi-quy-bổ-sung-trên-vivo) · [Ảnh chi tiết](../../../specs/120-admin/validation/screenshots/2026-11-29-admin-final/phone-light/06-report-detail.png)
- [x] Quản lý danh mục khu vực và tiện ích. [Ca thiết bị và Rules](../../../specs/120-admin/repair-validation.md) · [Ảnh danh mục](../../../specs/120-admin/validation/screenshots/2026-11-29-admin-final/phone-light/10-amenities.png)
- [x] Đọc thống kê theo ngày của hệ thống và cơ sở. Vivo hiển thị đúng số liệu đã lưu, nguồn, thời điểm và ngày trống. Job local tự chạy rồi app đọc được snapshot mới. [FR-013/T042](../../../specs/120-admin/quickstart.md#fr-013-và-voucher-trên-vivo-ngày-26122026) · [Ảnh thống kê cơ sở](../../../specs/120-admin/validation/screenshots/2026-11-29-admin-final/phone-light/09-venue-stats.png)
- [x] Gửi thông báo hệ thống. [Kịch bản broadcast](../../../specs/120-admin/repair-validation.md) · [Ảnh giao diện gửi](../../../specs/120-admin/validation/screenshots/2026-11-29-admin-final/phone-light/11-broadcast.png)
- [x] Tạo và sửa voucher toàn hệ thống. Ca sửa trên Vivo giữ mã, lượt đã dùng và thời gian hiệu lực. [Log sửa voucher](../../../specs/120-admin/validation/results/2026-12-26-vivo/admin-voucher.log) · [Ảnh form sửa](../../../specs/120-admin/validation/results/2026-12-26-vivo/admin-existing-voucher-edit.png)

## Ảnh chụp tham khảo

[Mẫu UI 120](../../../specs/120-admin/ui/README.md) · [Ma trận ảnh kiểm thử](../../../specs/120-admin/validation/README.md)

- [ ] Đối chiếu giao diện bước 8 khi có mẫu hợp lệ. Tệp mẫu hiện hiển thị `ERR_CONNECTION_REFUSED`. [Mẫu bước 8](../../../specs/120-admin/ui/12_admin_buoc8_chi-tiet-nguoi-dung.png) · [Hộp thoại thực tế](../../../specs/120-admin/validation/screenshots/2026-11-29-admin-final/phone-light/08-user-detail.png)

## Kiểm thử và minh chứng (Definition of Done)

- [x] Kiểm thử các chức năng và xử lý lỗi cơ bản. [Hồi quy Admin](../../../specs/120-admin/repair-validation.md) · [Lượt Vivo 26/12](../../../specs/120-admin/quickstart.md#fr-013-và-voucher-trên-vivo-ngày-26122026)
- [x] Hiển thị ở hai kích thước. Bản chụp Admin đã chạy trên phone và cấu hình `w600dp` của Vivo. [Ảnh phone](../../../specs/120-admin/validation/results/2026-12-26-vivo/admin-system-snapshot-cron.png) · [Ảnh w600dp](../../../specs/120-admin/validation/results/2026-12-26-vivo/admin-system-snapshot-w600dp.png)
- [ ] Xác nhận review và merge thay đổi bản chụp theo ngày vào `main`. Bản sửa biểu mẫu trước đây đã tích hợp qua [PR #83](https://github.com/ThanhDu14/Mobile-Project-Booking/pull/83).
- [x] Có kịch bản, log và ảnh kiểm thử. [Quickstart](../../../specs/120-admin/quickstart.md) · [Chuỗi cron → Firestore](../../../specs/120-admin/validation/results/2026-12-26-vivo/cron-to-device.log)
- [x] Có nhật ký AI cho lượt bàn giao. [Log 26/12](../../ai-log/2026-12-26-vivo-handoff.md)
