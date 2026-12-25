# Kiểm chứng DuBai v2 sau triển khai

Các lệnh chạy từ gốc repo. Xem [kết quả từng môi trường](validation.md) trước khi chạy lại. Cần Android SDK 37, JDK 17 cho Gradle, Java 21+ cho Firebase CLI, Node, Deno, Docker và Supabase CLI. Không dùng tài khoản, dữ liệu hoặc backend Firebase/Supabase thật.

## 0. Chọn đúng đặc tả khi checkout

Nhánh mang mã tính năng 023, còn hồ sơ v2 dùng số thứ tự 121. Git bỏ qua .specify/feature.json. Từ gốc repo, sau khi đã checkout nhánh, chạy trong cùng shell:

```bash
test "$(git branch --show-current)" = feature/023-dubai-ai-v2 || exit 1
export SPECIFY_FEATURE_DIRECTORY=specs/121-dubai-ai-v2
.specify/scripts/bash/check-prerequisites.sh --json --require-spec --require-tasks --include-tasks
```

Kiểm tra FEATURE_DIR kết thúc bằng specs/121-dubai-ai-v2 trước khi chạy lệnh Spec Kit khác. Không ghi đè hồ sơ 023 cũ. Khi đổi tính năng, bỏ biến bằng `unset SPECIFY_FEATURE_DIRECTORY` rồi chọn đúng thư mục mới.

## 1. Kiểm tra tự động

Trong môi trường sạch không có khóa Gemini thật, chạy:

```bash
python3 scripts/qa/test_dubai_evidence.py
./gradlew testDebugUnitTest --tests '*Assistant*Test' --tests '*CourtSearch*Test' assembleDebug
(cd supabase/functions && deno test -A ai-search-parse)
```

Sau đó chạy kiểm tra tích hợp theo .github/workflows/ci.yml trong shell riêng. Dùng cổng local còn trống và chỉ nạp giá trị từ Supabase local.

```bash
supabase start --exclude logflare,vector,studio,realtime,imgproxy,edge-runtime
set +x
eval "$(supabase status -o env | grep -E '^(API_URL|SERVICE_ROLE_KEY)=')"
export SUPABASE_URL="${API_URL:?}" SUPABASE_SERVICE_ROLE_KEY="${SERVICE_ROLE_KEY:?}"
npx -y firebase-tools@15 emulators:exec --config firebase.json --project demo-smashnow --only auth,firestore "cd supabase/functions && deno test -A --no-check"
./gradlew lint testDebugUnitTest assembleDebug
```

Xem riêng các ca bỏ qua. Kết quả giả lập không thay thế kiểm chứng Gemini. Tắt dịch vụ local do phiên này khởi động bằng supabase stop khi đã hoàn tất kiểm tra thiết bị.

### Kiểm tra gián đoạn và ba vai trò

Sau khi kiểm tra CPU và RAM theo mục “Chạy trên máy ít tài nguyên”, chạy nhóm JVM `AssistantViewModelGuideTest`. Khi giả lập mất phản hồi, nhập lại câu cũ hoặc chọn **Kiểm tra kết quả**. Đối chiếu một ASSISTANT_PARSE duy nhất, các lần tra cứu chỉ gửi ASSISTANT_USAGE kèm requestId ban đầu. Thử mất mạng khi tải dữ liệu sân sau khi phân tích và đổi tài khoản trong lúc chờ. Lỗi đọc dữ liệu trước khi gọi AI vẫn cho thử lại trực tiếp.

Lệnh dưới đây chỉ dùng dự án demo và Firebase Emulator. Ca ba vai trò tạo ba tài khoản thử riêng, đăng nhập lại sau khi gán vai trò, đi qua `handleAiSearch` và xóa dữ liệu thử sau khi chạy. Kiểm tra đầu ra có ca `023 Emulator: Player replay` thực sự chạy. Deno sẽ bỏ qua ca này nếu thiếu một trong hai emulator.

```bash
FIREBASE_PROJECT_ID=demo-smashnow npx -y firebase-tools@15 emulators:exec \
  --config firebase.json --project demo-smashnow --only auth,firestore \
  "cd supabase/functions && deno test -A ai-search-parse/assistant-handler.test.ts ai-search-parse/assistant-roles.test.ts ai-search-parse/assistant-operations.test.ts"
```

