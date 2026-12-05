# Rà soát Spec Kit 023 sau remediation

**Ngày**: 2026-12-05 · **Branch**: `feature/023-ai-chatbot`

**Phạm vi**: Người dùng đã cho phép sửa 4 phát hiện ban đầu và commit phần tài liệu; sau lần analyze tiếp theo tiếp tục cho phép xử lý A4/A5 trong tài liệu. Đây là kết quả đối chiếu thiết kế/spec/tasks sau sửa, không phải test ứng dụng hoặc provider thật. Không thay đổi source thực thi, constitution hoặc 5 câu trả lời clarify.

## Kết quả 6 phát hiện qua hai lượt

| ID | Trước sửa | Khắc phục | Task/test liên quan | Sau rà soát |
|---|---|---|---|---|
| C1 | HIGH — FR009 thiếu luồng041 | bookingMode RECURRING, action OPEN_RECURRING_BOOKING, resolve venue và đọc hỗ trợ fail-closed; mở form venue-only, không prefill/hold chuỗi | T004/T010, T033, T042, T044 | Đã xử lý trong thiết kế |
| A1 | HIGH — stale response cùng hội thoại chưa rõ | currentRequestId/contextRevision + tuple uid/epoch/conversationId/revision/UUID tại mọi parser/read/render/history/effect; explicit historical action tạo context mới rồi revalidate | T004/T008/T015/T017, T021/T024, T036/T041, T063/T068 | Đã xử lý trong thiết kế |
| A2 | MEDIUM — config env/server không có quy tắc ưu tiên | env AND server AND capability; min caps, approved model khớp, missing/malformed fail-closed; kiểm tra config version reserve/dispatch; không giả remote cancel đã dispatch | T002/T007/T008/T010/T011/T013/T014, T078 | Đã xử lý trong thiết kế |
| A3 | MEDIUM — TOTAL có thể bị quy đổi/làm tròn sai | quote đúng court/window trước voucher; không lấy cọc hoặc làm tròn ngân sách; action giữ priceConstraint để revalidate, giá vượt budget không tự preselect | T031/T034/T035/T036/T041, T044 | Đã xử lý trong thiết kế |
| A4 | MEDIUM — cache semantic chưa tách rõ request identity và envelope | payloadDigest giữ correlation; semanticCacheKey bỏ UUID/revision, vẫn khóa uid/conversation/day/auth scope/config/knowledge; cache chỉ intent, tạo response metadata mới | T008/T012/T015/T017 | Đã xử lý trong thiết kế |
| A5 | MEDIUM — clear/write history chưa có thứ tự atomic được định nghĩa | Gate Singleton theo uid tuần tự load/append/clear/key/invalidation; clear barrier, no re-entry, late writer bị loại; kiểm thử writer đang chạy và failure retry | T062/T063/T066–069/T074 | Đã xử lý trong thiết kế |

Nguồn quyết định: [spec](spec.md), [plan](plan.md), [data model](data-model.md), [API contract](contracts/assistant-api.md), [UI/navigation](contracts/navigation-and-ui.md), [research](research.md), [tasks](tasks.md).

## Độ phủ

| Requirement | Task chính | Ghi chú |
|---|---|---|
| FR001–006 | T020–030; T005/T006/T015 | Host/guide, guest, phiên và quyền |
| FR007–008 | T031/T034–036/T043–044 | Multi-turn, TOTAL/HOUR, dữ liệu nguồn, partial |
| FR009 | T033/T037–044 | Cả040 và route041, không tự giao dịch |
| FR010–012 | T045–054 | Own data, range/status/payment/totals/source |
| FR013–015 | T046/T055–061; T009/T016 | Policy/quote, own references, no-write |
| FR016–018 | T005/T006/T008/T017; T062–074 | PII, history, epoch và revision guard |
| FR019–022 | T007–017; T064/T070 | Turn/token/rate/scope/fallback |
| FR023–025 | T027/T037–044/T050–052/T060 | Typed action, revalidation và không ghi đè lựa chọn |
| FR026–033 | T005–018/T064/T076 | Scope/canonicalization/budget/cache/metrics |
| SC001–002 | T020/T021/T030 | Icon một chạm, guide30câu và điều hướng |
| SC003/SC009 | T031–044 | Hội thoại, đúng court/window, recurring route và race selection |
| SC004–005 | T045–054; T009/T046/T063 | Số liệu, own data, đổi tài khoản |
| SC006–007 | T079 | 4G50lượt/p95,5người thử, UI thực |
| SC008 | T062–074 | Lifecycle/history/lỗi/không phát lại |
| SC010–011 | T001/T005–017/T064/T075–078 | 44ca, call counts, budget race/capability |

