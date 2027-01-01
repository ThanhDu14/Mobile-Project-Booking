# Danh sách nhóm tính năng

Đây là bảng tổng hợp 12 nhóm tính năng của SmashNow. Mỗi nhóm có một thư mục riêng gồm phạm vi, ảnh tham khảo, ghi chú và checklist hoàn thành.
Spec kỹ thuật do Spec Kit sinh ra nằm ở [`/specs`](../../specs/) và được link từ README của từng nhóm.

Trạng thái: ⬜ Chưa bắt đầu · 🟨 Đang làm · 🟦 Đang review · ✅ Hoàn thành

| # | Nhóm tính năng | Vai trò | Phụ trách | Trạng thái | Spec |
|---|---|---|---|---|---|
| 01 | [Tài khoản](01-account/) | Người chơi | A | 🟨 Đang làm | [010](../../specs/010-account-auth/spec.md), [011](../../specs/011-account-profile/spec.md) |
| 02 | [Tìm kiếm sân (tích hợp AI Assistant)](02-court-search/) | Người chơi | A | 🟨 Đang làm | [020](../../specs/020-court-search/spec.md), [021](../../specs/021-court-map/spec.md) ([kế hoạch](../../specs/021-court-map/plan.md), [task](../../specs/021-court-map/tasks.md)), [022](../../specs/022-ai-court-search/spec.md), [023 DuBai V2.1 đạt T030 trên A54, còn T051 và T052](../../specs/121-dubai-ai-v2/validation.md#t030-1912), [Nghiệm thu DuBai V2.2](../../specs/121-dubai-ai-v2/validation.md#t051-t052), [DuBai V2.3 đã phát hành backend v50, T051 và T052 còn mở](../../specs/121-dubai-ai-v2/validation.md#t052-v50) |
| 03 | [Chi tiết sân](03-court-detail/) | Người chơi | A | 🟨 Đang làm | [030](../../specs/030-court-detail/spec.md) |
| 04 | [Đặt sân](04-booking/) | Người chơi | B | ⬜ Chưa bắt đầu | — |
| 05 | [Thanh toán và khuyến mãi (giả lập)](05-payment-promotion/) | Người chơi | B | ⬜ Chưa bắt đầu | — |
| 06 | [Quản lý lịch đặt](06-booking-management/) | Người chơi | B | ⬜ Chưa bắt đầu | — |
| 07 | [Đánh giá và yêu thích](07-review-favorite/) | Người chơi | C | ⬜ Chưa bắt đầu | — |
| 08 | [Đặt lịch vãng lai](08-drop-in/) | Người chơi | C | 🟨 Đang làm | [080](../../specs/080-drop-in-session/), [081](../../specs/081-drop-in-waitlist/) |
| 09 | [Cộng đồng và chat](09-community-chat/) | Người chơi | C | 🟨 Đang làm | [090](../../specs/090-community-group/), [091](../../specs/091-chat/) |
| 10 | [Thông báo](10-notification/) | Người chơi, chủ sân | D | ✅ [Hoàn thành](10-notification/README.md#kiểm-thử-và-minh-chứng-definition-of-done) | [100](../../specs/100-notification/spec.md) |
| 11 | [Quản lý sân (chủ sân)](11-court-owner/) | Chủ sân | D | 🟦 Đang review | [110](../../specs/110-owner-onboarding/spec.md), [111](../../specs/111-owner-venue-setup/spec.md), [112](../../specs/112-owner-operations/spec.md) |
| 12 | [Quản trị (admin)](12-admin/) | Admin | D | 🟦 Đang review | [120](../../specs/120-admin/spec.md) |

**Nhóm dự phòng** (làm nếu còn thời gian): tích điểm và hạng thành viên; đối tượng thi đấu/giải giao hữu.
