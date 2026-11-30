# Feature 120 repair validation — 28–30/11/2026

## Chốt ma trận R120-31

Ngày 30/11/2026, chạy lại đủ bộ Espresso trên Vivo V2247 Android 15 với cùng cặp APK `adminlocal`. Cấu hình w600dp dùng density override trên cùng điện thoại. Dữ liệu demo đi qua Auth/Firestore Emulator, Edge Function và Supabase Storage local. [SHA-256 APK](validation/results/r120-31-final/apk-sha256.txt)

| Cấu hình | Kết quả | Ảnh |
|---|---|---|
| Phone sáng | [12/12](validation/results/r120-31-final/phone-light.txt) | [27 ảnh](validation/screenshots/r120-31-final/phone-light/) |
| Phone tối | [12/12](validation/results/r120-31-final/phone-dark-retry.txt) | [27 ảnh](validation/screenshots/r120-31-final/phone-dark/) |
| w600dp sáng | [12/12](validation/results/r120-31-final/tablet-light.txt) | [27 ảnh](validation/screenshots/r120-31-final/tablet-light/) |
| w600dp tối | [12/12](validation/results/r120-31-final/tablet-dark.txt) | [27 ảnh](validation/screenshots/r120-31-final/tablet-dark/) |

Tổng **48/48 ca, 0 bỏ qua, 108 ảnh**. Ca kiểm duyệt từng mất focus đạt ở cả bốn cấu hình. Lượt phone tối đầu dừng ở bước tạo fixture do Firestore Emulator trả 500. Lượt chạy lại đủ 12 ca đạt với cùng cặp APK. Thiết bị trở về density 440, chế độ sáng và thời gian tắt màn hình ban đầu. Các cổng USB reverse của lượt này đã được gỡ. [Lỗi fixture](validation/results/r120-31-final/phone-dark.txt) · [Thiết lập sau lượt chốt](validation/results/r120-31-final/device-settings-after.txt)

## Nghiệm thu trên Vivo ngày 30/11/2026

Bản `.adminlocal` dùng Auth/Firestore Emulator và Supabase Storage local. Hai Admin và người nộp dùng tài khoản demo riêng. [Log, kết quả JVM/Rules/Edge và mã SHA-256 của APK](validation/results/2026-11-30-admin/)

### R120-23 · Duyệt hồ sơ và chứng từ

- Duyệt thêm cơ sở, đọc lại hàng đợi phía Admin và dùng tài khoản người nộp kiểm tra UID, `VENUE_ADDITION`, venue mới, venue hiện có, claim OWNER và số thông báo. App mở lại chứng từ sau khi URL thật hết hạn. Bridge chỉ rút TTL xuống ba giây cho đúng tệp demo sau khi handler đã kiểm tra quyền. [Log và ảnh](validation/results/2026-11-30-admin/)
- Hai phiên Firebase Auth trên Vivo khởi chạy đồng thời quyết định từ Android repository. Các ca kiểm tra một giao dịch thắng, yêu cầu còn lại nhận 409 và chỉ tăng một thông báo cho người nộp. Một ca khác để Admin đang mở bản cũ trong khi Admin thứ hai từ chối và người nộp gửi lại bằng repository Feature 110.
- Ca Auth dùng hàm tiêm lỗi chỉ cho hồ sơ duyệt demo. Dữ liệu hồ sơ và venue được commit qua handler thật. App báo quyền chưa đồng bộ, đọc claim vẫn PLAYER, rồi thử lại bằng nút đồng bộ và đọc claim OWNER. Kiểm tra số thông báo và nội dung venue trước/sau retry.

- Lượt ma trận tái hiện lỗi Android sau khi Feature 110 trả HTTP 200 cho `SUBMIT`. Repository giải mã phản hồi bằng `OwnerStatusResponse` và đòi trường `role` chỉ có trong `STATUS`. Bản sửa phân biệt kiểu phản hồi của hai lệnh và lấy quyền từ lần đọc `STATUS` tiếp theo. Ca hồi quy giữ màn hình Admin đang mở trong lúc người nộp gọi repository thật. [Log tái hiện](validation/results/2026-11-30-admin/device-phone-light-first.txt)

- Sau phản hồi 503, lần bấm nút đồng bộ ở cuối vùng cuộn không gọi tới Edge trên Vivo. Đưa thao tác đồng bộ vào thanh nút cố định của màn hồ sơ đã xử lý. Ca chạy lại đạt từ lúc người nộp gửi lại đến khi Admin phục hồi claim, rồi so sánh dữ liệu venue và số thông báo. [Lượt trước sửa](validation/results/2026-11-30-admin/device-acceptance-phone-light.txt), [ca đạt](validation/results/2026-11-30-admin/device-claim-footer.txt) và [ảnh](validation/screenshots/2026-11-30-admin-followup-final/phone-light/25-application-claim-pending.png).

### R120-24 · Kiểm duyệt

- Bảng bên dưới ghi bao phủ theo từng cặp target/action và quyền đọc. Vivo thử phục hồi một báo cáo USER đã RESOLVED với Firestore LOCKED và Auth ban đầu còn cho đăng nhập. Bộ Emulator kiểm tra thêm từ thao tác LOCK_USER thật qua handler và tiêm lỗi Auth sau commit.
- Đã tái hiện nút phục hồi hiện sai nhãn “Khóa và đóng báo cáo”. Nhánh gán nhãn chung ghi đè chuỗi đồng bộ Auth. Màn hình nay dùng nhãn “Đồng bộ trạng thái đăng nhập” khi mở lại báo cáo USER đã xử lý. [Log tái hiện trên Vivo](validation/results/2026-11-30-admin/device-report-label-red.txt)

