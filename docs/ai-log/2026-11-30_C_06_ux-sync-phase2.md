# Log AI: đồng bộ UX toàn app – đợt 2 (skeleton, phản hồi khi thành công, màn trống, nhập SĐT dễ dãi)

| Trường | Nội dung |
|---|---|
| Ngày | 2026-11-30 |
| Người thực hiện | Nguyễn Đức Duy |
| Nhóm tính năng liên quan | 01 – Tài khoản (SĐT); 02 – Tìm sân; 05 – Thanh toán (biên nhận); 06 – Lịch đặt (spec 060); 11 – Chủ sân (đơn đặt, đăng ký chủ sân); giao diện dùng chung |
| Công cụ AI | Claude Code: Claude Opus 5.5 (code, chạy luồng trên máy ảo với backend local, chụp ảnh), 1 subagent Claude Sonnet (review phần code Opus viết). Không dùng Gemini |
| Mục đích | Sinh mã, viết test, kiểm thử trên máy ảo, review chéo |
| Nhánh Git | `feat/ux-sync-phase2` |

## Prompt đã dùng

```
Bối cảnh: đợt 1 đồng bộ UX (PR #84) đã xong phần chuyển động và style dùng chung. Đợt 2 chỉ làm các màn trong
luồng demo: Trang chủ, kết quả tìm kiếm, Lịch đặt, biên nhận thanh toán, Đơn đặt của chủ sân.
Mục tiêu: áp các nguyên tắc Doherty, exaggeration, appeal, secondary action và Postel.
Yêu cầu:
1. Doherty: tạo skeleton dùng chung (khối xám nhấp nháy, không thêm thư viện) thay vòng xoay khi tải danh sách;
   màn chi tiết vẫn dùng vòng xoay.
2. Exaggeration: đặt sân thành công thì dấu tích vẽ ra (AnimatedVectorDrawable) và rung xác nhận; chủ sân duyệt đơn
   thì thẻ hiện "Đang xác nhận…" → "Đã xác nhận" màu xanh → trượt khỏi danh sách.
3. Appeal: kiểu màn trống thống nhất (icon 48dp + tiêu đề + nút) cho các màn trống trong luồng demo.
4. Secondary action: danh sách hiện dần từ dưới lên, cài một lần qua theme cho mọi RecyclerView (tắt ở lưới giờ).
5. Postel: SĐT có dấu cách, chấm, gạch vẫn nhận và chuẩn hóa trước khi kiểm tra và gửi server (đăng ký, đăng nhập,
   form chủ sân); email trim khoảng trắng; viết unit test.
6. Kiểm cả luồng trên máy ảo với Firebase Emulator và router function local; chụp ảnh vào
   docs/validation/ux-sync-phase2-2026-11-30.
Ràng buộc: không thêm thư viện; giữ ID view Espresso đang dùng; subagent Sonnet review trước khi commit; lint và
unit test phải xanh.
Kết quả mong muốn: code + test + ảnh minh chứng, sẵn sàng mở PR.
```

## Tóm tắt phản hồi của AI

- Thêm `core/ui/Skeleton.kt`, `include_skeleton_list.xml`, `include_skeleton_row.xml`; `StateViews` tự chọn
  skeleton cho màn danh sách, vòng xoay cho màn chi tiết. Lịch đặt, Đơn đặt chủ sân, kết quả tìm kiếm dùng skeleton.
- Biên nhận thanh toán: `avd_success_check.xml` vẽ dấu tích, rung CONFIRM.
- Đơn đặt chủ sân: ViewModel thêm `approvedBookingId` để giữ thẻ trong lúc chạy hiệu ứng; bỏ `refresh()` sau khi
  duyệt vì danh sách đã cập nhật realtime.
- Style `Widget.SmashNow.EmptyStateText`, icon `ic_empty_calendar_48`, `ic_empty_store_48`; theme đặt
  `recyclerViewStyle` có layoutAnimation.
- `core/format/PhoneInput.compactPhone` dùng ở PhoneRule, OwnerValidation, OwnerApplicationDraft và dữ liệu gửi
  server. Email đã được trim từ trước nên không sửa.

## Phần đã sử dụng / chỉnh sửa / bỏ

| Phần | Quyết định | Lý do |
|---|---|---|
| Skeleton, dấu tích, màn trống, danh sách hiện dần, chuẩn hóa SĐT | Dùng | Đúng phạm vi đợt 2, không thêm thư viện |
| Skeleton cho mọi trạng thái tải | Sửa | Màn chi tiết không có dạng danh sách; giữ vòng xoay ở đó |
| Hiệu ứng hiện dần ở lưới chọn giờ | Bỏ | Lưới nhiều ô, chạy hiệu ứng làm chậm thao tác chọn giờ |
| Trim email | Bỏ | Code đã trim sẵn |
| 3 lỗi mức Cao do Sonnet review phát hiện | Dùng | Đã sửa trước khi commit |

## Cách kiểm chứng

- Unit test toàn bộ + lint xanh; thêm/cập nhật test: ValidationRulesTest (SĐT có dấu cách, chấm), OwnerValidationTest,
  OwnerBookingsViewModelTest (duyệt đơn không gọi refresh).
- Chạy luồng trên máy ảo Pixel_9_Pro với Firebase Emulator và router function local: skeleton Trang chủ, danh sách
  hiện dần, Lịch đặt trống, biên nhận có dấu tích (khung hình từng bước), chủ sân duyệt đơn (khung hình từng bước)
  – 7 ảnh trong docs/validation/ux-sync-phase2-2026-11-30.
- Review chéo: subagent Sonnet review code Opus viết, 3 lỗi Cao đã sửa, chạy lại test và lint.
- Commit: `7903132b`.
- Chưa kiểm: Espresso các màn đổi layout, danh sách chat, màn hình w600dp.
