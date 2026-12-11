> Cập nhật 2026-12-05: yêu cầu mới dùng Gemini 3.5 Flash-Lite để trả lời hướng dẫn bằng RAG được đặc tả tại [rag-amendment.md](rag-amendment.md). Nội dung parser-only bên dưới là thiết kế gốc; phần mở rộng này thay giới hạn không sinh prose cho GUIDE, vẫn giữ JSON schema/budget/quyền nghiệp vụ.

# Implementation Plan: Trợ lý AI xuyên suốt SmashNow

**Branch**: `feature/023-ai-chatbot` | **Date**: 2026-12-05 | **Spec**: [spec.md](spec.md)

**Input**: Đặc tả 023 với 5 quyết định clarify đã chốt. Đây là thiết kế, chưa có mã thực thi hoặc kết quả nghiệm thu.

## Summary

Thêm icon trợ lý trên màn hình người chơi và màn hội thoại XML. Khách đọc hướng dẫn qua nút chọn; người đăng nhập được gửi câu tự do. AI chỉ phân loại/trích xuất nhu cầu thành JSON trong endpoint `ai-search-parse` hiện có, không viết lời đáp tự do hoặc đọc đơn. Kotlin dựng phản hồi từ mẫu đã duyệt và repository domain của 020/030/040/041/050/060. Nút đặt sân truyền cơ sở/sân con/ngày/giờ tới lưới 040, kiểm tra lại rồi chọn trước toàn khoảng; không tạo hold.

Lịch sử mã hóa cục bộ theo tài khoản, có xóa, không backup/đồng bộ. Server kiểm tra phạm vi, lượt, token và khóa; tối đa một lần sinh JSON mỗi câu, có tối đa một request chỉ đếm token trước đó. 022 giữ nguyên hành vi, hạn mức và chính sách fallback cũ.

## Technical Context

**Language/Version**: Kotlin tích hợp AGP 9.4.1, JVM 11 theo repo; TypeScript/Deno cho Edge Functions. Không nâng toolchain.

**Primary Dependencies**: Fragment/XML/ViewBinding, Navigation Safe Args, Material 3, Hilt 2.59.2, Coroutines/StateFlow, Firebase Auth/Firestore, supabase-kt 3.6.0, Ktor/serialization hiện có. Android Keystore, AES/GCM và AtomicFile của nền tảng; không thêm thư viện/module Gradle.

**Storage**: Firestore lưu bộ đếm/ledger yêu cầu/cache ý định ngắn hạn 023, không hội thoại server. Lịch sử tối đa 50 tin/tài khoản trong `noBackupFilesDir/assistant/`, mã hóa bằng khóa riêng theo tài khoản. Không Supabase DB nghiệp vụ; DataStore chỉ cho tùy chọn UI nếu cần.

**Testing**: JUnit4/MockK/coroutines-test/Turbine, Deno test với fake provider/Firestore, Rules Vitest trên Emulator, Supabase local cho integration; Espresso và thiết bị Android.

**Target Platform**: Android minSdk 29, compileSdk/targetSdk 37 hiện tại; điện thoại/w600dp, sáng/tối, tiếng Việt.

**Project Type**: Android mobile + mở rộng Edge Function hiện có, package `feature/assistant`.

**Performance Goals**: p95 phản hồi hoặc lỗi hữu ích ≤10 giây, dừng chờ ≤15 giây. Deadline chung; budget dự kiến gate/ledger 1,5 giây, count 2 giây, generation 5 giây, đọc dữ liệu/UI phần còn lại. Không cộng timeout vô hạn.

**Constraints**: 20 generation/người/ngày do người dùng chốt; khóa lạc đề 5 phút. Trần kỹ thuật khởi điểm: 4.096 input +384 output token/generation, 20.000 token/người/ngày, 200.000 token và 200 generation/toàn dịch vụ/ngày, 5 generation/phút và 10 tin tự do/phút/người. Trần nào chạm trước dừng AI; hướng dẫn cố định/thao tác app vẫn dùng được. Secrets/model/config chỉ ở server.