- Ca Vivo sau sửa đã kiểm tra POST ẩn bài và khóa nhóm cha, MESSAGE, REVIEW, GROUP và DROP_IN. App mở lại báo cáo USER đã khóa bằng fixture và gọi handler đồng bộ Auth thật. Firebase Auth từ chối đăng nhập sau thao tác. Ca thử trực tiếp Firestore trên Vivo xác nhận tài khoản ngoài phạm vi bị từ chối trên các target riêng tư đã chọn. [Ca đạt](validation/results/2026-11-30-admin/device-moderation-followup.txt) và [ảnh nút đồng bộ](validation/screenshots/2026-11-30-admin-followup-final/phone-light/23-report-account-auth-sync.png).

### R120-30 · Khôi phục lệnh quản trị

- Pha offline bỏ riêng đường ADB reverse tới Edge. Auth và Firestore vẫn hoạt động để kiểm chứng trạng thái và inbox. Lượt đầu phát hiện socket đang mở từ bước tra cứu có thể tiếp tục gửi lệnh. Bridge kiểm thử đóng kết nối sau mỗi phản hồi để pha offline thực sự chặn cả lần gửi thu hồi; cấu hình Wi-Fi và dữ liệu di động của Vivo giữ nguyên.
- Pha gửi lại sử dụng handler và transaction thật, sau đó bridge tiêm 503 để mô phỏng không nhận phản hồi thành công. Kiểm tra bấm lặp trong lúc gửi, dừng tiến trình `.adminlocal`, mở lại form/hộp thoại, so khớp UUID và giải quyết bằng replay. Trường hợp cấp lại OWNER trước replay dùng fixture Firestore demo để tạo đúng thứ tự thời điểm. Delivery FCM dùng transport giả trong bộ tự động.

- Vivo đạt cả ba pha cho SYSTEM và thu hồi owner, gồm bấm lặp, đóng/mở, ngắt đường Edge và dừng tiến trình. Hai ID ghi trên thiết bị khớp hai lượt gửi và replay ở bridge. Lần SYSTEM mới dùng ID khác dù nội dung giống nhau. Đọc Emulator thấy hai inbox/job SYSTEM cho hai lệnh chủ động, một inbox/job thu hồi giữ đúng lý do và vai trò OWNER ở cả Firestore và Auth. Thiết lập thiết bị trước/sau trùng nhau. [Offline](validation/results/2026-11-30-admin/device-acceptance-offline.txt), [gửi và bấm lặp](validation/results/2026-11-30-admin/device-acceptance-send.txt), [phục hồi](validation/results/2026-11-30-admin/device-acceptance-resume.txt), [UUID thiết bị](validation/results/2026-11-30-admin/device-acceptance-request-ids.txt), [UUID bridge](validation/results/2026-11-30-admin/bridge-acceptance-request-ids.txt) và [dữ liệu cuối](validation/results/2026-11-30-admin/demo-recovery-after.json).

### Build, kiểm thử tự động và ma trận thiết bị

- Build APK cô lập và APK Espresso đạt. JVM chạy 1.785 ca, gồm 1.783 ca đạt và 2 ca DataStore bỏ qua trên Windows. Lint có 0 lỗi và 864 cảnh báo. Rules đạt 353 ca. Edge đạt 68 ca, tích hợp local đạt 5 ca và delivery với FCM giả đạt 2 ca. [Android](validation/results/2026-11-30-admin/android-quality-summary.json), [Rules](validation/results/2026-11-30-admin/rules.txt), [Edge](validation/results/2026-11-30-admin/edge.txt), [tích hợp](validation/results/2026-11-30-admin/integration.txt) và [delivery](validation/results/2026-11-30-admin/delivery.txt).
- Bộ đầy đủ ghi nhận phone sáng 12/12, phone tối 6/12 và w600dp sáng 9/12. Espresso mất focus ở các lượt sau, khiến một ca ném lỗi trước khi giải phóng bộ chặn Intent và một ca tiếp theo thất bại khi khởi tạo bộ chặn. Harness đã chuyển giải phóng Intent sang bước dọn sau mỗi ca. Lượt w600dp tối dừng sau ca đầu vì app không tiến triển và launcher đang giữ focus. [Các lượt ma trận](validation/results/2026-11-30-admin/), [ảnh và SHA-256](validation/screenshots/2026-11-30-admin-followup-final/manifest.json) và [ghi nhận lần dừng](validation/results/2026-11-30-admin/device-tablet-dark-interrupted.txt).
- Chạy riêng ba ca chịu ảnh hưởng để rút ngắn lượt cuối. Phone tối đạt 3/3 và w600dp tối đạt 3/3 cho hồ sơ thêm cơ sở, nộp lại/phục hồi claim và kiểm duyệt. w600dp sáng đạt 2/3 ca còn thiếu của lượt đầy đủ. Ca kiểm duyệt vẫn mất focus. ADB ghi nhận cửa sổ nổi Messenger giữ focus trong lúc kiểm tra cấu hình này. Density 440, giao diện sáng, USB reverse và các thiết lập mạng khớp với trạng thái ban đầu. [Phone tối](validation/results/2026-11-30-admin/device-phone-dark-focused-final.txt), [w600dp sáng](validation/results/2026-11-30-admin/device-tablet-light-focused-final.txt), [w600dp tối](validation/results/2026-11-30-admin/device-tablet-dark-focused-final.txt), [focus](validation/results/2026-11-30-admin/device-focus-window.txt) và [thiết lập sau kiểm thử](validation/results/2026-11-30-admin/device-settings-after-final.txt).
- Ảnh và trạng thái Emulator được lưu theo lượt. Số inbox trong snapshot phone sáng gồm lịch sử các vòng seed cùng ID hồ sơ. Các assertion đo chênh lệch ngay trước và sau từng quyết định hoặc replay. [Snapshot phone sáng](validation/results/2026-11-30-admin/demo-applications-final-phone-light.json) và [snapshot phục hồi](validation/results/2026-11-30-admin/demo-recovery-after.json).

### Khoảng trống cấu hình local

