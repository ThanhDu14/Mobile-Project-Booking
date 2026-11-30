# Báo cáo tuần 7 (13/11 – 20/11/2026) – Nhóm 6 SmashNow

Tuần 7 theo [team contract](https://github.com/ThanhDu14/Mobile-Project-Booking/blob/main/docs/team-contract.md#4-kế-hoạch-10-tuần), họp 20/11, không có mốc. Kế hoạch tuần lấy từ mục 4 của Báo cáo tuần 6. Số liệu tính từ 18:00 13/11 đến 18:00 20/11/2026, chốt lúc 12:10 thứ Sáu 20/11 (`main` ở `fc924e3`); commit và PR sau thời điểm này chưa có trong báo cáo.

| Thành viên | MSSV | Họ tên | GitHub | Nhóm tính năng |
|---|---|---|---|---|
| 1 (A) | 24120288 | Nguyễn Thành Dự | ThanhDu14 | 01 Tài khoản · 02 Tìm kiếm sân · 03 Chi tiết sân |
| 2 (B) | 24120184 | Lê Quốc Hưng | LqHung06 | 04 Đặt sân · 05 Thanh toán và khuyến mãi · 06 Quản lý lịch đặt |
| 3 (C) | 24120294 | Nguyễn Đức Duy | DucDuyNguyen15-IT | 07 Đánh giá và yêu thích · 08 Đặt lịch vãng lai · 09 Cộng đồng và chat |
| 4 (D) | 24120211 | Lê Công Minh Nhựt | lecongminhnhut | 10 Thông báo · 11 Quản lý sân (chủ sân) · 12 Quản trị (admin) |

Tuần này A và B đổi một phần việc so với bảng trên: B làm toàn bộ tìm kiếm sân (020, 021, 022) của nhóm 02, A làm thanh toán (050) của nhóm 05.

## 1. Công việc đã hoàn thành

### 1.1. Việc của từng thành viên

| Thành viên | Công việc | Minh chứng |
|---|---|---|
| 1 – Nguyễn Thành Dự | **Thiết kế lại spec 050** (thanh toán và khuyến mãi) bằng `/speckit-clarify`, `/speckit-plan`, `/speckit-tasks`:<br>• bỏ ví giả lập;<br>• người chơi chuyển khoản thẳng cho chủ sân qua VietQR (cọc 30% hoặc trả đủ), hoặc trả tại sân;<br>• đơn được xác nhận tự động bằng webhook SePay ở chế độ Test;<br>• chủ sân hoàn tiền thủ công rồi bấm "Đã hoàn tiền".<br>`tasks.md` tăng từ 42 lên 69 task.<br>**Spec 050 đợt 1** (Setup + Foundational, T001–T017):<br>• công thức tiền dùng chung Kotlin/TS (một file ca test cho cả hai);<br>• helper server cho thanh toán và voucher;<br>• chuyển `HoldToPaymentArgs` sang `core/navigation`;<br>• khóa ghi tiền và đơn PENDING từ app;<br>• thêm Rules thanh toán.<br>Review và merge PR #69 (C) | 5 commit `27717d5` … `e02e612` trên nhánh `feature/050-payment-voucher`, **chưa push** lúc chốt số liệu (17/69 task). AI log mục 42–45 chưa commit |
| 2 – Lê Quốc Hưng | **Hoàn thành tìm kiếm sân (020)**:<br>• tab Tìm kiếm với từ khóa, quận, giá, tiện ích, giờ trống, sắp xếp;<br>• lịch sử tìm kiếm (US4);<br>• gợi ý nới điều kiện khi không ra sân.<br>**Tìm bằng AI (022)**:<br>• Edge Function `ai-search-parse` (Gemini, dự phòng Groq, che thông tin liên hệ, giới hạn lượt);<br>• đề xuất sân theo đánh giá công khai (RAG, US7);<br>• nhập bằng giọng nói (US4);<br>• bộ đánh giá 42 câu (đúng ý định 96,2%, đúng bộ lọc 96,2%).<br>**Bản đồ sân (021)**:<br>• marker gom cụm, thẻ tóm tắt, "Tìm ở khu vực này";<br>• dải "Sân gần bạn";<br>• bố cục ngang và máy tính bảng.<br>**Rà soát và sửa 040, 060**:<br>• Rules slot và đơn (không nhả slot đã BOOKED, chặn client tự khai tiền đã trả);<br>• sửa 28 mốc thời gian lưu sai kiểu;<br>• tab Đã hủy, phân trang;<br>• lưới khung giờ theo bề ngang màn hình và giờ server.<br>**Deploy**: Firestore Rules và 4 Edge Function; bật 3 cron job Supabase (`expire-holds`, `complete-bookings`, `booking-timeout`).<br>Review và merge PR #66, #70 (D) | PR #65 (merge 16/11), #67 (merge 20/11); commit `3cec2fe` … `20aabae` |
| 3 – Nguyễn Đức Duy | **Spec 081** (hàng chờ vãng lai):<br>• vào/rời hàng chờ;<br>• đẩy người đầu hàng chờ lên trong cùng transaction hủy;<br>• vị trí realtime, nhãn "Được nhận";<br>• cron `dropin-close`;<br>• kiểm thử thủ công M1–M8 trên máy ảo (38 ảnh minh chứng).<br>**Spec 090** (nhóm/CLB và bảng tin):<br>• 3 Edge Function `group-manage`, `group-post`, `group-media-url`;<br>• Rules, bucket ảnh;<br>• app US1–US6 (tạo nhóm, tìm và tham gia, bảng tin, sự kiện giao lưu, quản lý thành viên, báo cáo/ẩn bài).<br>Cập nhật đặc tả CSDL cho 081, 090 (D đồng ý). Viết tài liệu bàn giao cho A, D. Làm phần server spec 091 (chat) trên nhánh riêng | PR #68 (merge 20/11), #69 (merge 20/11); commit `84b5856` … `ecd2b19`. Server 091 chưa push |
| 4 – Lê Công Minh Nhựt | **Rà soát và sửa 110, 111, 112 trên máy thật**:<br>• thay dữ liệu mẫu bằng Firebase/Supabase;<br>• hoàn thiện đăng ký và duyệt hồ sơ chủ sân, quản lý cơ sở/sân/khóa giờ, booking, check-in, voucher, thống kê.<br>**Sửa CI**:<br>• fixture admin;<br>• thử lại transaction bị hủy;<br>• tránh trùng cổng Supabase trên runner GitHub.<br>**Đồng bộ với 081**:<br>• kiểm duyệt và hàng chờ theo bàn giao của C;<br>• Rules cho admin xem trước nội dung bị báo cáo;<br>• deploy và bật cron `dropin-close`;<br>• kiểm thử trên vivo V2247.<br>Review và merge PR #65, #67, #68 | PR #66 (merge 16/11), #70 (merge 20/11); commit `f46d019` … `f8d906e` |

**Việc chung tuần 7:**

- Deploy `firestore.rules` mới lên `mobile-22e6c`: đã làm. B deploy ngày 18/11 (ruleset `c5491e28…`). Rules và index của 081, 090 chưa deploy.
- Dọn HOLD cũ của 041: đã làm. Lượt chạy đầu của cron `expire-holds` (19/11) chuyển 38 đơn HOLD quá hạn sang EXPIRED; không còn slot HELD nào.
- Mọi PR phải xanh CI và có ít nhất 1 approve trước khi merge: đạt. Cả 6 PR merge trong tuần đều xanh 3 job CI và có approve của thành viên khác.
- Mỗi người review ít nhất 1 PR của người khác: đạt (A: #69; B: #66, #70; C: không có; D: #65, #67, #68). C chưa review PR nào trong tuần.
- Không rebase hoặc đổi tác giả trên nhánh đã push: không thấy bản sao commit mới. Có 2 lần viết lại nhánh riêng của chính tác giả trước khi merge: 36 commit của Hưng tạo lại lúc 18:21 15/11, và 4 commit 081 của Duy rebase lúc 22:43 19/11.
- Chốt project ID cho Firebase Emulator, chốt M20, cập nhật spec 060, 090, 112 theo thanh dưới 5 tab: chưa thấy ghi nhận trong repo.

**So với kế hoạch tuần 7:**

| Thành viên | Việc theo kế hoạch | Kết quả |
|---|---|---|
| 1 – Nguyễn Thành Dự | 021 (bản đồ, sân gần). Hỗ trợ B nạp ví SePay. Tồn tuần 6:<br>• push nhánh 020;<br>• 020 US2–US4;<br>• 2 lỗi HIGH của 022;<br>• kiểm thử tay 011, 030 | Đổi việc với B: 020, 021, 022 do B làm (PR #65, #67); nhánh 020 của A không push. Thay vào đó A nhận spec 050, thiết kế lại và làm xong Setup + Foundational (17/69 task) nhưng **chưa push**. **Chưa làm**: kiểm thử tay 011 (105/114), 030 (71/78) |
| 2 – Lê Quốc Hưng | Nhóm 06:<br>• hủy theo chuỗi (T021, T028, T037);<br>• test tích hợp transaction (T042);<br>• dọn HOLD cũ.<br>Tồn tuần 6:<br>• 050 và gỡ Rules tạm tạo đơn PENDING;<br>• test 2 người đặt cùng slot;<br>• helper xóa tài khoản | **Làm thêm**: 020 (76/114), 021 (47/84), 022 (97/135) theo đổi việc với A. Dọn HOLD xong bằng cron. Đã chặn client tự khai số tiền đã trả (`ec84a36`). 050 chuyển cho A. **Chưa làm**:<br>• 060 vẫn 42/48 (hủy theo chuỗi, T042);<br>• test 2 người đặt cùng slot (ghi "chờ có người thử cùng");<br>• helper xóa tài khoản |
| 3 – Nguyễn Đức Duy | 081 (hàng chờ). Tồn tuần 6:<br>• 070 còn 10 task;<br>• 080 còn T020, T065 | 081 xong 51/54 (PR #68). **Làm thêm**: 090 xong 71/75 (PR #69, lịch tuần 8); server 091 trên nhánh riêng. **Chưa làm**: 070 vẫn 68/78, 080 vẫn 69/72 |
| 4 – Lê Công Minh Nhựt | Nhóm 10: FCM, thông báo đặt/hủy/nhắc lịch (100). Tồn tuần 6:<br>• Rules `venues` cho VD-1b, VD-3, VD-4, VD-10;<br>• `minPricePerHour = null` khi duyệt cơ sở mới;<br>• ghi `nameKeywords` khi đổi tên cơ sở | Rà soát 110–112 trên máy thật và tích hợp kiểm duyệt với 081 (PR #66, #70). **Chưa làm**:<br>• spec 100 (0/56);<br>• Rules `venues` (4 ca vẫn `[BLOCKED: D]`);<br>• `admin-review-application` vẫn ghi `minPricePerHour: 0`;<br>• chưa ghi `nameKeywords` khi đổi tên cơ sở |

### 1.2. Trạng thái spec

✅ có · — chưa có. Số task lấy theo dòng `- [x]` trong `tasks.md` trên `main` (`fc924e3`), hoặc trên nhánh nếu ghi rõ.

| Spec | plan.md | tasks.md | Mã ứng dụng |
|---|---|---|---|
| `010-account-auth` | ✅ | ✅ | Đã merge (81/83 task) |
| `011-account-profile` | ✅ | ✅ | Đã merge (105/114 task, còn kiểm thử tay) |
| `020-court-search` | ✅ | ✅ | Đã merge tab Tìm kiếm, bộ lọc, sắp xếp, lịch sử (PR #65, #67, tuần này; 76/114 task) |
| `021-court-map` | ✅ | ✅ | Đã merge bản đồ, sân gần bạn, bố cục máy tính bảng (PR #67, tuần này; 47/84 task) |
| `022-ai-court-search` | ✅ | ✅ | Đã merge Tìm bằng AI, RAG, giọng nói, gợi ý nới điều kiện (PR #65, #67, tuần này; 97/135 task) |
| `030-court-detail` | ✅ | ✅ | Đã merge US1–US6 và Polish (71/78 task, còn 7 task kiểm thử) |
| `040-booking-slot-grid` | ✅ | ✅ | Đã merge (46/48 task); sửa Rules slot, lưới theo bề ngang màn hình (tuần này) |
| `041-weekly-recurring-booking` | ✅ | ✅ | Đã merge (43/44 task) |
| `050-payment-voucher` | ✅ | ✅ | Spec, plan, tasks làm lại theo chuyển khoản trực tiếp. Setup + Foundational trên nhánh `feature/050-payment-voucher` chưa push (17/69 task). Trên `main`: 0/42 |
| `060-my-bookings` | ✅ | ✅ | Đã merge (42/48 task); sửa tab Đã hủy, phân trang, hiển thị tiền (tuần này) |
| `070-review-favorite` | ✅ | ✅ | Đã merge US1–US6 (68/78 task) |
| `080-drop-in-session` | ✅ | ✅ | Đã merge US1–US5 và Polish (69/72 task) |
| `081-drop-in-waitlist` | ✅ | ✅ | Đã merge (PR #68, tuần này; 51/54 task) |
| `090-community-group` | ✅ | ✅ | Đã merge server và app US1–US6 (PR #69, tuần này; 71/75 task) |
| `091-chat` | ✅ | ✅ | Server trên nhánh `feature/091-chat` của C, chưa push. Trên `main`: 0/59 |
| `100-notification` | ✅ | ✅ | — (0/56) |
| `110-owner-onboarding` | ✅ | ✅ | Đã merge (35/35 task); sửa trên máy thật (PR #66, tuần này) |
| `111-owner-venue-setup` | ✅ | ✅ | Đã merge (39/39 task); sửa trên máy thật (PR #66, tuần này) |
| `112-owner-operations` | ✅ | ✅ | Đã merge (58/58 task); sửa trên máy thật, đồng bộ hàng chờ 081 (PR #66, #70, tuần này) |
| `120-admin` | ✅ | ✅ | Đã merge (75/75 task); xem trước nội dung bị báo cáo (PR #70, tuần này) |

Có mã trên `main`: 17 spec, tăng từ 13 spec ở tuần 6. Bốn spec mới có mã trong tuần là 021, 022, 081, 090. Còn 3 spec chưa có mã trên `main`: 050 (đang làm, chưa push), 091 (server chưa push), 100.

### 1.3. Kết quả kiểm thử

| Kiểm thử | Kết quả |
|---|---|
| `./gradlew lint testDebugUnitTest assembleDebug` trên `main` (`fc924e3`, chạy lại lúc chốt số liệu) | Unit test **1536/1536** đạt; **Lint 0 lỗi Error** (812 cảnh báo); `assembleDebug` build được. Lệnh gộp `BUILD SUCCESSFUL` (tuần 6: 1183 test, 793 cảnh báo) |
| CI GitHub Actions trên `main` | 5/6 lần chạy xanh cả 3 job (Android, Edge Functions, Firestore Rules). Lần còn lại (`f329c20`) bị hủy vì có lần push mới hơn ngay sau đó, không phải đỏ. Cả 6 PR trong tuần đều xanh CI trước khi merge |
| Spec 020, 021, 022 (B), PR #65, #67 | Bộ đánh giá Tìm bằng AI 42 câu: đúng ý định 96,2%, đúng bộ lọc 96,2%, ca biên 100%, 0 vi phạm thông tin cá nhân (`docs/reports/ai-eval/`). Unit test tìm kiếm, bản đồ; test Edge Function `ai-search-parse` trên Emulator. Duyệt lại trên Galaxy A54: tìm không dấu, lọc quận/giờ/giá, 3 cách sắp xếp, bản đồ, câu hỏi AI |
| Spec 040, 060 (B) | Firestore Rules 246/250 (thêm 9 test cho slot và đơn; 4 ca đỏ là `[BLOCKED: D]` của 030); Edge Function 29 test (thêm 5 test `booking-timeout`). Cron sau khi bật: 12/12 lượt gọi HTTP 200 |
| Spec 081 (C), PR #68 | Unit test dropin, Deno test function dropin, Rules test đạt. Kiểm thử thủ công trên máy ảo Android 17: M1, M2, M4–M8 đạt; M3, T050 đạt một phần (chưa kiểm thông báo đẩy và trạng thái lỗi/loading); 38 ảnh ở `specs/081-drop-in-waitlist/evidence/` |
| Spec 090 (C), PR #69 | 163 unit test `feature.community`; Deno test các function nhóm, gồm 20 người tham gia sự kiện cùng lúc (lặp 10 lần); Rules GR1–GR12; pgTAP bucket S1–S5. Chưa làm: Espresso (T070), kiểm 4 trạng thái/chế độ tối/màn rộng trên máy (T071) |
| Spec 110–112, 120 (D), PR #66, #70 | Chạy đủ 3 job CI ở máy; kiểm thử kiểm duyệt, hàng chờ, xem trước nội dung trên vivo V2247 với backend local |
| Spec 050 đợt 1 (A), nhánh chưa push | `testDebugUnitTest lintDebug assembleDebug` đạt; 42 test Deno mới của 050 xanh; Rules 242 đạt (4 đỏ là `[BLOCKED: D]` của 030) |

## 2. Thống kê commit

Commit nội dung (không tính merge commit), lấy từ mọi nhánh trên `origin`, từ 18:00 13/11 đến 18:00 20/11/2026. Chi tiết ở [Git Commit Log Total](Git%20Commit%20Log%20Total.md).

```bash
git fetch --all
git shortlog -sne --no-merges --remotes --since="2026-11-13 18:00" --until="2026-11-20 18:00"
```

| Thành viên | Commit nội dung | PR đã mở | PR đã merge | Merge PR của người khác | Review PR của người khác |
|---|---|---|---|---|---|
| 1 – Nguyễn Thành Dự | 0 (thêm 5 chưa push) | 0 | 0 | #69 | #69 |
| 2 – Lê Quốc Hưng | 126 | 2 (#65, #67) | 2 (#65, #67) | #66, #70 | #66, #70 |
| 3 – Nguyễn Đức Duy | 27 | 2 (#68, #69) | 2 (#68, #69) | — | — |
| 4 – Lê Công Minh Nhựt | 7 | 2 (#66, #70) | 2 (#66, #70) | #65, #67, #68 | #65, #67, #68 |

- **Dự**: 0 commit trên `origin` trong tuần. 5 commit spec 050 (16/11) ở trên máy, chưa push lúc chốt; push trước 18:00 thì được tính 5, vừa đủ cam kết. AI log mục 42–45 cũng chưa commit.
- **Hưng**: 126 commit gồm 116 commit tên `Lê Quốc Hưng` và 10 commit tên `LqHung` (cùng email). 36 commit đầu (020/022) có cùng giờ commit 18:21 15/11 vì được tạo lại khi sắp xếp nhánh trước khi mở PR #65. Đây là commit của chính Hưng, không phải bản sao commit người khác như tuần 6.
- **Duy**: 27 commit trong tuần. Ngoài ra có 18 commit spec 090 commit lúc 02:56–03:57 13/11 (trước mốc chốt tuần 6) nhưng đến 19/11 mới push, nên báo cáo tuần 6 chưa có. Git Commit Log Total tính 18 commit này vào tuần 6 theo thời điểm commit.
- **Nhựt**: 7 commit; ngoài ra 5 merge commit gộp `main` vào nhánh và bấm merge PR.
- Hưng, Duy, Nhựt đủ 5 commit/tuần theo team contract. Dự chưa đủ trên `origin` lúc chốt.

## 3. Vấn đề gặp phải và cách giải quyết

- **Thiết kế thanh toán 050 đổi lần hai.** Ngày 13/11, A và B thống nhất dùng SePay Test mode để nạp tiền vào ví giả lập. Ngày 16/11, A làm rõ lại spec: bỏ ví, người chơi chuyển khoản thẳng cho chủ sân qua VietQR, webhook SePay xác nhận theo mã thanh toán của đơn, không hoàn tiền tự động. Cách giải quyết: cập nhật spec, plan, tasks 050 (42 → 69 task). Còn phải báo B, D và sửa theo các spec liên quan: 060, 110/111 (chủ sân nhập tài khoản nhận tiền), 112, 011, đặc tả CSDL và nguyên tắc VI của constitution. Nhóm vẫn chưa có tài khoản SePay.
- **Nhánh 050 có 2 lỗi chặn trước khi mở PR (chưa giải quyết).** Khi review thử nhánh `feature/050-payment-voucher`, phát hiện 2 lỗi:
  - Rules mới chỉ cho tạo đơn `HOLD`, nhưng màn xác nhận đặt sân vẫn ghi đơn `PENDING`, nên người chơi không xác nhận đặt sân được.
  - `sepay-webhook` vẫn tìm giao dịch nạp ví cũ, nên mọi chuyển khoản thật bị ghi là không khớp rồi bị coi là trùng.

  Cách giải quyết: A sửa cả hai trong đợt 2 (chuyển xác nhận đơn sang Edge Function, webhook tìm đơn theo `paymentCodes`) trước khi push. Ngoài ra còn vài lỗi nhỏ hơn: voucher phần trăm không có trần giảm tối đa (lưu `maxDiscount = 0`) thì app tính không giảm còn server giảm đủ; mã voucher chưa được kiểm định dạng trước khi ghép vào đường dẫn Firestore.

- **Lỗ hổng tiền ảo trong ví (đã chặn tạm).** B phát hiện client tự khai số tiền đã trả khi tạo đơn; hủy sớm lại được hoàn, tạo ra 141.000 đ tiền ảo trong ví tài khoản thử. Cách giải quyết: chặn tạm trong Rules (`ec84a36`), giữ phạm vi 040. Giải pháp gốc là tạo đơn và tính tiền ở server (thuộc 050).
- **Job định kỳ trên Supabase chưa từng chạy, thời gian lưu sai kiểu.** `player-cancel-booking`, `expire-holds`, `complete-bookings` ghi thời gian dạng chuỗi thay vì Timestamp, làm tab "Đã hủy" lỗi khi có trên 10 đơn. Cron không chạy vì thiếu `CRON_SECRET`. Lúc phát hiện có 38 HOLD, 128 slot HELD hết hạn chưa dọn và 1 đơn PENDING quá hạn duyệt. Cách giải quyết: B sửa function, chạy script sửa 28 mốc thời gian, deploy 4 Edge Function, đặt `CRON_SECRET` rồi bật 3 cron (19/11); lượt đầu dọn hết HOLD/HELD quá hạn.
- **Rules `venues` làm 4 test chi tiết sân vẫn đỏ (chưa giải quyết, tồn từ tuần 6).** VD-1b, VD-3, VD-4, VD-10 `[BLOCKED: D]`. CI bỏ qua qua `SKIP_BLOCKED`. D cần sửa Rules `venues` theo research R10 của spec 030.
- **Dữ liệu cơ sở mới làm sai kết quả tìm kiếm (chưa giải quyết, tồn từ tuần 6).** `admin-review-application` vẫn ghi `minPricePerHour: 0` cho cơ sở mới. Màn sửa cơ sở vẫn chưa ghi lại `nameKeywords` khi đổi tên. Tìm kiếm 020 đã lên `main` nên ảnh hưởng thấy rõ hơn.
- **Gộp `main` vào nhánh tiếp tục xung đột.** `main` siết `isAdmin()`, đổi `_shared/firestore.ts` và `firestore.indexes.json` trong khi 081, 090 đang mở. Cách giải quyết:
  - C gộp `main` vào cả hai nhánh, cho `_shared/firestore.ts` nhận cả hai dạng `orderBy`, hợp hai danh sách index, seed admin theo Rules mới.
  - D giải xung đột lần nữa khi gộp nhánh owner (PR #70).
  - Kiểm tra PR #69: không mất index nào của `main`.
- **Nhiều phiên AI chạy song song tranh cổng Emulator và file log.** C chạy 2 phiên AI trên 2 nhánh cùng lúc, và cả hai dùng chung một bộ Firebase Emulator. Cách giải quyết:
  - kiểm tra cổng trước khi bật Emulator; cổng bận thì làm việc khác;
  - ghi AI log ra file riêng thay vì cùng ghi vào cuối `AI_log_3.md`.

  B cũng gặp cổng 8080 bị chiếm và chạy Emulator ở cổng 8187.

- **Việc cần A, D làm theo bàn giao của C (chưa làm).** Xem `specs/081-drop-in-waitlist/handoffs/README.md` và `specs/091-chat/handoffs/README.md`:
  - **A:** `delete-account` gọi `anonymizeCommunityGroups` (090) và cho người dùng rời hàng chờ (081).
  - **D:** `send-notification` nhận `GROUP_ACTIVITY`; `admin-moderate-report` ghi `hiddenBy = SYSTEM` khi ẩn bài và thêm thao tác khóa nhóm; `owner-cancel-session` đóng hàng chờ.
- **Rules, index, Edge Function và bucket của 090 chưa deploy.** PR #69 ghi rõ phải deploy sau khi merge: Firestore Rules và index, `group-manage`, `group-post`, `group-media-url`, migration bucket. Trước khi deploy, tab Cộng đồng trên project thật chưa dùng được.
- **Review PR 090 nêu 2 góp ý nhỏ (để sau).**
  - `anonymizeCommunityGroups` tìm nhóm qua collection group `members`. Nếu bước dọn nhóm lỗi sau khi đã xóa `members`, lần chạy lại sẽ không thấy nhóm đó nữa.
  - `group-media-url` ký URL cho mọi ảnh thuộc nhóm của người gọi, kể cả ảnh của bài đang ẩn (nếu biết đường dẫn).
- **Bảng mục lục của AI log chưa khớp thân file.** `AI_log_2.md` thiếu dòng mục 61, 62. `AI_log_3.md` bảng mới đến mục 30 trong khi thân file đến mục 38; log tuần này của C nằm ở 2 file riêng, chưa gộp vào `AI_log_3.md`.

## 4. Kế hoạch tuần 8 (23/11 – 29/11)

Việc tuần 7 theo kế hoạch còn dở:

- Thành viên 1:
  - push nhánh 050 sau khi sửa 2 lỗi chặn;
  - làm 050 US1–US5 (chọn cách trả, VietQR, webhook xác nhận đơn, voucher, hoàn tiền thủ công);
  - mở PR 050;
  - `delete-account` gọi `anonymizeCommunityGroups` và rời hàng chờ theo bàn giao của C;
  - kiểm thử tay 011, 030.
- Thành viên 2:
  - 060 hủy theo chuỗi (T021, T028, T037) và T042;
  - test 2 người đặt cùng slot;
  - helper xóa tài khoản phần đơn đặt sân;
  - phối hợp với A gỡ Rules tạm và chuyển tạo đơn sang server khi 050 xong.
- Thành viên 3: 070 còn 10 task; 080 còn T020, T065; 081 còn T049, T050, T053; 090 còn T070, T071, T074, T075.
- Thành viên 4:
  - spec 100 (FCM, thông báo đặt/hủy/nhắc lịch);
  - Rules `venues` cho VD-1b, VD-3, VD-4, VD-10;
  - `minPricePerHour = null` khi duyệt cơ sở mới;
  - ghi `nameKeywords` khi đổi tên cơ sở;
  - việc bàn giao của C (`GROUP_ACTIVITY`, `hiddenBy = SYSTEM`, khóa nhóm, đóng hàng chờ khi chủ sân hủy buổi).
- Việc chung:
  - deploy Rules, index, Edge Function và bucket của 081, 090;
  - chốt project ID cho Firebase Emulator;
  - chốt M20;
  - cập nhật spec 060, 090, 112 theo thanh dưới 5 tab.

Việc tuần 8 theo team contract (mốc **M3: Đóng băng tính năng** sau buổi họp 27/11, sau đó chỉ sửa lỗi):

- Thành viên 1: nhóm 03 (tiện ích, bản đồ nhúng, chỉ đường; nối chi tiết sân → đặt sân) phần lớn đã xong ở 030. Ưu tiên đưa 050 lên `main` trước 27/11 vì A đã nhận 050 thay B.
- Thành viên 2: nhóm 04 đặt cố định theo tuần (041, đã merge 43/44); nhóm 06 hoàn thiện (060 còn 6 task).
- Thành viên 3: nhóm 09: nhóm cộng đồng (090 đã xong tuần này), chat realtime (091: push server, làm app), báo cáo nội dung.
- Thành viên 4:
  - nhóm 10: cài đặt thông báo (100, chưa bắt đầu cả phần FCM của tuần 7);
  - nhóm 11: thống kê doanh thu;
  - nhóm 12: kiểm duyệt nội dung, thống kê hệ thống.
- Việc chung:
  - chỉ còn tuần 8 để đưa tính năng lên `main` trước khi đóng băng: 050, 091, 100 cần có PR trước 27/11;
  - không rebase hoặc đổi tác giả trên nhánh đã push;
  - mọi PR phải xanh CI và có ít nhất 1 approve trước khi merge;
  - mỗi người review ít nhất 1 PR của người khác;
  - push commit trước 18:00 thứ Sáu để được tính vào tuần.

## 5. Log AI trong tuần

Xem [AI Usage Declaration](AI%20Usage%20Declaration.md) và chat log trong thư mục này:

- [AI_log_1](AI_log_1.md) – A: mục 42–45 (spec 050: clarify, plan, tasks, đợt 1 Setup + Foundational)
- [AI_log_2](AI_log_2.md) – B: mục 42–62 (spec 020, 021, 022; rà soát 040, 060; deploy và cron)
- [2026-11-13_C_09-community_spec090](2026-11-13_C_09-community_spec090.md), [2026-11-20_C_08-09_spec081-090-091](2026-11-20_C_08-09_spec081-090-091.md) – C: spec 081, 090, server 091 (`AI_log_3.md` không có mục mới)
- [AI_log_4](AI_log_4.md) – D: mục 48–52 (rà soát 110–112, tích hợp kiểm duyệt với 081)

## 6. Minh chứng

Tuần này không đóng gói bộ ảnh chụp app. Minh chứng chạy thử nằm trong repo và PR:

- CI: lịch sử chạy GitHub Actions của `main` và từng PR ở tab Actions của repo.
- Spec 022: báo cáo bộ đánh giá Tìm bằng AI ở `docs/reports/ai-eval/` (PR #67).
- Spec 020, 021, 022, 040, 060: kết quả duyệt lại trên máy ở mục 58, 62 của `AI_log_2.md`.
- Spec 081: báo cáo kiểm thử thủ công và 38 ảnh ở `specs/081-drop-in-waitlist/evidence/` (PR #68).
- Spec 110–112, 120: kết quả kiểm thử trên vivo V2247 ở mục 48, 50, 51 của `AI_log_4.md`.

## 7. Video demo

Chưa quay video tuần này. Các luồng có thể demo trên emulator:
- tab Tìm kiếm (bộ lọc, lịch sử, Tìm bằng AI, giọng nói);
- bản đồ sân và sân gần bạn;
- hàng chờ vãng lai;
- tab Cộng đồng (cần deploy backend 090 trước nếu demo trên project thật).