**Scale/Scope**: Bản đồ án, một hội thoại đang hoạt động mỗi tài khoản/thiết bị, không đồng bộ, agent tools, web search hoặc tự thực hiện giao dịch. Ma trận 44 ca là tiêu chí nghiệm thu, chưa chạy.

## Constitution Check

*Gate trước research và sau thiết kế: PASS về thiết kế theo các điều kiện dưới đây; chưa chứng nhận mã triển khai.*

| Nguyên tắc | Trước / sau thiết kế | Cách đáp ứng |
|---|---|---|
| I — MVVM/package | PASS / PASS | Fragment → VM → use case → repository. Chỉ import domain của feature khác; host qua core interface, không Firebase trong UI/VM. |
| II — Server security | PASS / PASS | requireUser xác minh JWT; uid từ token; counters/ledger client deny; JSON AI/mode không cấp quyền. |
| III — Booking integrity | PASS / PASS | Chỉ đọc/chọn trước; hold/confirm/cancel/payment theo transaction và state machine gốc. |
| IV — Tests | PASS / PASS | Budget/rules/concurrency, hồi quy 022, selection 040; fake/emulator/local cho tự động. |
| V — UI | PASS / PASS | XML/Material3, resource, 48dp, đủ trạng thái, không Compose. |
| VI — Privacy | PASS / PASS | Không PII/đơn/QR/chat riêng sang AI; local history theo uid, xóa/no-backup; dữ liệu demo giả. |
| VII — Simplicity/log | PASS / PASS | Không agent SDK, vector DB, module/thư viện mới; có AI log. |
| LLM constraint v1.2.0 | PASS / PASS | Count/generate chỉ trong ai-search-parse, JSON schema, mô hình nhỏ có gói miễn phí/no-card, không AI ghi nghiệp vụ. |

Không cần sửa constitution với thiết kế này: endpoint và đầu ra JSON giữ nguyên. Ghi nhận trước về việc phải sửa constitution được giải quyết bằng kiến trúc phù hợp. Nếu thêm endpoint LLM, văn bản sinh tự do hoặc dịch vụ trả phí sau này thì phải làm amendment riêng theo Governance; plan này không cho phép.

Release gate: `AI_CHAT_ENABLED=false` mặc định. Chỉ bật sau khi model/key cấu hình và xác minh free tier/no-card, countTokens, schema, bound output gồm thinking, usage metadata trên model thực tế. Không suy diễn model/key 022 còn chạy; không đọc/in secrets trong plan. Không bảo đảm trần thì giữ AI tắt, deterministic flow vẫn kiểm thử được.

## Project Structure

### Documentation (this feature)

```text
specs/023-ai-chatbot/
├── spec.md
├── plan.md
├── tasks.md
├── research.md
├── data-model.md
├── feasibility.md
├── clarification-review.md
├── quickstart.md
├── contracts/
│   ├── assistant-api.md
│   └── navigation-and-ui.md
└── checklists/requirements.md
```

`tasks.md` được tạo ở bước `speckit-tasks` sau plan; các checkbox là đầu việc chưa triển khai.

### Source Code (repository root; dự kiến, chưa tạo)

```text
app/src/main/java/com/example/booking_app/
├── core/assistant/                 # host visibility, navigator, typed request
├── feature/assistant/
│   ├── ui/                         # Fragment, VM, message/card adapters
│   ├── domain/                     # intents, session, orchestration, history interface
│   └── data/                       # Supabase, encrypted history, domain bridges
├── feature/booking/ui/             # courtId + apply selection once
└── core/di/                        # bindings
app/src/main/res/{layout,drawable,values,navigation,xml}/
app/src/test/java/com/example/booking_app/feature/{assistant,booking}/
app/src/androidTest/java/com/example/booking_app/feature/assistant/
supabase/functions/ai-search-parse/
├── assistant-handler.ts            # isolated action dispatch/guards
├── assistant-provider.ts           # count + one generation + usage
└── assistant-*.test.ts
supabase/functions/_shared/assistant-*.ts
firestore-tests/
```

**Structure Decision**: Một app/module. `CourtSearchRepository`, `BookingRepository`, `BookingManagementRepository` và domain contract hiện có là điểm tích hợp; bridge assistant chuyển domain models thành DTO, không tạo datasource Firebase riêng trong VM, không import data/UI xuyên feature.