- `daily-stats` tự kích hoạt lúc 00:15 giờ Việt Nam ngày 30/11. Lần chạy đó thất bại trước khi gọi worker vì URL không hợp lệ hoặc vắng cấu hình. Vault local thiếu hai mục `project_url` và `cron_secret`. Ca tích hợp gọi handler và đọc projection vẫn đạt. [Lịch sử pg_cron](validation/results/2026-11-30-admin/daily-stats-cron-observed.txt), [chẩn đoán local](validation/results/2026-11-30-admin/daily-stats-cron-diagnosis.txt) và [log tích hợp](validation/results/2026-11-30-admin/integration.txt).

## Bằng chứng bổ sung trước lượt Vivo 30/11

Mốc so sánh là `0c024bda` với 32/32 ca Vivo và 88 ảnh. Các kết quả bên dưới dùng Firebase Auth/Firestore Emulator và Supabase Storage local. Bộ cũ vẫn là bằng chứng máy thật cho những luồng đã chạy trước các thay đổi này. [Mốc Vivo](validation/results/2026-11-29-admin-final/)

### Hồ sơ và giấy tờ

- Hai Admin cạnh tranh duyệt cùng hồ sơ `VENUE_ADDITION`. Một lệnh nhận 200, một lệnh nhận 409. Lệnh thử lại của Admin thắng giữ nguyên venue, claim OWNER và một thông báo. Người nộp đọc lại đúng UID, purpose và trạng thái APPROVED. Ảnh được sao chép qua Storage local. Bộ tích hợp cũng kiểm tra nộp lại sau từ chối, quyết định theo phiên cũ và phục hồi claim sau lỗi tiêm. [Log tích hợp](validation/results/2026-11-29-admin-followup/integration.txt)
- Storage local cho link TTL 1 giây hết hạn. Sau đó, Admin hợp lệ xin đường dẫn mới bằng handler thật và tải lại cùng tệp. Chính người nộp cũng tải được; người ngoài bị từ chối. Trước bản sửa, profile ADMIN có `accountStatus=INACTIVE` vẫn nhận 200 vì handler chỉ kiểm tra trường role. Bản sửa dùng chung kiểm tra ADMIN hiện hành và ca đó nhận 403. Token demo được che trong log tái hiện. [Log tái hiện](validation/results/2026-11-29-admin-followup/storage-authority-red.txt), [log tích hợp](validation/results/2026-11-29-admin-followup/integration.txt)

### Bao phủ kiểm duyệt theo đối tượng

| TargetType | Đường dẫn và quyền đọc | Action | Firestore/Auth Emulator hoặc Edge | Vivo |
|---|---|---|---|---|
| POST | `groups/{id}/posts/{id}`, thành viên/quản trị nhóm theo Rules hoặc ADMIN hiện hành đọc một document | `HIDE_CONTENT` | Ẩn bài, xác định đúng document và giữ nguyên mục tiêu khi nội dung đã ẩn. | Ẩn trực tiếp và đọc lại bài HIDDEN. |
| POST | Như trên, đồng thời lấy nhóm cha từ path | `LOCK_GROUP` | Khóa nhóm cha, giữ nguyên trạng thái bài. | Khóa nhóm cha từ báo cáo bài, giữ bài VISIBLE. |
| POST | Như trên | `NONE` | Dismiss giữ bản ghi bài đã ẩn. | — |
| MESSAGE | `chats/{id}/messages/{id}`, thành viên chat hoặc ADMIN hiện hành đọc một document | `HIDE_CONTENT` | Ẩn tin và xóa text. Rules từ chối người ngoài chat và claim ADMIN mất hiệu lực. | Ẩn tin, text rỗng. Tài khoản ngoài chat bị từ chối. |
| MESSAGE | Như trên | `NONE` | Dismiss giữ bản ghi tin đã ẩn. | — |
| REVIEW | `reviews/{id}`, VISIBLE công khai, bản ẩn cho tác giả hoặc ADMIN hiện hành | `HIDE_CONTENT` | Cập nhật đúng đánh giá, Rules bảo vệ bản ẩn. | Ẩn đánh giá. Tài khoản khác bị từ chối khi đọc bản ẩn. |
| REVIEW | Như trên | `NONE` | Dismiss giữ nguyên đánh giá. | — |
| GROUP | `groups/{id}`, quyền community hoặc ADMIN hiện hành | `LOCK_GROUP` | Khóa nhóm trực tiếp, từ chối nhóm đã chuyển DELETED. | Khóa nhóm từ báo cáo GROUP, đọc lại LOCKED. |
| GROUP | Như trên | `NONE` | Dismiss khi nhóm đã DELETED, giữ nguyên nhóm. | — |
| VENUE | `venues/{id}`, ACTIVE công khai, venue hạn chế theo quyền chủ sân hoặc ADMIN | `LOCK_VENUE` | Khóa đúng venue và từ chối action sai loại. | Resolve thành công. Sau khi target bị xóa hoặc chuyển DELETED, nhận 404/409. |
| VENUE | Như trên | `NONE` | Dismiss giữ nguyên venue. | Dismiss sau khi target bị xóa hoặc chuyển DELETED. |
| USER | `users/{uid}`, chính chủ hoặc ADMIN hiện hành | `LOCK_USER` | Lưu RESOLVED và LOCKED, tiêm lỗi Auth 503, replay và kiểm tra Auth từ chối đăng nhập. | Mở lại báo cáo RESOLVED, xác nhận nhãn đồng bộ, gọi Auth và kiểm tra đăng nhập bị từ chối. |
| USER | Như trên | `NONE` | Dismiss không đổi hồ sơ user. | — |
| DROP_IN | `dropInSessions/{id}`, đọc công khai theo Rules | `NONE` | Dismiss, từ chối HIDE_CONTENT. | Dismiss từ app, giữ nguyên target. |

Dấu — ở cột Vivo chỉ các cặp đã kiểm tra ở Emulator.

Ca tích hợp kiểm duyệt kiểm tra trạng thái report, action, người xử lý, Timestamp và mục tiêu sau ghi. Claim ADMIN còn trong token, action sai loại và cố sửa report đã đóng đều có ca từ chối và đọc lại để xác nhận dữ liệu giữ nguyên. [Rules](validation/results/2026-11-29-admin-followup/rules.txt), [Edge và Emulator](validation/results/2026-11-29-admin-followup/edge-followup.txt)

