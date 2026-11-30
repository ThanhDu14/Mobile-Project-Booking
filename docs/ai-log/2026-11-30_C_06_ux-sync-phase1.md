# Log AI: đồng bộ UX toàn app – đợt 1 (chuyển màn, style nút/ô nhập, vùng chạm 48dp)

| Trường | Nội dung |
|---|---|
| Ngày | 2026-11-30 |
| Người thực hiện | Nguyễn Đức Duy |
| Nhóm tính năng liên quan | Toàn app (giao diện dùng chung), đụng layout của nhóm 01–12 |
| Công cụ AI | Claude Code: Claude Opus 5.5 (lập kế hoạch, sửa code, chụp ảnh trước/sau trên máy ảo), 1 subagent Claude Sonnet (review phần code Opus viết). Skill ui-ux-pro-max làm checklist. Không dùng Gemini |
| Mục đích | Rà soát UX theo nguyên tắc thiết kế, gợi ý cấu trúc, sinh mã, review chéo |
| Nhánh Git | `feat/ux-sync-phase1` (PR #84) |

## Prompt đã dùng

**Prompt 1: Rà soát và lập kế hoạch đồng bộ UX**

```
Bối cảnh: app SmashNow do nhiều thành viên làm theo từng nhóm tính năng nên chuyển màn, kiểu nút, ô nhập và
vùng chạm mỗi màn một kiểu.
Mục tiêu: đồng bộ trải nghiệm toàn app theo 20 nguyên tắc: 12 nguyên lý hoạt hình (squash & stretch, anticipation,
timing, easing, secondary action, exaggeration, appeal, ...) và các định luật UX Fitts, Hick, Miller, Doherty,
Postel, Jakob, tần suất sử dụng.
Yêu cầu: rà soát code và layout hiện có, chỉ ra chỗ lệch nguyên tắc, chia việc thành 3 đợt (mỗi đợt một nhánh và
một PR), ước thời gian từng đợt; báo kế hoạch trước khi làm.
Ràng buộc: không thêm thư viện; tận dụng theme/style sẵn có; giữ ID view mà test Espresso đang dùng.
Kết quả mong muốn: kế hoạch 3 đợt có phạm vi và thời gian.
```

**Prompt 2: Thực hiện đợt 1**

```
Bối cảnh: kế hoạch đợt 1 đã duyệt.
Mục tiêu: thống nhất chuyển động, style nút/ô nhập và kích thước vùng chạm toàn app.
Yêu cầu:
1. Chuyển màn dùng chung: fade through giữa các tab gốc, shared axis X cho màn con, cài một lần ở MainActivity;
   thời lượng 150/250/350ms đặt trong values/motion.xml.
2. Nút hơi lún khi nhấn (state list animator), nút chính rung nhẹ; không áp hiệu ứng lún cho nút trong toggle group.
3. Thay các style Widget.Material3.* gốc trong layout bằng style SmashNow dùng chung; thêm style Tonal, ô nhập có
   nhãn nổi, dropdown; form đăng ký chủ sân kế thừa thang chữ và style ô nhập chung.
4. Nâng mọi vùng chạm dưới 48dp lên 48dp (Fitts).
5. Chụp ảnh trước/sau trên máy ảo vào docs/validation/ux-sync-phase1-2026-11-30.
Ràng buộc: subagent Sonnet review code trước khi commit; chạy lint, unit test, assembleDebug.
Kết quả mong muốn: một commit, PR vào main, ảnh minh chứng.
```

## Tóm tắt phản hồi của AI

- Kế hoạch 3 đợt: đợt 1 nền tảng dùng chung (chuyển động, style, vùng chạm); đợt 2 các màn trong luồng demo
  (skeleton, phản hồi khi thành công, màn trống, danh sách hiện dần, nhập liệu dễ dãi); đợt 3 tài liệu hướng dẫn UX
  và bảng màn đạt/chưa.
- Đợt 1: thêm `core/ui/motion/ScreenMotion.kt`, `values/motion.xml`, `animator/sn_press_scale.xml`,
  `color/sn_button_outlined_fg.xml`, style `Widget.SmashNow.Button.Tonal`, `TextInputLayout.Labeled`,
  `TextInputLayout.OwnerLabeled`, `Dropdown`; khoảng 45 layout bỏ style Material gốc; 17 nút từ 38–44dp lên 48dp.

## Phần đã sử dụng / chỉnh sửa / bỏ

| Phần | Quyết định | Lý do |
|---|---|---|
| Kế hoạch 3 đợt | Dùng | Chia nhỏ để mỗi PR dễ review; phần nền dùng chung làm trước |
| ScreenMotion, motion.xml, style nút/ô nhập dùng chung | Dùng | Một chỗ cài, mọi màn hưởng; không thêm thư viện |
| Hiệu ứng lún cho mọi nút | Sửa | Nút trong toggle group bị lún lệch nhau khi chọn; bỏ hiệu ứng cho nhóm này |
| Nhãn nổi cho form chủ sân | Sửa | Nhãn đè lên chữ gợi ý; dùng biến thể OwnerLabeled (expandedHint false) |
| Góp ý review của Sonnet | Dùng | Đã sửa trước khi commit |

## Cách kiểm chứng

- Chạy app trên máy ảo Pixel_9_Pro, chụp ảnh trước/sau: chuyển màn chi tiết, bộ lọc, ô giá, màn chi tiết sân
  (docs/validation/ux-sync-phase1-2026-11-30, 4 ảnh).
- CI của PR #84 xanh: Android (lint, unit test, assemble), Edge Functions (deno test trên Emulator), Firestore Rules.
- Review chéo: subagent Sonnet review code Opus viết, góp ý đã sửa.
- Commit: `3212eef0`.
- Chưa kiểm: màn cần đăng nhập chưa xem hết, Espresso chưa chạy lại; vị trí tab khi khôi phục sau xoay màn hình
  (chỉ ảnh hưởng thẩm mỹ).