## Phase 0 — Research decisions

[research.md](research.md) chốt endpoint JSON hiện có, đường execution 023 độc lập retry/fallback 022, phân biệt generation với count-only preflight, model capability gate, reservation transaction, domain reads và local history.

Ngưỡng kỹ thuật là cấu hình khởi điểm, không giả làm quyết định người dùng hoặc số liệu đã đo. Giá trị model/key/hạn mức thực của tài khoản là điều kiện runtime với trạng thái tắt an toàn được định nghĩa; không mặc định là đã kiểm tra thành công.

## Phase 1 — Architecture and flow

1. **Host**: Activity giữ icon kéo được trong vùng nội dung. Policy kết hợp phiên, quyền hiện tại và graph Player/Owner/Admin, ẩn tại auth/OTP/QR, giao dịch và chi tiết nhạy cảm. Dialog và route giữ ngăn xếp cùng trạng thái màn nguồn.
2. **Guest**: Chủ đề hướng dẫn trong resources/assets, không network AI; gửi tự do cần đăng nhập. Không endpoint AI anonymous hoặc tin installationId để cấp AI.
3. **Send**: UUID requestId, conversationId và epoch. Mọi tin tự do được server auth, kiểm tra rate/lock, canonicalize theo allowlist và phân loại chắc chắn; không gửi transcript hoặc phần chưa chắc an toàn sang provider. FAQ/off-topic/chip trả enum/mã mẫu không gọi provider. Client không thể bypass bằng cờ skipAI/mode.
4. **AI parse**: Khi cần, server cấp ngân sách transaction, count exact payload một lần, generation một lần, validate JSON; lỗi trả mã cố định. Quy tắc quyền/phạm vi không phụ thuộc model. Không văn bản ngoài JSON schema; GUIDE RAG có thể dùng answerText đã kiểm tra nguồn theo amendment.
5. **Orchestrate**: Use cases gọi domain repositories để tìm sân/tra lịch/estimate; Rules của data source kiểm tra quyền. ID chỉ từ dữ liệu thật có quyền, mơ hồ hỏi lại. Không gửi nghiệp vụ hoặc history riêng tư sang model. Bridge chỉ đọc, không gọi hold/cancel/payment/send.
6. **Render/action**: Mẫu có nguồn/phiên bản, ≤600 ký tự, ≤5 thẻ, ≤3 action. Sealed navigation, không URL tùy ý. Thẻ cũ revalidate khi bấm; 040 kiểm tra toàn khoảng, chọn trước đúng một lần.
7. **Lifecycle**: Epoch đổi khi clear/logout/mode switch, bỏ response cũ trước UI và ghi file. Lưu nguyên tử 50 tin mã hóa; không persist in-flight tasks/QR/secrets. Restore để tham khảo, không tự send. “Mới” tách context; xóa history không đổi quota server.
8. **Report bounds**: Dựa source 060, query uid + giờ bắt đầu, không coi tab là backend status. Thêm read contract date-range nếu cần; 50 đơn/trang, scan tối đa 200 buổi/10 giây mỗi lần tổng hợp. Quá trần đánh dấu partial/chỉ tổng phần tải. Khoảng tối đa 366 ngày, dài hơn hỏi chia nhỏ, không coi lạc đề. Long VND, không cộng nhóm/child trùng; thiếu phân bổ tiền ghi không xác định. Đây là trần đọc kỹ thuật cần test tương đương nguồn.

## Delivery slices and validation

1. Foundation, guest FAQ, local history/no-backup và host; fake parser/data để kiểm chứng back stack.
2. Typed booking action + courtId/window preselection trong 040; slot mất một phần, giá đổi, stale action.
3. Server scope guard, user/global budget, parser capability; regression 022, fake model trước mọi kiểm thử provider có chủ ý.
4. Tìm đa lượt + lịch/tổng hợp/chính sách; source equivalence, pagination, tiền định kỳ và hai tài khoản.
5. Quality gates, emulator/local, 44 ca và thiết bị sáng/tối/w600dp; ghi bằng chứng/AI log. Không tự deploy/push hoặc tạo giao dịch thật ở bước plan.