### Phục hồi broadcast và thu hồi owner

Trước thay đổi, ViewModel tạo UUID mới sau khi app mất tiến trình. App hiện lưu UUID và nội dung đã xác nhận trước khi gọi mạng, theo UID Admin và UID đích nếu thu hồi quyền. Form broadcast và hộp thoại thu hồi đọc lại nội dung khi mở lại. Bản sao lưu Android loại trừ tệp chứa thao tác chờ. Thử lại cùng dữ liệu dùng mã cũ, thao tác đang gửi chặn lần bấm lặp và thao tác mới sau khi nhận kết quả có mã mới.

Giao dịch O2 đã có journal phía server. Ca Emulator dùng lại yêu cầu sau khi owner được cấp quyền trở lại và kiểm tra chỉ có một inbox và một delivery job. Sau replay, Android thông báo đã xác nhận yêu cầu trước và tải lại danh sách để đọc vai trò hiện tại. Delivery SYSTEM dùng Emulator cho inbox/job và transport giả để tiêm lỗi FCM. [Edge và Emulator](validation/results/2026-11-29-admin-followup/edge-followup.txt), [Delivery](validation/results/2026-11-29-admin-followup/owner-and-delivery.txt)

JVM kiểm tra ghi thao tác lên đĩa rồi tạo lại DataStore, không khôi phục thao tác của Admin khác, giữ nguyên nội dung khi kết quả chưa biết, chặn gửi trùng khi đang chờ và cấp mã mới cho thao tác kế tiếp. Ca ghi nhiều lần vào cùng tệp gặp giới hạn đổi tên tệp của DataStore trên Windows. Lượt chạy lại dùng tệp riêng cho từng loại thao tác và giữ ca kiểm tra nhiều lần gửi ở lớp ViewModel. [Tóm tắt JVM](validation/results/2026-11-29-admin-followup/android-summary.json)

ADB không phát hiện Vivo trong lượt này. Các ca cần thao tác trên máy thật vẫn mở, gồm URL hết hạn qua UI, hai Admin quyết định cùng lúc, nộp lại trong khi đang xét, phục hồi claim, kiểm duyệt ngoài VENUE và mất mạng hoặc tiến trình giữa thao tác. Kịch bản Espresso duyệt thêm cơ sở được bổ sung để dùng với harness `.adminlocal`.

## Đối chiếu trước khi sửa — 28/11/2026

Baseline ở `3e511162`. Các dấu [X] cũ được đối chiếu với mã và bằng chứng 12–13/11; các điểm chịu ảnh hưởng sau merge được theo dõi ở R120-22–29.

| Yêu cầu, scenario, tiêu chí | Mã và bằng chứng có trước | Việc kiểm tra trên bản hiện tại |
|---|---|---|
| FR-001/016, SC-004, R120-16/19–21 | MainActivity, FirebaseSessionManager, admin-authorization, Rules; thiết bị 13/11 xác nhận PLAYER | Mất quyền trong khi đang ở Admin, cache/profile thiếu và gỡ listener |
| FR-002/003, US1.1, SC-003, R120-01/03/10 | AdminApplicationRepositoryImpl, owner-docs, JVM/Edge và thiết bị với hai tài liệu | Phân trang, hồ sơ bổ sung, đúng người nộp/ADMIN, tải và hết hạn signed URL |
| FR-004/005/006/007/015, US1.2–5, SC-001/002/006, R120-04/05/11 | admin-review-application, Feature 110 submit, integration trước merge | Nhánh onboarding/VENUE_ADDITION, từ chối/nộp lại, race, claim recovery, inbox/job Feature 100 và SLA bằng thao tác |
| FR-008/009, US3.1–5, R120-08/12/18 | admin-manage-user/venue/revoke-owner, tìm theo email trên điện thoại | Chi tiết có nhãn, lock/unlock Auth, UUID ở DTO Android, replay và bảo toàn hồ sơ/venue |
| FR-010/011/012, US2.1–4, SC-005, R120-03/10 | AdminReportRepositoryImpl, admin-moderate-report; các nguồn group-post/chat-action/refund-report | Kiểu và path, đối tượng mất/đã đổi, resolve/dismiss và Auth sau LOCK_USER |
| FR-013, US4.1, R120-09 | AdminToolsRepositoryImpl đọc systemStats theo ngày từ server; dailyStats chưa có Rules hoặc màn đọc | Hợp đồng đã duyệt, đọc snapshot có thật, loading/empty/retry, quyền đọc |
| FR-014, US4.2, R120-02/17 | Hai collection và UI add/edit, kiểm thử đổi tab ngày 13/11 | Validation, ngừng sử dụng/bật lại giữ ID và không làm mất tham chiếu |
| FR-014, US4.3, R120-07 | Broadcast mới dùng notification-enqueue, thử thiết bị trước migration Feature 100 | ACTIVE/LOCKED/deleting, requestId, partial failure, inbox/job và trạng thái đọc |
| FR-014a, R120-06/15 | admin-manage-voucher và voucher-uniqueness, test edit/race cũ | Feature 050 lưu Timestamp, Android đọc cả kiểu cũ và mới, phạm vi và protected counters |
| R120-13/14/17/18/20 | 11 ảnh UI hợp lệ và ảnh lỗi bước 8 đã mở trực tiếp; ảnh thiết bị 12–13/11 | Chạy lại phone/w600dp sáng/tối với cấu hình thiết bị được khôi phục |

### Các lỗi được tái hiện và sửa