Tất cả task có mục đích: phục vụ FR/SC hoặc nền tảng/quality gate/log theo constitution. Không có task ngoài phạm vi được phát hiện trong lần rà soát này. Các task [P] chỉ có hiệu lực sau prerequisite, không cho sửa đồng thời file chung.

## Kiểm chứng tài liệu

- 33 FR và 11 SC có ID liên tục, không trùng; 5 câu clarify giữ nguyên đáp án.
- 81 task liên tục T001–T081, tất cả chưa check; shared26, US1=11, US2=14, US3=10, US4=7, US5=13; 20 task [P]. Story label, đường dẫn và tham chiếu sau đánh lại số khớp phase.
- Checklist21/21 ở mức tài liệu. JSON examples parse được, liên kết nội bộ tồn tại, không conflict marker/placeholder hoặc trailing whitespace.
- Rà lại lựa chọn040/041, correlation, cấu hình, đơn vị tiền, hai loại digest/cache envelope và history operation ordering giữa spec/plan/data-model/contracts/tasks/quickstart. Constitution I–VII và giới hạn LLM vẫn được giữ; không có CRITICAL hoặc HIGH còn mở được phát hiện sau remediation này.
- Độ phủ có ít nhất một task liên quan: 33/33FR và11/11SC,100%. Số này thể hiện phân rã công việc, không phải tỷ lệ test đã chạy hoặc tính năng hoàn thành.

## Giới hạn và bước tiếp theo

Chưa chạy build, test Android/Deno/Rules hoặc kiểm tra model/key vì chỉ sửa tài liệu. Model capability, p95, thử người dùng và tất cả checkbox triển khai vẫn cần thực hiện với bằng chứng. Không tự deploy functions/rules, push nhánh hoặc tạo giao dịch.

Có thể chuyển sang `speckit-implement` theo task order; phần deterministic/fake được làm trước, AI thật chỉ được bật sau release gate T078. Nếu thay đổi scope hoặc thiết kế khi code, cập nhật artifacts rồi rà lại thay vì coi kết quả lần này là bảo đảm cho mã chưa viết.

## Kiểm chứng bổ sung A4/A5

- Contract request digest khác semanticCacheKey; UUID/revision mới không tự gây cache miss, nhưng same UUID/different revision vẫn409. Auth/rate/lock và read nguồn không bị bỏ qua.
- Cache hit chỉ dùng intent value, envelope mới chứa correlation/usage/serverNow của request hiện tại; không lưu/tái dùng raw response chứa metadata cũ, lỗi hoặc dữ liệu nghiệp vụ.
- History gate chung cho mọi instance của cùng uid và accepted epoch/revision transitions; kiểm tra tuple và file commit không có clear/invalidation chen ngang. Clear có trạng thái pending/failure, không báo thành công giả; queued old writer không tái tạo file/key.
- Test bổ sung gồm writer thắng trước/clear thắng trước, hai writer/hai repository, lỗi ghi/rollback/xóa/key, retry/cancellation và tránh re-entrant/cross-account deadlock. Task count và IDs giữ nguyên81/20[P]; tất cả vẫn chưa check.

Hai điểm MEDIUM của lần analyze thứ hai được giải quyết ở mức thiết kế và task coverage. Không phát hiện CRITICAL/HIGH hoặc A4/A5 còn mở sau đối chiếu này; đây không phải chứng minh mã thực thi đã đúng. Không chạy test model/Android/Rules vì chưa có implementation023; không tạo commit mới trong lần chỉnh tài liệu này.