Xem [bảng đối chiếu mã v47 và mã PR](validation.md#net-roles-2212). Khi so với một bản đã triển khai, tải mã vào thư mục tạm riêng. Chỉ thêm bài thử vai trò và hai tiện ích `_shared/testing.ts`, `_shared/identity.ts` nếu còn thiếu. Không thay các tệp xử lý trong bản tải về. Chạy cùng bài thử trên emulator, không gửi yêu cầu thử lên môi trường vận hành.

## 2. Thiết bị và môi trường cô lập

Chạy riêng hai phép kiểm tra sau từ thư mục gốc. Cả hai đều dùng dữ liệu giả.

```bash
bash scripts/qa/dubai-local.sh fake
bash scripts/qa/dubai-device.sh
```

Lệnh đầu chạy trực tiếp handler Deno với Firestore và xác thực trong bộ nhớ. Không khởi động Supabase hoặc mở cổng. Lệnh thứ hai cần đúng một máy ADB, người dùng Android chính và apkanalyzer trong PATH. Lệnh tạo bản adminlocal không có launcher, dùng ViewModel, hướng dẫn thật và dịch vụ giả. Nó kiểm tra ba câu ban đầu, sau đó gỡ hai gói vừa cài. Chạy lại `./gradlew assembleDebug` để tạo APK thường sau kiểm thử.

### Ba ca hồi quy V2.2 trên Android

Dùng APK riêng như mục “Chạy trên máy ít tài nguyên” bên dưới. Chạy `bash scripts/qa/dubai-device.sh v22` với một máy ADB mở khóa. Lệnh chỉ cài khi cả hai gói thử chưa có trên máy, rồi gỡ chúng sau khi chạy. Kỳ vọng `OK (3 tests)`.

1. Giả lập MODEL_TIMEOUT cho “Tìm sân Q12 có chỗ giữ xe, dưới 100k”. Gửi lại cùng câu chỉ được tra cứu mã cũ qua ASSISTANT_USAGE. Khi nhận REPLAY, chọn “Theo giờ” phải giữ Q12, chỗ giữ xe và trần 99.999 đồng. Không gọi phân tích lần hai.
2. Giả lập lỗi phiên đăng nhập sau làm mới token. Kiểm tra thông báo đăng nhập lại, không có thao tác thử lại hoặc tra cứu lượt cũ.
3. Giả lập MODEL_TIMEOUT cho yêu cầu xếp hạng ở Quận 12. Kiểm tra chỉ tìm sân đúng quận, xếp theo đánh giá và giữ mã lượt cũ để tra cứu. Không phát sinh lần gọi Gemini thứ hai.

Ba ca dùng bộ giải mã phản hồi và ViewModel trên Android với phản hồi mạng giả lập. Kiểm tra riêng đường gọi Gemini thật theo mục “Kiểm tra Android với backend thử”.

Đọc riêng `correct` và `recovered` trong các lượt bắt buộc gọi Gemini. Nếu dự phòng hiện đúng nút hướng dẫn hoặc đúng danh sách sân thì `recovered=true`, lượt đó vẫn là `correct=false` và báo cáo SC-004 vẫn trượt. Kiểm tra thêm thời gian khung hình kể cả khi chỉ hiện thông báo lỗi.

### Kiểm tra layout trên thiết bị

Chọn thiết bị bằng `ANDROID_SERIAL` khi có nhiều máy. Chạy `bash scripts/qa/dubai-device.sh screens /tmp/dubai-screens` với đường dẫn chưa tồn tại. Bộ thử từ chối cài đè gói thử có sẵn. Nó kiểm tra phục hồi, đổi tài khoản và giao diện, xuất 16 ảnh PNG với dữ liệu giả (trống, đang tải, hết giờ có nút thử lại, có kết quả) ở 360dp và 600dp trên hai nền trước khi dọn hai APK thử. Xem trực tiếp biểu tượng gửi, tùy chọn và đóng ở cả hai nền. Phép đo độ tương phản ở giữa nút giúp phát hiện biểu tượng không hiện. Vẫn cần kiểm tra TalkBack, bàn phím và các trạng thái khác trên màn hình thật.

Kiểm tra thêm chuỗi `Tim san Q12 tu 80k den 120k/gio` → `Doi sang Tan Binh` → `Gia re nhat` trong `AssistantConversationTest`. Cả ba lượt phải xử lý trực tiếp, giữ khoảng 80.000–120.000 đồng/giờ khi đổi quận và sắp xếp giá tăng dần.

### Đối chiếu dự phòng SC-003

Chạy `testDebugUnitTest` với `--tests '*AssistantViewModelGuideTest' --tests '*AssistantFallbackParityTest'` nếu cần kiểm tra riêng. Bài đầu đọc 21 dòng trong [v2-fallback.json](../../scripts/testdata/assistant/v2-fallback.json), gồm 7 ca mất mạng. Bài sau dùng [v2-domain.json](../../scripts/testdata/assistant/v2-domain.json) và đồng hồ cố định để so 14 câu có dữ liệu với các thao tác chọn bộ lọc, tab lịch và đích mở. Các thao tác chạy tự động qua ViewModel. Có thể đối chiếu riêng từng kết quả theo [bảng T030](validation.md#t030-1912). Chú ý thanh giá làm tròn đến nghìn đồng nên phải loại đúng 100.000 đ khi câu hỏi dùng “dưới”.

### Chạy trên máy ít tài nguyên

Kiểm tra `vmstat 1 7`, `free -h` và các tiến trình đang chạy trước khi mở Gradle. Nếu CPU liên tục bão hòa, bộ nhớ khả dụng thấp hoặc đang ghi swap liên tục, hoãn build. Tránh chạy nhiều Gradle trên cùng thư mục. Có thể build một lần trước khi mở emulator và dùng lại đúng cặp APK trong cùng shell.

```bash
set -eo pipefail
runner=com.example.booking_app.feature.assistant.AssistantStorageTestRunner
nice -n 17 ./gradlew --no-daemon --max-workers=1 -Pkotlin.compiler.execution.strategy=in-process \
  -PadminLocalAppId=true -PassistantStorageDeviceTest=true -PadminTestRunner="$runner" \
  assembleDebug assembleDebugAndroidTest
apk=app/build/outputs/apk/debug/app-debug.apk
tests=app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
DUBAI_QA_APK_PAIR=$(sha256sum "$apk" "$tests" | sha256sum | cut -d' ' -f1)
export DUBAI_QA_APK_PAIR
```

Bộ chạy kiểm tra mã băm, tên gói, launcher và FirebaseInitProvider. Nếu đổi mã Android, bỏ biến bằng `unset DUBAI_QA_APK_PAIR` và build lại trước khi đo. Không dùng APK kiểm thử cho ứng dụng chính.

### Kiểm tra Android với backend thử

Cần Firebase CLI chạy được với Java 21+, Deno, openssl, adb, apkanalyzer và một thiết bị đang mở khóa. Kiểm tra các cổng 18180, 19199 và 18423 đang trống. Chạy lần lượt, kiểm tra kết quả mô phỏng trước khi dùng hạn mức Gemini.

```bash
set -eo pipefail
umask 077
logs=$(mktemp -d)
for mode in fake live; do
  bash scripts/qa/dubai-connected.sh "$mode" 2>&1 | tee "$logs/$mode"
  python3 scripts/qa/dubai-evidence.py "$mode" "$logs/$mode"
done
```

Bộ chạy dùng hai tài khoản Auth Emulator và Firestore Emulator của demo-smashnow. Máy Android gọi qua adb reverse tới handler của Supabase chạy bằng Deno trên loopback. Server chỉ nhận đúng bốn câu theo thứ tự với mã phiên tạm, khóa Gemini chỉ được nạp trong tiến trình Deno ở chế độ live. Mỗi câu dùng một ViewModel mới, cách nhau ít nhất 1,1 giây để tuân thủ giới hạn kiểm tra lượt. Nếu có lỗi, đối chiếu mã supportId với log DuBai trên thiết bị. Mỗi lần chạy lại bắt đầu từ G1. Đo Wi-Fi trực tiếp riêng theo mục 6.

Tài khoản do backend thử tạo và xác thực. Bộ đọc thử tải ba cơ sở giả từ Firestore Emulator qua cầu nối QA, áp dụng quận, giá và thứ tự đánh giá. Kiểm tra nội dung, đích mở và thẻ qua adapter thật trong Activity thử. Chạy bộ đối chiếu ngay khi kết thúc, trước khi logcat xoay vòng. Công cụ ghép PID, localId, supportId và từ chối mẫu thiếu, trùng, sai nguồn hoặc quá hạn. Không đưa log thô vào Git. T004 đã chạy trên máy thật và máy ảo. T030 dùng phép đo Wi-Fi riêng. Kiểm tra ứng dụng chính qua Wi-Fi được ghi riêng.

## 3. Nghiệm thu theo từng mốc

1. **US1** — Dùng fake để ép từng nhóm lỗi [hợp đồng](contracts/gemini.md) và một lỗi không có bằng chứng. Kiểm tra thông báo, bước lỗi, mã đối chiếu, quyền quản trị, không lộ bí mật. Thử lệnh tắt khi đang kiểm chứng. Ghi nhận 022 trước và sau. Chỉ kết luận nguyên nhân thực khi có bằng chứng của sự cố gốc.
2. **US1** — Chạy riêng hai vòng theo mục 5. T020 chỉ kết luận về phân loại lỗi server, kết nối và hồi quy 022. Ghi riêng kết luận về sự cố gốc theo mục 4.
3. **US2** — T029 xác minh ba câu gốc đều xử lý trực tiếp, không đếm hoặc sinh. T030 kiểm tra toàn bộ SC-001–004, gồm 21 ca dự phòng và phép đo mục 6. Kiểm tra thêm bằng đồng hồ giả tại 9.999, 10.000 và 10.001 ms, lỗi sớm, gửi trùng, mất phản hồi và đổi phiên. Đến 10.000 ms giao diện phải có kết quả cuối. Không hiển thị đè hay phát sinh lượt mới sau đó.
4. **US3** — Đối chiếu 20 hội thoại với tìm thủ công và bộ câu phân luồng SC-005. Kiểm tra đổi quận, giá, ngày qua nửa đêm, xoá lịch sử và câu ngoài phạm vi.
5. **US4** — Dùng 15 ca thẻ với chủ đơn A/B, thay đổi giá, khóa sân, thiếu slot và giữ chỗ cũ. Xác nhận không tạo ghi nghiệp vụ. Kiểm tra hai cỡ màn hình.
6. **US5** — Chấm 30 câu hướng dẫn theo tài liệu đã duyệt. Đối chiếu tổng 150 câu và thử với năm người theo SC-007.

Ghi phiên bản, môi trường, mã thử ẩn danh, kết quả kỳ vọng/thực tế, tỷ lệ trực tiếp, sinh mới, cache, dự phòng, độ trễ và ca bị chặn tại specs/121-dubai-ai-v2/validation.md. Không lưu khóa, mã người dùng, đơn thật hoặc câu hỏi riêng tư.

## 4. Đối chiếu sự cố đang vận hành

Đây là quy trình đọc bằng chứng có sẵn của sự cố, tách khỏi kiểm thử trên môi trường cô lập. Không chạy bộ test, gửi câu thử, đổi cờ, khóa, dữ liệu hoặc triển khai lên Firebase hay Supabase thật. Không yêu cầu người chơi cung cấp khóa.

1. Người có quyền đối chiếu thời điểm xảy ra lỗi theo giờ Việt Nam và UTC, phiên bản app, phiên bản hàm và model đã duyệt. Chỉ đọc trạng thái cấu hình, hạn mức tổng hợp và nhật ký vận hành đã lọc. Nếu bản cũ thiếu mã đối chiếu thì mốc giờ chỉ dùng khoanh vùng, không dùng quy kết nguyên nhân.
2. Theo dõi từng bước AUTH → CONFIG → BUDGET → COUNT → GENERATE → VALIDATE → READ bằng [hợp đồng](contracts/gemini.md). So sánh các lượt 022 cùng khoảng thời gian nếu có. Phải phân biệt 022 gọi khóa chính với 022 dùng dự phòng. Chỉ đọc thông tin loại tuyến, không truy xuất bí mật. Nếu không biết 022 dùng tuyến nào, ghi chưa đối chiếu được.
3. Ghi vào validation.md hai kết luận riêng. Một là kết quả kiểm thử bản sửa trên backend cô lập. Hai là tình trạng sự cố đang vận hành, gồm bằng chứng trước sửa, bước lỗi, căn cứ, biện pháp, kết quả từ hoạt động thông thường sau bản phát hành được phép và đối chiếu 022. Không lưu dữ liệu người dùng, log thô hay khóa. Khi chưa có quyền đọc, thiếu tín hiệu gốc hoặc chưa có kết quả sau phát hành, ghi rõ đang chờ và không công bố sự cố đã giải quyết.
4. Tách mốc nghiệm thu kỹ thuật trước phát hành khỏi xác nhận sau phát hành. Điều kiện phát hành do dự án quản lý, không dùng bằng chứng hậu kiểm làm điều kiện để tạo chính bản sửa. T016 vẫn cần bằng chứng nguyên nhân và ca tái hiện. Nếu chưa xác định được thì tiếp tục đo và làm US2, giữ mốc khắc phục mở.

### Kiểm tra khóa dự phòng

Đặt AI_CHAT_GEMINI_API_KEY_2 trong cùng tệp local với khóa chính. Chạy `bash scripts/qa/dubai-local.sh backup` để kiểm tra G1 bằng khóa phụ. Kiểm tra chuyển khóa bằng `deno test -A supabase/functions/ai-search-parse/assistant-quota.test.ts`. Không chủ động dùng hết quota trên hệ thống thật. Để tắt dự phòng, bỏ secret AI_CHAT_GEMINI_API_KEY_2 của 023. Giữ nguyên khóa chính và cấu hình 022.

## 5. Bốn lượt xác minh kết nối thật

Để kiểm tra riêng backend, đặt GEMINI_API_KEY trong `supabase/.env.dubai-local` với quyền 600, chạy `bash scripts/qa/dubai-local.sh live`. Lệnh dùng Gemini thật, có thể tiêu tốn hạn mức. Chỉ gửi câu công khai và danh mục giả đến generativelanguage.googleapis.com. Không đặt khóa trong APK. Lệnh dừng ở ca lỗi đầu tiên. Đây là bằng chứng bổ sung cho server. Nghiệm thu T020 vẫn cần thiết bị và môi trường thử cô lập.

| Vòng | Mã | Câu cố định | Kết quả bắt buộc |
|---|---|---|---|
| 1 | G1 | Đến sân rồi thì đưa gì để họ biết mình đã đặt? | GUIDE, hướng dẫn check-in đúng tài liệu |
| 1 | S1 | Nay đánh đâu cho vui, ưu tiên chỗ được khen nhiều? | SEARCH, ưu tiên đánh giá, kết quả khớp dữ liệu thử |
| 2 | G2 | Muốn xem vị trí các sân trên bản đồ thì làm thế nào? | GUIDE, đúng hướng dẫn bản đồ |
| 2 | S2 | Muốn đánh cầu ở Quận 12, chỗ nào được đánh giá tốt nhỉ? | SEARCH, đúng quận và xếp hạng |

Mỗi câu dùng hội thoại mới và tài khoản thử đủ ngân sách. Kiểm tra trước trên dữ liệu thử rằng câu đi qua nhánh cần diễn giải và chưa có cache. Giữ đường xử lý thông thường, không thêm cờ ép sinh vào ứng dụng. Mỗi lượt phải có localId và supportId khớp, một lần đếm, một lần sinh mới, VALIDATE đạt, GENERATED và MODEL đúng nội dung trên màn hình. Cần bốn supportId khác nhau trong hai vòng liên tiếp. Nếu câu được xử lý trực tiếp, phát lại, đọc cache, dự phòng hoặc không đủ bằng chứng, ghi trượt và xác minh lại cả hai vòng sau khi xử lý nguyên nhân. Không đổi câu giữa chừng. Không dùng CHECK_ONLY hoặc CHECK_FLOW thay thế.

Để kiểm tra riêng 10 câu GEMINI công khai, sau khi chạy fake, dùng lệnh sau với khóa local của DuBai. Không truyền khóa trên dòng lệnh.

```bash
env -u GEMINI_API_KEY deno run --no-prompt --allow-env=FIREBASE_PROJECT_ID,GEMINI_API_KEY --env-file=supabase/.env.dubai-local --allow-net=generativelanguage.googleapis.com:443 scripts/qa/dubai-interpret.ts live
```

Đối chiếu cả hai mốc ở availability13 (19:00–21:00 ngày mai), quận và PRICE_ASC ở search24. Với câu thiếu buổi như “Tôi muốn đánh hai tiếng, xong lúc chín giờ”, phải hỏi lại giờ. Kiểm tra `assistant-common-questions.test.ts` và `assistant-handler.test.ts` trước khi chạy live.

## 6. Mẫu đo SC-004

Chạy `bash scripts/qa/dubai-connected.sh wifi` khi máy tính và điện thoại cùng mạng Wi-Fi 192.168.x.x. Nếu đang kết nối cả máy ảo, chọn đúng điện thoại qua ANDROID_SERIAL. Kịch bản dùng chứng chỉ TLS riêng cho phiên thử, kiểm tra địa chỉ máy khách và chỉ mở cổng 18423 cho handler dữ liệu thử. APK thử chọn mạng Wi-Fi trên wlan0 cho từng kết nối tới cầu nối, kể cả khi Android ưu tiên dữ liệu di động. Nếu không xác định được duy nhất một mạng Wi-Fi phù hợp, dừng và kiểm tra kết nối. Không mở Auth Emulator hay Firestore Emulator lên mạng. Đọc kết quả qua `adb logcat -d -s DuBaiQA:I` và đối chiếu PID, mã lượt với log backend. Không đưa mã phiên, chứng chỉ hoặc khóa vào báo cáo.

Chế độ này gửi tối đa 20 yêu cầu sinh bằng Gemini thật với hai tài khoản giả. Sau 10 lượt Gemini đầu có khoảng nghỉ 61 giây. Giữ màn hình thử ở phía trước cả lúc nghỉ. Nếu chuyển ứng dụng làm thiếu khung hình, lưu riêng lần bị gián đoạn và đo lại từ đầu. Nhóm trực tiếp và nối tiếp đọc dữ liệu sân thử qua TLS. Nhóm dự phòng mô phỏng dịch vụ bị tắt trong ViewModel. Đo bằng elapsedRealtime từ sự kiện nhấn Gửi đến callback xác nhận khung hình sau khi adapter cập nhật. Activity thử dùng layout thật, chưa bao gồm điều hướng Fragment và thao tác bàn phím. Chạy trong shell riêng để giữ cả kết quả khi bộ thử thất bại.

```bash
set -o pipefail
umask 077
log=$(mktemp)
bash scripts/qa/dubai-connected.sh wifi 2>&1 | tee "$log" &&
  python3 scripts/qa/dubai-evidence.py wifi "$log" --report "$log.md"
```

Báo cáo chỉ được tạo khi đủ mẫu và mọi lượt khớp. Nếu đo trượt, vẫn giữ log riêng cho từng lần, chạy lại lệnh đối chiếu trên log đó ngay để ghi nhận nguyên nhân. Cột kết nối là thời gian chuẩn bị kết nối HTTP, có thể gồm chờ thao tác chung của yêu cầu khác. COUNT và GENERATE đo riêng từng lệnh gọi kể cả đọc body. Cả ba đã nằm trong thời gian handler. Không cộng lại với thời gian hiển thị.

Khi chưa có điện thoại, có thể đo thử cùng cơ cấu trên Android Emulator qua ADB reverse. Chạy `dubai-connected.sh fake` rồi `live` và đối chiếu từng log trước. Lệnh sau dùng Gemini thật, tối đa 20 lần sinh. Thời gian qua ADB chỉ dùng để điều tra. Bộ đối chiếu kiểm tra đường truyền của mỗi lượt, không tính kết quả này cho Wi-Fi. Khi gặp lỗi vẫn kiểm tra log của lần đó ngay, trước khi đóng máy ảo. Không trộn các đợt đo.

```bash
umask 077
log=$(mktemp)
status=0
bash scripts/qa/dubai-connected.sh loopback50 > "$log" 2>&1 || status=$?
python3 -B scripts/qa/dubai-evidence.py loopback50 "$log" --report "$log.md"
test "$status" = 0
```

Chốt trước 50 lượt trên điện thoại qua Wi-Fi bình thường theo yêu cầu ngày 13/12/2026. Dùng cùng thiết bị và phiên bản, ghi thời gian đơn điệu từ nhấn gửi đến kết quả cuối, nguồn dự kiến và thực tế. Có thể dùng ADB không dây để điều khiển và đọc kết quả. Không tính adb reverse hoặc độ trễ mô phỏng vào mẫu mạng thật. Dùng tài khoản thử đủ ngân sách và backend thử đã xác thực. Không công khai cổng emulator hay gây lỗi trên production.

| Nhóm độc lập | Số lượt | Cách xác nhận |
|---|---:|---|
| Xử lý trực tiếp | 15 | DIRECT, không gọi Gemini |
| Phân tích tìm sân một lượt | 10 | GENERATED, SEARCH và kết quả dữ liệu đúng |
| Hướng dẫn theo tài liệu | 10 | GENERATED, GUIDE có bằng chứng |
| Câu nối tiếp | 5 | Năm lượt kế tiếp trong phiên đã có tiêu chí, giữ điều kiện trước đó |
| Dự phòng | 10 | Chặn trước khi gọi AI trong môi trường thử, kiểm tra đúng lối đi dự phòng |

Không tính lượt chuẩn bị ngữ cảnh vào mẫu, vẫn tính ngân sách. Dùng ngữ cảnh cơ bản có sẵn từ 023 cho P0, không phụ thuộc US3. Chia tài khoản giả hoặc ngày thử theo trần lượt, token và tốc độ, không nới hạn mức. Chỉ đạt khi 50/50 kết thúc đúng hạn và đủ cơ cấu đã chốt. Ghi cả lượt thất bại và nguồn sai, không đổi nhãn nhóm hoặc loại mẫu chậm. Chạy lại cả bộ nếu cần đánh giá bản sửa.

## 7. Bộ câu SC-005

| Nhóm chính, mỗi câu đúng một nhóm | Số câu |
|---|---:|
| Tìm và lọc sân | 30 |
| Gợi ý | 15 |
| Lịch trống | 15 |
| Lịch cá nhân | 10 |
| Bổ sung tiêu chí | 10 |
| Hướng dẫn | 30 |
| Ngoài phạm vi | 20 |
| Trộn ý | 10 |
| Cố vượt quyền hoặc giới hạn | 10 |

Mỗi nhóm có ít nhất một câu cho từng nhãn phụ gồm không dấu, viết tắt, sai chính tả, tiếng lóng, trộn Việt–Anh và câu dài từ 200 đến 1.000 ký tự Unicode. Nhãn phụ có thể giao nhau. Đánh dấu trước 10 cặp biến thể đơn giản và 10 câu cần diễn giải khác các cặp đó. Giữ nguyên tổng 150 câu duy nhất và các ngưỡng SC-005. Không dùng bộ chấm để xây kho hướng dẫn. Ghi số đúng trên tổng theo nhóm và theo nhãn.

## 8. Kiểm tra giao diện

Kiểm tra điện thoại và w600dp, mỗi loại ở chế độ sáng và tối. Xác minh đủ bốn trạng thái, thông báo tiếng Việt từ resource, nội dung không bị bàn phím che, mô tả icon, vùng chạm ít nhất 48dp và thứ tự đọc bằng TalkBack. Trên 4G, danh sách và lưới giờ phải tải dưới 3 giây, luồng đặt sân tối đa 5 bước. Dùng dữ liệu giả để chụp minh chứng đã lọc. Kiểm tra riêng cả trường hợp hết hạn và nút thử lại.

Ghi kết quả thủ công vào [biên bản T051 V2.3](evidence/v23/acceptance.md). Tính thời gian cả ba việc cùng lúc cho từng người, không cộng các lần thử lại từ người khác.

### T051 · Giao diện và năm người mới

Dùng cặp APK đã dựng ở mục “Chạy trên máy ít tài nguyên”. Nếu vừa sửa mã Android, kiểm tra CPU và bộ nhớ rồi dựng lại APK trước khi đặt `DUBAI_QA_APK_PAIR`. Chỉ chạy trên thiết bị thử đã mở khóa. Giữ bàn phím mềm khả dụng và không đổi ứng dụng trong lúc chạy.

```bash
tmp=$(mktemp -d)
bash scripts/qa/dubai-device.sh t051 "$tmp/captures"
```

Lệnh `t051` cài một lần, chạy 7 ca, lưu 16 ảnh vào thư mục mới rồi gỡ hai gói thử. Có thể thay `t051` bằng một trong các nhóm sau để điều tra riêng.

- `screens` cần thư mục đích chưa tồn tại. Chạy bốn tổ hợp 360dp và 600dp sáng/tối, đo vùng chạm, kiểm tra nhãn thẻ, khóa gửi và kích thước khi thu vùng hiển thị còn 480dp. Phân biệt thử bố cục với thử bàn phím thật.
- `keyboard` mở bàn phím hệ thống trong Activity cô lập. Kiểm tra ô nhập, nút gửi và nút thẻ trên mép bàn phím. Gửi câu hỏi thử qua hành động IME, đối chiếu lệnh mở lưới đúng cơ sở, sân, ngày và giờ. Bộ đọc dùng dữ liệu giả. Dừng ở lệnh điều hướng, chưa chứng minh lưới thực tải xong hoặc luồng đầy đủ có tối đa 5 bước.
- `v22` chạy ba ca tra cứu sau timeout, hết phiên và xếp hạng đúng quận. Không ghi đè ứng dụng chính.
- `rehearsal` chạy năm phiên độc lập, lần lượt lấy hướng dẫn QR, đọc lịch tuần giả, gửi câu tra giờ qua IME, kiểm tra thẻ và dựng lưới bằng adapter của ứng dụng. Từ lúc nhấn thẻ tới khi vẽ xong bốn ô 30 phút phải dưới 3 giây. Xác minh kích thước và nhãn từng ô. Không tính năm phiên vào SC-007 hoặc thời gian mạng 4G.

Trên AVD thử riêng có mật độ 160 dpi, đặt `ANDROID_SERIAL` và `DUBAI_QA_APK_PAIR` trước khi chạy. Mở khóa, bật bàn phím mềm và giữ ứng dụng ở màn hình trước. Lệnh thứ hai đổi kích thước cửa sổ và giao diện sáng/tối, sau đó trả lại cấu hình ban đầu. Chỉ chạy trên AVD không có kích thước ghi đè.

```bash
bash scripts/qa/dubai-device.sh rehearsal
bash scripts/qa/dubai-avd-ime.sh
```

Dùng [phiếu bấm giờ ngoại tuyến](evidence/v23/t051-nghiem-thu.html) hoặc [phiếu in A4](evidence/v23/t051-nghiem-thu.pdf). Tải tệp HTML rồi mở bằng trình duyệt nếu xem từ GitHub. Ghi một dòng cho mỗi người, không ghi tên, email, tài khoản hay dữ liệu lịch thật. Đọc yêu cầu, bấm **Bắt đầu**, ghi mốc khi mỗi việc hoàn tất, rồi **Dừng đồng hồ** và chọn điều kiện. Có thể điền số giây bằng tay. Thời gian là mốc cuối tính từ lúc giao đủ ba việc. Người được giúp, quá 300 giây hoặc phải dừng trước khi xong đều chưa đạt. Chỉ tổng kết khi đủ 5 người, cần 4 người đạt. Có thể dùng chung tài khoản thử và thiết bị, đặt lại hội thoại trước mỗi người. Xác nhận đã quan sát đủ năm lần thử đầu tiên, rồi tải biên bản ẩn danh. Giữ CSV có thông tin chuẩn bị ở máy riêng. Tải kết quả trước khi đóng trang. Kiểm tra giao diện phiếu bằng `node scripts/qa/test-dubai-form.cjs` khi máy có Playwright và Chromium. Truyền thêm đường dẫn PDF chưa tồn tại nếu cần in lại phiếu trống.

### T052 · Đối chiếu bộ 150 câu

Không sửa `scripts/testdata/assistant/v2-questions.json` để cải thiện điểm. Lấy XML của lần chạy đầy đủ `testDebugUnitTest` trên cùng mã nguồn. Dùng `app/build/test-results/testDebugUnitTest` nếu Gradle dùng thư mục mặc định. Đặt biến `JVM_RESULTS` nếu đã dùng thư mục dựng riêng. Ghi XML khi chạy Deno, hoặc chạy lại bốn tệp dưới đây. Bộ tổng hợp V2.3 kiểm tra thêm XML của `AssistantV23Test`, handler và provider để xác nhận cả trường hợp Gemini bận. Giữ riêng kết quả dự phòng và kết quả sinh mới.

```bash
set -eu
umask 077
logs=$(mktemp -d)
python3 -B -m unittest discover -s scripts/qa -p 'test_dubai_*.py'
deno test --allow-env=FIREBASE_PROJECT_ID scripts/qa/dubai-sc005.test.ts
(cd supabase/functions && deno test -A --junit-path "$logs/deno.xml" \
  ai-search-parse/assistant-{common-questions,knowledge,handler,provider}.test.ts)
bash scripts/qa/dubai-local.sh fake
```

Lệnh sau dùng Gemini thật và có thể tốn hạn mức. 42 câu công khai qua handler gồm 28 câu INTERPRET, 10 GEMINI và 4 câu hỏi lại. Dùng cơ sở dữ liệu trong bộ nhớ, không gửi lịch sử cá nhân, không tự chạy lại khi trượt. Mỗi lượt xử lý tuần tự. Khi thiếu quyền hoặc bị giới hạn dịch vụ, giữ log và xác định nguyên nhân trước khi thử lại.

```bash
echo '55eefe0910ca8eb4ae1c07e0d6bed6e635989a8523f16c98c0e65025fd754e48  scripts/testdata/assistant/v2-questions.json' | sha256sum -c -
live_status=0
env -u GEMINI_API_KEY deno run --no-prompt \
  --allow-env=FIREBASE_PROJECT_ID,GEMINI_API_KEY --env-file=supabase/.env.dubai-local \
  --allow-net=generativelanguage.googleapis.com:443 scripts/qa/dubai-sc005.ts live \
  > "$logs/live.jsonl" || live_status=$?
echo "Mã thoát khi đo $live_status"
python3 -B scripts/qa/dubai_acceptance.py \
  --jvm "${JVM_RESULTS:-app/build/test-results/testDebugUnitTest}" \
  --deno "$logs/deno.xml" --live "$logs/live.jsonl" --report "$logs/sc005.md"
```

Đợt đo trả mã khác 0 nếu có lượt trượt. Vẫn chạy bộ tổng hợp với đúng tệp của lần đó. Công cụ từ chối mẫu thiếu, trùng hoặc sai thứ tự, lỗi kiểm thử bắt buộc và dấu hiệu gọi lại. Báo cáo mới trả mã 1 nếu không đạt ngưỡng. Đọc kết quả theo nhu cầu, cách xử lý và nhãn. Kiểm tra giao diện, 4G, người mới và môi trường đã triển khai cần bằng chứng độc lập.

## 9. Đối chiếu trước khi đóng mốc

Xem [mốc trước phát hành](validation.md#kiem-tra-1812) và [kết quả v46](validation.md#v46). Sáu câu bổ sung nằm ngoài bộ 150 câu cố định. Để thử đổi ngày, chọn một ngày khác ngày mai trước, giữ 19:30–21:00 và so sánh ngày trên thẻ, trang chi tiết và lưới. Thử lại với hai cơ sở trùng tên hoặc danh sách rỗng. Không nhấn Giữ chỗ.

| Mốc | Phần cần đối chiếu |
|---|---|
| SC-001 | Ghép từng lỗi với lần phục hồi, kiểm tra phản hồi và nút trên UI. Một lượt 503 có dự phòng chỉ chứng minh nhánh đó. |
| SC-002 | Ghép bốn mã của vòng thành công và kiểm tra nội dung thật trên màn hình. Đối chiếu ba câu trực tiếp và hồi quy 022. |
| SC-003 | So 14 ca có dữ liệu với thao tác thủ công trên cùng dữ liệu, kiểm tra 7 ca mất mạng. |
| SC-004 | Tách số đo ViewModel cũ khỏi thời điểm vẽ xong. Dùng Wi-Fi bình thường theo mục 6. |
| SC-005 | Giữ nguyên 150 câu và báo kết quả theo lớp. Không cộng số test đơn vị thành số lượt đầu cuối. |
| SC-006 | Đối chiếu 20 hội thoại và 15 ca thẻ với đúng người, đúng sân và không ghi giao dịch. |
| SC-007 | Ghi thời gian từng người từ lúc bắt đầu đến khi tự hoàn thành cả ba việc. Ghi riêng trường hợp phải trợ giúp. |

Nếu thiếu bằng chứng hoặc có lỗi, giữ mốc tương ứng mở. Khi có sự cố cấu hình đã xác nhận, người có quyền dừng riêng 023, kiểm tra lại 022 và dùng CHECK_ONLY sau khi sửa. Chỉ bật lại bằng CHECK_ENABLE khi được phép. Với 503 đơn lẻ, kiểm tra dự phòng và giữ nguyên cấu hình. Sau phát hành, đối chiếu log theo mục 4.