| Ca lỗi | Nguyên nhân | Bản sửa và kiểm thử |
|---|---|---|
| Chỉnh voucher giữ ngày dạng chuỗi | Handler lưu nguyên dữ liệu từ JSON, còn Feature 050 đọc thời gian Firestore | Ghi Timestamp, Android đọc cả Timestamp và chuỗi cũ. Bộ ca hồi quy đỏ/xanh và tranh mã với voucher cơ sở dùng chung kiểm tra trong transaction. |
| Báo cáo thứ hai ghi lại lên nội dung đã ẩn, hoặc ghi LOCKED lên nhóm đã xóa | Handler xác nhận document tồn tại rồi ghi trạng thái dù target đã kết thúc | Bỏ qua tác động đã áp dụng, từ chối target đã xóa và cho đóng bằng NONE. Ghi handledAt kiểu Timestamp. LOCK_USER đồng bộ lại Auth từ hồ sơ hiện tại khi replay. |
| Sao chép lại ảnh sau duyệt dở trả 503 trên Vivo | Storage local trả HTTP 400 với `statusCode=409` và `KeyAlreadyExists` cho cùng khóa đích | Nhận diện đúng phản hồi trùng khóa bên cạnh HTTP 409. Các lỗi Storage khác vẫn trả 503. Ca unit tái hiện dạng phản hồi thật và bài duyệt qua app kiểm tra lại đường gọi. |
| Thiết bị chờ RecyclerView sau khi hồ sơ cuối rời tab, hoặc chọn trùng hàng lúc đổi trạng thái | Espresso chờ vùng danh sách đang ẩn và dùng text trùng trong animation RecyclerView | Chờ màn hình hàng đợi và định vị hàng theo vai trò hiển thị. Kiểm tra trạng thái Firestore thay cho việc suy ra thành công từ thao tác bấm. |
| Claim ADMIN còn trong token sau khi profile không hợp lệ | Phiên vốn chỉ nạp lại token hoặc bỏ qua profile rỗng | Đăng xuất ADMIN khi profile mất, đổi vai trò, bị khóa hoặc đang xóa. Chờ snapshot xác nhận khi cache rỗng. Có regression ở session JVM và kịch bản gỡ profile khi dashboard đang chạy. |
| Báo cáo giữ nguyên bản xem trước sau khi máy chủ từ chối thao tác | ViewModel chỉ hiển thị lỗi, không tải lại dữ liệu đọc từ server | Khi báo cáo đã đóng hoặc đối tượng đã mất, tải lại báo cáo và đối tượng. Màn hình giữ cảnh báo và chỉ còn thao tác bỏ qua nếu đối tượng đã mất mà báo cáo vẫn mở. |
| Vivo dừng khi người nộp mở Tài khoản để xem lý do từ chối | Feature 011 ép `submittedAt` về Timestamp. Hồ sơ cũ lưu chuỗi ISO và thứ tự Firestore theo kiểu dữ liệu có thể ưu tiên hồ sơ cũ hơn | Giải mã cả hai kiểu và chọn theo thời điểm. Ca JVM có cả bản cũ dạng chuỗi và bản mới Timestamp, cùng hồ sơ thêm cơ sở để kiểm tra lọc loại. [Log tái hiện](validation/results/2026-11-29-admin-extended/device-phone-light-legacy-date-red.txt) |

### Cổng kiểm thử tự động

- Firebase Rules: 33 tệp, 353/353 đạt, gồm truy cập dailyStats, validation danh mục và khóa/mở khóa venue chỉ qua server. [Log Rules](validation/results/2026-11-28-admin/rules.txt)
- Deno Edge: 79/79 đạt. Các ca kiểm tra logic dùng store giả khi suite định nghĩa fixture giả. [Log Edge](validation/results/2026-11-28-admin/edge.txt)
- Bộ tích hợp/phụ thuộc ngày 29/11 đạt 36/36. Bao gồm Firestore/Auth Emulator, Supabase Storage local, projection dailyStats, tranh mã voucher, quyền và TTL giấy tờ. Người nộp đọc đúng lý do, sửa hồ sơ rồi nộp lại với tệp đã tải lên. Giao dịch giữ vai trò PLAYER, xóa lý do quyết định cũ và từ chối quyết định theo phiên nộp trước bằng HTTP 409. Suite delivery kiểm tra job/inbox qua Emulator và tiêm lỗi gửi bằng transport giả. [Log tích hợp](validation/results/2026-11-29-admin/integration-and-dependencies.txt)
- Android JVM chọn lọc ngày 28/11 có 69 ca Admin và 16 ca session đạt. Lượt cuối chạy `lint testDebugUnitTest assembleDebug` thành công với 1.778/1.780 ca đạt. Hai ca DataStore bỏ qua theo điều kiện Windows. Lint có 0 lỗi và 864 cảnh báo. Hai ca hồi quy mới kiểm tra chọn hồ sơ ngày ISO/Timestamp và tải trạng thái mới khi report đã đóng. [Log cuối](validation/results/2026-11-29-admin-final/android-default-build-lint.txt), [tóm tắt](validation/results/2026-11-29-admin-final/android-default-summary.json) và [lượt giữa](validation/results/2026-11-29-admin/android-default-summary.json)
- Build APK cô lập và APK instrumentation trên bốn cấu hình thành công. Gradle dùng thư mục đầu ra riêng và giới hạn worker sau khi hai phiên build/lint chạy trùng làm Windows hết bộ nhớ native. [Log build cô lập](validation/results/2026-11-29-admin/android-isolated-build.txt) và [SHA-256 APK](validation/results/2026-11-29-admin/apk-sha256.txt)

### Phạm vi đã chạy trên Vivo

App kết nối Firebase Auth/Firestore Emulator bằng SDK Android và gọi handler thật qua HTTP loopback. Đối tượng trong Supabase Storage local là dữ liệu demo. Espresso chặn Intent trình duyệt và xác nhận tải byte từ hai signed URL qua HTTP. Lượt tích hợp Storage riêng xác nhận quyền và URL hết hạn.