FR-001–006: host/FAQ/auth; FR-007–013: domain reads/actions/report; FR-014–018: no writes/privacy/history/epoch; FR-019–022, 026–033: guard/budgets; FR-023–025: navigation/preselection. SC-001–011 đối chiếu [quickstart.md](quickstart.md).

## Complexity Tracking

Không có ngoại lệ constitution. Ledger server cần cho idempotency và ngân sách đồng thời; file mã hóa 50 tin đáp ứng lưu cục bộ mà không thêm DB/thư viện. Không chọn agent SDK, vector DB, LLM answer generation hoặc backend search thứ hai vì không cần cho phạm vi 023.

### Rà soát thiết kế cuối

Đã sửa bốn rủi ro sau review: hỏi xung đột selection trước apply/consume; dùng typed task state thay transcript và canonicalization bảo vệ PII; fence/CAS chặn worker count tới muộn sau reclaim ngân sách; tính OFF_TOPIC từ model vào streak đúng một lần sau settlement. Read contract060 có index/pagination rõ và không fallback quét toàn bộ. Các tình huống này phải thành test ở bước tasks.

### Quyết định khắc phục sau analyze

- **C1**: bookingMode RECURRING và OPEN_RECURRING_BOOKING mở bookingRecurringConfigFragment với venueId sau kiểm tra hỗ trợ định kỳ thành công true. Không prefill cả chuỗi; người chơi tự cấu hình/xác nhận041. Bổ sung task/test riêng trong US2.
- **A1**: Coordinator quản lý currentRequestId/contextRevision bên cạnh uid/epoch/conversationId. Mọi stage parser/read/Flow/render/history/effect kiểm tra tuple hiện tại; revision đổi khi người chơi sửa nhu cầu. Không phụ thuộc riêng coroutine cancellation hoặc epoch. Quota server vẫn settle request cũ.
- **A2**: Effective enabled = envEnabled AND serverEnabled AND verifiedCapability. Caps=min(env,server,spec/plan). Model env phải trùng approvedModelId. Fail closed nếu doc/config lỗi; reserve/dispatch kiểm tra effectiveConfigVersion, đổi giữa count/dispatch thì bỏ generation, không retry. Generation đã dispatch không được hứa thu hồi.
- **A3**: TOTAL dùng quote LongVND của đúng court/toàn khoảng trước voucher, không lấy tiền cọc hoặc đổi/ceil sang threshold/giờ để kết luận. Lấy candidate020 không lọc per-hour cho TOTAL rồi đối chiếu quote040 có slot trống; cap vẫn đánh partial. HOUR giữ020. Giá vượt ngân sách sau revalidation không tự chọn sẵn.

### A4/A5 — Làm rõ bổ sung sau lần analyze thứ hai

- **A4**: Dùng payloadDigest + uid/requestId cho idempotency, semanticCacheKey riêng (không UUID/revision) cho intent cache trong cùng conversation/day/auth scope/knowledge/config. Cache chỉ chứa value intent/patch thành công, response được đóng envelope mới theo correlation và usage hiện tại. T008/T012/T015/T017 kiểm thử và triển khai lookup/envelope/index; vẫn giữ guard trước cache, count/generate0 và refresh business data sau hit.
- **A5**: Per-uid operation gate Singleton dùng chung giữa session coordinator và mọi history repository. Gate tuyến tính hóa commit file/key với clear/load/append và accepted epoch/revision transition; không chỉ kiểm tra tuple rồi chạy IO độc lập. T062/T063/T066–069/T074 bao phủ writer đang chạy, queued writer, hai instance, rollback/delete failure và clear retry. Clear pending chặn UI/submit, chỉ báo xong sau hoàn tất xóa và không còn writer cũ có thể phục hồi dữ liệu.

Các thay đổi làm rõ thiết kế đã có, không thêm endpoint/provider hoặc task ID mới; task count vẫn81, tất cả chưa thực hiện. Mục tiêu hiện tại là đóng ambiguity A4/A5, không tuyên bố cache/storage đã được viết hoặc đã qua test thực thi.
