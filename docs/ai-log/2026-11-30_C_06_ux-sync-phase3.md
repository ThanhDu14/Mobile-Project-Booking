# Log AI: đồng bộ UX toàn app – đợt 3 (hướng dẫn UX chung + bảng màn đạt/chưa)

| Trường | Nội dung |
|---|---|
| Ngày | 2026-11-30 |
| Người thực hiện | Nguyễn Đức Duy |
| Nhóm tính năng liên quan | Giao diện dùng chung; 06 – Lịch đặt; 11 – Chủ sân (test đơn đặt) |
| Công cụ AI | Claude Code: Claude Opus 5.5 (viết tài liệu, quét layout, chạy Espresso), 1 subagent Claude Sonnet (review tài liệu đối chiếu code). Không dùng Gemini |
| Mục đích | Viết tài liệu thiết kế, rà soát giao diện, kiểm thử, review chéo |
| Nhánh Git | `feat/ux-sync-phase3` |

## Prompt đã dùng

```
Bối cảnh: đợt 1 (PR #84) và đợt 2 (PR #85) đã cài các nguyên tắc UX vào phần dùng chung (theme, style,
core/ui). Mỗi thành viên làm màn theo kiểu riêng nên cần một tài liệu chung để màn mới làm đúng ngay từ đầu.
Mục tiêu: hoàn tất đợt 3 của đồng bộ UX.
Yêu cầu:
1. Chạy Espresso các màn đã đổi layout ở đợt 2 (Lịch đặt, Đơn đặt chủ sân) trên máy ảo, tắt animation trước khi
   chạy; test fail thì tìm nguyên nhân gốc, phân biệt lỗi do đợt UX với lỗi có sẵn.
2. Viết docs/design/ux-guidelines.md: 20 nguyên tắc (12 nguyên lý hoạt hình + Fitts, vùng chạm lớn, Jakob, Hick,
   Miller, Doherty, Postel, tần suất sử dụng). Mỗi nguyên tắc gồm: quy tắc, chỗ đã cài trong code, nên/không nên.
   Thêm phần tóm tắt nhanh cho người làm màn mới.
3. Lập bảng màn đạt/chưa bằng cách quét toàn bộ layout fragment theo các tiêu chí: skeleton khi tải danh sách,
   màn trống chuẩn, không dùng thẳng style Material3 cho nút/ô nhập, vùng chạm ≥ 48dp. Màn nào chưa rõ thì mở code
   Fragment để chốt.
Ràng buộc: chỉ ghi điều đã kiểm trong code; subagent Sonnet review đối chiếu code trước khi commit; mở PR riêng.
Kết quả mong muốn: tài liệu + bảng chính xác, test xanh, PR sẵn sàng review.
```

## Tóm tắt phản hồi của AI

- Espresso: `MyBookingsScreensUiTest` qua. `OwnerBookingsLayoutTest` fail do một commit trên main đã chuyển nút làm mới
  vào header dựng bằng code (`MainTabHeader.addAction`), nên `R.id.refresh` không còn trong layout. Đây là lỗi có sẵn,
  không do đợt UX. Đã sửa test cho khớp và chạy lại thì qua.
- Viết `docs/design/ux-guidelines.md`, gồm bảng "chỗ cài trong code" và 20 nguyên tắc; thêm liên kết vào `docs/design/README.md`.
- Quét 81 layout `fragment_*.xml` bằng script đọc XML. Kết quả: 14/30 màn danh sách đạt cả tải lẫn màn trống; phần chưa đạt
  chủ yếu là màn chủ sân và admin; còn 3 style Material3 sót ở `court_detail` và `payment`.

## Phần đã sử dụng / chỉnh sửa / bỏ

| Phần | Quyết định | Lý do |
|---|---|---|
| Tài liệu 20 nguyên tắc, bảng màn | Dùng | Đúng phạm vi đợt 3 |
| Các khẳng định chưa kiểm (nhãn tab chủ sân, mã đặt sân hiển thị theo cụm) | Bỏ | Không đối chiếu được với code |
| 4 dòng gán nhãn sai trong bảng do Sonnet phát hiện (Lịch đặt, tìm sân, thông báo, hàng chờ admin) | Dùng | Đã sửa theo bằng chứng trong code |
| Góp ý của Sonnet "lưới chặn giờ chưa tắt hiệu ứng" | Bỏ | Fragment đã tắt bằng code (`layoutAnimation = null`) |
| Sửa `OwnerBookingsLayoutTest` | Dùng | Test cũ kiểm id đã bị xóa |

## Cách kiểm chứng

- Espresso trên máy ảo Pixel_9_Pro: `MyBookingsScreensUiTest`, `OwnerBookingsLayoutTest` xanh.
- Review chéo: subagent Sonnet đối chiếu mọi đường dẫn, tên style, con số và các dòng trong bảng với code.
- Màn "Chưa rõ" đã được mở code Fragment để chốt; bảng không còn dòng chưa rõ.
- Commit: `4001a3c5`, `5f5a5a11`; PR #86.
- Chưa kiểm: Espresso cho màn tìm sân và biên nhận thanh toán (hiện chưa có test).