Các hành trình ghi trên thiết bị gồm duyệt và từ chối hồ sơ, bỏ qua report, tìm và xem chi tiết người dùng, khóa/mở khóa tài khoản, thu hồi quyền chủ sân, khóa/mở khóa cơ sở, thêm tiện ích, gửi SYSTEM và tạo voucher theo phần trăm. Kiểm thử đọc lại dữ liệu ghi, quyền OWNER/PLAYER, inbox và trạng thái điều hướng sau khi profile ADMIN bị gỡ. Thống kê cơ sở lấy từ booking demo do job tính. Test đẩy đồng hồ của job sang ngày hôm sau để tạo snapshot cho ngày được chọn trong UI.

### Lượt chạy lại ngày 29/11/2026

- Phone tối và w600dp sáng ngày 28/11 cùng ghi nhận `AmbiguousViewMatcherException` lúc đổi trạng thái khóa. Hàng trước và sau khi đổi trạng thái cùng mang tên người dùng trong lúc RecyclerView chạy animation. Test ngày 29/11 chọn theo email và badge trạng thái ở cùng hàng. [Log phone tối](validation/results/2026-11-28-admin/device-previous-phone-dark.txt), [log w600dp sáng](validation/results/2026-11-28-admin/device-previous-tablet-light.txt)
- Form voucher đưa ví dụ ISO ra một khối hướng dẫn riêng với nhãn ngắn, nên ví dụ đọc được trên màn hẹp. Danh mục có thông báo khi chưa có mục, nút tải lại khi lỗi và hàng bấm rộng. AAPT phát hiện style chưa khai báo của nút tải lại, sau đó build thành công khi dùng style viền hiện có của theme. [Ảnh voucher](validation/screenshots/2026-11-29-admin/phone-light/12-voucher-validation-fields.png), [log lỗi resource](validation/results/2026-11-29-admin/android-resource-red.txt), [build APK cuối](validation/results/2026-11-29-admin/android-isolated-build.txt)
- Bài thiết bị đọc lại Firestore khi ngừng sử dụng và bật lại tiện ích. Màn thống kê hiển thị số liệu ngày có snapshot và hiện thông báo khi chọn ngày trống. [Thống kê có dữ liệu](validation/screenshots/2026-11-29-admin/phone-light/09-venue-stats.png), [thống kê rỗng](validation/screenshots/2026-11-29-admin/phone-light/09-venue-stats-empty.png)
- Vivo V2247 chạy đạt 7/7 ca ở từng cấu hình phone sáng, phone tối, w600dp sáng và w600dp tối. Tổng cộng 28 ca gồm 12 lượt thao tác dùng SDK thật và 16 ca kiểm tra layout, với 76 ảnh. Các cấu hình w600dp dùng density 240 trên cùng điện thoại. Sau kiểm thử, thiết bị về density 440, giao diện hệ thống sáng và không còn USB reverse thử nghiệm. [Manifest ảnh](validation/screenshots/2026-11-29-admin/manifest.json), [log thiết bị](validation/results/2026-11-29-admin/) và [thiết lập sau kiểm thử](validation/results/2026-11-29-admin/device-settings-after.json)
- Mỗi ca duyệt hoặc từ chối kiểm tra thời gian từ lúc chọn hồ sơ đến khi app hiện hàng đợi sau xác nhận. Các mốc lưu được khoảng 16,5 giây cho duyệt và 2,1–2,3 giây cho từ chối, trong giới hạn 120 giây của SC-006. Kiểm tra cuối qua Emulator xác nhận hồ sơ, claim, inbox, nguồn thống kê, report và kiểu Timestamp của voucher. [Mốc thời gian](validation/results/2026-11-29-admin/review-timing.txt) và [dữ liệu demo sau thao tác](validation/results/2026-11-29-admin/demo-database-after.json)
- Bài Vivo riêng xác nhận hàng đợi tải tiếp sau hồ sơ thứ 30. App xử lý báo cáo cơ sở hợp lệ bằng `LOCK_VENUE`. Khi cơ sở bị xóa hoặc chuyển `DELETED` sau khi đã mở báo cáo, server từ chối với 404/409, hiển thị lại trạng thái hiện hành và cho bỏ qua. Test đọc lại `status`, `action`, `handledBy` và `handledAt` Firestore. [Log](validation/results/2026-11-29-admin-extended/device-phone-light-focused.txt), [ảnh hàng đợi](validation/screenshots/2026-11-29-admin-extended/phone-light/13-queue-second-page.png) và [ảnh báo cáo](validation/screenshots/2026-11-29-admin-extended/phone-light/14-moderation-conflicts-completed.png)
- Vivo chạy lại ca người nộp sau khi sửa lỗi kiểu ngày. Người nộp thấy cùng lý do trong Tài khoản và inbox, sửa tên cơ sở, gửi lại và thấy trạng thái chờ duyệt. Firestore trả `PENDING`, lý do cũ đã xóa và claim vẫn `PLAYER`. Lượt giữa bị dừng vì Espresso tìm text cũ sau khi đổi giá trị trường. Chuyển thao tác sửa sang bộ chọn ID đã kiểm tra trước đó. [Log ca đạt](validation/results/2026-11-29-admin-final/device-resubmit-focused.txt), [ảnh nộp lại](validation/screenshots/2026-11-29-admin-final/phone-light/15-applicant-resubmitted.png) và [log bộ chọn lỗi](validation/results/2026-11-29-admin-extended/device-phone-light-venue-input-red.txt)
- APK cuối trên Vivo đạt 8/8 ca ở mỗi cấu hình sáng/tối và phone/w600dp. 32 lượt gồm 16 lượt thao tác với SDK thật và 16 ca kiểm tra layout. Lưu 88 ảnh với SHA-256, log thao tác và dữ liệu demo đọc lại sau lượt cuối. Thiết bị trở về density 440, giao diện hệ thống sáng và không còn USB reverse thử nghiệm. [Ảnh và manifest](validation/screenshots/2026-11-29-admin-final/manifest.json), [log](validation/results/2026-11-29-admin-final/), [dữ liệu demo](validation/results/2026-11-29-admin-final/demo-database-after.json) và [thiết lập thiết bị](validation/results/2026-11-29-admin-final/device-settings-after.json)

