# Git Commit Log Total – Nhóm 6 SmashNow

Danh sách toàn bộ commit của repo [ThanhDu14/Mobile-Project-Booking](https://github.com/ThanhDu14/Mobile-Project-Booking) từ commit đầu tiên (03/10/2026) đến ngày xuất file (16/10/2026), gồm danh sách tổng và danh sách riêng của từng thành viên.

## 1. Git username tương ứng với sinh viên

Một số bạn commit bằng hai tên khác nhau (tên cấu hình trên máy và tên tài khoản GitHub khi bấm merge trên web). Bảng dưới gom các tên đó về đúng người, đối chiếu bằng email commit.

| Thành viên | MSSV | Họ tên | Git username (tên trong commit) | Tài khoản GitHub | Email commit | Nhóm tính năng |
|---|---|---|---|---|---|---|
| 1 (A) | 24120288 | Nguyễn Thành Dự | `Thanhdu14`, `Nguyen Thanh Du` | [ThanhDu14](https://github.com/ThanhDu14) | thanhdunguyen561@gmail.com | 01 Tài khoản · 02 Tìm kiếm sân · 03 Chi tiết sân |
| 2 (B) | 24120184 | Lê Quốc Hưng | `LqHung06`, `Lê Quốc Hưng` | [LqHung06](https://github.com/LqHung06) | hungj2020@gmail.com | 04 Đặt sân · 05 Thanh toán và khuyến mãi · 06 Quản lý lịch đặt |
| 3 (C) | 24120294 | Nguyễn Đức Duy | `DucDuyNguyen15-IT`, `DuckDee` | [DucDuyNguyen15-IT](https://github.com/DucDuyNguyen15-IT) | nguyenduycn06@gmail.com | 07 Đánh giá và yêu thích · 08 Đặt lịch vãng lai · 09 Cộng đồng và chat |
| 4 (D) | 24120211 | Lê Công Minh Nhựt | `Nhut`, `lecongminhnhut` | [lecongminhnhut](https://github.com/lecongminhnhut) | lecongminhnhut6533@gmail.com | 10 Thông báo · 11 Quản lý sân (chủ sân) · 12 Quản trị (admin) |

## 2. Tổng hợp

Tổng cộng **87 commit**: 62 commit nội dung và 25 merge commit.

| Thành viên | Commit nội dung | Merge commit | Tổng | Commit nội dung tuần 1 (03/10–11/10) | Commit nội dung tuần 2 (12/10–16/10) | PR đã mở | PR đã merge |
|---|---|---|---|---|---|---|---|
| 1 – Nguyễn Thành Dự | 22 | 8 | 30 | 10 | 12 | 12 | 12 |
| 2 – Lê Quốc Hưng | 13 | 7 | 20 | 8 | 5 | 5 | 4 |
| 3 – Nguyễn Đức Duy | 14 | 7 | 21 | 9 | 5 | 4 | 4 |
| 4 – Lê Công Minh Nhựt | 13 | 3 | 16 | 8 | 5 | 10 | 10 |

- **Commit nội dung**: commit có một cha, gồm cả commit do GitHub tạo khi bấm *Squash and merge* (tính cho người bấm merge).
- **Merge commit**: commit có hai cha (merge PR hoặc merge `main` vào nhánh). Theo [team contract](https://github.com/ThanhDu14/Mobile-Project-Booking/blob/main/docs/team-contract.md#3-thống-kê-commit), số liệu tính cam kết hằng tuần không gồm merge commit.
- Không gồm commit trong `git stash`. Dữ liệu lấy từ mọi nhánh trên `origin`, nên commit đã vào `main` chỉ được đếm một lần.

Lệnh tạo lại dữ liệu:

```bash
git fetch --all --prune
git log --branches --remotes --tags --reverse --date=format:'%Y-%m-%d %H:%M' --format='%h | %ad | %an | %s'
git shortlog -sne --branches --remotes --no-merges
```

## 3. Toàn bộ commit theo thời gian

| # | Thời gian | Hash | Git username | Thành viên | Loại | Nội dung |
|---|---|---|---|---|---|---|
| 1 | 2026-10-03 10:32 | [`5f119c3`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/5f119c3) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | first commit |
| 2 | 2026-10-03 12:40 | [`6296d6e`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/6296d6e) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | feat: set up spec-kit and docs |
| 3 | 2026-10-03 21:06 | [`1b1a650`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/1b1a650) | Nguyen Thanh Du | 1 – Nguyễn Thành Dự | Merge | Merge pull request #1 from ThanhDu14/set-up-projects |
| 4 | 2026-10-05 10:27 | [`9a01850`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/9a01850) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | docs: phân công tuần 1-2, đặc tả CSDL và chuyển sang Firebase Spark + Supabase |
| 5 | 2026-10-05 10:48 | [`84a6e22`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/84a6e22) | LqHung06 | 2 – Lê Quốc Hưng | Commit | docs(search): đồng bộ tính năng AI Assistant vào proposal và nhóm 02 |
| 6 | 2026-10-05 10:52 | [`59cbd8d`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/59cbd8d) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Squash merge (GitHub) | docs(search): đồng bộ tính năng AI Assistant vào proposal và nhóm 02 (#3) |
| 7 | 2026-10-05 11:10 | [`499805c`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/499805c) | Nguyen Thanh Du | 1 – Nguyễn Thành Dự | Merge | Merge branch 'main' into set-up-projects |
| 8 | 2026-10-05 11:11 | [`33afac7`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/33afac7) | Nguyen Thanh Du | 1 – Nguyễn Thành Dự | Squash merge (GitHub) | docs: phân công tuần 1-2, đặc tả CSDL và chuyển sang Firebase Spark + Supabase (#2) |
| 9 | 2026-10-05 11:15 | [`a9f2296`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/a9f2296) | LqHung06 | 2 – Lê Quốc Hưng | Merge | Merge branch 'main' of https://github.com/ThanhDu14/Mobile-Project-Booking into Hung |
| 10 | 2026-10-05 12:20 | [`b69f7ff`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/b69f7ff) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | docs: đồng bộ AI Assistant vào constitution, CSDL và phân công |
| 11 | 2026-10-05 12:20 | [`1c56569`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/1c56569) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | docs(auth): spec 010 đăng ký/đăng nhập và spec 011 hồ sơ tài khoản |
| 12 | 2026-10-05 18:55 | [`f85df00`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/f85df00) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Merge | Merge pull request #5 from ThanhDu14/feature/01-account-specs |
| 13 | 2026-10-05 18:55 | [`13c3bd1`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/13c3bd1) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Merge | Merge pull request #4 from ThanhDu14/docs/ai-assistant-sync |
| 14 | 2026-10-05 18:56 | [`fe5988b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/fe5988b) | LqHung06 | 2 – Lê Quốc Hưng | Merge | Merge branch 'main' of https://github.com/ThanhDu14/Mobile-Project-Booking into Hung |
| 15 | 2026-10-05 21:25 | [`c896df2`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/c896df2) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | chore: cập nhật Spec Kit lên 1.1.1.dev0 |
| 16 | 2026-10-05 22:10 | [`410a3bf`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/410a3bf) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | docs(review): spec 070 đánh giá sân và sân yêu thích (specify + clarify) |
| 17 | 2026-10-05 22:10 | [`cac7018`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/cac7018) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | docs(review): plan spec 070 (research, data model, contracts, quickstart) |
| 18 | 2026-10-05 22:15 | [`57a81d0`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/57a81d0) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | docs(review): tasks spec 070 (78 task theo user story) |
| 19 | 2026-10-05 22:57 | [`42cd8dd`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/42cd8dd) | DuckDee | 3 – Nguyễn Đức Duy | Squash merge (GitHub) | Feature/07 review favorite (#6) |
| 20 | 2026-10-05 23:23 | [`b08bd6a`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/b08bd6a) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | docs(search): spec 020 tìm kiếm sân và spec 022 tìm sân thông minh (AI) |
| 21 | 2026-10-05 23:59 | [`0d5ddf4`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/0d5ddf4) | LqHung06 | 2 – Lê Quốc Hưng | Merge | Merge branch 'main' of https://github.com/ThanhDu14/Mobile-Project-Booking into Hung |
| 22 | 2026-10-06 00:52 | [`cd35b30`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/cd35b30) | LqHung06 | 2 – Lê Quốc Hưng | Commit | chore: add Antigravity (agy) skills for Spec Kit |
| 23 | 2026-10-06 01:12 | [`be229f7`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/be229f7) | LqHung06 | 2 – Lê Quốc Hưng | Commit | docs(spec): add booking slot grid spec (040) |
| 24 | 2026-10-06 01:38 | [`eee0388`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/eee0388) | LqHung06 | 2 – Lê Quốc Hưng | Commit | docs(spec): add weekly recurring booking spec (041) |
| 25 | 2026-10-06 07:55 | [`c868d62`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/c868d62) | Nhut | 4 – Lê Công Minh Nhựt | Commit | Chore: Add Codex skills |
| 26 | 2026-10-06 09:33 | [`eaa9338`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/eaa9338) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | docs: bổ sung ai_log.md |
| 27 | 2026-10-06 09:50 | [`6a4d2d9`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/6a4d2d9) | lecongminhnhut | 4 – Lê Công Minh Nhựt | Squash merge (GitHub) | Chore: Add Codex skills (#8) |
| 28 | 2026-10-06 10:03 | [`06be2d2`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/06be2d2) | DuckDee | 3 – Nguyễn Đức Duy | Merge | Merge pull request #9 from ThanhDu14/feature/02-court-search |
| 29 | 2026-10-06 10:44 | [`4c3e828`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/4c3e828) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | docs(court): spec 030 chi tiết sân và log AI |
| 30 | 2026-10-06 10:45 | [`55ccd3a`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/55ccd3a) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | docs(search): spec 021 bản đồ sân, sân gần bạn và log AI |
| 31 | 2026-10-06 18:02 | [`cd2c5ee`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/cd2c5ee) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | docs(dropin): spec 080 đặt lịch chơi vãng lai theo lượt (specify + clarify) |
| 32 | 2026-10-06 18:52 | [`0f778d2`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/0f778d2) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | docs(dropin): spec 081 hàng chờ buổi vãng lai (specify + clarify) |
| 33 | 2026-10-06 20:21 | [`178ab74`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/178ab74) | Nhut | 4 – Lê Công Minh Nhựt | Merge | chore: merge main into feature/10-notification |
| 34 | 2026-10-06 20:27 | [`958c336`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/958c336) | LqHung06 | 2 – Lê Quốc Hưng | Merge | Merge main into Hung: keep Codex skill syntax in .agents |
| 35 | 2026-10-06 20:28 | [`972e389`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/972e389) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | docs(community): spec 090 nhóm/CLB và bảng tin cộng đồng (specify + clarify) |
| 36 | 2026-10-06 20:34 | [`b3fea26`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/b3fea26) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | docs(community): spec 091 chat nhóm và chat với chủ sân (specify + clarify) |
| 37 | 2026-10-06 21:08 | [`fad177c`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/fad177c) | LqHung06 | 2 – Lê Quốc Hưng | Commit | docs(spec): add and clarify mock payment & voucher spec (050) |
| 38 | 2026-10-06 21:08 | [`706e368`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/706e368) | LqHung06 | 2 – Lê Quốc Hưng | Commit | docs(ai-log): log spec 050 specify and clarify sessions in AI_log_2 |
| 39 | 2026-10-06 21:36 | [`543fa63`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/543fa63) | LqHung06 | 2 – Lê Quốc Hưng | Commit | docs(spec): add and clarify booking management spec 060 |
| 40 | 2026-10-06 22:00 | [`4002e70`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/4002e70) | DuckDee | 3 – Nguyễn Đức Duy | Merge | Merge pull request #10 from ThanhDu14/feature/03-court-detail |
| 41 | 2026-10-06 22:01 | [`0964491`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/0964491) | DuckDee | 3 – Nguyễn Đức Duy | Merge | Merge pull request #14 from ThanhDu14/Hung |
| 42 | 2026-10-06 22:11 | [`fccf986`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/fccf986) | Nhut | 4 – Lê Công Minh Nhựt | Commit | feat(notification): specify notification requirements |
| 43 | 2026-10-06 22:14 | [`4e08da5`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/4e08da5) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Merge | Merge pull request #13 from ThanhDu14/feature/09-community-chat |
| 44 | 2026-10-06 23:32 | [`aa3587b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/aa3587b) | lecongminhnhut | 4 – Lê Công Minh Nhựt | Merge | Merge branch 'main' into feature/02-court-map |
| 45 | 2026-10-06 23:34 | [`18d53d2`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/18d53d2) | lecongminhnhut | 4 – Lê Công Minh Nhựt | Merge | Merge pull request #11 from ThanhDu14/feature/02-court-map |
| 46 | 2026-10-07 21:55 | [`9ff8e42`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/9ff8e42) | Nguyen Thanh Du | 1 – Nguyễn Thành Dự | Merge | Feature/10 notification (#15) |
| 47 | 2026-10-07 22:32 | [`4736247`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/4736247) | Nhut | 4 – Lê Công Minh Nhựt | Commit | docs(notification): add requirements checklist |
| 48 | 2026-10-08 00:10 | [`7736f4b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/7736f4b) | Nhut | 4 – Lê Công Minh Nhựt | Commit | feat(owner): specify owner onboarding requirements |
| 49 | 2026-10-08 09:06 | [`4e68cbd`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/4e68cbd) | Nhut | 4 – Lê Công Minh Nhựt | Commit | feat(owner): specify owner venue setup requirements |
| 50 | 2026-10-08 09:55 | [`d6109bd`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/d6109bd) | Nhut | 4 – Lê Công Minh Nhựt | Commit | feat(owner): specify owner operations requirements |
| 51 | 2026-10-08 10:26 | [`086a93f`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/086a93f) | Nhut | 4 – Lê Công Minh Nhựt | Commit | feat(admin): specify admin requirements |
| 52 | 2026-10-09 07:49 | [`5a13b95`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/5a13b95) | DuckDee | 3 – Nguyễn Đức Duy | Merge | Merge pull request #18 from ThanhDu14/feature/12-admin-specs |
| 53 | 2026-10-09 07:50 | [`c8453e6`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/c8453e6) | DuckDee | 3 – Nguyễn Đức Duy | Merge | Merge pull request #16 from ThanhDu14/feature/10-notification |
| 54 | 2026-10-13 18:59 | [`323cb7d`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/323cb7d) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Squash merge (GitHub) | spec(booking): standardize 30-minute slot duration across specs and schema (#19) |
| 55 | 2026-10-13 20:38 | [`0c56d5c`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/0c56d5c) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | docs(spec): đồng bộ 20 spec và đặc tả CSDL sau khi chốt slot 30 phút |
| 56 | 2026-10-14 09:55 | [`44d0d4c`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/44d0d4c) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | docs(design): thêm wireframe SmashNow vào từng spec |
| 57 | 2026-10-14 09:55 | [`7d83302`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/7d83302) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | chore: bỏ qua google-services.json trong git |
| 58 | 2026-10-14 09:55 | [`3e2762b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/3e2762b) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | chore: bỏ qua google-services.json trong git |
| 59 | 2026-10-14 10:07 | [`359e293`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/359e293) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | chore(firebase): thêm plugin google-services và Firebase BoM |
| 60 | 2026-10-14 11:03 | [`d8802b5`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/d8802b5) | DuckDee | 3 – Nguyễn Đức Duy | Merge | Merge pull request #21 from ThanhDu14/chore/firebase-gradle-setup |
| 61 | 2026-10-14 11:04 | [`0dff3cf`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/0dff3cf) | DuckDee | 3 – Nguyễn Đức Duy | Merge | Merge pull request #20 from ThanhDu14/fix/specs-consistency |
| 62 | 2026-10-14 10:49 | [`85c5348`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/85c5348) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | chore(firestore): thêm cấu hình Firebase, Rules nền và test Emulator |
| 63 | 2026-10-14 11:26 | [`0fdf462`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/0fdf462) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | chore(supabase): khởi tạo Supabase local và Third-party Auth Firebase |
| 64 | 2026-10-15 00:40 | [`444325e`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/444325e) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | docs(dropin): plan kỹ thuật spec 080 (research, data-model, contracts, quickstart) |
| 65 | 2026-10-15 00:40 | [`671b6dd`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/671b6dd) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | docs(dropin): chia task triển khai spec 080 |
| 66 | 2026-10-15 00:40 | [`6be7cc0`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/6be7cc0) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | docs(ai-log): ghi log plan và tasks spec 080 |
| 67 | 2026-10-15 01:19 | [`b852fb0`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/b852fb0) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | docs(dropin): plan kỹ thuật spec 081 hàng chờ (research, data-model, contracts, quickstart) |
| 68 | 2026-10-15 01:19 | [`2fe972c`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/2fe972c) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | docs(ai-log): ghi log analyze spec 080 và plan spec 081 |
| 69 | 2026-10-15 08:40 | [`42e8397`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/42e8397) | Nguyen Thanh Du | 1 – Nguyễn Thành Dự | Merge | Feature/08 drop in (#24) |
| 70 | 2026-10-15 08:42 | [`1404aff`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/1404aff) | Nguyen Thanh Du | 1 – Nguyễn Thành Dự | Squash merge (GitHub) | chore(firestore): thêm cấu hình Firebase, Rules nền và test Emulator (#22) |
| 71 | 2026-10-15 08:54 | [`6ebef19`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/6ebef19) | Nguyen Thanh Du | 1 – Nguyễn Thành Dự | Squash merge (GitHub) | chore(supabase): khởi tạo Supabase local và Third-party Auth Firebase (#23) |
| 72 | 2026-10-15 22:28 | [`0510b51`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/0510b51) | LqHung06 | 2 – Lê Quốc Hưng | Commit | docs(040): technical plan for booking slot grid (research, data-model, contracts, quickstart) |
| 73 | 2026-10-15 22:53 | [`53a5e25`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/53a5e25) | Nhut | 4 – Lê Công Minh Nhựt | Commit | feat(notification): add notification implementation plan |
| 74 | 2026-10-15 22:59 | [`c105e5e`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/c105e5e) | LqHung06 | 2 – Lê Quốc Hưng | Commit | docs(041): technical plan for weekly recurring booking |
| 75 | 2026-10-15 23:10 | [`2b78b22`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/2b78b22) | LqHung06 | 2 – Lê Quốc Hưng | Commit | docs(050): technical plan for payment and mock voucher |
| 76 | 2026-10-15 23:26 | [`846a187`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/846a187) | LqHung06 | 2 – Lê Quốc Hưng | Commit | docs(060): technical plan for my bookings management |
| 77 | 2026-10-15 23:35 | [`bbfe6fb`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/bbfe6fb) | Nguyen Thanh Du | 1 – Nguyễn Thành Dự | Merge | Merge pull request #26 from ThanhDu14/060-my-bookings |
| 78 | 2026-10-15 23:35 | [`9e3cad8`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/9e3cad8) | Nguyen Thanh Du | 1 – Nguyễn Thành Dự | Merge | Merge pull request #25 from ThanhDu14/feature/100-notification-plan |
| 79 | 2026-10-15 23:57 | [`f00b409`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/f00b409) | Nhut | 4 – Lê Công Minh Nhựt | Commit | feat(owner): add owner onboarding implementation plan |
| 80 | 2026-10-15 23:58 | [`e511e0b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/e511e0b) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | docs(account): plan kỹ thuật và chia task spec 010 đăng ký, đăng nhập |
| 81 | 2026-10-15 23:58 | [`e9118ab`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/e9118ab) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | docs(account): plan kỹ thuật và chia task spec 011 hồ sơ, quản lý tài khoản |
| 82 | 2026-10-15 23:58 | [`8c0a1da`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/8c0a1da) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | docs(ai-log): ghi log plan, tasks, analyze spec 010 và 011 |
| 83 | 2026-10-16 00:21 | [`98c8d0b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/98c8d0b) | Nhut | 4 – Lê Công Minh Nhựt | Commit | feat(owner): add owner venue setup implementation plan |
| 84 | 2026-10-16 00:43 | [`2cb0533`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/2cb0533) | Nhut | 4 – Lê Công Minh Nhựt | Commit | feat(owner): add owner operations implementation plan |
| 85 | 2026-10-16 01:05 | [`945fbc9`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/945fbc9) | Nhut | 4 – Lê Công Minh Nhựt | Commit | feat(admin): add admin implementation plan |
| 86 | 2026-10-16 07:52 | [`3c6a82b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/3c6a82b) | Nguyen Thanh Du | 1 – Nguyễn Thành Dự | Merge | Merge pull request #31 from ThanhDu14/feature/120-admin-plan |
| 87 | 2026-10-16 07:52 | [`cfe2312`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/cfe2312) | Nguyen Thanh Du | 1 – Nguyễn Thành Dự | Merge | Merge pull request #27 from ThanhDu14/feature/01-account-plan |

## 4. Commit của từng thành viên

### Thành viên 1 (A): 24120288 – Nguyễn Thành Dự

Git username: `Thanhdu14`, `Nguyen Thanh Du` · 22 commit nội dung, 8 merge commit.

| # | Thời gian | Hash | Git username | Loại | Nội dung |
|---|---|---|---|---|---|
| 1 | 2026-10-03 10:32 | [`5f119c3`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/5f119c3) | Thanhdu14 | Commit | first commit |
| 2 | 2026-10-03 12:40 | [`6296d6e`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/6296d6e) | Thanhdu14 | Commit | feat: set up spec-kit and docs |
| 3 | 2026-10-03 21:06 | [`1b1a650`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/1b1a650) | Nguyen Thanh Du | Merge | Merge pull request #1 from ThanhDu14/set-up-projects |
| 4 | 2026-10-05 10:27 | [`9a01850`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/9a01850) | Thanhdu14 | Commit | docs: phân công tuần 1-2, đặc tả CSDL và chuyển sang Firebase Spark + Supabase |
| 5 | 2026-10-05 11:10 | [`499805c`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/499805c) | Nguyen Thanh Du | Merge | Merge branch 'main' into set-up-projects |
| 6 | 2026-10-05 11:11 | [`33afac7`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/33afac7) | Nguyen Thanh Du | Squash merge (GitHub) | docs: phân công tuần 1-2, đặc tả CSDL và chuyển sang Firebase Spark + Supabase (#2) |
| 7 | 2026-10-05 12:20 | [`b69f7ff`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/b69f7ff) | Thanhdu14 | Commit | docs: đồng bộ AI Assistant vào constitution, CSDL và phân công |
| 8 | 2026-10-05 12:20 | [`1c56569`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/1c56569) | Thanhdu14 | Commit | docs(auth): spec 010 đăng ký/đăng nhập và spec 011 hồ sơ tài khoản |
| 9 | 2026-10-05 23:23 | [`b08bd6a`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/b08bd6a) | Thanhdu14 | Commit | docs(search): spec 020 tìm kiếm sân và spec 022 tìm sân thông minh (AI) |
| 10 | 2026-10-06 09:33 | [`eaa9338`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/eaa9338) | Thanhdu14 | Commit | docs: bổ sung ai_log.md |
| 11 | 2026-10-06 10:44 | [`4c3e828`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/4c3e828) | Thanhdu14 | Commit | docs(court): spec 030 chi tiết sân và log AI |
| 12 | 2026-10-06 10:45 | [`55ccd3a`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/55ccd3a) | Thanhdu14 | Commit | docs(search): spec 021 bản đồ sân, sân gần bạn và log AI |
| 13 | 2026-10-07 21:55 | [`9ff8e42`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/9ff8e42) | Nguyen Thanh Du | Merge | Feature/10 notification (#15) |
| 14 | 2026-10-13 20:38 | [`0c56d5c`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/0c56d5c) | Thanhdu14 | Commit | docs(spec): đồng bộ 20 spec và đặc tả CSDL sau khi chốt slot 30 phút |
| 15 | 2026-10-14 09:55 | [`44d0d4c`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/44d0d4c) | Thanhdu14 | Commit | docs(design): thêm wireframe SmashNow vào từng spec |
| 16 | 2026-10-14 09:55 | [`7d83302`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/7d83302) | Thanhdu14 | Commit | chore: bỏ qua google-services.json trong git |
| 17 | 2026-10-14 09:55 | [`3e2762b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/3e2762b) | Thanhdu14 | Commit | chore: bỏ qua google-services.json trong git |
| 18 | 2026-10-14 10:07 | [`359e293`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/359e293) | Thanhdu14 | Commit | chore(firebase): thêm plugin google-services và Firebase BoM |
| 19 | 2026-10-14 10:49 | [`85c5348`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/85c5348) | Thanhdu14 | Commit | chore(firestore): thêm cấu hình Firebase, Rules nền và test Emulator |
| 20 | 2026-10-14 11:26 | [`0fdf462`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/0fdf462) | Thanhdu14 | Commit | chore(supabase): khởi tạo Supabase local và Third-party Auth Firebase |
| 21 | 2026-10-15 08:40 | [`42e8397`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/42e8397) | Nguyen Thanh Du | Merge | Feature/08 drop in (#24) |
| 22 | 2026-10-15 08:42 | [`1404aff`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/1404aff) | Nguyen Thanh Du | Squash merge (GitHub) | chore(firestore): thêm cấu hình Firebase, Rules nền và test Emulator (#22) |
| 23 | 2026-10-15 08:54 | [`6ebef19`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/6ebef19) | Nguyen Thanh Du | Squash merge (GitHub) | chore(supabase): khởi tạo Supabase local và Third-party Auth Firebase (#23) |
| 24 | 2026-10-15 23:35 | [`bbfe6fb`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/bbfe6fb) | Nguyen Thanh Du | Merge | Merge pull request #26 from ThanhDu14/060-my-bookings |
| 25 | 2026-10-15 23:35 | [`9e3cad8`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/9e3cad8) | Nguyen Thanh Du | Merge | Merge pull request #25 from ThanhDu14/feature/100-notification-plan |
| 26 | 2026-10-15 23:58 | [`e511e0b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/e511e0b) | Thanhdu14 | Commit | docs(account): plan kỹ thuật và chia task spec 010 đăng ký, đăng nhập |
| 27 | 2026-10-15 23:58 | [`e9118ab`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/e9118ab) | Thanhdu14 | Commit | docs(account): plan kỹ thuật và chia task spec 011 hồ sơ, quản lý tài khoản |
| 28 | 2026-10-15 23:58 | [`8c0a1da`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/8c0a1da) | Thanhdu14 | Commit | docs(ai-log): ghi log plan, tasks, analyze spec 010 và 011 |
| 29 | 2026-10-16 07:52 | [`3c6a82b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/3c6a82b) | Nguyen Thanh Du | Merge | Merge pull request #31 from ThanhDu14/feature/120-admin-plan |
| 30 | 2026-10-16 07:52 | [`cfe2312`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/cfe2312) | Nguyen Thanh Du | Merge | Merge pull request #27 from ThanhDu14/feature/01-account-plan |

### Thành viên 2 (B): 24120184 – Lê Quốc Hưng

Git username: `LqHung06`, `Lê Quốc Hưng` · 13 commit nội dung, 7 merge commit.

| # | Thời gian | Hash | Git username | Loại | Nội dung |
|---|---|---|---|---|---|
| 1 | 2026-10-05 10:48 | [`84a6e22`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/84a6e22) | LqHung06 | Commit | docs(search): đồng bộ tính năng AI Assistant vào proposal và nhóm 02 |
| 2 | 2026-10-05 10:52 | [`59cbd8d`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/59cbd8d) | Lê Quốc Hưng | Squash merge (GitHub) | docs(search): đồng bộ tính năng AI Assistant vào proposal và nhóm 02 (#3) |
| 3 | 2026-10-05 11:15 | [`a9f2296`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/a9f2296) | LqHung06 | Merge | Merge branch 'main' of https://github.com/ThanhDu14/Mobile-Project-Booking into Hung |
| 4 | 2026-10-05 18:55 | [`f85df00`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/f85df00) | Lê Quốc Hưng | Merge | Merge pull request #5 from ThanhDu14/feature/01-account-specs |
| 5 | 2026-10-05 18:55 | [`13c3bd1`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/13c3bd1) | Lê Quốc Hưng | Merge | Merge pull request #4 from ThanhDu14/docs/ai-assistant-sync |
| 6 | 2026-10-05 18:56 | [`fe5988b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/fe5988b) | LqHung06 | Merge | Merge branch 'main' of https://github.com/ThanhDu14/Mobile-Project-Booking into Hung |
| 7 | 2026-10-05 23:59 | [`0d5ddf4`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/0d5ddf4) | LqHung06 | Merge | Merge branch 'main' of https://github.com/ThanhDu14/Mobile-Project-Booking into Hung |
| 8 | 2026-10-06 00:52 | [`cd35b30`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/cd35b30) | LqHung06 | Commit | chore: add Antigravity (agy) skills for Spec Kit |
| 9 | 2026-10-06 01:12 | [`be229f7`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/be229f7) | LqHung06 | Commit | docs(spec): add booking slot grid spec (040) |
| 10 | 2026-10-06 01:38 | [`eee0388`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/eee0388) | LqHung06 | Commit | docs(spec): add weekly recurring booking spec (041) |
| 11 | 2026-10-06 20:27 | [`958c336`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/958c336) | LqHung06 | Merge | Merge main into Hung: keep Codex skill syntax in .agents |
| 12 | 2026-10-06 21:08 | [`fad177c`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/fad177c) | LqHung06 | Commit | docs(spec): add and clarify mock payment & voucher spec (050) |
| 13 | 2026-10-06 21:08 | [`706e368`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/706e368) | LqHung06 | Commit | docs(ai-log): log spec 050 specify and clarify sessions in AI_log_2 |
| 14 | 2026-10-06 21:36 | [`543fa63`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/543fa63) | LqHung06 | Commit | docs(spec): add and clarify booking management spec 060 |
| 15 | 2026-10-06 22:14 | [`4e08da5`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/4e08da5) | Lê Quốc Hưng | Merge | Merge pull request #13 from ThanhDu14/feature/09-community-chat |
| 16 | 2026-10-13 18:59 | [`323cb7d`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/323cb7d) | Lê Quốc Hưng | Squash merge (GitHub) | spec(booking): standardize 30-minute slot duration across specs and schema (#19) |
| 17 | 2026-10-15 22:28 | [`0510b51`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/0510b51) | LqHung06 | Commit | docs(040): technical plan for booking slot grid (research, data-model, contracts, quickstart) |
| 18 | 2026-10-15 22:59 | [`c105e5e`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/c105e5e) | LqHung06 | Commit | docs(041): technical plan for weekly recurring booking |
| 19 | 2026-10-15 23:10 | [`2b78b22`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/2b78b22) | LqHung06 | Commit | docs(050): technical plan for payment and mock voucher |
| 20 | 2026-10-15 23:26 | [`846a187`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/846a187) | LqHung06 | Commit | docs(060): technical plan for my bookings management |

### Thành viên 3 (C): 24120294 – Nguyễn Đức Duy

Git username: `DucDuyNguyen15-IT`, `DuckDee` · 14 commit nội dung, 7 merge commit.

| # | Thời gian | Hash | Git username | Loại | Nội dung |
|---|---|---|---|---|---|
| 1 | 2026-10-05 21:25 | [`c896df2`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/c896df2) | DucDuyNguyen15-IT | Commit | chore: cập nhật Spec Kit lên 1.1.1.dev0 |
| 2 | 2026-10-05 22:10 | [`410a3bf`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/410a3bf) | DucDuyNguyen15-IT | Commit | docs(review): spec 070 đánh giá sân và sân yêu thích (specify + clarify) |
| 3 | 2026-10-05 22:10 | [`cac7018`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/cac7018) | DucDuyNguyen15-IT | Commit | docs(review): plan spec 070 (research, data model, contracts, quickstart) |
| 4 | 2026-10-05 22:15 | [`57a81d0`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/57a81d0) | DucDuyNguyen15-IT | Commit | docs(review): tasks spec 070 (78 task theo user story) |
| 5 | 2026-10-05 22:57 | [`42cd8dd`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/42cd8dd) | DuckDee | Squash merge (GitHub) | Feature/07 review favorite (#6) |
| 6 | 2026-10-06 10:03 | [`06be2d2`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/06be2d2) | DuckDee | Merge | Merge pull request #9 from ThanhDu14/feature/02-court-search |
| 7 | 2026-10-06 18:02 | [`cd2c5ee`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/cd2c5ee) | DucDuyNguyen15-IT | Commit | docs(dropin): spec 080 đặt lịch chơi vãng lai theo lượt (specify + clarify) |
| 8 | 2026-10-06 18:52 | [`0f778d2`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/0f778d2) | DucDuyNguyen15-IT | Commit | docs(dropin): spec 081 hàng chờ buổi vãng lai (specify + clarify) |
| 9 | 2026-10-06 20:28 | [`972e389`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/972e389) | DucDuyNguyen15-IT | Commit | docs(community): spec 090 nhóm/CLB và bảng tin cộng đồng (specify + clarify) |
| 10 | 2026-10-06 20:34 | [`b3fea26`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/b3fea26) | DucDuyNguyen15-IT | Commit | docs(community): spec 091 chat nhóm và chat với chủ sân (specify + clarify) |
| 11 | 2026-10-06 22:00 | [`4002e70`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/4002e70) | DuckDee | Merge | Merge pull request #10 from ThanhDu14/feature/03-court-detail |
| 12 | 2026-10-06 22:01 | [`0964491`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/0964491) | DuckDee | Merge | Merge pull request #14 from ThanhDu14/Hung |
| 13 | 2026-10-09 07:49 | [`5a13b95`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/5a13b95) | DuckDee | Merge | Merge pull request #18 from ThanhDu14/feature/12-admin-specs |
| 14 | 2026-10-09 07:50 | [`c8453e6`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/c8453e6) | DuckDee | Merge | Merge pull request #16 from ThanhDu14/feature/10-notification |
| 15 | 2026-10-14 11:03 | [`d8802b5`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/d8802b5) | DuckDee | Merge | Merge pull request #21 from ThanhDu14/chore/firebase-gradle-setup |
| 16 | 2026-10-14 11:04 | [`0dff3cf`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/0dff3cf) | DuckDee | Merge | Merge pull request #20 from ThanhDu14/fix/specs-consistency |
| 17 | 2026-10-15 00:40 | [`444325e`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/444325e) | DucDuyNguyen15-IT | Commit | docs(dropin): plan kỹ thuật spec 080 (research, data-model, contracts, quickstart) |
| 18 | 2026-10-15 00:40 | [`671b6dd`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/671b6dd) | DucDuyNguyen15-IT | Commit | docs(dropin): chia task triển khai spec 080 |
| 19 | 2026-10-15 00:40 | [`6be7cc0`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/6be7cc0) | DucDuyNguyen15-IT | Commit | docs(ai-log): ghi log plan và tasks spec 080 |
| 20 | 2026-10-15 01:19 | [`b852fb0`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/b852fb0) | DucDuyNguyen15-IT | Commit | docs(dropin): plan kỹ thuật spec 081 hàng chờ (research, data-model, contracts, quickstart) |
| 21 | 2026-10-15 01:19 | [`2fe972c`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/2fe972c) | DucDuyNguyen15-IT | Commit | docs(ai-log): ghi log analyze spec 080 và plan spec 081 |

### Thành viên 4 (D): 24120211 – Lê Công Minh Nhựt

Git username: `Nhut`, `lecongminhnhut` · 13 commit nội dung, 3 merge commit.

| # | Thời gian | Hash | Git username | Loại | Nội dung |
|---|---|---|---|---|---|
| 1 | 2026-10-06 07:55 | [`c868d62`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/c868d62) | Nhut | Commit | Chore: Add Codex skills |
| 2 | 2026-10-06 09:50 | [`6a4d2d9`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/6a4d2d9) | lecongminhnhut | Squash merge (GitHub) | Chore: Add Codex skills (#8) |
| 3 | 2026-10-06 20:21 | [`178ab74`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/178ab74) | Nhut | Merge | chore: merge main into feature/10-notification |
| 4 | 2026-10-06 22:11 | [`fccf986`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/fccf986) | Nhut | Commit | feat(notification): specify notification requirements |
| 5 | 2026-10-06 23:32 | [`aa3587b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/aa3587b) | lecongminhnhut | Merge | Merge branch 'main' into feature/02-court-map |
| 6 | 2026-10-06 23:34 | [`18d53d2`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/18d53d2) | lecongminhnhut | Merge | Merge pull request #11 from ThanhDu14/feature/02-court-map |
| 7 | 2026-10-07 22:32 | [`4736247`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/4736247) | Nhut | Commit | docs(notification): add requirements checklist |
| 8 | 2026-10-08 00:10 | [`7736f4b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/7736f4b) | Nhut | Commit | feat(owner): specify owner onboarding requirements |
| 9 | 2026-10-08 09:06 | [`4e68cbd`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/4e68cbd) | Nhut | Commit | feat(owner): specify owner venue setup requirements |
| 10 | 2026-10-08 09:55 | [`d6109bd`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/d6109bd) | Nhut | Commit | feat(owner): specify owner operations requirements |
| 11 | 2026-10-08 10:26 | [`086a93f`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/086a93f) | Nhut | Commit | feat(admin): specify admin requirements |
| 12 | 2026-10-15 22:53 | [`53a5e25`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/53a5e25) | Nhut | Commit | feat(notification): add notification implementation plan |
| 13 | 2026-10-15 23:57 | [`f00b409`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/f00b409) | Nhut | Commit | feat(owner): add owner onboarding implementation plan |
| 14 | 2026-10-16 00:21 | [`98c8d0b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/98c8d0b) | Nhut | Commit | feat(owner): add owner venue setup implementation plan |
| 15 | 2026-10-16 00:43 | [`2cb0533`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/2cb0533) | Nhut | Commit | feat(owner): add owner operations implementation plan |
| 16 | 2026-10-16 01:05 | [`945fbc9`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/945fbc9) | Nhut | Commit | feat(admin): add admin implementation plan |
