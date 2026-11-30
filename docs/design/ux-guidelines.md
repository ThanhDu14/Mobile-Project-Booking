# Hướng dẫn UX chung

Quy tắc chung để mọi màn của SmashNow trông và phản hồi giống nhau, dù do ai làm. Phần lớn đã được cài sẵn ở chỗ dùng chung (theme, style, `core/ui`), nên màn mới **chỉ cần dùng đúng component** là đạt. Tài liệu này nói: quy tắc là gì, đã cài ở đâu, nên/không nên làm gì.

Nguồn gốc: đợt đồng bộ UX tháng 11/2026 (PR #84 đợt 1, PR #85 đợt 2). Bảng màn đạt/chưa ở cuối.

## Tóm tắt nhanh cho màn mới

1. Nút dùng `Widget.SmashNow.Button*`, ô nhập dùng `Widget.SmashNow.TextInputLayout*`. Không dùng thẳng `Widget.Material3.*` (trừ Chip, xem mục 15).
2. Không tự khai báo transition cho màn trong NavHost: `ScreenMotion` lo hết.
3. Màn danh sách: đặt `include_state_views.xml` chồng lên RecyclerView và gọi `binding.state.render(uiState, recyclerView, EmptyStateSpec(...))`. Có ngay skeleton, màn trống có icon + nút, màn lỗi có nút Thử lại.
4. Thời lượng hiệu ứng chỉ lấy từ `@integer/motion_short|medium|long`.
5. Vùng chạm tối thiểu 48dp.
6. Ô nhập chấp nhận cách gõ tự nhiên (dấu cách, chấm), chuẩn hóa trước khi kiểm và gửi đi.

## Chỗ cài trong code

| Thứ | File |
|---|---|
| Thời lượng hiệu ứng 150/250/350ms | `app/src/main/res/values/motion.xml` |
| Chuyển màn (fade through tab gốc, shared axis màn con) + rung nút chính | `core/ui/motion/ScreenMotion.kt`, đăng ký 1 lần trong `MainActivity` |
| Nút lún 0.96 khi nhấn, bật lại có nảy | `res/animator/sn_press_scale.xml`, gắn trong các style `Widget.SmashNow.Button*` (`themes.xml`; `Button.Danger` ở `styles_account.xml`) |
| Style nút / ô nhập chung | `Widget.SmashNow.Button`, `.Outlined`, `.Tonal`, `.Text`, `.Link`, `.Danger`; `Widget.SmashNow.TextInputLayout`, `.Labeled`, `.OwnerLabeled`, `.Dropdown` |
| Tải / rỗng / lỗi cho màn danh sách | `core/ui/StateViews.kt` + `res/layout/include_state_views.xml` |
| Skeleton | `core/ui/Skeleton.kt` (`View.showSkeleton`), `include_skeleton_list.xml`, `include_skeleton_row.xml`, `anim/sn_skeleton_pulse.xml` |
| Danh sách hiện dần từ dưới lên | `anim/sn_list_layout_rise.xml` + `sn_list_item_rise.xml`, gắn cho mọi RecyclerView qua `recyclerViewStyle` trong theme |
| Dấu tích thành công | `drawable/avd_success_check.xml` (dùng ở `PaymentReceiptFragment`) |
| Chữ màn trống, icon 48dp | `Widget.SmashNow.EmptyStateText` (`styles_screen.xml`), `ic_empty_calendar_48`, `ic_empty_store_48` |
| Chuẩn hóa số điện thoại | `core/format/PhoneInput.kt` (`compactPhone`) |

Mọi hiệu ứng ở trên tự tắt (hoặc đứng yên) khi người dùng tắt animation trong cài đặt hệ thống.

## 20 nguyên tắc

12 nguyên tắc đầu là 12 nguyên lý hoạt hình áp vào giao diện; 8 nguyên tắc sau là các định luật UX quen thuộc.

### 1. Nén và giãn (Squash & stretch)

Thứ bị chạm phải "có khối": lún xuống khi nhấn, bật lại khi thả.

- **Đã cài:** `sn_press_scale.xml` (0.96 khi nhấn, nảy về 1 khi thả) trong mọi style nút SmashNow.
- **Nên:** để nút dùng style chung là có sẵn.
- **Không nên:** tự viết `animate().scaleX(...)` trong click listener; bật lún cho nút trong `MaterialButtonToggleGroup` (hở khe giữa các viền, `ScreenMotion` đã tắt).

### 2. Đón trước (Anticipation)

Người dùng phải thấy hệ thống đã nhận thao tác ngay lúc chạm, trước khi kết quả về.

- **Đã cài:** nút lún ngay khi chạm; nút chính rung nhẹ khi thả (`ScreenMotion.addPrimaryButtonHaptics`).
- **Nên:** nút gửi yêu cầu mạng chuyển sang trạng thái đang xử lý ngay (tắt nút, hiện `Widget.SmashNow.ButtonProgress` hoặc đổi chữ "Đang …").
- **Không nên:** để nút y nguyên trong lúc chờ server, khiến người dùng bấm lần hai.

### 3. Dàn cảnh (Staging)

Mỗi lúc chỉ một thứ chính được chú ý.

- **Đã cài:** cả màn trượt như một khối (`isTransitionGroup = true`), không phải từng view con bay riêng.
- **Nên:** mỗi màn chỉ một nút tô màu primary; hành động phụ dùng Outlined/Tonal/Text.
- **Không nên:** hai nút primary cạnh nhau; hiệu ứng ở góc màn tranh chú ý với nội dung chính.

### 4. Khung hình chính (Pose to pose)

Hiệu ứng được khai báo bằng trạng thái đầu và cuối, để hệ thống nội suy.

- **Đã cài:** transition Material (`MaterialFadeThrough`, `MaterialSharedAxis`), `AnimatedVectorDrawable`, `stateListAnimator`, `layoutAnimation`.
- **Nên:** dùng các API khai báo trên, hoặc `TransitionManager.beginDelayedTransition` khi đổi bố cục.
- **Không nên:** tự chạy vòng lặp/handler đổi vị trí từng khung.

### 5. Theo đà và chồng lớp (Follow through & overlapping action)

Các phần tử không dừng/xuất hiện cùng lúc; phần sau nối tiếp phần trước.

- **Đã cài:** dòng danh sách hiện lần lượt (`delay="15%"`); duyệt đơn chủ sân: thẻ "Đang xác nhận…" → "Đã xác nhận" xanh → trượt ra (`OwnerBookingsFragment`).
- **Nên:** khi một mục đổi trạng thái, cho thấy trạng thái mới một nhịp rồi mới bỏ khỏi danh sách.
- **Không nên:** mục biến mất ngay sau khi bấm, người dùng không biết đã thành công hay lỗi.

### 6. Chậm vào, chậm ra (Slow in & slow out)

Chuyển động tăng tốc rồi giảm tốc, không chạy đều.

- **Đã cài:** `fast_out_slow_in` cho lún nút, dòng danh sách, skeleton; transition Material có easing chuẩn.
- **Nên:** dùng `@android:interpolator/fast_out_slow_in` (hoặc mặc định của Material).
- **Không nên:** `linear_interpolator` cho chuyển động vị trí (chỉ dùng cho xoay vô hạn).

### 7. Đường cong (Arcs)

Chuyển màn cho thấy hướng: vào sâu thì trượt tới, quay lại thì trượt lùi.

- **Đã cài:** `ScreenMotion`: màn con trượt ngang + mờ, quay lại trượt ngược; đổi tab thì mờ dần (không có hướng vì các tab ngang hàng).
- **Nên:** thêm id màn gốc của tab mới vào `ScreenMotion.install(...)` trong `MainActivity`.
- **Không nên:** đặt `enterAnim/exitAnim` riêng trong nav graph cho một màn (lệch với phần còn lại).

### 8. Hành động phụ (Secondary action)

Chuyển động nhỏ đi kèm làm màn sống động hơn nhưng không cản trở.

- **Đã cài:** danh sách hiện dần từ dưới lên, chỉ ở lần vẽ đầu, cho mọi RecyclerView.
- **Nên:** tắt ở lưới hoặc danh sách cập nhật liên tục: `android:layoutAnimation="@null"` (đã làm ở lưới giờ đặt sân trong layout, lưới chặn giờ trong `OwnerSlotBlockFragment`).
- **Không nên:** hiệu ứng lặp lại mỗi lần dữ liệu cập nhật realtime.

### 9. Nhịp độ (Timing)

Nhanh mà vẫn kịp thấy. Ba mức dùng chung:

| Mức | ms | Dùng cho |
|---|---|---|
| `motion_short` | 150 | phản hồi chạm (lún nút) |
| `motion_medium` | 250 | hiện/ẩn, dòng danh sách, nảy nút |
| `motion_long` | 350 | chuyển màn, hiệu ứng thành công |

- **Nên:** chỉ dùng ba mức trên.
- **Không nên:** gõ số ms trực tiếp; hiệu ứng trên 500ms chặn thao tác của người dùng.

### 10. Phóng đại (Exaggeration)

Kết quả quan trọng (đặt sân thành công, duyệt đơn) phải rõ hơn thao tác thường.

- **Đã cài:** biên nhận thanh toán: dấu tích vẽ ra + rung xác nhận (`PaymentReceiptFragment`); duyệt đơn: thẻ đổi màu xanh.
- **Nên:** dành phản hồi mạnh cho vài khoảnh khắc chính của luồng.
- **Không nên:** rung/hiệu ứng lớn cho mọi nút (mất giá trị, gây khó chịu).

### 11. Hình khối vững (Solid drawing)

Hình dạng, độ nổi, icon nhất quán.

- **Đã cài:** style chung quy định bo góc, viền, màu nút; icon màn trống 48dp, icon thường 24dp.
- **Nên:** lấy màu từ thuộc tính theme (`?attr/colorPrimary`, `?attr/colorOnSurfaceVariant`), khoảng cách từ `@dimen/space_*`.
- **Không nên:** mã màu hex hoặc dp lẻ trong layout; trộn icon nét và icon đặc trong cùng màn.

### 12. Cuốn hút tổng thể (Appeal)

Không màn nào "lạc tông": màn trống, lỗi, tải trông giống nhau toàn app.

- **Đã cài:** `include_state_views.xml` (icon + chữ + nút), `Widget.SmashNow.EmptyStateText`.
- **Nên:** màn trống luôn có: icon, một câu nói rõ vì sao trống, và một nút đi tiếp nếu có việc để làm ("Tìm sân", "Tạo voucher").
- **Không nên:** một dòng chữ xám trơ trọi giữa màn.

### 13. Định luật Fitts

Mục tiêu càng lớn và càng gần thì càng dễ chạm.

- **Đã cài:** 17 nút 38–44dp đã nâng lên 48dp (đợt 1).
- **Nên:** nút chính rộng hết màn ở cuối form/màn đặt sân, trong tầm ngón cái.
- **Không nên:** nút hành động chính nhỏ ở góc trên.

### 14. Vùng chạm lớn (Bigger hit areas)

Vùng chạm tối thiểu 48×48dp, kể cả khi icon nhìn thấy nhỏ hơn.

- **Nên:** icon 24dp đặt trong `ImageButton` 48dp; dùng `minHeight="48dp"` thay vì ép `layout_height` nhỏ.
- **Không nên:** nút/chip có `layout_height` dưới 48dp. (Hiện không còn nút nào trong `fragment_*.xml` vi phạm.)

### 15. Định luật Jakob

Người dùng quen cách các app khác làm; đừng bắt họ học lại.

- **Đã cài:** nhãn nổi chuẩn của ô nhập (`TextInputLayout.Labeled`), nút quay lại ở toolbar, thanh tab dưới.
- **Nên:** dùng component Material qua style SmashNow. Chip hiện vẫn dùng `Widget.Material3.Chip.Filter/Assist` (chưa có style SmashNow cho chip): chấp nhận được.
- **Không nên:** tự vẽ lại control có sẵn (công tắc, dropdown, chọn ngày).

### 16. Định luật Hick

Càng nhiều lựa chọn cùng lúc, người dùng quyết càng chậm.

- **Nên:** bộ lọc phụ để trong bottom sheet, màn chính chỉ để vài chip hay dùng; mỗi màn tối đa một nút chính và vài nút phụ.
- **Không nên:** dồn mọi tùy chọn lên một màn.

### 17. Định luật Miller

Người dùng chỉ giữ được khoảng 7±2 mục trong đầu.

- **Nên:** chia form dài thành nhóm có tiêu đề (`Widget.SmashNow.FieldLabel`) hoặc thành bước (như hồ sơ chủ sân).
- **Không nên:** form một khối 15 ô liền nhau.

### 18. Ngưỡng Doherty

Phản hồi dưới 400ms thì người dùng thấy app "theo kịp" mình.

- **Đã cài:** skeleton thay vòng xoay ở màn danh sách (qua `StateViews.render`: content là RecyclerView thì skeleton, còn lại thì vòng xoay); danh sách realtime không gọi lại `refresh()` sau thao tác.
- **Nên:** màn danh sách dùng `include_state_views`; màn chi tiết/form dùng vòng xoay giữa màn hoặc trong nút.
- **Không nên:** vòng xoay toàn màn cho danh sách; chặn cả màn khi chỉ một nút đang chờ.

### 19. Nguyên tắc Postel

Nhận rộng rãi, lưu chặt chẽ.

- **Đã cài:** `compactPhone` bỏ dấu cách, chấm, gạch, ngoặc trong SĐT (đăng ký, hồ sơ chủ sân, gửi server); email được `trim()`.
- **Nên:** chuẩn hóa ở ViewModel/validation rồi mới kiểm và gửi đi; có unit test cho hàm chuẩn hóa.
- **Không nên:** báo lỗi "sai định dạng" chỉ vì người dùng gõ `0901 234 567`.

### 20. Tần suất sử dụng (Frequency of use)

Việc hay làm nhất phải ít bước nhất.

- **Đã cài:** thanh tab dưới theo vai trò; danh sách màn gốc của tab nằm trong `ScreenMotion.install(...)` ở `MainActivity`.
- **Nên:** thao tác hằng ngày (đặt sân, duyệt đơn, check-in) đi được từ tab gốc trong 1–2 chạm.
- **Không nên:** giấu thao tác thường dùng trong menu ba chấm.

## Bảng màn đạt/chưa

Quét 81 layout `fragment_*.xml` ngày 30/11/2026 (nhánh `feat/ux-sync-phase3`). Tiêu chí:

- **Tải:** màn danh sách phải có skeleton (`include_state_views` hoặc `include_skeleton_list`). Màn chi tiết/form được dùng vòng xoay.
- **Màn trống:** màn danh sách dùng phần trống của `include_state_views` hoặc `Widget.SmashNow.EmptyStateText`.
- **Style:** không dùng `Widget.Material3.*` cho nút/ô nhập (chip được phép).
- **Vùng chạm:** không nút/chip nào có `layout_height` dưới 48dp.

### Màn danh sách

| Màn (layout) | Tải | Màn trống | Ghi chú |
|---|---|---|---|
| `home` | Đạt | Đạt | |
| `court_search` | Đạt | Chưa | skeleton qua `view_court_search_controls`; chữ trống dùng chung `resultsMessage` với lỗi, không icon |
| `my_bookings_060` | Đạt | Chưa | chữ trống là TextView thường, không icon |
| `owner_bookings` | Đạt | Đạt | |
| `chat`, `chat_list` | Đạt | Đạt | |
| `community_home`, `group_search`, `group_detail`, `group_members`, `join_requests` | Đạt | Đạt | |
| `dropin_list`, `dropin_mine` | Đạt | Đạt | |
| `favorite_list` | Đạt | Đạt | |
| `review_list`, `review_owner_list` | Đạt | Đạt | |
| `notification` | Chưa | Chưa | vòng xoay riêng; chữ trống là TextView `message` không style |
| `owner_venue_list` | Chưa | Chưa | vòng xoay + chữ trống tự làm |
| `owner_vouchers` | Chưa | Chưa | vòng xoay + chữ trống tự làm; danh sách là LinearLayout dựng bằng code |
| `owner_dropin`, `owner_dropin_roster` | Chưa | Chưa | như trên |
| `owner_calendar` | Chưa | Chưa | vòng xoay + chữ trống tự làm |
| `owner_price_rule` | Chưa | Chưa | còn 7 chip Material3 (được phép) |
| `owner_statistics` | Được (bảng số liệu) | Chưa | chữ trống tự làm |
| `admin_application_queue`, `admin_report_queue`, `admin_user_management`, `admin_venue_management`, `admin_system_vouchers`, `admin_tools_dashboard` | Chưa | Chưa | vòng xoay riêng; chữ trống là TextView tự làm (`textEmptyMessage`, `textUserNotFound`, `textVenueEmpty`, `textVouchersEmpty`, `textCategoryState`) |

Tổng: 14/30 màn danh sách đạt cả tải và màn trống. Màn chưa đạt chủ yếu là màn chủ sân và admin, ngoài luồng demo nên đợt 2 chưa đụng.

### Màn chi tiết / form (51 màn còn lại)

Tải, vùng chạm: đạt hết (vòng xoay được phép). Style còn sót:

| Màn | Còn sót |
|---|---|
| `court_detail` | 2 nút `Widget.Material3.Button.OutlinedButton.Icon` (dòng ~392, ~602) → đổi sang `Widget.SmashNow.Button.Outlined` |
| `payment` | 1 ô `Widget.Material3.TextInputLayout.OutlinedBox.Dense` (dòng ~252) → đổi sang `Widget.SmashNow.TextInputLayout*` |

Phản hồi thành công mạnh (nguyên tắc 10) hiện có ở biên nhận thanh toán và duyệt đơn chủ sân. Các khoảnh khắc khác nên cân nhắc: đăng ký drop-in thành công, gửi hồ sơ chủ sân, check-in.

### Cách quét lại

Bảng trên dựng bằng cách đọc thuộc tính trong layout (ProgressBar/SmashLoadingView, `include` state views, id chứa `empty`, style `Widget.Material3.*`, `layout_height` của nút/chip). Script chỉ đọc layout, nên màn nào không có view trống trong layout thì phải mở Fragment tương ứng để xem nó đặt trạng thái trống thế nào (lần quét này đã xem hết). Khi sửa một màn, cập nhật dòng của nó trong bảng.