### Các khoảng trống ghi nhận tại mốc Vivo 29/11

- Nhánh hồ sơ thêm cơ sở, nhánh mở khóa cơ sở về HIDDEN và kiểm tra signed URL hết hạn đã có ca tích hợp. Chưa có thao tác tương ứng trên điện thoại.
- Bài trên điện thoại kiểm tra resolve, dismiss và target cũ của báo cáo VENUE. Quyền và thao tác trên từng nguồn report còn lại cần thêm hành trình thiết bị.
- R120-30 theo dõi offline, timeout, bấm lặp và phục hồi sau khi tiến trình bị hủy. Tại mốc này, Broadcast và thu hồi owner giữ requestId trong ViewModel khi thử lại cùng dữ liệu. Bằng chứng backend bao phủ cạnh tranh giao dịch, replay, đồng bộ claim và lỗi từng lô. Push FCM dùng transport giả trong kiểm thử delivery.
- Thiếu artboard hợp lệ cho bước 8. Hộp thoại chi tiết dùng thành phần Material của dự án. [Ảnh chi tiết người dùng](validation/screenshots/2026-11-29-admin/phone-light/08-user-detail.png)
- Supabase local có lịch `daily-stats` lúc 00:15 theo giờ Việt Nam. Bộ tích hợp gọi worker và đọc lại projection. Chưa theo dõi một lần lịch tự kích hoạt theo đồng hồ. [Lịch local](validation/results/2026-11-29-admin/daily-stats-local-cron.txt)

## Bằng chứng lịch sử 12–13/11/2026

Latest investigation and fresh physical-device results (13/11): [PERMISSION_DENIED report](permission-denied-2026-11-13.md), covering R120-19–R120-21. JVM: 129 pass / 2 existing Windows skips; Edge: 40 pass; local integration: 3 pass; Firestore: 223 pass / 4 unchanged spec 030 failures; device: 24/24 pass, 60 new screenshots. Original production-account rights/active hosted Rules are not verified or changed.

Status: repair implementation and requested local validation recorded. The full Firestore suite still has the four pre-existing spec 030 failures; step 8 design acceptance is blocked by its invalid reference. This report supersedes historical claims of 100% completion in quickstart/tasks; reviewer checklist markers are unchanged.

## Observed regression failures before repairs

- JVM: duplicate decision submission; rejection draft/signed URL state leaking between selected applications; invalid voucher dates/negative amounts (3 failures in 60 tests).
- JVM category regression: requesting amenities called `districts` (MockK verification failure).
- JVM queue regression: selected status/page window never reached the repository.
- Edge: approve retry returned success despite Auth failure; REJECT retry compared REJECT with REJECTED; Invalid Date accepted; list stopped after one page (4 failures).
- Edge: partial broadcast retry included users without ACTIVE status and repeated effects; revoked ADMIN claim reached application lookup; email lookup lost user identity/email; PERCENT contract rejected; missing submission version still decided a PENDING application; reopening a completed application had no claim recovery action; voucher UPDATE unsupported.
- Emulator voucher race with a barrier: both system and venue creation returned 200 for the same code before shared transaction; after repair the same test returns one 200 and one 409.
- First real device run: signed downloads/approval/moderation executed against local services; Espresso failed at the clipped “Đã đóng” button (less than 90% visible). Four inflation tests passed despite this failure. Device screenshots also exposed the remaining sample “2 days”/“00:15” text and empty sample-history section; these were removed and the report header/filter layout corrected before rerun.
- R120-17: device assertion failed before the hint repair: expected “Thêm tiện ích mới”, actual TextInputLayout hint “Thêm khu vực mới”. Original overlap screenshot and the red run are retained in validation/regressions and validation/results/admin-hint-red-device.txt. The hint now belongs to TextInputLayout and is restored from the selected category.

## Repair trace

| Tasks | Regression / integration evidence |
|---|---|
| R120-01, 04, 05, 10, 11 | AdminApplicationsViewModelTest; admin-review-application/handler.test.ts; owner-docs/handler.test.ts; admin-integration.local.test.ts; actual signed-download/review device flow. |
| R120-02, 03 | AdminCategoryRoutingTest, AdminQueueRepositoryTest, category/status tests in AdminApplicationsViewModelTest and AdminToolsViewModelTest; local category edits and live APPROVED/closed queues. |
| R120-06, 15 | AdminVoucherRepairTest, SystemVoucherValidationTest; admin-manage-voucher/handler.test.ts; owner-create-voucher/handler.test.ts; local shared-transaction barrier race. |
| R120-07 | _shared/firestore-list.test.ts; admin-broadcast-notification/handler.test.ts; local >300 recipients, injected second-batch failure, repeat delivery and preserved read state. |
| R120-08 | admin-manage-user/handler.test.ts: name/email/phone, filters/cursors/sanitization and exact email beyond scan window; real device email search. |
| R120-09 | AdminStatsRepositoryTest, AdminToolsViewModelTest; current-date systemStats fixture and source/time screenshots. |
| R120-12, 13, 17 | AdminLocalInteractionTest; regression screenshots; comparison notes in validation/README.md. |
| R120-16 | admin-current-profile.test.ts; stale-profile Edge regression in admin-review-application/handler.test.ts. |

Tests live under app/src/test/java/com/example/booking_app/feature/admin, app/src/adminLocalAndroidTest/java/com/example/booking_app/feature/admin, supabase/functions and firestore-tests/test. R120-14 records the full run results below. Markers in tasks.md summarize this evidence; they are not a substitute for it.

## Recorded runs

