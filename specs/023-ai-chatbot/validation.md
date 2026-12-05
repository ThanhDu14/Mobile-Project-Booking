# Validation — 023 AI Chatbot

Branch: `feature/023-ai-chatbot`. Trạng thái: **đang triển khai**, chưa đạt DoD/release gate. Không deploy, push hoặc gọi provider thật trong các kiểm thử dưới đây.

## Kết quả đã xác nhận (2026-12-05)

| Phần | Lệnh/phạm vi | Kết quả |
|---|---|---|
| Server parser và hồi quy 022 | `deno test -A ai-search-parse` từ `supabase/functions`, trong Auth/Firestore Emulator | 46 pass, 0 fail, 0 ignore |
| Phân quyền Firestore | `npx vitest run --hookTimeout=60000` từ `firestore-tests`, project `demo-smashnow` | 35 file / 369 test pass |
| Android domain, history, codec, API, guides | `./gradlew testDebugUnitTest --tests '*Assistant*Test' --max-workers=2` | 22 test pass, 0 fail; gồm timeout và revision/clear VM |
| Build Android | `./gradlew testDebugUnitTest --tests '*Assistant*Test' assembleDebug --max-workers=2` | Thành công; APK debug chưa có host/icon mới vì UI chưa tích hợp |
| Provider thật | Không thực hiện | AI mặc định tắt; capability gate chưa đạt |
| Điện thoại | `adb devices -l` | Chưa có thiết bị kết nối |

Emulator dùng cấu hình tạm cổng8180 vì8080 có dịch vụ khác. Firebase CLI chạy bằng JBR25 có sẵn; Gradle vẫn dùng Java17/toolchain repo hiện tại. Không đổi `firebase.json` hay toolchain. Một lượt test thêm đã phát hiện câu “Cách đặt sân” bị phân loại TASK; đã sửa thành GUIDE và kiểm tra0provider. Lỗi assertion `usedTokens` trong test mới đã đổi đúng tên field ledger `settledTokens`; lần full emulator sau sửa46/46 qua.

## Bằng chứng hành vi

- Scope/config: Unicode1000codepoints; transcript/uid/businessID giả bị từ chối; tên app không tự làm câu hợp lệ; mixed task chỉ gửi task canonical; config env/server/capability AND và min caps.
- Budget/ledger/cache: optimistic race user/global, cap token/lượt, ngàyVN, idempotency, deadline/fence, đổi config giữa count/dispatch, unknown usage sau dispatch tính thận trọng; cache intent tạo correlation mới và không tái dùng dữ liệu nghiệp vụ.
- Provider/API: payload bất biến,1count+1generation tối đa, JSON schema/approved model+usage, không retry/fallback/repair; polling chỉ kiểm tra trạng thái request cũ và không gửi lại text.
- History: tối đa50tin qua nhiều conversation/account; account A/B tách biệt; đang ghi/hai repository/queued writer rồi clear; failed-clear barrier và retry; codec nonce mới, AAD account hash, sai key/tamper/corrupt fail closed. Thử nghiệm này dùng fake IO/JCE, chưa chứng minh AndroidKeyStore hoặc AtomicFile trên máy thật.
- Guides:10chủ đề/30câu mẫu; source/version/date; không FAQ ví cũ, không khẳng định nguyên nhân lỗi hoặc hứa hoàn tiền; text/card/action có giới hạn, LongVND và giờVN.

## Chưa xác nhận

- Host/icon/DialogFragment và điều hướng thực tế, toàn bộ story tìm/đặt sân/report/policy, takeover selection/hold040 và route041.
- AndroidKeyStore/AtomicFile/backup/device transfer; đổi tài khoản/xóa tài khoản và late callback ở UI thật.
- Cleanup ledger/retention7ngày, sweep/delete-account integration và quality gate Android toàn dự án sau khi tích hợp UI.
- Model/API key/free-tier/count/usage/thinking/version capability (T078). Giữ `AI_CHAT_ENABLED=false`; test fake không thay bằng chứng này.
- Demo≥5người/p95≥50lượt4G/accessibility/tablet và screenshot máy thật (T079).

Chỉ check `tasks.md` theo công việc đã thực hiện và bằng chứng phù hợp; các test/device/user-study gate còn thiếu tiếp tục để mở.

## ViewModel/visibility checkpoint

VM mới được kiểm tra bằng fake ports: khách không gửi free text, guide vẫn dùng; hai parser result về ngược thứ tự thì chỉ result mới được đọc/render/persist; clear lỗi chặn submit đến khi retry thành công. Policy chỉ hiện trên allowlist destination của player graph, ẩn auth/confirm/cancel/admin/modeOWNER. Timeout test đi từ fail (cancellation khiến phase còn SUBMITTING) sang pass sau khi phân biệt timeout với lifecycle cancellation; request không tự gửi lại. Parser và domain read chia cùng deadline15giây.

VM chưa được gắn Hilt/host/dialog, reader nghiệp vụ và navigation chưa triển khai; APK build chỉ chứng minh source/dependencies hiện tại biên dịch được. Không coi là demo end-to-end hoặc hoàn tấtUS1. T021/T024/T025/T027–T030 và các task story còn thiếu vẫn mở.

## Canonical budget regression

Sau checkpoint emulator46/46, bổ sung ca149.000đ/149k/1,5triệu. Sửa canonicalizer023 không làm mất hàng nghìn hoặc đơn vị. Lượt Deno sau sửa:43pass/0fail/4ignore (4integration022 đã qua với emulator ở checkpoint trước). Chưa dùng model thật để xác nhận chất lượng hiểu câu.
