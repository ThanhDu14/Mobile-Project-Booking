# Thiết kế cơ sở dữ liệu (Firestore + Supabase Storage)

Tài liệu này là **đặc tả CSDL dùng chung** của SmashNow. Dữ liệu nghiệp vụ nằm trong **Cloud Firestore** (Firebase gói Spark). Ảnh nằm trong **Supabase Storage**, thao tác phía server chạy bằng **Supabase Edge Functions** (gói Free), theo constitution v1.1.0. Nó chốt quy ước, danh sách collection, người chịu trách nhiệm từng collection và các ràng buộc giữa các nhóm tính năng. Chi tiết riêng của một tính năng (query cụ thể, contract, test) vẫn viết trong `specs/NNN-.../data-model.md` và phải khớp với file này.

Trạng thái: 🟨 Bản nháp, chốt tại buổi họp 16/10/2026 (mốc M1). Phân công xem [w1-w2-spec-assignment.md](../../guides/w1-w2-spec-assignment.md).

## 1. Quy ước chung

| Hạng mục | Quy ước |
|---|---|
| Tên collection | `camelCase`, số nhiều: `users`, `venues`, `dropInSessions` |
| Tên trường | `camelCase`. Khóa ngoại đặt tên `<thựcThể>Id`: `userId`, `venueId`, `courtId` |
| ID document | ID tự sinh của Firestore, trừ các trường hợp ID tất định ở [mục 5](#5-id-tất-định) |
| Thời gian | `Timestamp` (UTC). Ngày dùng để truy vấn lưu thêm dạng chuỗi `yyyyMMdd` theo giờ `Asia/Ho_Chi_Minh` |
| Giờ trong ngày | Chuỗi `HHmm` (ví dụ `"1730"`) |
| Tiền | `Long`, đơn vị VND. Không dùng `Double` |
| Enum | Chuỗi IN HOA: `PENDING`, `CONFIRMED`. Mỗi enum được liệt kê trong file này |
| Trường hệ thống | Mọi document có `createdAt`, `updatedAt` (ghi bằng `serverTimestamp()`) |
| Xóa | Ưu tiên xóa mềm bằng trường `status` (`HIDDEN`, `LOCKED`, `DELETED`) cho dữ liệu có liên kết |
| Phi chuẩn hóa | Được phép sao chép trường hiển thị (tên sân, ảnh đại diện) để tránh đọc thêm. Bản sao ghi rõ là `*Snapshot` hoặc nêu trong bảng trường |
| Trường chỉ server ghi | Đánh dấu 🔒 trong bảng. Client không được ghi, Rules phải chặn |
| Dữ liệu cá nhân | Trường chứa dữ liệu cá nhân (`users`) chỉ chủ tài khoản và admin đọc; tính năng khác cần tên/ảnh dùng snapshot |

Các trường 🔒 do Edge Functions ghi qua Firestore REST API bằng service account (bỏ qua Rules). Mã truy cập Firestore dùng chung đặt ở `supabase/functions/_shared/firestore.ts` (B phụ trách). Xác thực Firebase ID token (`verifyIdToken`, `requireUser`, `requireRole`, `errorResponse`) ở `_shared/auth.ts` và thao tác Identity Toolkit (custom claims, khóa tài khoản) ở `_shared/identity.ts` (A phụ trách, spec 010).

## 2. Danh sách collection và người phụ trách

Người phụ trách viết bảng trường chi tiết, index, Rules và test Emulator cho collection đó. Người khác cần thêm trường thì mở issue hoặc comment vào PR của người phụ trách, không tự sửa.

| Collection | Mô tả | Phụ trách | Nhóm đọc/ghi |
|---|---|---|---|
| `users/{uid}` | Hồ sơ người dùng, vai trò | **A** | 01, mọi nhóm đọc |
| `users/{uid}/searchHistory/{id}` | Lịch sử tìm kiếm | **A** | 02 |
| `users/{uid}/aiUsage/{yyyyMMdd}` | Số lượt dùng AI Assistant trong ngày, số câu lạc đề liên tiếp 🔒 | **A** | 02 (AI) |
| `aiMetrics/{id}` | Số liệu vận hành tìm sân, không chứa câu gốc hoặc UID | **A** | 02 (AI) |
| `aiSearchCache/{hash}` | Kết quả phân tích của câu đã chuẩn hóa, hết hạn trong ngày 🔒 | **A** | 02 (AI) |
| `districts/{id}`, `amenities/{id}` | Danh mục khu vực, tiện ích. Bảng trường `districts`: [data-model 011 §3](../../../specs/011-account-profile/data-model.md#3-firestore-districtsid-a) (`name`, `cityName`, `sortOrder`, `isActive`, `createdAt`, `updatedAt`) | **A** | 02, 03, 11 đọc; 12 ghi |
| `accountDeletions/{uid}` | Tiến trình xóa tài khoản (`state`, `steps`, `notify`…), không chứa thông tin cá nhân 🔒 | **A** | Chỉ server (spec 011) |
| `ownerApplications/{id}` | Hồ sơ đăng ký chủ sân | **D** | 01 đọc, 11 tạo, 12 duyệt |
| `venues/{venueId}` | Cơ sở (cụm sân) | **D** | 11 ghi; 02, 03 đọc |
| `venues/{venueId}/courts/{courtId}` | Sân con | **D** | 11 ghi; 03, 04 đọc |
| `venues/{venueId}/priceRules/{id}` | Bảng giá theo khung giờ | **D** | 11 ghi; 03, 04 đọc |
| `slots/{slotId}` | Trạng thái từng khung giờ của sân con | **B** | 04 ghi (transaction); 11 khóa giờ |
| `bookings/{bookingId}` | Đơn đặt sân | **B** | 04, 05, 06; 11 duyệt, check-in |
| `recurringGroups/{recurringGroupId}` | Nhóm đơn đặt cố định theo tuần | **B** | 04, 05, 06 |
| `venues/{venueId}/vouchers/{code}` | Voucher của cơ sở | **B** (schema), **D** (tạo) | 05 áp dụng; 11 tạo |
| `systemVouchers/{code}` | Voucher toàn hệ thống | **B** (schema), **D** (tạo) | 05 áp dụng; 12 tạo |
| `paymentCodes/{code}`, `sepayTransactions/{sepayId}` | Yêu cầu và đối soát chuyển khoản 🔒 | **B** | 05 |
| `refunds/{refundId}` | Khoản cần chuyển trả 🔒 | **B & D** | 05, 06, 11 |
| `reviews/{reviewId}` | Đánh giá sân/buổi vãng lai | **C** | 07, 08; 11 phản hồi |
| `users/{uid}/favorites/{venueId}` | Sân yêu thích (= theo dõi) | **C** | 07; 10 đọc để gửi khuyến mãi |
| `dropInSessions/{id}` | Buổi chơi vãng lai | **C** | 08 đọc; 11 tạo |
| `dropInSessions/{id}/registrations/{uid}` | Đăng ký, hàng chờ | **C** | 08; 11 check-in |
| `groups/{groupId}` (+ `members`, `posts`) | Nhóm/CLB và bảng tin | **C** | 09 |
| `chats/{chatId}` (+ `participants`, `messages`) | Hội thoại nhóm/riêng | **C** | 09 |
| `reports/{reportId}` | Báo cáo vi phạm | **D** | 07, 09 tạo; 12 xử lý |
| `users/{uid}/notifications/{id}` | Hộp thư thông báo | **D** | 10; mọi nhóm phát sinh qua Edge Functions |
| `venues/{venueId}/dailyStats/{yyyyMMdd}` | Thống kê theo ngày | **D** | 11, 12 đọc 🔒 |
| `systemStats/{yyyyMMdd}` | Thống kê toàn hệ thống | **D** | 12 đọc 🔒 |

## 3. Sơ đồ ER

```mermaid
erDiagram
    USER ||--o| OWNER_APPLICATION : "nộp"
    USER ||--o{ VENUE : "sở hữu (owner)"
    VENUE ||--|{ COURT : "gồm"
    VENUE ||--|{ PRICE_RULE : "có"
    COURT ||--o{ SLOT : "theo ngày giờ"
    USER ||--o{ BOOKING : "đặt"
    RECURRING_GROUP ||--|{ BOOKING : "gồm các buổi"
    BOOKING ||--|{ SLOT : "giữ"
    VOUCHER |o--o{ BOOKING : "áp dụng"
    BOOKING ||--o| REVIEW : "sinh"
    VENUE ||--o{ REVIEW : "nhận"
    USER ||--o{ FAVORITE : "lưu"
    VENUE ||--o{ FAVORITE : ""
    VENUE ||--o{ DROPIN_SESSION : "mở"
    DROPIN_SESSION ||--o{ REGISTRATION : ""
    USER ||--o{ REGISTRATION : "đăng ký"
    USER }o--o{ GROUP : "thành viên"
    GROUP ||--o{ POST : ""
    GROUP ||--o| CHAT : "chat nhóm"
    CHAT ||--o{ MESSAGE : ""
    USER ||--o{ NOTIFICATION : "nhận"
    USER ||--o{ REPORT : "gửi"
```

Người tích hợp tuần 2 cập nhật sơ đồ này sau khi ghép các `data-model.md`, xuất thêm ảnh `er-diagram.png` vào thư mục này.

## 4. Bảng trường của các collection

Các bảng dưới đây là bản khởi đầu. Người phụ trách hoàn thiện (thêm trường, kiểu, bắt buộc hay không) trong `data-model.md` của spec tương ứng rồi cập nhật lại đây.

### 4.1. `users/{uid}` — A

| Trường | Kiểu | Ghi chú |
|---|---|---|
| `displayName` | String | |
| `email`, `phone` | String? | Ít nhất một trong hai. Lấy từ Firebase ID token khi tạo (`email` viết thường); đổi email hoặc số điện thoại theo spec 011 |
| `avatarPath` | String? | Bucket `avatars`, object `{uid}/avatar_{epochMillis}.jpg` (mỗi lần đổi ảnh là object mới, tránh cache; spec 011) |
| `level` | String? | `BEGINNER`, `INTERMEDIATE`, `ADVANCED`. Khởi tạo `null` (chưa chọn) |
| `favoriteDistrictIds` | Array\<String> | Khu vực hay chơi |
| `role` 🔒 | String | `PLAYER`, `OWNER`, `ADMIN`. Bản sao của custom claim `appRole` |
| `ownerStatus` 🔒 | String | `NONE`, `PENDING`, `APPROVED`, `REJECTED`. Bị admin thu hồi quyền thì về `NONE` (spec 120) |
| `ownerRevokedReason` 🔒 | String? | Lý do admin ghi khi thu hồi quyền chủ sân; xóa khi được duyệt lại |
| `accountStatus` 🔒 | String | `ACTIVE`, `LOCKED` |
| `fcmTokens` | Array\<String> | Chỉ chủ tài khoản ghi |
| `notificationPrefs` | Map\<String, Boolean> | Theo loại thông báo ở [4.13](#413-usersuidnotificationsid--d) |
| `termsAcceptedAt` 🔒 | Timestamp | Bắt buộc khi đăng ký. Chỉ `on-signup` ghi, bằng giờ server |
| `deletionRequestedAt` 🔒 | Timestamp? | Ghi khi `delete-account` chốt xóa tài khoản. Có giá trị thì `requireUser()` trả `403 ACCOUNT_DELETING` (spec 011) |

**Custom claims** (Firebase Auth): `role = "authenticated"` (Supabase Third-party Auth cần) và `appRole` (`PLAYER`, `OWNER`, `ADMIN`). Token chưa có `appRole` nghĩa là tài khoản chưa khởi tạo xong (spec 010). Mọi Edge Function ghi claim phải **gộp** vào claim cũ (`_shared/identity.ts` `mergeClaims`) và ghi claim **trước** khi ghi `users.role`, để app làm mới token là thấy vai trò mới.

Xóa tài khoản (spec 011): Edge Function `delete-account` chạy 2 giai đoạn. (1) **Chốt** trong một transaction: hủy đơn và lượt vãng lai sắp tới (hoàn tiền theo chính sách), rời hàng chờ; với chủ sân thì ẩn cơ sở, hủy đơn và buổi của khách và hoàn 100%; ghi `deletionRequestedAt`, tạo `accountDeletions/{uid}`. Lỗi thì không có gì đổi. (2) **Dọn dẹp** idempotent 10 bước: tắt Auth, báo khách, ẩn danh đánh giá, cộng đồng, đơn đã qua, xóa hồ sơ chủ sân, subcollection, ảnh, `users/{uid}` và cuối cùng là người dùng Auth; chưa xong thì `delete-account-sweeper` làm tiếp. Chi tiết: [contract `delete-account`](../../../specs/011-account-profile/contracts/edge-functions-account.md).

**AI Assistant (spec 022):**
- `users/{uid}/aiUsage/{yyyyMMdd}` 🔒 theo ngày Việt Nam. `count` đếm lượt xử lý, `attempts` đếm lần gọi nhà cung cấp, `recommendCount` đếm lượt truy xuất. Còn 10 trừ số lớn hơn giữa count và attempts. `offTopicStreak` đạt 3 thì `lockedUntil` khóa 5 phút, kể cả khi chuyển ngày. `expiresAt` là 00:00 ngày D+8.
- `aiMetrics/{id}` 🔒 lưu 90 ngày. `day`, `action`, `outcome`, `promptVersion`, `latencyMs`, `createdAt`, `expiresAt`. Tùy kết quả có `intent`, `provider`, `fallbackUsed`, `llmLatencyMs`, `schemaValid`, `piiDetected` (boolean), `dropped` (mã lỗi). Không lưu văn bản người dùng.
- `aiSearchCache/{hash}` 🔒 dùng SHA-256 của phiên bản prompt, ngày và câu đã che thông tin, chuẩn hóa NFC, chữ thường và khoảng trắng. `promptVersion`, `result`, `expiresAt` lúc 00:00 hôm sau. Không dùng lại cache hết hạn.

### 4.2. `ownerApplications/{id}` — D

`uid`, `purpose` (OWNER_ONBOARDING hoặc VENUE_ADDITION; thiếu trường là onboarding cũ), `venueDraft` (Map: tên, địa chỉ, `districtId`, tọa độ, số điện thoại cơ sở, số sân, giờ mở cửa, `photoPaths` ảnh cơ sở; đủ các trường bắt buộc của `venues` để tạo cơ sở khi duyệt), `representativeName`, `representativePhone`, `documentPaths` (Array, object trong bucket private `owner-docs`), `status` 🔒 (`PENDING`, `APPROVED`, `REJECTED`), `rejectReason` 🔒 (bắt buộc khi từ chối), `reviewedBy` 🔒, `reviewedAt` 🔒, `submittedAt`.

Duyệt hồ sơ chạy bằng Edge Function `review-owner-application`: set custom claim `appRole=OWNER`, cập nhật `users.role/ownerStatus`, tạo `venues` từ `venueDraft`, gửi thông báo.

### 4.3. `venues/{venueId}` — D

| Trường | Kiểu | Ghi chú |
|---|---|---|
| `ownerId` | String | |
| `name` | String | |
| `nameKeywords` | Array\<String> | Tiền tố chữ thường, bỏ dấu, dùng cho tìm tên theo [quy ước 020](../../../specs/020-court-search/contracts/keyword-normalization.md), tối đa 60 phần tử. Nếu vượt 60 thì lưu 59 tiền tố và dấu `~` |
| `address`, `districtId` | String | |
| `location` | GeoPoint | Cơ sở ACTIVE cần tọa độ hợp lệ. 021 loại tọa độ thiếu, (0,0) hoặc ngoài vùng hỗ trợ khỏi bản đồ, vẫn cho xem trong danh sách. |
| `geohash` | String | Chuỗi 10 ký tự do seed và admin-review-application tạo. Có thể cũ sau khi chủ sân đổi vị trí. 021 đọc location, không phụ thuộc geofire-android-common. |
| `openTime`, `closeTime` | String `HHmm` | Có thể mở rộng thành Map theo thứ |
| `phone` | String | |
| `amenityIds` | Array\<String> | Phải đủ tất cả tiện ích đã chọn, lọc trên máy (020 R2) |
| `photoPaths` | Array\<String> | Bucket `venue-photos`, object `{venueId}/...`. URL công khai ghép từ path |
| `courtCount` | Int | 🔒 Số court `isActive=true`, server duy trì cùng transaction khi thêm/sửa sân; có thể bằng 0 (quyết định 2026-11-21). Số khai báo trong hồ sơ vẫn ở venueDraft. |
| `minPricePerHour` 🔒 | Long? | Luôn có trường. Khi chưa có giá dùng `null`. Hàm `sync-venue-price` cập nhật cùng giao dịch sửa bảng giá |
| `ratingAvg` 🔒, `ratingCount` 🔒 | Double, Int | Khởi tạo 0.0 và 0, cập nhật khi có đánh giá mới |
| `acceptsRecurring` | Boolean | Cơ sở có nhận đặt cố định theo tuần không (spec 041). Mặc định `true`, chủ sân bật/tắt ở spec 111 |
| `status` | String | `ACTIVE`, `HIDDEN` (chủ sân ẩn), `LOCKED` 🔒 (admin khóa) |
| `hiddenReason` 🔒 | String? | `OWNER_DELETED`: chủ sân đã xóa tài khoản, không ai mở lại được (spec 011). **Chờ D xác nhận** |

**Sân con `courts/{courtId}`:** `name`, `surfaceType` (`WOOD`, `PU`, `MAT`), `isActive`, `sortOrder`.

**Bảng giá `priceRules/{id}`:** `daysOfWeek` (Array\<Int> 1–7 theo ISO, thứ hai là 1), `startTime`, `endTime` (`HHmm`, bội số 30 phút), `pricePerHour` (Long, VND/giờ, chia hết cho 2.000), `label` (`NORMAL`, `PEAK`, `WEEKEND`). Giá mỗi khung 30 phút = `pricePerHour / 2` (phương án 1.A). Bảng giá áp dụng chung cho mọi sân con của cơ sở. Các rule cùng ngày không được chồng giờ; khung nào không có rule thì không đặt được.

**Tài khoản nhận tiền của cơ sở** · `venues/{venueId}.payoutAccount` là map do chủ sân cập nhật, gồm `bankBin` (chuỗi 6 số), `bankShortName`, `accountNumber` (chuỗi 6–19 số, giữ số 0 đầu) và `accountHolderName` (viết hoa, không dấu). Chỉ dùng dữ liệu thử. Không dùng cho thanh toán thật.

### 4.4. `slots/{courtId}_{yyyyMMdd}_{HHmm}` — B

Một document cho mỗi khung giờ **đang bị chiếm**. Không có document nghĩa là khung giờ trống.

| Trường | Kiểu | Ghi chú |
|---|---|---|
| `venueId`, `courtId` | String | |
| `date` | String `yyyyMMdd` | Lưới giờ truy vấn theo `venueId` + `date` |
| `startAt`, `endAt` | Timestamp | |
| `status` | String | `HELD` (đơn đang `HOLD`), `BOOKED` (từ khi đơn sang `PENDING`), `BLOCKED` |
| `bookingId` | String? | Mã nhóm hoặc đơn khi `HELD`, mã từng buổi khi `BOOKED` |
| `holdBy` | String? | `uid` người đang giữ |
| `holdExpiresAt` | Timestamp? | 5 phút khi giữ, 15 phút từ lúc lập lệnh chuyển khoản. Đã hết hạn coi như trống |
| `blockReason` | String? | `MAINTENANCE`, `EVENT`, `WALK_IN`, `DROP_IN` (khi `BLOCKED`) |

Độ dài khung giờ: **30 phút** (thống nhất đồng bộ giữa B và D theo spec 111/112 và spec 040/041). Mở buổi vãng lai (11) phải ghi `BLOCKED` với `blockReason = DROP_IN` cho các slot của buổi đó, trong transaction.

### 4.5. `bookings/{bookingId}` — B

Đơn lẻ dùng mã yêu cầu làm `bookingId`. Đơn chuỗi dùng mã nhóm làm mã yêu cầu thanh toán và lưu từng buổi dưới một `bookingId` riêng.

| Trường | Kiểu | Ghi chú |
|---|---|---|
| `userId`, `venueId` | String | |
| `venueSnapshot` | Map | `name`, `address`, `phone`, `photoUrl` |
| `items` | Array\<Map> | `courtId`, `courtName`, `slotId`, `startAt`, `endAt`, `price` (mỗi phần tử là một khung 30 phút) |
| `startAt`, `endAt` 🔒 | Timestamp | Giờ bắt đầu sớm nhất và kết thúc muộn nhất trong `items`; dùng để sắp xếp, nhắc lịch, tính hạn hủy và chuyển `COMPLETED`/`NO_SHOW` |
| `recurringGroupId` | String? | Các đơn đặt cố định theo tuần dùng chung ID |
| `status` 🔒 | String | Xem máy trạng thái bên dưới |
| `subtotal`, `discount`, `total` 🔒 | Long | Tính ở server |
| `voucherCode` 🔒 | String? | |
| `voucherScope` 🔒 | String? | `VENUE`, `SYSTEM`: voucher nằm ở collection nào, dùng khi nhả hoặc chốt |
| `paymentMethod` 🔒 | String | `AT_VENUE`, `TRANSFER_DEPOSIT`, `TRANSFER_FULL` |
| `paymentStatus` 🔒 | String | `UNPAID`, `AWAITING_TRANSFER`, `DEPOSITED`, `PAID`, `REFUND_PENDING`, `REFUNDED` |
| `amountDue` 🔒 | Long | Số phải chuyển (cọc hoặc `total`); 0 với `AT_VENUE` |
| `depositAmount`, `paidAmount`, `remainingAmount` 🔒 | Long | Giữ nguyên tên đang dùng ở 060/112 |
| `paymentCode` 🔒 | String? | `SNP` + 8 ký tự; có khi chọn chuyển khoản |
| `holdExpiresAt` 🔒 | Timestamp | Khi chuyển khoản: `now + 15 phút` |
| `paidAt`, `sepayTransactionId` 🔒 | Timestamp?, Long? | Ghi khi webhook xác nhận |
| `qrToken` 🔒 | String | Chuỗi ngẫu nhiên, sinh khi `CONFIRMED` |
| `checkedInAt` 🔒 | Timestamp? | Ghi khi chủ sân quét QR hoặc nhập mã đặt sân (Edge Function `checkin-booking`); đơn vẫn ở `CONFIRMED` |
| `completedAt` 🔒 | Timestamp? | Ghi khi đơn chuyển `COMPLETED`; spec 070 tính hạn 7 ngày đánh giá từ mốc này |
| `pendingAt`, `approvalDeadline` 🔒 | Timestamp? | Ghi khi đơn sang `PENDING`. `approvalDeadline = min(pendingAt + 60 phút, startAt)` |
| `cancelReason`, `cancelledBy`, `rejectionReason`, `rejectedAt` 🔒 | String?, String?, String?, Timestamp? | Hủy bởi `USER` hoặc `OWNER`. Từ chối và quá hạn dùng cặp trường rejection |
| `cancelledAt`, `refundAmount`, `penaltyAmount`, `fullRefundEligible` 🔒 | Timestamp?, Long?, Long?, Boolean? | Thời điểm hủy, số phải hoàn, số phạt và điều kiện trả lượt voucher |
| `userDeleted` 🔒 | Boolean? | `true` khi người đặt đã xóa tài khoản; thông tin liên hệ của người đặt bị xóa (`anonymizeBookings`, spec 011). **Chờ B xác nhận** |
| `rescheduleRequest` | Map? | `newItems`, `status` (`PENDING`, `ACCEPTED`, `DECLINED`) |

**Chuyển `paymentStatus` hợp lệ**:

```
(chọn tại sân)        ──▶ UNPAID ─(chủ sân thu khi check-in, 112)──▶ PAID
(tổng = 0)            ──▶ PAID
(chọn chuyển khoản)   ──▶ AWAITING_TRANSFER ─(webhook đúng tiền)──▶ DEPOSITED | PAID
                              └─(đổi sang tại sân)──▶ UNPAID
DEPOSITED | PAID ─(từ chối / quá hạn duyệt / hủy)──▶ REFUND_PENDING ─(chủ sân bấm Đã hoàn)──▶ REFUNDED
```

Khi xác nhận thu phần còn lại tại sân, `DEPOSITED` chuyển sang `PAID`. Chỉ chuyển sang `REFUND_PENDING` nếu có khoản hoàn dương. Khoản hoàn vì sai số tiền hoặc đến muộn gắn với giao dịch riêng.

**Máy trạng thái đơn:**

```
HOLD ──(chọn thanh toán)──▶ PENDING ──(chủ sân duyệt)──▶ CONFIRMED ──(hết giờ, đã check-in)──▶ COMPLETED
  │                           │  └─(chủ sân từ chối)──▶ REJECTED      └──(hết giờ, chưa check-in)─▶ NO_SHOW
  └─(hết hạn giữ)──▶ EXPIRED   └──────────┬──────────────────┘
                                         ▼
                                     CANCELLED (người chơi hủy theo chính sách / chủ sân hủy)
```

Check-in tại sân chỉ ghi `checkedInAt`, đơn vẫn ở `CONFIRMED` cho tới khi hết giờ chơi. Khi qua giờ kết thúc muộn nhất trong `items`, `complete-bookings` chuyển đơn sang `COMPLETED` (nếu có `checkedInAt`, đồng thời ghi `completedAt`) hoặc `NO_SHOW` (nếu không có). Đơn đã check-in không hủy được nữa.

Đơn quá hạn duyệt chuyển sang `REJECTED`. Nếu đã trả, máy chủ lập khoản hoàn toàn bộ và chờ chủ sân xác nhận.

Mọi chuyển trạng thái khác bị Rules/Edge Functions chặn. Khi đơn sang `EXPIRED`, `REJECTED`, `CANCELLED` thì xóa các document `slots` của đơn trong cùng transaction.

### 4.5a. `recurringGroups/{recurringGroupId}` — B

Mỗi buổi là một document `bookings` riêng cùng `userId`, `venueId` và `recurringGroupId`. Nhóm lưu `totalSessions`, `status` (`HOLD` → `DONE` hoặc `EXPIRED`), `holdExpiresAt`, `createdAt`, `updatedAt`, các trường tiền, voucher, phương thức và trạng thái thanh toán ở $4.5. Chuyển khoản lưu thêm `paymentCode`, `paymentSessionIds`, `paidAt` và `sepayTransactionId`. Nhóm lưu số tiền lúc chốt. Mỗi buổi giữ phần giảm giá và tiền cọc theo giá trị, bù phần lẻ từ cuối. Hủy, check-in và hoàn tiền cập nhật từng buổi.

### 4.6. `venues/{venueId}/vouchers/{code}` & `systemVouchers/{code}` — B & D

Tách 2 collection độc lập (Thống nhất 12/10 phương án 3.B):
- **Voucher cơ sở**: `venues/{venueId}/vouchers/{code}` (do chủ sân tạo ở spec 111).
- **Voucher hệ thống**: `systemVouchers/{code}` (do admin tạo ở spec 120).

Cả hai cùng chia sẻ cấu trúc trường: `code`, `type` (`PERCENT`, `FIXED`), `value`, `maxDiscount`, `minOrderTotal` (Long), `validFrom`, `validTo`, `usageLimit`, `usedCount` 🔒, `perUserLimit`, `isActive`. Máy chủ ghi `userUsage/{uid}` (`userId`, `count`) và `redemptions/{key}` (`userId`, `status`, `reservedAt`, `usedAt`). Khóa là mã đơn lẻ hoặc mã nhóm. `RESERVED` và `USED` đều chiếm lượt. Khi hết hạn giữ, nhả lượt `RESERVED`. Khi hủy đủ điều kiện hoàn toàn bộ, xóa lượt `USED` và giảm cả hai bộ đếm trong cùng transaction. Với chuỗi, mọi buổi phải thỏa điều kiện.

ID document là chính mã `code` (chữ in hoa). Mã phải duy nhất trên toàn hệ thống, tính cả hai collection; Edge Function tạo voucher kiểm tra bằng collection group query trước khi ghi. Khi người chơi nhập mã, server tìm trong voucher của cơ sở đang đặt trước, rồi tới `systemVouchers`.

### 4.6a. Đối soát và hoàn tiền 🔒

| Đường dẫn | Dữ liệu và quyền |
|---|---|
| `paymentCodes/{code}` | Mã SNP + 8 ký tự, đơn hoặc nhóm, người chơi, cơ sở, số cần chuyển, trạng thái `active` và thời gian tạo. Chỉ máy chủ truy cập. |
| `sepayTransactions/{sepayId}` | ID giao dịch chống trùng, số tiền, chiều giao dịch, nội dung, mã tham chiếu, kết quả đối soát, mã đơn/nhóm và khoản hoàn nếu có. Chỉ máy chủ truy cập. |
| `refunds/{refundId}` | `refund_{bookingId}` hoặc `refund_sepay_{sepayId}`, `venueId`, `userId`, `bookingId`, `recurringGroupId`, `amount`, `penaltyAmount`, `reason`, `createdAt`, `doneAt`. Người đặt, chủ cơ sở và quản trị viên được đọc. Máy chủ ghi `PENDING` → `DONE`. |
| `bookingCancellationRequests/{uid}/requests/{requestId}` | Biên nhận hủy chỉ máy chủ đọc/ghi, lưu đích, số buổi, tổng tiền hoàn/phạt và thời điểm. Dùng lại ID với đích khác bị từ chối. |

### 4.7. `reviews/{reviewId}` — C

`notificationGeneration` 🔒 (String UUID, R1 duyệt 24/11/2026): server tạo cùng review, giữ khi sửa, đổi khi xóa/tạo lại. Review legacy chỉ được gán trong transaction phản hồi đầu tiên, không backfill inbox/job. REVIEW_NEW và first REVIEW_REPLIED enqueue cùng transaction nguồn; client không ghi trường này.

`reviewId` = `bookingId` hoặc `{sessionId}_{uid}` để mỗi đơn/lượt chỉ đánh giá một lần.

`targetType` (`VENUE`, `DROP_IN`), `venueId`, `sessionId?`, `userId`, `userSnapshot` (tên, ảnh), `ratings` (Map: `court`, `cleanliness`, `service`, 1–5), `overall` (Double), `comment`, `photoPaths`, `ownerReply` (Map: `text`, `repliedAt`), `status` (`VISIBLE`, `HIDDEN` 🔒). Mọi ghi qua Edge Function `review`. Đánh giá sân: chỉ tạo khi đơn tương ứng `COMPLETED` và thuộc người viết. Đánh giá buổi vãng lai: `reviewId` = `{sessionId}_{uid}`, `targetType = DROP_IN`, `bookingId = null`, `completedAt` = `session.endAt`; chỉ tạo khi đăng ký `CHECKED_IN`, buổi đã kết thúc và trong 7 ngày kể từ `session.endAt`, người viết không phải chủ cơ sở (xem [R10](../../../specs/080-drop-in-session/research.md#r10-đánh-giá-buổi-chơi-fr-022-fr-023)).

### 4.8. `users/{uid}/favorites/{venueId}` — C

`venueSnapshot` (tên, ảnh, địa chỉ), `createdAt`. Yêu thích đồng thời là "theo dõi" để nhận khuyến mãi (nhóm 10). C và D chốt điều này trong clarify.

### 4.9. `dropInSessions/{id}` và `registrations/{uid}` — C

**Buổi:** `venueId`, `ownerId`, `districtId`, `courtIds`, `date`, `startAt`, `endAt`, `timeSlot` (String: `MORNING` 05:00–11:00, `NOON` 11:00–13:00, `AFTERNOON` 13:00–18:00, `EVENING` 18:00–23:00, theo giờ bắt đầu; D ghi qua `deriveSessionFields()`), `venueSnapshot` (Map: `name`, `address`, `districtName`, chụp lúc tạo/sửa buổi; D ghi qua `deriveSessionFields()`), `level`, `capacity`, `registeredCount` 🔒, `pricePerPerson` (Long), `status` (`OPEN`, `FULL` (server đổi theo `registeredCount`), `CANCELLED` (D hủy buổi), `COMPLETED` (cron của spec 081)), `note`, `waitlistNextTicket` 🔒 (Int, bắt đầu từ 1, chỉ tăng; số thứ tự cấp cho lượt chờ kế tiếp), `waitlistTickets` 🔒 (Array\<Int>, số vé của các lượt đang chờ, tăng dần, không có danh tính), `waitlistCount` 🔒 (Int, số lượt đang chờ).

**Đăng ký** (ID = `uid`; mọi trường 🔒, client chỉ đọc, ghi qua Edge Function): `userId` (String), `sessionId` (String), `venueId` (String), `sessionStartAt`, `sessionEndAt` (Timestamp, sao từ buổi), `partySize` (Int), `status` (`REGISTERED`, `WAITLISTED`, `CANCELLED`, `CHECKED_IN`), `paymentMethod` (`MOCK_PAY`, `AT_VENUE`), `paymentStatus` (`PAID`, `UNPAID`, `REFUNDED`), `pricePerPerson` (Long, giá chốt lúc đăng ký), `amount` (Long), `refundAmount` (Long?), `qrToken` (String?, `null` khi `CANCELLED`), `ticketCode` (String?, `DI-XXXXXXXX`, `null` khi `CANCELLED`), `requestId` (String), `lastAddRequestId` (String?), `cancelRequestId` (String?), `sessionChanged` (Boolean), `registeredAt` (Timestamp), `cancelledAt` (Timestamp?), `cancelledBy` (`USER`, `OWNER`, `SYSTEM`), `checkedInAt` (Timestamp?), `waitlistedAt` (Timestamp?), `waitlistTicket` (Int?, thứ tự trong hàng chờ), `promotedAt` (Timestamp?, lúc được đẩy từ hàng chờ lên), `waitlistEndReason` (String?: `LEFT`, `AUTO_LEFT_OVERLAP`, `CLOSED`, `SESSION_CANCELLED`; lý do rời hàng chờ mà không được nhận), `createdAt`, `updatedAt` (Timestamp). Lượt chờ dùng chung document đăng ký (`status = WAITLISTED`), giá được chốt lúc vào hàng chờ. Đăng ký, hủy và đẩy người từ hàng chờ lên đều chạy trong transaction trên document buổi (`registeredCount`).

### 4.10. `groups/{groupId}` — C

**Nhóm:** `name`, `nameKeywords` 🔒 (tiền tố từng từ, chữ thường, bỏ dấu), `description`, `avatarPath` (path trong bucket `group-avatars`, `null` thì dùng ảnh mặc định), `districtId`, `ownerId` 🔒, `memberCount` 🔒, `pendingRequestCount` 🔒, `visibility` (`PUBLIC`, `PRIVATE`), `status` 🔒 (`ACTIVE`, `LOCKED` (admin khóa, spec 120), `DELETED` (đang xóa dở)), `createdAt`, `updatedAt`. `groupId` = `requestId` của lần bấm "Tạo nhóm". Mọi ghi qua Edge Function `group-manage` (xem [spec 090 data-model](../../../specs/090-community-group/data-model.md)).

**Con:**
- `members/{uid}`: `userId`, `groupId` (cho truy vấn collection group "Nhóm của tôi"), `role` (`OWNER`, `ADMIN`, `MEMBER`; đúng một `OWNER`), `userSnapshot` 🔒 (`displayName`, `avatarPath`), `joinedAt`.
- `joinRequests/{uid}`: `userId`, `userSnapshot` 🔒, `wasRemoved` (từng bị mời ra), `requestId`, `createdAt`.
- `removals/{uid}`: `userId`, `removedBy`, `removedAt`. Có document này thì `join` nhóm công khai thành yêu cầu chờ duyệt.
- `posts/{postId}` (`postId` = `requestId` của lần bấm "Đăng"): `groupId`, `authorId`, `authorSnapshot` 🔒 (`null` khi người đăng xóa tài khoản), `authorDeleted` 🔒, `type` (`POST`, `EVENT`), `content`, `photoPaths` (0–4, bắt đầu bằng `{groupId}/{postId}/`), `eventTitle?`, `eventAt?`, `eventLocation?`, `expectedCount?` (chỉ để tham khảo), `attendeeCount` 🔒, `status` 🔒 (`VISIBLE`, `HIDDEN`), `hiddenBy` 🔒 (`GROUP`, `SYSTEM`), `hiddenByUid` 🔒, `editedAt` 🔒, `createdAt`, `updatedAt`. Bài `HIDDEN` bởi `SYSTEM` (admin, spec 120) thì nhóm không bỏ ẩn được.
- `posts/{postId}/attendees/{uid}`: `userId`, `groupId`, `postId`, `eventAt` (chép từ bài), `userSnapshot` 🔒, `joinedAt`.

### 4.11. `chats/{chatId}` — C

**Chat:** `type` 🔒 (`GROUP`, `DIRECT`), `memberIds` 🔒 (Array, dùng cho Rules và truy vấn `array-contains`; chat nhóm khớp đúng `groups/{groupId}/members`), `groupId?` 🔒 (chat nhóm), `ownerId?` 🔒 (chat riêng: chủ sân, cố định lúc tạo), `playerId?` 🔒 (chat riêng: người chơi mở chat), `venueId?` 🔒 (chat riêng: cơ sở được hỏi gần nhất), `venueSnapshot?` 🔒 (`name`, `photoPath` của cơ sở đó), `memberSnapshots?` 🔒 (chat riêng: uid → `{ displayName, avatarPath }`, `null` khi người đó xóa tài khoản), `lastMessage?` 🔒 (Map: `messageId`, `senderId`, `type` (`TEXT`, `IMAGE`), `preview` (≤ 100 ký tự đầu, hoặc "Tin nhắn đã được thu hồi"), `createdAt`), `unreadCounts` (Map uid → Int; `chat-send` tăng, chính người đó chỉ được ghi khóa của mình về 0), `status` 🔒 (`ACTIVE`, `READ_ONLY` (bên kia đã xóa tài khoản), `DELETED` (nhóm đã xóa)), `createdAt`, `updatedAt` (= `createdAt` của tin cuối; danh sách sắp `updatedAt desc`). ID: chat riêng `{uidNhỏ}_{uidLớn}`, chat nhóm `group_{groupId}`. Mọi ghi 🔒 qua Edge Function `chat-send`, `chat-action` (và hook của `group-manage`); xem [spec 091 data-model](../../../specs/091-chat/data-model.md).

- `participants/{uid}`: `userId`, `chatId` (cho truy vấn collection group), `userSnapshot` 🔒 (`displayName`, `avatarPath`; nguồn của `senderSnapshot`), `joinedAt` 🔒, `lastReadAt` (phải bằng `request.time`), `muted` (tắt thông báo cuộc này), `blockedOther` (chỉ chat riêng), `viewingUntil?` (đang mở cuộc này thì không gửi thông báo; ≤ `request.time` + 10 phút). Chính người đó ghi `lastReadAt`, `muted`, `blockedOther`, `viewingUntil`; còn lại 🔒.
- `messages/{messageId}` (`messageId` = `requestId` của lần bấm "Gửi"; mọi trường 🔒): `senderId`, `senderSnapshot?` (`displayName`, `avatarPath`; `null` khi người gửi xóa tài khoản), `senderDeleted`, `text` (tin chữ 1–1000 ký tự; tin ảnh: chú thích 0–1000), `imagePath?` (`{chatId}/{messageId}.{jpg,png,webp}` trong `chat-media`, một ảnh mỗi tin), `createdAt` (giờ server lúc commit), `status` (`NORMAL`, `RECALLED`, `HIDDEN` (admin ẩn, spec 120)), `recalledAt?`. Thu hồi trong 10 phút kể từ `createdAt`: `status = RECALLED`, `text = ""`, `imagePath = null`.

### 4.12. `reports/{reportId}` — D

`reporterId`, `targetType` (`POST`, `MESSAGE`, `REVIEW`, `VENUE`, `USER`, `GROUP`, `DROP_IN`), `targetPath` (đường dẫn document), `reason`, `detail`, `status` 🔒 (`OPEN`, `RESOLVED`, `DISMISSED`), `action` 🔒 (`NONE`, `HIDE_CONTENT`, `LOCK_USER`, `LOCK_VENUE`, `LOCK_GROUP`), `handledBy` 🔒, `handledAt` 🔒.

`HIDE_CONTENT`: bài nhóm ghi `hiddenBy = SYSTEM`, `hiddenByUid = null`; tin nhắn ghi `text = ""`. `LOCK_GROUP` ghi `groups/{id}.status = LOCKED`. Chủ nhóm không được xóa nhóm đang khóa; admin mở khóa qua `admin-manage-group` với `{ groupId, status: ACTIVE }` (hoặc khóa với `LOCKED`). Mọi thao tác xóa nhóm phải kiểm tra trạng thái trong transaction theo contract 090; function `group-manage` chưa có trong repo này.

Preview kiểm duyệt: admin có claim ADMIN, hồ sơ hiện tại vẫn ADMIN/ACTIVE và chưa yêu cầu xóa tài khoản được `get` từng document `groups/{id}/posts/{postId}` và `chats/{id}/messages/{messageId}`, kể cả HIDDEN. Quyền này không mở `list` hay ghi trực tiếp. Quyền đọc của thành viên nhóm/người tham gia chat thuộc contract 090/091 và chưa được triển khai qua khối preview này. Màn admin đọc nội dung từ `content`, `text`, `comment` và tên từ `authorSnapshot`/`senderSnapshot`.

Báo cáo bài đăng nhóm (spec 090, Edge Function `group-post`): `reportId` = `POST_{groupId}_{postId}_{uid}` (mỗi người báo một lần), `targetPath` = `groups/{groupId}/posts/{postId}`; `reason` dùng chung `SPAM`, `OFFENSIVE`, `SCAM`, `INAPPROPRIATE`, `OTHER`; `detail` ≤ 500 ký tự (bắt buộc khi `OTHER`).

Báo cáo tin nhắn (spec 091, Edge Function `chat-action`): `reportId` = `MESSAGE_{chatId}_{messageId}_{uid}` (mỗi người báo một lần), `targetType = MESSAGE`, `targetPath` = `chats/{chatId}/messages/{messageId}`; `reason`, `detail` như trên.

### 4.13. `users/{uid}/notifications/{id}` — D

`type`, `title`, `body`, `data` (Map: `bookingId`, `sessionId`, ...), `isRead`, `createdAt`. Client chỉ được sửa `isRead`.

Các `type` (đã chốt 13/10 theo yêu cầu của các spec nguồn; thêm loại mới phải cập nhật cả bảng này và spec 100):

| type | Phát sinh từ |
|---|---|
| `BOOKING_CONFIRMED`, `BOOKING_REJECTED`, `BOOKING_CANCELLED`, `BOOKING_REMINDER` | 04, 06, 11 (người chơi; `BOOKING_REJECTED` dùng cho cả chủ sân từ chối và quá hạn duyệt, nội dung ghi số tiền đã hoàn) |
| `BOOKING_NEW` | 05 (chủ sân nhận khi có đơn `PENDING` cần duyệt, kèm hạn duyệt) |
| `DROPIN_REGISTERED`, `DROPIN_SPOT_OPENED`, `DROPIN_CHANGED` | 08, 11 |
| `DROPIN_WAITLIST_CLOSED` | 08 (hàng chờ đóng mà chưa được nhận, hoặc buổi bị hủy khi đang chờ) |
| `PROMOTION` | 05, 11 (voucher của sân đang theo dõi) |
| `OWNER_APPROVED`, `OWNER_REJECTED`, `OWNER_REVOKED` | 12 |
| `REVIEW_REPLIED`, `REVIEW_NEW`, `REVIEW_REMINDER` | 07 (`REVIEW_NEW` cho chủ sân, `REVIEW_REMINDER` nhắc người chơi đánh giá) |
| `GROUP_ACTIVITY` | 09 (yêu cầu tham gia, được duyệt/từ chối, bị mời ra, sự kiện mới/sửa/xóa; `data.event` ghi loại cụ thể) |
| `CHAT_MESSAGE` | 09 |
| `SYSTEM` | 12 |

O2 thêm journal server-only `users/{uid}/ownerRevocationCommands/{requestId}`. Mỗi UUID là một lần gọi thu hồi, lưu `actorUid`, `reasonHash` và `createdAt` (Timestamp). Journal được ghi cùng role/inbox/job và được dọn khi xóa tài khoản.

D4 thêm journal server-only `dropInSessions/{sessionId}/notificationCommands/{requestId}` gồm `actorUid`, `fingerprint`, `result`, `createdAt`. Transaction giữ journal theo vòng đời session. Khi không đủ ngân sách ghi từng inbox trong transaction nguồn, ghi `notificationFanouts/{eventId}` với identity, family, actorUid, content, createdAt, state, cursor và pageCount, kèm các trang `recipients/{page}` (tối đa 100 UID). Mỗi transaction worker ghi inbox/job và tiến cursor cùng lúc. Trang snapshot được dọn sau 7 ngày kể từ khi hoàn tất. Thiết kế này mới triển khai cho D4.

Người dùng tự làm một thao tác (tự hủy đơn, tự hủy đăng ký vãng lai, tự vào hàng chờ) thì không nhận thông báo cho thao tác đó; app hiện kết quả ngay trên màn hình.

### 4.14. Tìm sân (020)

- `users/{uid}/searchHistory/{id}` lưu `keyword`, `districtId`, `priceMin`, `priceMax`, `date`, `startTime`, `endTime`, `amenityIds`, `sort`, `searchedAt`, `createdAt`, `updatedAt`. Giữ nguyên ngày tạo khi tìm lại.
- `districts/{id}` và `amenities/{id}` là danh mục dùng chung. Ẩn bằng `isActive = false` để giữ tham chiếu cũ. Xem [schema 020](../../../specs/020-court-search/data-model.md).

## 5. ID tất định

| Document | ID | Lý do |
|---|---|---|
| `searchHistory` | `sha256(canonicalKey)[0..20)` | Dùng 20 ký tự hex đầu để tìm lại cùng tổ hợp mà không tạo mục trùng |
| `slots` | `{courtId}_{yyyyMMdd}_{HHmm}` | Hai người đặt cùng slot tranh chấp đúng một document (constitution III) |
| `bookings` | `requestId` (UUID) | Bấm nhiều lần không tạo đơn trùng |
| `reviews` | `bookingId` / `{sessionId}_{uid}` | Mỗi đơn chỉ đánh giá một lần |
| `registrations` | `uid` | Mỗi người một đăng ký mỗi buổi |
| `favorites` | `venueId` | Không trùng |
| `chats` (riêng) | `{uidNhỏ}_{uidLớn}` | Không tạo hai hội thoại cho cùng một cặp |
| `chats` (nhóm) | `group_{groupId}` | Mỗi nhóm đúng một chat |
| `groups`, `posts` | `requestId` | Bấm nhiều lần không tạo nhóm/bài trùng |
| `messages` | `requestId` (UUID) | Gửi lại (mạng chập chờn) không tạo tin trùng |
| `members`, `joinRequests`, `removals`, `attendees`, `participants` | `uid` | Mỗi người một document mỗi nhóm/sự kiện |

## 6. Index dự kiến

Người phụ trách bổ sung vào `firestore.indexes.json` khi viết `plan.md`.

| Collection | Trường | Dùng cho |
|---|---|---|
| `venues` | [V1–V12 và pha chưa có giá](../../../specs/020-court-search/research.md#r8-index-cần-tạo) | Lọc ACTIVE theo tên, quận, giá và sắp xếp (020) |
| `venues` | Dùng chung index của 020 | 021 lọc theo vùng trên máy theo quyết định 18/11, không cần index riêng status + geohash. |
| `slots` | `venueId`, `date`, `status` | Lọc giờ trống cho khách và thành viên (020) |
| `slots` | `venueId`, `date`, `startTime` | Lưới khung giờ (04), lịch tổng hợp (11) |
| `bookings` | `userId`, `status`, `startAt` | Lịch của tôi (06) |
| `bookings` | `venueId`, `status`, `startAt` | Duyệt đơn, lịch chủ sân (11) |
| `bookings` | `status`, `approvalDeadline` | Quét đơn quá hạn duyệt (`booking-timeout`) |
| `bookings` | `status`, `endAt` | Chuyển `COMPLETED`/`NO_SHOW` (`complete-bookings`) |
| `reviews` | `venueId`, `status`, `createdAt desc` | Chi tiết sân (03) |
| `dropInSessions` | `status`, `startAt` | Danh sách không lọc (08) |
| `dropInSessions` | `status`, `districtId`, `startAt` | Lọc khu vực (08) |
| `dropInSessions` | `status`, `date`, `startAt` | Lọc ngày (08) |
| `dropInSessions` | `status`, `timeSlot`, `startAt` | Lọc khung giờ (08) |
| `dropInSessions` | `status`, `level`, `startAt` | Lọc trình độ (08) |
| `dropInSessions` | `status`, `startAt`, `pricePerPerson` | Lọc giá tối đa (08) |
| `chats` | `memberIds` (array-contains), `updatedAt desc` | Danh sách hội thoại (09) |
| `chats` | `memberIds` (array-contains), `ownerId`, `type`, `updatedAt desc` | "Tin nhắn khách hàng" của chủ sân (09) |
| `messages` (collection) | `createdAt desc` | Tải 30 tin mỗi trang (09, tự có) |
| `messages` (collection group) | `senderId` | Ẩn danh khi xóa tài khoản (09, 011) |
| `participants` (collection group) | `userId` | Ẩn danh khi xóa tài khoản, kiểm tra tắt thông báo (09, 011) |
| `groups` | `status`, `memberCount desc` | Danh sách nhóm không lọc (09) |
| `groups` | `status`, `districtId`, `memberCount desc` | Lọc khu vực (09) |
| `groups` | `status`, `nameKeywords` (array-contains), `memberCount desc` | Tìm nhóm theo tên (09) |
| `groups` | `status`, `nameKeywords` (array-contains), `districtId`, `memberCount desc` | Tên + khu vực (09) |
| `groups` | `ownerId`, `status` | Đếm giới hạn 5 nhóm mỗi chủ (09) |
| `members` (collection group) | `userId`, `joinedAt desc` | "Nhóm của tôi" (09) |
| `members` (collection) | `role`, `joinedAt` | Danh sách thành viên, chuyển quyền (09) |
| `posts` (collection) | `status`, `createdAt desc` | Bảng tin thành viên (09) |
| `posts` (collection) | `authorId`, `status`, `createdAt desc` | Bài bị ẩn của chính mình (09) |
| `posts` (collection group) | `authorId` | Ẩn danh khi xóa tài khoản (09, 011) |
| `attendees` (collection group) | `userId`, `groupId`, `eventAt` | Bỏ tham gia khi rời nhóm (09) |
| `joinRequests` (collection) | `createdAt` | Danh sách yêu cầu (09) |
| `joinRequests` (collection group) | `userId` | Hủy yêu cầu chờ duyệt khi xóa tài khoản (09, 011) |
| `reports` | `status`, `createdAt` | Hàng đợi xử lý (12) |
| `ownerApplications` | `status`, `submittedAt` | Hồ sơ chờ duyệt (12) |
| `districts` | `isActive`, `sortOrder` | Danh sách khu vực (011, 02) |
| `ownerApplications` | `uid`, `submittedAt desc` | Hồ sơ gần nhất của người dùng (011) |
| `accountDeletions` | `state`, `requestedAt` | `delete-account-sweeper` (011) |
| `bookings` | `userId`, `status` / `venueId`, `status` | Tác động khi xóa tài khoản (011); `venues.ownerId` là index đơn trường, tự có |
| `registrations` (collection group) | `userId`, `status` | Lượt vãng lai, lượt chờ của người xóa tài khoản (011) |
| `registrations` (collection group) | `userId`, `status`, `sessionStartAt` | Tab "Sắp tới" (08) |
| `registrations` (collection group) | `userId`, `sessionStartAt desc` | Tab "Đã qua" (08) |
| `registrations` (collection group) | `qrToken` | Check-in bằng QR (Edge Function của D) |
| `registrations` (collection group) | `ticketCode` | Check-in bằng mã vé (Edge Function của D) |
| `registrations` | `status`, `waitlistTicket` | Lấy người chờ kế tiếp theo thứ tự (081) |
| `dropInSessions` | `status`, `endAt` | `dropin-close` tìm buổi đã qua `endAt` để chuyển `COMPLETED` (081; bước đóng hàng chờ dùng index `status`, `startAt` sẵn có) |

## 7. Phân quyền (tóm tắt Security Rules)

Ký hiệu: R đọc, C tạo, U sửa, D xóa. "Chủ" = người sở hữu document. "Owner sân" = `request.auth.token.appRole == 'OWNER'` và `venues.ownerId == uid`. "Server" = Edge Function dùng service account.

| Collection | Người chơi | Owner sân | Admin | Server (Edge Functions) |
|---|---|---|---|---|
| `users` | R **của mình**, U của mình trừ 🔒; không C/D | như người chơi | R; khóa/mở khóa qua Edge Function `set-account-status` | Tạo document (`on-signup`), ghi 🔒 |
| `aiUsage`, `aiSearchCache`, `aiMetrics` | Không | Không | Không | Edge Function đọc/ghi, app lấy lượt qua USAGE |
| `districts`, `amenities` | R (khách hoặc đã khởi tạo) | như người chơi | R; ghi | — |
| `accountDeletions` | Không | Không | Không | Chỉ server (`delete-account`, `delete-account-sweeper`) |
| `ownerApplications` | C, R của mình; U khi `REJECTED` (nộp lại) | R của mình | R, duyệt qua Edge Function | Ghi 🔒 |
| `venues`, `courts`, `priceRules` | R cả khách khi cơ sở `ACTIVE` | CRUD cơ sở của mình (trừ 🔒) | R, khóa | Ghi 🔒 |
| `districts`, `amenities` | R cho khách và tài khoản đã khởi tạo | R | R/C/U, cấm xóa | — |
| `searchHistory` | Chỉ chủ tài khoản CRUD, cấm khách | Chỉ của mình | Chỉ của mình | Dọn khi xóa tài khoản |
| `slots` | R kể cả khách; C/U chỉ trong transaction đặt sân với `holdBy == uid` | C/D `BLOCKED` cho sân của mình | R | Dọn slot hết hạn |
| `bookings` | C `HOLD` của mình, R của mình, hủy qua Edge Function | R đơn sân mình, U duyệt/từ chối, check-in qua `checkin-booking` | R | Tính tiền, `EXPIRED`, `COMPLETED`, `NO_SHOW` |
| `recurringGroups` | R của mình | R nhóm thuộc sân mình | R | Ghi toàn bộ |
| `venues/*/vouchers`, `systemVouchers` | R voucher đang hiệu lực | CRUD voucher sân mình (qua Edge Function kiểm tra mã trùng) | CRUD `systemVouchers` | Ghi `usedCount`, `redemptions` |
| `reviews` | C qua Edge Function `review` (đơn `COMPLETED` hoặc lượt vãng lai `CHECKED_IN` đã kết thúc), U/D của mình | U `ownerReply` cho sân mình | U `status` | Cập nhật `ratingAvg` |
| `dropInSessions` | R (kể cả khách chưa đăng nhập) | CRUD buổi sân mình | R, khóa | Ghi `registeredCount` |
| `registrations` | R của mình (kể cả collection group theo `userId`) | R đăng ký của buổi mình | R | Ghi toàn bộ (mọi ghi qua Edge Function) |
| `groups` | Giới thiệu nhóm (`ACTIVE`, `LOCKED`) ai cũng R, kể cả khách; bảng tin, thành viên chỉ thành viên R; `joinRequests` R của mình; mọi ghi qua Edge Function | như người chơi | R để kiểm duyệt | Ghi toàn bộ (`group-manage`, `group-post`) |
| `chats` | Người trong cuộc R; chỉ ghi `unreadCounts.{mình} = 0` và `participants/{mình}` (`lastReadAt`, `muted`, `blockedOther`, `viewingUntil`); `messages` chỉ đọc, gửi/thu hồi/báo cáo qua Edge Function | như người chơi (R chat với khách của sân mình) | R để kiểm duyệt | Ghi toàn bộ (`chat-send`, `chat-action`) |
| `reports` | C | C | R, U | |
| `notifications` | R, U `isRead` của mình | như người chơi | Gửi SYSTEM qua Edge Function; client không C | C |

Mỗi dòng trên cần ít nhất một test Emulator "được phép" và một test "bị chặn".

## 8. Supabase Storage

Ảnh lưu trong Supabase Storage. Firestore chỉ lưu **path** của object (không lưu URL đầy đủ) để đổi bucket hay domain không phải sửa dữ liệu. Supabase nhận diện người dùng bằng Firebase ID token (Third-party Auth): `auth.jwt() ->> 'sub'` là Firebase `uid`, `auth.jwt() ->> 'appRole'` là vai trò.

| Bucket | Loại | Object | Ai được ghi | Ai được đọc | Phụ trách |
|---|---|---|---|---|---|
| `avatars` | public | `{uid}/avatar_{epochMillis}.jpg` | Chủ (`sub == uid`) và token có `appRole`; không cho `UPDATE` (mỗi lần đổi là object mới); `delete-account` xóa cả thư mục bằng service role | Mọi người | A |
| `venue-photos` | public | `{venueId}/{tên file}` | Owner sân (kiểm tra qua Edge Function `sign-upload`) | Mọi người | D |
| `review-photos` | public | `{reviewId}/{tên file}` | Người viết | Mọi người | C |
| `owner-docs` | **private** | `{uid}/{applicationId}/{tên file}` | Chủ | **Chỉ chủ và `appRole == ADMIN`**, qua signed URL hết hạn sau 5 phút | D |
| `group-avatars` | public | `{groupId}/avatar.{jpg,png,webp}` | Chủ nhóm, qua signed upload URL của Edge Function `group-manage` (không có policy ghi trực tiếp) | Mọi người | C |
| `group-media` | private | `{groupId}/{postId}/{n}.{ext}` | Thành viên, qua signed upload URL của Edge Function `group-media-url` | Thành viên, qua signed URL của `group-media-url` | C |
| `chat-media` | private | `{chatId}/{messageId}.{jpg,png,webp}` | Thành viên chat, qua signed upload URL của Edge Function `chat-media-url` (không có policy ghi trực tiếp) | Thành viên chat, qua signed URL của `chat-media-url` (1 giờ) | C |

- Chính sách RLS chỉ đọc được JWT, không đọc được Firestore. Quyền nào cần dữ liệu Firestore (owner của `venueId` nào, thành viên của `chatId` nào) thì app gọi Edge Function `sign-upload` hoặc `sign-download`; Edge Function kiểm tra Firestore rồi trả signed URL.
- Giới hạn: ảnh ≤ 2 MB, MIME `image/jpeg`, `image/png`, `image/webp` (đặt ở cấu hình bucket). Ảnh được nén ở client trước khi upload.
- Chính sách bucket viết trong `supabase/migrations/` và có test chạy trên Supabase local.
- Tổng dung lượng gói Free khoảng 1 GB: chỉ dùng ảnh demo nhỏ, ảnh sân ≤ 5 ảnh/cơ sở.

## 8a. Edge Functions dự kiến

| Function | Việc | Phụ trách |
|---|---|---|
| `on-signup` | App gọi sau khi tạo tài khoản và đồng ý điều khoản (Spark không có trigger Auth). Idempotent; tạo `users/{uid}` rồi gộp claim `role: "authenticated"`, `appRole: "PLAYER"` | A |
| `set-account-status` | Khóa/mở khóa: ghi `accountStatus` và cờ `disabled` của Firebase Auth | D |
| `delete-account` | `preview` (chỉ đọc, tác động của việc xóa) và `confirm` (chốt trong một transaction, rồi dọn dẹp idempotent) — xem mục 4.1 | A |
| `delete-account-sweeper` (pg_cron mỗi 5 phút) | Làm tiếp các `accountDeletions` chưa xong, lượt quét cuối sau 65 phút; header `x-cron-secret` | A |
| `sync-account-email` | Chép email đã xác minh trong token vào `users.email` sau khi đổi email | A |
| `ai-cache-cleanup` (022, cấu hình trong repo) | Dự kiến 00:30 giờ Việt Nam qua pg_cron, xóa bản ghi hết hạn theo lô 300. [Hướng dẫn và điều kiện triển khai](../../../specs/022-ai-court-search/validation.md) | A |
| `ai-search-parse` | AI Assistant: kiểm tra lượt dùng và cache, gọi LLM, kiểm tra JSON theo schema, trả bộ lọc (xem [AI-feature.md](../../proposal/AI-feature.md)) | A |
| `booking-payment-confirm`, `booking-payment-transfer` | Chốt đơn tại sân/miễn phí hoặc giữ chỗ 15 phút và tạo mã chuyển khoản | B |
| `sepay-webhook`, `booking-payment-simulate` | Đối soát theo mã và số tiền, chống lặp. Mô phỏng chỉ trong môi trường thử | B |
| `player-cancel-booking` | Hủy một đơn hoặc các buổi còn lại, nhả slot, hoàn lượt đủ điều kiện và lập khoản hoàn | B |
| `owner-cancel-booking`, `owner-reject-booking`, `owner-mark-refunded` | Hủy hoặc từ chối, lập khoản hoàn nếu đã trả. Xác nhận đã hoàn chỉ sau khi chuyển trả | D |
| `refund-report`, `refund-reminders` | Gửi phản ánh chưa nhận tiền và nhắc khoản hoàn quá hạn | B |
| `expire-holds` (pg_cron mỗi phút) | Chuyển đơn `HOLD` quá hạn sang `EXPIRED`, xóa slot | B |
| `booking-timeout` (pg_cron mỗi phút) | Đơn `PENDING` quá `approvalDeadline` → `REJECTED`, lập khoản hoàn `APPROVAL_TIMEOUT` nếu đã trả, xóa slot, gửi `BOOKING_REJECTED` | D |
| `complete-bookings` (pg_cron mỗi phút) | Đơn `CONFIRMED` đã qua giờ kết thúc: có `checkedInAt` → `COMPLETED` + `completedAt`; không có → `NO_SHOW` | B |
| `checkin-booking` | Chủ sân check-in đơn đặt sân bằng QR hoặc mã đặt sân: kiểm tra quyền, trạng thái, khung giờ cho phép; ghi `checkedInAt`, và `paymentStatus = PAID` khi chủ sân xác nhận đã thu tiền | D |
| `register-drop-in`, `cancel-drop-in` | Đăng ký/hủy, trả chỗ; vào/rời hàng chờ (081); hủy làm trả chỗ thì đẩy người chờ lên ngay trong cùng transaction | C |
| `dropin-close` (pg_cron mỗi phút) | Đóng hàng chờ lúc T−30 phút (lượt chờ còn lại → `waitlistEndReason = CLOSED`, gửi `DROPIN_WAITLIST_CLOSED`); chuyển buổi đã qua sang `COMPLETED`; header `x-cron-secret` | C |
| `_shared/dropin.ts` | Helper dùng chung cho 081, 112, `delete-account` (`deriveSessionFields`, `computeRefund`, `cancelRegistrationInTx`, `afterSpotsReleased`) | C |
| `group-manage` | Nhóm/CLB: `create`, `update`, `delete`, `join`, `cancelRequest`, `leave`, `approve`, `reject`, `setRole`, `transferOwner`, `remove`; cấp signed upload URL cho ảnh đại diện | C |
| `group-post` | Bài đăng nhóm: `create`, `update`, `delete`, `hide`, `unhide`, `attend`, `unattend`, `report` | C |
| `group-media-url` | Signed URL ảnh bài viết `group-media`: `upload`, `download`, `discard` | C |
| `chat-send` | Gửi tin chữ/ảnh (idempotent theo `messageId`): ghi `messages`, `lastMessage`, tăng `unreadCounts`, gửi `CHAT_MESSAGE` | C |
| `chat-action` | Chat: `openDirect` (mở/tạo chat riêng với chủ sân), `recall`, `report` | C |
| `chat-media-url` | Signed URL ảnh chat `chat-media`: `upload`, `download`, `discard` | C |
| `on-review-created` | Cập nhật `ratingAvg`, `ratingCount` | C |
| `review-owner-application` | Duyệt/từ chối chủ sân, gán `appRole=OWNER` | D |
| `sign-upload`, `sign-download` | Cấp signed URL cho bucket cần kiểm tra Firestore | D |
| `send-notification`, `booking-reminders` (pg_cron) | Ghi `notifications`, gửi FCM HTTP v1 | D |
| `daily-stats` (pg_cron mỗi đêm) | Cộng dồn `dailyStats`, `systemStats` | D |

## 9. Điểm cần chốt khi `/speckit-clarify`

| # | Câu hỏi | Người chốt |
|---|---|---|
| 1 | ~~Độ dài một slot: 30 hay 60 phút?~~ Đã chốt 10/10: Cố định **30 phút** toàn hệ thống | B, D |
| 2 | ~~Đơn có cần chủ sân duyệt không?~~ Đã chốt 12/10: Đơn qua `PENDING` chờ chủ sân duyệt trong 60 phút; quá hạn Server Cron Job tự động hủy và hoàn 100% ví (thỏa thuận 2.A) | B, D |
| 3 | ~~Chính sách hủy cụ thể~~ Đã chốt 12/10: Mốc 4 giờ cố định; hủy sớm hoàn 100%; hủy trễ mất cọc hoặc phạt 30% tiền trả đủ (hoàn 70%); quá giờ chuyển `NO_SHOW` khóa review (thỏa thuận 5.A) | B |
| 4 | "Sân yêu thích" và "sân đang theo dõi" có là một không? | C, D |
| 5 | ~~Có bật gói Blaze không?~~ Đã chốt 05/10: không dùng Blaze; Storage và Functions chuyển sang Supabase | Cả nhóm |
| 6 | Đã chốt 19/10 dùng `nameKeywords` (020 R6). | A |

## Quyết định mở thêm cơ sở — 2026-11-20

Hồ sơ bổ sung dùng purpose VENUE_ADDITION, độc lập với quyền OWNER/APPROVED. Hồ sơ cũ thiếu purpose thuộc OWNER_ONBOARDING. Duyệt tạo venues/{applicationId} một lần; từ chối/nộp lại không đổi tài khoản hoặc venue cũ. Không giới hạn số venue/hồ sơ.

Hợp đồng chi tiết: [owner-application-api.md](../../../specs/110-owner-onboarding/contracts/owner-application-api.md).

## Đồng bộ vận hành OWNER — 2026-11-21

Feature 111 priceRules và minPricePerHour được ghi cùng transaction sync-venue-price; client không ghi rule/aggregate trực tiếp. Không đổi collections/field schema. Feature 112 dùng owner-statistics-source projection bookings/slots với availability DTO cùng snapshot, không dailyStats; xem [contract hiện tại](../../../specs/112-owner-operations/contracts/owner-operations-boundaries.md). Check-in drop-in áp dụng [startAt - 30 phút, endAt) theo quyết định người dùng 2026-11-21, giữ enum OPEN/FULL/CANCELLED/COMPLETED và cơ chế 081.

Theo quyết định cùng ngày, courtCount là số court isActive=true, cho phép 0. owner-manage-court kiểm tra quyền/ownership/LOCKED, ghi court và tính lại bộ đếm trong một transaction; Rules chặn client ghi courts/courtCount. Số khai báo dương của hồ sơ vẫn ở venueDraft; venue mới duyệt chưa cấu hình sân có courtCount=0. Mutation kế tiếp sửa bộ đếm legacy từ collection thực; chưa chạy backfill trên hosted.

## Feature 100 — quyết định đã duyệt 23/11/2026

Nguồn quyết định: [backend-decision-package.md](../../../specs/100-notification/backend-decision-package.md), các ID D1, D2-W1, T1, C1, P1, S1 đã được người dùng duyệt. Bảng fields, kiểu, retention, lease, token mutation và giới hạn trong tài liệu đó là contract cho phần bổ sung này; không mở rộng sang các producer ngoài W1.

- `notificationDeliveries/{jobId}` và subcollection `tokens/{tokenHash}`: schema D1, server-only cả đọc lẫn ghi, kể cả Admin client. Inbox giữ đúng sáu field §4.13. Job tham chiếu inbox, không chứa raw token/body. Receipt ghi kết quả provider acceptance từng token, tối đa sáu attempt. Terminal giữ bảy ngày, xóa child trước parent; không TTL job pending. Enqueue cùng transaction source, đọc user ACTIVE/không xóa. Không backfill job cho inbox cũ hoặc inbox còn lại sau retention. Account deletion dọn toàn bộ receipt/job theo recipientUid trước final sweep.
- D2-W1: booking terminal dùng bookingId/type; waitlist dùng sessionId/uid/waitlistTicket/type; kết quả hồ sơ dùng applicationId/submittedAt/decision; SYSTEM dùng adminUid/requestId. UUID inbox hiện có được giữ. Các generation/outbox khác vẫn chưa có schema được duyệt.
- `users.fcmTokens`: T1 giữ Array<String>, owner mutation tối đa một token mới và một token bị gỡ; token mới không rỗng, dài tối đa 4096. Không đặt giới hạn số thiết bị. Removal-only tương thích legacy. Raw token chỉ ở Firebase SDK/profile, không local journal. `notification_device_prefs` chỉ có lastRegisteredUid/tokenHash/rotationRequired và installationId UUID, không phải credential. Logout cleanup best effort; đổi UID phải rotate trước registration, P1 chặn hiển thị sai UID nhưng không hứa chặn network traffic cũ.
- `chats/{chatId}/participants/{uid}/presence/{installationId}`: C1 có đúng `viewingUntil: Timestamp`; own UID và current chat member, không quá request.time + 10 phút. Lease 60 giây, renew 45 giây, leave chỉ xóa installation mình; server kiểm bất kỳ lease còn hạn thì suppress push cả tài khoản. Muted/viewing không ngăn tạo inbox. Field aggregate cũ giữ cho client legacy, không đảm bảo nhiều máy trên client cũ. Account/participant deletion phải dọn presence children.
- P1: data-only đúng hai String `recipientUid`, `notificationId`. Không notification block/title/body nguồn. Local notification generic “Bạn có thông báo mới”, PRIVATE/public generic, tap tải own inbox rồi recheck source. Sai UID hoặc không xác minh session thì bỏ hiển thị. OS force-stop/hạn chế nền có thể làm mất hoặc trễ push. S1 giữ create inbox hoàn toàn server-only, SYSTEM kiểm ADMIN claim và profile ACTIVE ADMIN hiện tại.
## Booking decisions approved 24/11/2026

User approved B1 (payment source will be supplied later) and B2 with the stated limits in specs/100-notification/booking-decision-package-2026-11-24.md. B1 authorizes the internal helper contract, not a replacement payment flow; actual HOLD-to-PENDING producer integration remains blocked. B2 authorizes one reminder per booking ID, invocation-local paginated CONFIRMED/startAt window, late catch-up only before start, data.reminderStartAt Timestamp, same-transaction recheck/enqueue, and delivery-time source/time recheck. After a reminder exists, reschedule does not generate a second inbox; stale push is skipped. No booking marker, collection or reschedule API is added. Full field/query/identity semantics are in the approved package; no deploy/live migration is authorized.
## Approved notification continuation, 24/11/2026

User explicitly approved D3, R1 and H1 in specs/100-notification/continuation-decisions-2026-11-24.md. D3 treats DROPIN_REGISTERED as the explicit confirmation exception to generic self-action exclusion: transaction identity sessionId/uid/requestId/type, deterministic inbox, no callback; join/leave waitlist/add-party/self-cancel stay silent. Stale reused request IDs with an existing event inbox are rejected before source writes. R1 adds reviews.notificationGeneration String UUID, server-only, renewed on recreate and retained on edit; legacy generation is assigned on first reply without backfill. REVIEW_NEW and first REVIEW_REPLIED enqueue in source transaction, actor excluded, data reviewId/venueId. H1 applies atomic message/inbox/job only to DIRECT chat, identity chatId/messageId/recipient/type; GROUP fanout remains unapproved. Use existing D1 job/receipts, C1 suppression and P1 payload. No outbox, group-size policy, deployment or live migration is approved. Full scope/limits are recorded in the decision package.

## Cập nhật notification ngày 26/11/2026

F1 bổ sung family `group` vào `notificationFanouts`, với groupId, audience, mode và cursor after cho quét theo document ID. Snapshot dùng 100 UID/trang, dọn trang sau 7 ngày và giữ marker. Journal server-only `groups/{groupId}/notificationCommands/{requestId}` ghi actor, fingerprint, kết quả và thời điểm.

P2 thêm `publishedAt` server-only cho voucher sân mới. Null đăng ký vào lịch phát, Timestamp chốt lần phát duy nhất cùng outbox family `promotion`. Voucher legacy thiếu field giữ nguyên. Worker đọc favorite, quyền tài khoản và các bộ đếm Feature 050 `usedCount` và `userUsage/{uid}.count`, tính cả lượt RESERVED/USED.

B1 ghi inbox/job cùng PENDING, slot và redemption trong checkout Feature 050. Giữ ID inbox `booking_new_{requestKey}` và một thông báo cho cả nhóm định kỳ theo bookingId của buổi sớm nhất.

### Cấu hình riêng cho 022

Đặt GEMINI_API_KEY, GEMINI_API_KEY_2 và GROQ_API_KEY theo nhà cung cấp được bật. CRON_SECRET của Edge Function phải trùng Vault cron_secret. Vault project_url trỏ tới Supabase. Không đưa giá trị secret vào mã nguồn hoặc ứng dụng.