| Validation | Result / evidence |
|---|---|
| Reviewer checklist | requirements.md: 16 checked, 0 unchecked. Read-only. |
| Seven admin Edge suites plus shared list and affected owner-create-voucher | Latest completed run: 39 passed, 0 failed: 36 admin, 1 shared list, 2 owner-create-voucher (`.gradle/admin-edge-final.log`). |
| owner-docs endpoint | 1 passed, covering applicant/current admin/privacy/TTL and client-facing Storage URL (`.gradle/admin-owner-docs-test.log`). |
| Full Firestore suite | 223 passed, 4 failed, 26 files / 227 tests (`.gradle/admin-firestore-final.log`). New regression: stale ADMIN claims rejected after role revocation/lock/deletion. Four failures are unchanged spec 030 court-detail: VD-1b, VD-3, VD-4, VD-10. No skips or expectation changes. Existing allow fixtures now seed real ACTIVE ADMIN profiles. |
| Local Firebase + Supabase Storage | 3 integration tests passed (`.gradle/admin-integration-all.log`): decisions/claims/retry/race, user/venue/revoke/moderation/voucher/broadcast; simultaneous voucher writers; both signed documents/download/privacy/expiry/retry. |
| Real HTTP local Edge to Emulator | Passed (`.gradle/admin-http-smoke.mjs`), using demo-admin-repair only. |
| Full admin JVM + APK/instrumentation build | 68 JVM tests passed across 12 suites; APK/test APK build passed (`.gradle/admin-isolated-final-build.log`). Pre-fix red runs are separate and not reported as acceptance passes. |
| Default build configuration | compileDebugAndroidTestKotlin and all 68 admin JVM tests passed with the normal runner and without local opt-in flags (`validation/results/admin-default-build.txt`). |
| Attached device | Vivo V2247, serial 10ADBY2GH30038C, Android 15. Final phone-light, phone-dark, tablet-light and tablet-dark: 5/5 each, 0 failures/skips. Across the four runs: 4 actual interaction tests and 16 inflation smoke tests. All 56 screenshots were pulled. Hilt test application and Firebase/Supabase DI use local services only. |

Captured test/build output is retained in [validation/results](validation/results); JVM suite totals are in [admin-jvm-suites.json](validation/results/admin-jvm-suites.json). Device runs: [phone light](validation/results/admin-device-phone-light.txt), [phone dark](validation/results/admin-device-phone-dark.txt), [tablet light](validation/results/admin-device-tablet-light.txt), [tablet dark](validation/results/admin-device-tablet-dark.txt).

## UI evidence and known differences

- Valid wireframes 1–7 and 9–12 are the comparison sources. Step 8 is missing design evidence (connection error).
- Added required full date/timezone and usage-limit inputs to voucher form; wireframe 12 omits them.
- Added a reachable venue-management action to tools and an explicit claim-recovery action on decided application details.
- Stats totals are labelled according to stored fields; the wireframe's new-user/active-venue/drop-in metrics cannot be inferred from totals. Sample recent history is removed because there is no authoritative source contract for it.
- Category venue counts are omitted when no count source exists; sortOrder is not a count.
- Instrumentation inflation classes are smoke checks only. They do not establish an end-to-end pass. The separate actual interaction tests passed against local services.
- Comparison notes and remaining typography/icon/spacing differences are documented in [validation/README.md](validation/README.md). The unsupported unlock-notification sentence was removed in R120-18 on 13/11; prior screenshots still show the old copy. No unlock notification is claimed as implemented; FR-009 defines no such event. A dedicated user-detail artboard is still missing.
- Screenshots: [phone light](validation/screenshots/phone-light), [phone dark](validation/screenshots/phone-dark), [tablet light](validation/screenshots/tablet-light), [tablet dark](validation/screenshots/tablet-dark). [Manifest](validation/screenshots-manifest.json) records dimensions/checksums. Tablet variants exercise w600dp at 720 dp on the same physical phone using a temporary density override, not physical tablet hardware. No independent dark/tablet canvas PNG baselines are supplied; comparison uses the valid source structure and responsive rendering, not pixel-equivalence claims.

## Environment notes

- All mutation tests use demo Firebase Emulator and Supabase local. No deployment or hosted-project mutation.
- Supabase analytics/logflare was unhealthy. Local stack ran with logflare, vector, studio, realtime and imgproxy excluded; Auth/API/Storage/Edge services needed by these tests are running.
- Windows Bash/SDK sandbox restrictions required approved execution outside the sandbox. Git Bash prerequisite resolved the explicitly selected specs/120-admin; no feature-state/checklist rewrite.
- No before/after implementation extension hooks are registered (`.specify/extensions.yml` absent).
- Existing Vivo app signing differs from the validation APK. It is preserved. Device validation uses a separate `.adminlocal` application ID, fake demo Google Services configuration, and Hilt test DI. No uninstall/replacement of the existing app is authorized or performed.
- Final device check confirmed physical density 440 with no override and the original package still installed. Only the isolated `.adminlocal` application was force-stopped after collecting evidence; its APKs remain available for reruns.
- A first redirected final phone-light command reported adb's successful pull progress as a PowerShell native error after 5/5 tests had passed and all images had transferred. The script now captures progress as text and checks the actual adb exit code. The final phone-light rerun and the other final variants completed with exit code 0. Gradle's JVM sharing warning is printed on stderr; BUILD SUCCESSFUL and the 68-test XML results determine test status, and the default build command also completed with exit code 0.

## Follow-up 2026-11-13 — R120-18

Removed the unlock footer's unsupported owner-notification promise; retained the admin-only restriction. No backend notification behavior was added. `node --test scripts/admin/unlock-copy.test.cjs` first failed against the old resource (1 failure), then passed after correction (1 pass, no skips). It checks the wording and the unlock dialog's resource reference. Red/green output is retained under validation/results/admin-unlock-copy-*.txt.

Android `:app:processDebugResources` passed (39 seconds); output is retained in validation/results/admin-unlock-copy-resources.txt.

At the time of the text-only follow-up, no adb device was attached; the earlier 56 screenshots were preserved as historical evidence. That device blocker was later resolved by the physical-device investigation linked above, which produced 60 fresh screenshots and rechecked the corrected footer. Step 8 remains missing a valid design; reviewer checklists and court-detail.test.ts remain unchanged.
