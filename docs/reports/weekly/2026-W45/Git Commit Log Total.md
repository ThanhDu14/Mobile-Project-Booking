# Git Commit Log Total – Nhóm 6 SmashNow

Danh sách toàn bộ commit của repo [ThanhDu14/Mobile-Project-Booking](https://github.com/ThanhDu14/Mobile-Project-Booking) từ commit đầu tiên (03/10/2026) đến ngày xuất file (06/11/2026), gồm danh sách tổng và danh sách riêng của từng thành viên.

## 1. Git username tương ứng với sinh viên

Một số bạn commit bằng hai tên khác nhau (tên cấu hình trên máy và tên tài khoản GitHub khi bấm merge trên web). Bảng dưới gom các tên đó về đúng người, đối chiếu bằng email commit.

| Thành viên | MSSV | Họ tên | Git username (tên trong commit) | Tài khoản GitHub | Email commit | Nhóm tính năng |
|---|---|---|---|---|---|---|
| 1 (A) | 24120288 | Nguyễn Thành Dự | `Thanhdu14`, `Nguyen Thanh Du` | [ThanhDu14](https://github.com/ThanhDu14) | thanhdunguyen561@gmail.com | 01 Tài khoản · 02 Tìm kiếm sân · 03 Chi tiết sân |
| 2 (B) | 24120184 | Lê Quốc Hưng | `LqHung06`, `Lê Quốc Hưng` | [LqHung06](https://github.com/LqHung06) | hungj2020@gmail.com | 04 Đặt sân · 05 Thanh toán và khuyến mãi · 06 Quản lý lịch đặt |
| 3 (C) | 24120294 | Nguyễn Đức Duy | `DucDuyNguyen15-IT`, `DuckDee` | [DucDuyNguyen15-IT](https://github.com/DucDuyNguyen15-IT) | nguyenduycn06@gmail.com | 07 Đánh giá và yêu thích · 08 Đặt lịch vãng lai · 09 Cộng đồng và chat |
| 4 (D) | 24120211 | Lê Công Minh Nhựt | `Nhut`, `lecongminhnhut`, `Lê Công Minh Nhựt` | [lecongminhnhut](https://github.com/lecongminhnhut) | lecongminhnhut6533@gmail.com | 10 Thông báo · 11 Quản lý sân (chủ sân) · 12 Quản trị (admin) |

## 2. Tổng hợp

Tổng cộng **242 commit**: 188 commit nội dung và 54 merge commit.

| Thành viên | Commit nội dung | Merge commit | Tổng | Tuần 1 (03/10–11/10) | Tuần 2 (12/10–16/10) | Tuần 3 (16/10–23/10) | Tuần 4 (23/10–30/10) | Tuần 5 (30/10–06/11) | PR đã mở | PR đã merge |
|---|---|---|---|---|---|---|---|---|---|---|
| 1 – Nguyễn Thành Dự | 70 | 22 | 92 | 10 | 12 | 17 | 10 | 21 | 23 | 22 |
| 2 – Lê Quốc Hưng | 42 | 17 | 59 | 8 | 5 | 8 | 7 | 14 | 8 | 7 |
| 3 – Nguyễn Đức Duy | 40 | 10 | 50 | 9 | 5 | 10 | 12 | 4 | 9 | 9 |
| 4 – Lê Công Minh Nhựt | 36 | 5 | 41 | 8 | 5 | 6 | 4 | 13 | 13 | 13 |

- **Commit nội dung**: commit có một cha, gồm cả commit do GitHub tạo khi bấm *Squash and merge* (tính cho người bấm merge).
- **Merge commit**: commit có hai cha (merge PR hoặc merge `main` vào nhánh). Theo [team contract](https://github.com/ThanhDu14/Mobile-Project-Booking/blob/main/docs/team-contract.md#3-thống-kê-commit), số liệu tính cam kết hằng tuần không gồm merge commit.
- **Các cột tuần** chỉ đếm commit nội dung, theo thời điểm commit (committer date): tuần 1 đến hết 11/10; tuần 2 đến 09:00 16/10 (mốc chốt báo cáo tuần 1–2); tuần 3 đến 18:00 23/10; tuần 4 đến 18:00 30/10; tuần 5 đến 18:00 06/11. Mốc tuần 3 ở đây là 18:00 23/10 (bản tuần 3 tính đến hết ngày 23/10) để khớp với mốc bắt đầu của báo cáo tuần 4.
- Commit làm trên máy nhưng push sau mốc chốt vẫn được xếp theo ngày commit, nên có thể chưa có trong báo cáo của tuần đó (xem ghi chú ở mục 2 của Báo cáo tuần 5).
- Không gồm commit trong `git stash`. Dữ liệu lấy từ mọi nhánh trên `origin`, nên commit đã vào `main` chỉ được đếm một lần. PR đã mở/đã merge tính từ đầu dự án theo người mở PR.

Lệnh tạo lại dữ liệu:

```bash
git fetch --all --prune
git log --branches --remotes --reverse --date=format:'%Y-%m-%d %H:%M' --format='%h | %cd | %an | %s'
git shortlog -sne --branches --remotes --no-merges
```

## 3. Toàn bộ commit theo thời gian

| # | Thời gian | Hash | Git username | Thành viên | Loại | Nội dung |
|---|---|---|---|---|---|---|
| 1 | 2026-10-03 10:32 | [`5f119c3`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/5f119c3) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | first commit |
| 2 | 2026-10-03 12:40 | [`6296d6e`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/6296d6e) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | feat: set up spec-kit and docs |
| 3 | 2026-10-03 21:06 | [`1b1a650`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/1b1a650) | Nguyen Thanh Du | 1 – Nguyễn Thành Dự | Merge | Merge pull request #1 from ThanhDu14/set-up-projects |
| 4 | 2026-10-05 10:28 | [`9a01850`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/9a01850) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | docs: phân công tuần 1-2, đặc tả CSDL và chuyển sang Firebase Spark + Supabase |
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
| 58 | 2026-10-14 10:04 | [`3e2762b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/3e2762b) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | chore: bỏ qua google-services.json trong git |
| 59 | 2026-10-14 10:07 | [`359e293`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/359e293) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | chore(firebase): thêm plugin google-services và Firebase BoM |
| 60 | 2026-10-14 11:03 | [`d8802b5`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/d8802b5) | DuckDee | 3 – Nguyễn Đức Duy | Merge | Merge pull request #21 from ThanhDu14/chore/firebase-gradle-setup |
| 61 | 2026-10-14 11:04 | [`0dff3cf`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/0dff3cf) | DuckDee | 3 – Nguyễn Đức Duy | Merge | Merge pull request #20 from ThanhDu14/fix/specs-consistency |
| 62 | 2026-10-14 11:25 | [`85c5348`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/85c5348) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | chore(firestore): thêm cấu hình Firebase, Rules nền và test Emulator |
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
| 88 | 2026-10-16 09:05 | [`58a2f96`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/58a2f96) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | docs(report): hồ sơ nộp bài tuần 1-2 (AI Usage Declaration, Git Commit Log Total, báo cáo tuần) |
| 89 | 2026-10-16 10:10 | [`b68dae4`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/b68dae4) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | docs(dropin): chia task triển khai spec 081 hàng chờ |
| 90 | 2026-10-16 10:10 | [`8e0cc9d`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/8e0cc9d) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | docs(dropin): cập nhật đường dẫn test Rules theo firestore-tests trên main |
| 91 | 2026-10-16 10:13 | [`c2b4c07`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/c2b4c07) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | docs(dropin): sửa tasks spec 081 theo kết quả speckit-analyze |
| 92 | 2026-10-16 10:15 | [`f2bf108`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/f2bf108) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | docs(review): đồng bộ tasks 070, 080 với spec 010 và cấu hình Firebase, Supabase trên main |
| 93 | 2026-10-16 10:43 | [`baa60f7`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/baa60f7) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | docs(community): plan kỹ thuật spec 090 nhóm/CLB và bảng tin (research, data-model, contracts, quickstart) |
| 94 | 2026-10-16 10:48 | [`28a7a8c`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/28a7a8c) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | docs(community): chia task triển khai spec 090 |
| 95 | 2026-10-16 10:50 | [`538c24c`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/538c24c) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | docs(community): sửa plan, tasks spec 090 theo kết quả speckit-analyze |
| 96 | 2026-10-16 10:59 | [`2aa2183`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/2aa2183) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | docs(chat): plan kỹ thuật spec 091 chat nhóm và chat với chủ sân |
| 97 | 2026-10-16 11:03 | [`22b4a44`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/22b4a44) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | docs(chat): chia task triển khai spec 091 |
| 98 | 2026-10-16 11:06 | [`9fd6479`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/9fd6479) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | docs(chat): sửa plan, tasks spec 091 theo kết quả speckit-analyze |
| 99 | 2026-10-19 12:37 | [`4a751e7`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/4a751e7) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | docs(auth): thêm chế độ khách cho spec 010 và 011 |
| 100 | 2026-10-19 12:37 | [`cfb8dbf`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/cfb8dbf) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | docs(search): thêm plan, research, data-model, contracts và tasks spec 020 |
| 101 | 2026-10-19 13:14 | [`2feffcc`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/2feffcc) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | chore(core): thêm Hilt, phiên đăng nhập, điều hướng, chế độ khách và theme SmashNow |
| 102 | 2026-10-19 13:21 | [`9cc0d36`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/9cc0d36) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | feat(auth): thêm validation, AuthError, AuthRepository, on-signup và chuỗi giao diện đăng nhập |
| 103 | 2026-10-19 14:09 | [`ca7b1bd`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/ca7b1bd) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | feat(auth): thêm Edge Function on-signup, xác thực token dùng chung và Rules cho users |
| 104 | 2026-10-19 14:28 | [`1a892c6`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/1a892c6) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | feat(auth): thêm màn hình đăng nhập email theo wireframe |
| 105 | 2026-10-19 14:34 | [`2b3017f`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/2b3017f) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | feat(auth): thêm đăng nhập Google, bước Hoàn tất tài khoản và liên kết tài khoản |
| 106 | 2026-10-19 14:48 | [`267310b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/267310b) | Thanhdu14 | 1 – Nguyễn Thành Dự | Merge | Merge branch 'feature/01-account-signup-server' into feature/01-account-auth-domain |
| 107 | 2026-10-19 18:07 | [`cad575e`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/cad575e) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Merge | Merge pull request #32 from ThanhDu14/feature/09-community-chat |
| 108 | 2026-10-19 18:07 | [`147d852`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/147d852) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Merge | Merge pull request #33 from ThanhDu14/feature/01-account-guest-mode |
| 109 | 2026-10-19 18:08 | [`e4ddadf`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/e4ddadf) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Merge | Merge pull request #34 from ThanhDu14/feature/02-court-search-plan |
| 110 | 2026-10-19 18:56 | [`cedb9f2`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/cedb9f2) | LqHung06 | 2 – Lê Quốc Hưng | Commit | docs(040): generate implementation tasks for booking slot grid |
| 111 | 2026-10-19 19:02 | [`698731f`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/698731f) | LqHung06 | 2 – Lê Quốc Hưng | Commit | docs(040): refine tasks and contracts after speckit-analyze |
| 112 | 2026-10-19 19:14 | [`e0db6d4`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/e0db6d4) | LqHung06 | 2 – Lê Quốc Hưng | Commit | docs(041): generate implementation tasks for weekly recurring booking |
| 113 | 2026-10-19 19:21 | [`9e7c055`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/9e7c055) | LqHung06 | 2 – Lê Quốc Hưng | Commit | docs(041): refine spec entities, standardize Safe Args, and update AI log |
| 114 | 2026-10-19 19:32 | [`137372d`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/137372d) | LqHung06 | 2 – Lê Quốc Hưng | Commit | docs(050): generate tasks.md and update AI log |
| 115 | 2026-10-19 19:39 | [`86fc56e`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/86fc56e) | LqHung06 | 2 – Lê Quốc Hưng | Commit | docs(050): standardize HoldToPaymentArgs across 050/060, refine voucher attributes and update AI log |
| 116 | 2026-10-19 19:48 | [`6227fa0`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/6227fa0) | LqHung06 | 2 – Lê Quốc Hưng | Commit | docs(060): generate tasks.md and update AI log |
| 117 | 2026-10-19 19:56 | [`f6a7802`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/f6a7802) | LqHung06 | 2 – Lê Quốc Hưng | Commit | docs(060): refine data-model and tasks after speckit-analyze, update AI log |
| 118 | 2026-10-19 20:07 | [`5b920df`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/5b920df) | Nhut | 4 – Lê Công Minh Nhựt | Commit | feat(notification): refine notification implementation tasks |
| 119 | 2026-10-19 20:30 | [`190128a`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/190128a) | Nhut | 4 – Lê Công Minh Nhựt | Commit | feat(owner): add owner onboarding implementation tasks |
| 120 | 2026-10-19 21:11 | [`ec76893`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/ec76893) | Nhut | 4 – Lê Công Minh Nhựt | Commit | fix(owner): refine venue setup tasks after analysis |
| 121 | 2026-10-19 21:35 | [`5b74ed1`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/5b74ed1) | Nhut | 4 – Lê Công Minh Nhựt | Commit | feat(owner): add owner operations implementation tasks |
| 122 | 2026-10-19 21:57 | [`9037fc8`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/9037fc8) | Nhut | 4 – Lê Công Minh Nhựt | Commit | feat(admin): add admin implementation tasks |
| 123 | 2026-10-19 23:23 | [`b587f94`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/b587f94) | Nguyen Thanh Du | 1 – Nguyễn Thành Dự | Merge | Merge pull request #35 from ThanhDu14/feature/01-account-core |
| 124 | 2026-10-19 23:24 | [`52f2a8e`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/52f2a8e) | Nguyen Thanh Du | 1 – Nguyễn Thành Dự | Merge | Merge pull request #37 from ThanhDu14/feature/120-admin-tasks |
| 125 | 2026-10-19 23:25 | [`680dd77`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/680dd77) | Nguyen Thanh Du | 1 – Nguyễn Thành Dự | Merge | Merge pull request #36 from ThanhDu14/060-my-bookings |
| 126 | 2026-10-19 23:27 | [`33bc991`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/33bc991) | DuckDee | 3 – Nguyễn Đức Duy | Merge | Merge pull request #38 from ThanhDu14/feature/01-account-guest-mode |
| 127 | 2026-10-19 23:30 | [`0f11a11`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/0f11a11) | Thanhdu14 | 1 – Nguyễn Thành Dự | Merge | Merge remote-tracking branch 'origin/main' into feature/01-account-auth-domain |
| 128 | 2026-10-19 23:46 | [`417b843`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/417b843) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | feat(auth): thêm đăng ký email, màn hình chờ khởi tạo và banner xác minh email |
| 129 | 2026-10-19 23:49 | [`933f589`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/933f589) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | feat(auth): thêm màn hình quên mật khẩu |
| 130 | 2026-10-19 23:57 | [`aecd299`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/aecd299) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | feat(auth): thêm đăng nhập bằng số điện thoại và mã OTP |
| 131 | 2026-10-20 00:06 | [`7ca49ca`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/7ca49ca) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | chore(auth): hoàn thiện spec 010 (tài liệu CSDL, README, Espresso, sửa layout) |
| 132 | 2026-10-20 00:07 | [`acb6b51`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/acb6b51) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | docs(ai-log): ghi log implement spec 010 (US1, US3, US5, Polish) |
| 133 | 2026-10-20 01:18 | [`6e8c8ea`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/6e8c8ea) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | fix(auth): dùng Sign in with Google để máy chưa có tài khoản Google vẫn đăng nhập được |
| 134 | 2026-10-20 13:35 | [`cd385d1`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/cd385d1) | Nhut | 4 – Lê Công Minh Nhựt | Commit | fix(admin): correct requirement traceability matrix |
| 135 | 2026-10-23 08:32 | [`5a67404`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/5a67404) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | chore: bỏ qua file zip báo cáo tuần |
| 136 | 2026-10-23 08:32 | [`f4091d8`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/f4091d8) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | test(auth): chạy được Espresso đăng ký/đăng nhập trên Firebase Emulator |
| 137 | 2026-10-23 08:32 | [`0ea1a42`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/0ea1a42) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | docs(auth): ghi kết quả T005, T075, T076 và thêm ảnh chụp M1, M12, M18 |
| 138 | 2026-10-23 22:27 | [`eb6c918`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/eb6c918) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | docs(reports): thêm kế hoạch triển khai tuần 4 |
| 139 | 2026-10-23 22:30 | [`5d2650e`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/5d2650e) | DuckDee | 3 – Nguyễn Đức Duy | Merge | Merge pull request #40 from ThanhDu14/docs/week4-plan |
| 140 | 2026-10-23 22:31 | [`5786bb3`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/5786bb3) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Merge | Merge pull request #39 from ThanhDu14/feature/01-account-auth-domain |
| 141 | 2026-10-24 05:34 | [`ec047fc`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/ec047fc) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | chore(seed): thêm package seed và danh mục quận, tiện ích |
| 142 | 2026-10-24 05:34 | [`c22f7dc`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/c22f7dc) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | feat(seed): thêm dữ liệu 10 sân cầu lông |
| 143 | 2026-10-24 05:34 | [`5592316`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/5592316) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | feat(seed): script nạp venues, courts, priceRules vào Firestore |
| 144 | 2026-10-24 05:34 | [`8e58c56`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/8e58c56) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | docs(seed): hướng dẫn chạy seed và các điểm cần nhóm chốt |
| 145 | 2026-10-25 13:29 | [`54d8412`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/54d8412) | Nguyen Thanh Du | 1 – Nguyễn Thành Dự | Merge | Merge pull request #41 from ThanhDu14/feature/seed-demo-data |
| 146 | 2026-10-25 14:09 | [`74a2fba`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/74a2fba) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | docs(court-detail): lập plan, chia task và sửa theo phân tích chéo spec 030 |
| 147 | 2026-10-25 14:09 | [`feb212b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/feb212b) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | docs(ai-log): ghi log plan, tasks, analyze spec 030 |
| 148 | 2026-10-25 14:37 | [`67f678b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/67f678b) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | chore(core): mở rộng session cho spec 011 (AppMode, SignOutHook, StorageUrls) |
| 149 | 2026-10-25 15:31 | [`6c65d5c`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/6c65d5c) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | feat(account): trang Tài khoản, sửa hồ sơ và đăng xuất (spec 011 2C, US1, US2) |
| 150 | 2026-10-25 15:31 | [`a14f790`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/a14f790) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | docs(ai-log): ghi log hai lần /speckit-implement spec 011 (mục 24, 25) |
| 151 | 2026-10-26 17:19 | [`4fdde1b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/4fdde1b) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Merge | Merge pull request #42 from ThanhDu14/feature/03-court-detail-plan |
| 152 | 2026-10-26 20:40 | [`e1fd1a0`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/e1fd1a0) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Commit | feat(040): implement domain and data layers for booking slot     ￹grid (T001-T022) |
| 153 | 2026-10-26 21:58 | [`42e7dd2`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/42e7dd2) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Commit | fix(040): review follow-ups — Locale warnings, missing tests, AppError.Conflict |
| 154 | 2026-10-26 23:50 | [`ec41041`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/ec41041) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Commit | feat(booking): implement Phase 4 UI and slot grid interaction (spec 040) |
| 155 | 2026-10-27 02:16 | [`379bfbc`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/379bfbc) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Commit | feat(booking): complete spec 040 matrix grid, confirmation screen and test     ￹integration |
| 156 | 2026-10-27 09:42 | [`0b9a41d`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/0b9a41d) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Commit | feat(booking): add display-only payment UI and per-court slot limits |
| 157 | 2026-10-27 10:16 | [`c2b7a94`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/c2b7a94) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | feat(account): mục chủ sân và đổi chế độ trên trang Tài khoản (spec 011 US3, US4) - OwnerSectionResolver (hàm thuần) chọn trạng thái mục chủ sân theo 6 dòng bảng R6:   đăng ký, đang chờ duyệt, bị từ chối, bị thu hồi quyền, đã là chủ sân - OwnerApplicationRepository: lắng nghe hồ sơ đăng ký gần nhất, chỉ mở listener khi   ownerStatus là PENDING hoặc REJECTED - SwitchModeUseCase bọc AppModeController.switchTo, ánh xạ OwnerRevokedException   thành AccountError.OwnerRevoked kèm lý do - Khối "Chế độ đang dùng" (Người chơi / Quản lý sân) trong fragment_account.xml - Test OwnerSectionResolver, SwitchModeUseCase, AccountViewModel (owner, mode);   ảnh Q13, Q15, Q16 vào docs/features/01-account/screenshots - Đánh dấu T057–T065, bổ sung quickstart |
| 158 | 2026-10-27 11:28 | [`7034fbf`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/7034fbf) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Commit | feat(booking): connect feature 040 to real seed data and remove mocks |
| 159 | 2026-10-27 13:13 | [`9f1268c`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/9f1268c) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Commit | feat(booking): merge firestore rules, fix confirm bottom payment display and court header restore |
| 160 | 2026-10-28 10:54 | [`15fa357`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/15fa357) | Nguyen Thanh Du | 1 – Nguyễn Thành Dự | Merge | Merge pull request #43 from ThanhDu14/feature/040-booking-slot-grid |
| 161 | 2026-10-28 13:54 | [`3093edd`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/3093edd) | Thanhdu14 | 1 – Nguyễn Thành Dự | Merge | Merge remote-tracking branch 'origin/main' into feature/01-account-profile |
| 162 | 2026-10-29 08:05 | [`3b24769`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/3b24769) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | docs(specs): add plan, research, data model, contracts and tasks for 021 court map and 022 AI court search |
| 163 | 2026-10-29 08:22 | [`97029f9`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/97029f9) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | feat(account): xác nhận lại danh tính dùng chung cho US5–US7 (spec 011 Phase 2B) |
| 164 | 2026-10-29 08:26 | [`92e0a00`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/92e0a00) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | feat(account): đổi mật khẩu trên trang Tài khoản (spec 011 US5) |
| 165 | 2026-10-29 20:03 | [`e9be5ec`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/e9be5ec) | Nhut | 4 – Lê Công Minh Nhựt | Commit | feat(owner-venue): implement venue management with pending write-contract safeguards |
| 166 | 2026-10-30 09:31 | [`a8812b4`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/a8812b4) | Nhut | 4 – Lê Công Minh Nhựt | Commit | feat(owner-venue): implement price rules management, minPricePerHour sync, and venue onboarding redirect |
| 167 | 2026-10-30 10:07 | [`5ce53f0`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/5ce53f0) | Nhut | 4 – Lê Công Minh Nhựt | Commit |  feat(owner-venue): implement atomic slot locking, unlock safeguards, and calendar grid UI |
| 168 | 2026-10-30 10:35 | [`f399499`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/f399499) | Nhut | 4 – Lê Công Minh Nhựt | Commit | feat(owner-venue): establish recurring integration contract and verify UI accessibility |
| 169 | 2026-10-30 10:38 | [`be64262`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/be64262) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | chore(core): thêm Coil, UiState/StateViews dùng chung và VenueSummary |
| 170 | 2026-10-30 10:38 | [`b1c76b0`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/b1c76b0) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | feat(review): sân yêu thích – Rules, repository, màn danh sách và nút trái tim (spec 070 US3) |
| 171 | 2026-10-30 10:38 | [`27cdd60`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/27cdd60) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | feat(review): gắn trái tim vào lưới đặt sân và nút tạm ở trang chủ để demo |
| 172 | 2026-10-30 16:27 | [`18db820`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/18db820) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | feat(review): Rules đọc reviews và test R1–R9 (spec 070 T022, T023) |
| 173 | 2026-10-30 16:27 | [`a2b6528`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/a2b6528) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | feat(review): thêm index Firestore cho danh sách và bộ lọc đánh giá (spec 070 T024) |
| 174 | 2026-10-30 16:29 | [`0f0e887`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/0f0e887) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | feat(review): mã lỗi ReviewError và DTO gọi Edge Function review (spec 070 T013) |
| 175 | 2026-10-30 16:35 | [`ba70aaa`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/ba70aaa) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | docs(ai-log): ghi log triển khai sân yêu thích, tài liệu test và phần nền đánh giá spec 070 |
| 176 | 2026-10-30 16:47 | [`001f97f`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/001f97f) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | fix(core): khai báo ACCESS_LOCAL_NETWORK cho bản debug để gọi Firebase Emulator, Supabase local |
| 177 | 2026-10-30 19:35 | [`db4cfd1`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/db4cfd1) | DuckDee | 3 – Nguyễn Đức Duy | Merge | Merge pull request #44 from ThanhDu14/feature/070-review-favorite |
| 178 | 2026-10-30 19:37 | [`1b3968a`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/1b3968a) | Lê Công Minh Nhựt | 4 – Lê Công Minh Nhựt | Merge | Merge pull request #45 from ThanhDu14/feature/111-owner-venue-setup-implement |
| 179 | 2026-10-30 22:29 | [`d6c2875`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/d6c2875) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | feat(core): thêm loading SmashNow ở màn khởi động |
| 180 | 2026-10-30 22:30 | [`65c31a9`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/65c31a9) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | fix(review): hiện sân tạm ngừng khi Rules chặn đọc cơ sở không ACTIVE |
| 181 | 2026-10-30 23:11 | [`e93c96a`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/e93c96a) | Nguyen Thanh Du | 1 – Nguyễn Thành Dự | Merge | Merge pull request #46 from ThanhDu14/docs/week4-report |
| 182 | 2026-10-30 23:13 | [`c54c73f`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/c54c73f) | Thanhdu14 | 1 – Nguyễn Thành Dự | Merge | Merge remote-tracking branch 'origin/main' into feature/01-account-profile |
| 183 | 2026-10-30 23:13 | [`15158f9`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/15158f9) | Thanhdu14 | 1 – Nguyễn Thành Dự | Merge | Merge remote-tracking branch 'origin/main' into feature/01-account-profile |
| 184 | 2026-10-30 23:43 | [`b8b0f9b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/b8b0f9b) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | fix(owner-venue): chủ sân đọc được danh sách cơ sở của mình (spec 111) |
| 185 | 2026-10-30 23:43 | [`cdcc7e4`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/cdcc7e4) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | feat(account): mục Sân yêu thích trên trang Tài khoản (spec 011, 070) |
| 186 | 2026-10-30 23:43 | [`d2017c8`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/d2017c8) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | feat(core): BottomNav người chơi, OwnerNav chủ sân và chuyển chế độ |
| 187 | 2026-11-02 21:06 | [`8db7e44`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/8db7e44) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Merge | Merge pull request #47 from ThanhDu14/feature/01-account-profile |
| 188 | 2026-11-02 23:34 | [`f8495cb`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/f8495cb) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Commit | feat(auth): add temporary entry button from Home to booking slot grid (040) |
| 189 | 2026-11-02 23:35 | [`6136cd0`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/6136cd0) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Commit | feat(booking): allow multi-block selection and single-slot gap resolution dialog (040) |
| 190 | 2026-11-02 23:35 | [`dafb561`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/dafb561) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Commit | feat(booking): implement domain and data layer for weekly recurring booking (041) |
| 191 | 2026-11-02 23:35 | [`783c8c7`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/783c8c7) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Commit | feat(booking): implement recurring booking UI with session summary, conflict resolution and dark mode (041) |
| 192 | 2026-11-02 23:35 | [`10abd51`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/10abd51) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Commit | docs(spec-041): update tasks checklist and dev logs for weekly recurring booking |
| 193 | 2026-11-03 00:57 | [`0829d40`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/0829d40) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Commit | feat(security): add firestore security rules and tests for recurringGroups and bookings (041) |
| 194 | 2026-11-03 00:57 | [`1ecb0fc`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/1ecb0fc) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Commit | feat(booking): set booking session status to HOLD in mapper and add T042 integration test |
| 195 | 2026-11-04 12:17 | [`1cad656`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/1cad656) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | feat(account): đổi email đăng nhập và đồng bộ users.email (spec 011 US7) |
| 196 | 2026-11-04 12:40 | [`df7fb11`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/df7fb11) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | feat(account): khung xóa tài khoản dùng chung trong _shared (spec 011 US6) |
| 197 | 2026-11-04 12:40 | [`6df728b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/6df728b) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | feat(account): Edge Function delete-account và delete-account-sweeper (spec 011 US6) |
| 198 | 2026-11-04 12:46 | [`71b9cf2`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/71b9cf2) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | feat(account): màn hình Xóa tài khoản trên app (spec 011 US6) |
| 199 | 2026-11-04 12:52 | [`87f7b2e`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/87f7b2e) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | fix(account): bỏ dòng import mẫu trong comment helper xóa tài khoản (spec 011 US6) |
| 200 | 2026-11-04 12:52 | [`c84e3d9`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/c84e3d9) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | docs(account): cập nhật README database, checklist Q1–Q28 và mẫu SC-009 (spec 011 Polish) |
| 201 | 2026-11-04 14:57 | [`e45b067`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/e45b067) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | feat(court): thư viện, tài nguyên và phần core dùng chung cho chi tiết sân (spec 030 Foundational) |
| 202 | 2026-11-04 15:11 | [`22d93a4`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/22d93a4) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | feat(court): repository, model và nav graph chi tiết sân (spec 030 Foundational) |
| 203 | 2026-11-04 15:14 | [`4466398`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/4466398) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | feat(court): test Rules đọc chi tiết sân VD-1 → VD-10 và seed đánh giá demo-k3 (spec 030 Foundational) |
| 204 | 2026-11-04 15:25 | [`346919b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/346919b) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | feat(court): màn chi tiết sân – thông tin, ảnh, sân con, tiện ích và nút Đặt sân (spec 030 US1) |
| 205 | 2026-11-04 15:29 | [`d9d2adc`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/d9d2adc) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | feat(court): bảng giá theo nhóm ngày và giá khung bạn chọn (spec 030 US2) |
| 206 | 2026-11-04 19:00 | [`af66060`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/af66060) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Commit | perf(booking): optimize data layer with metadata cache, busy slot filter, and server time sync |
| 207 | 2026-11-04 19:00 | [`5a60b15`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/5a60b15) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Commit | fix(booking): handle expired HELD slots and guard 500-write transaction limit |
| 208 | 2026-11-04 19:00 | [`3eb157f`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/3eb157f) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Commit | perf(booking): parallelize initial UI load and add stable requestId with expiry ticker |
| 209 | 2026-11-04 19:00 | [`c6983e7`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/c6983e7) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Commit | docs(ai-log): document P0 optimization and concurrency improvements in AI_log_2 |
| 210 | 2026-11-04 20:30 | [`0a49bd2`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/0a49bd2) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Commit | perf(booking): optimize 040 slot grid responsiveness (P1-2, P1-3, P1-1) |
| 211 | 2026-11-04 21:08 | [`95647d1`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/95647d1) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Commit | perf(040): toi uu phan hoi luoi slot, triet tieu lag doi ngay va cap nhat delta (P1) |
| 212 | 2026-11-04 22:32 | [`5723829`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/5723829) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Commit | perf(booking): tối ưu view cache và pre-warm màn lưới 040 mở tức thì |
| 213 | 2026-11-04 22:41 | [`c112062`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/c112062) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Merge | Merge pull request #48 from ThanhDu14/feature/041-weekly-recurring-booking |
| 214 | 2026-11-04 23:41 | [`2848b1a`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/2848b1a) | Nhut | 4 – Lê Công Minh Nhựt | Commit | chore: fix tests and configure debug role override for feature 111 |
| 215 | 2026-11-05 13:46 | [`60863f6`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/60863f6) | Nhut | 4 – Lê Công Minh Nhựt | Commit | feat(owner): refine Feature 111 UI to match design references |
| 216 | 2026-11-05 14:33 | [`b75a9a4`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/b75a9a4) | Nhut | 4 – Lê Công Minh Nhựt | Commit | feat(110-owner-onboarding): implement draft validation and record approved design decisions |
| 217 | 2026-11-05 16:05 | [`5806099`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/5806099) | Nhut | 4 – Lê Công Minh Nhựt | Commit | feat(110-owner-onboarding): implement owner onboarding and application workflow |
| 218 | 2026-11-05 17:04 | [`081c8c3`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/081c8c3) | Nhut | 4 – Lê Công Minh Nhựt | Commit | feat(110-owner-onboarding): hoàn thiện upload, theo dõi hồ sơ và kiểm thử lifecycle |
| 219 | 2026-11-05 17:58 | [`b6595a9`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/b6595a9) | Nhut | 4 – Lê Công Minh Nhựt | Commit | feat(110-owner-onboarding): add signed document downloads and verify local storage integration |
| 220 | 2026-11-05 21:29 | [`7c7562b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/7c7562b) | Nhut | 4 – Lê Công Minh Nhựt | Commit | feat(owner): add Feature 112 dashboard and realtime calendar |
| 221 | 2026-11-05 23:04 | [`24ac081`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/24ac081) | Nhut | 4 – Lê Công Minh Nhựt | Commit | feat(owner): add Feature 112 operations screens and domain flows |
| 222 | 2026-11-06 00:41 | [`bb9fda1`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/bb9fda1) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | feat(070): US1 viết đánh giá sân (Edge Function review + màn hình Android) |
| 223 | 2026-11-06 00:57 | [`48664b4`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/48664b4) | DucDuyNguyen15-IT | 3 – Nguyễn Đức Duy | Commit | docs(ai-log): ghi mục 29 triển khai US1 spec 070 |
| 224 | 2026-11-06 07:55 | [`d6f6acf`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/d6f6acf) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Merge | Merge pull request #49 from ThanhDu14/feature/01-account-profile |
| 225 | 2026-11-06 07:56 | [`936fd95`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/936fd95) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Merge | Merge pull request #50 from ThanhDu14/feature/070-review-us1 |
| 226 | 2026-11-06 09:03 | [`5e0c7f5`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/5e0c7f5) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | docs(account): bỏ tab Tài khoản, mở trang Tài khoản từ avatar ở header (spec 011 US8) |
| 227 | 2026-11-06 09:03 | [`d6b2993`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/d6b2993) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | feat(account): header dùng chung có avatar, bỏ tab Tài khoản ở thanh dưới người chơi (spec 011 US8) |
| 228 | 2026-11-06 09:03 | [`6a4f820`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/6a4f820) | Thanhdu14 | 1 – Nguyễn Thành Dự | Merge | Merge branch 'feature/01-account-avatar-header' into feature/03-court-detail-impl |
| 229 | 2026-11-06 09:29 | [`2af80a1`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/2af80a1) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | feat(court): bản đồ, số điện thoại, khoảng cách và 3 đánh giá mới nhất (spec 030 US3, US4) |
| 230 | 2026-11-06 09:29 | [`a026a40`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/a026a40) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | docs(search): tách Trang chủ và Tìm kiếm thành 2 tab, thanh dưới 5 tab (spec 020, 2026-11-06) |
| 231 | 2026-11-06 09:29 | [`1d08923`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/1d08923) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | feat(nav): thêm tab Tìm kiếm, sắp lại thanh dưới người chơi (spec 020 FR-028) |
| 232 | 2026-11-06 09:29 | [`f2b4315`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/f2b4315) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | feat(search): Trang chủ hiện danh sách sân, bấm thẻ mở chi tiết sân rồi đặt sân (spec 020 US5) |
| 233 | 2026-11-06 09:30 | [`ea73618`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/ea73618) | Nhut | 4 – Lê Công Minh Nhựt | Commit | feat(owner): refine Feature 112 UI layouts to match wireframe designs |
| 234 | 2026-11-06 10:03 | [`a41fdf3`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/a41fdf3) | Lê Quốc Hưng | 2 – Lê Quốc Hưng | Merge | Merge pull request #52 from ThanhDu14/feature/02-court-map-plan |
| 235 | 2026-11-06 12:04 | [`f472614`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/f472614) | Nhut | 4 – Lê Công Minh Nhựt | Commit | feat(owner): implement Feature 112 backend edge functions, repositories, and unit tests |
| 236 | 2026-11-06 12:27 | [`4a3208d`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/4a3208d) | Nhut | 4 – Lê Công Minh Nhựt | Commit | test(owner): run connected UI layout tests on device and complete all 58 tasks |
| 237 | 2026-11-06 12:42 | [`51dda8e`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/51dda8e) | Nhut | 4 – Lê Công Minh Nhựt | Commit | test(owner-onboarding): fix status layout XML and verify connected UI tests on device |
| 238 | 2026-11-06 12:57 | [`82bc386`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/82bc386) | Nhut | 4 – Lê Công Minh Nhựt | Commit | fix(auth): remove temporary debug role override in FirebaseSessionManager |
| 239 | 2026-11-06 06:07 | [`a9d4b4f`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/a9d4b4f) | Lê Công Minh Nhựt | 4 – Lê Công Minh Nhựt | Merge | Merge branch 'main' into feature/112-owner-operations-implement |
| 240 | 2026-11-06 14:37 | [`75d2463`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/75d2463) | Nguyen Thanh Du | 1 – Nguyễn Thành Dự | Merge | Merge pull request #53 from ThanhDu14/feature/112-owner-operations-implement |
| 241 | 2026-11-06 14:44 | [`dc16d37`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/dc16d37) | Thanhdu14 | 1 – Nguyễn Thành Dự | Merge | Merge branch 'main' into feature/03-court-detail-impl |
| 242 | 2026-11-06 14:44 | [`5847b9b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/5847b9b) | Thanhdu14 | 1 – Nguyễn Thành Dự | Commit | test(home): bỏ HomeTempBookingEntryTest vì màn Trang chủ tạm đã thay bằng danh sách sân (spec 020 US5) |

## 4. Commit của từng thành viên

### Thành viên 1 (A): 24120288 – Nguyễn Thành Dự

Git username: `Thanhdu14`, `Nguyen Thanh Du` · 70 commit nội dung, 22 merge commit.

| # | Thời gian | Hash | Git username | Loại | Nội dung |
|---|---|---|---|---|---|
| 1 | 2026-10-03 10:32 | [`5f119c3`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/5f119c3) | Thanhdu14 | Commit | first commit |
| 2 | 2026-10-03 12:40 | [`6296d6e`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/6296d6e) | Thanhdu14 | Commit | feat: set up spec-kit and docs |
| 3 | 2026-10-03 21:06 | [`1b1a650`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/1b1a650) | Nguyen Thanh Du | Merge | Merge pull request #1 from ThanhDu14/set-up-projects |
| 4 | 2026-10-05 10:28 | [`9a01850`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/9a01850) | Thanhdu14 | Commit | docs: phân công tuần 1-2, đặc tả CSDL và chuyển sang Firebase Spark + Supabase |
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
| 17 | 2026-10-14 10:04 | [`3e2762b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/3e2762b) | Thanhdu14 | Commit | chore: bỏ qua google-services.json trong git |
| 18 | 2026-10-14 10:07 | [`359e293`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/359e293) | Thanhdu14 | Commit | chore(firebase): thêm plugin google-services và Firebase BoM |
| 19 | 2026-10-14 11:25 | [`85c5348`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/85c5348) | Thanhdu14 | Commit | chore(firestore): thêm cấu hình Firebase, Rules nền và test Emulator |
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
| 31 | 2026-10-16 09:05 | [`58a2f96`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/58a2f96) | Thanhdu14 | Commit | docs(report): hồ sơ nộp bài tuần 1-2 (AI Usage Declaration, Git Commit Log Total, báo cáo tuần) |
| 32 | 2026-10-19 12:37 | [`4a751e7`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/4a751e7) | Thanhdu14 | Commit | docs(auth): thêm chế độ khách cho spec 010 và 011 |
| 33 | 2026-10-19 12:37 | [`cfb8dbf`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/cfb8dbf) | Thanhdu14 | Commit | docs(search): thêm plan, research, data-model, contracts và tasks spec 020 |
| 34 | 2026-10-19 13:14 | [`2feffcc`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/2feffcc) | Thanhdu14 | Commit | chore(core): thêm Hilt, phiên đăng nhập, điều hướng, chế độ khách và theme SmashNow |
| 35 | 2026-10-19 13:21 | [`9cc0d36`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/9cc0d36) | Thanhdu14 | Commit | feat(auth): thêm validation, AuthError, AuthRepository, on-signup và chuỗi giao diện đăng nhập |
| 36 | 2026-10-19 14:09 | [`ca7b1bd`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/ca7b1bd) | Thanhdu14 | Commit | feat(auth): thêm Edge Function on-signup, xác thực token dùng chung và Rules cho users |
| 37 | 2026-10-19 14:28 | [`1a892c6`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/1a892c6) | Thanhdu14 | Commit | feat(auth): thêm màn hình đăng nhập email theo wireframe |
| 38 | 2026-10-19 14:34 | [`2b3017f`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/2b3017f) | Thanhdu14 | Commit | feat(auth): thêm đăng nhập Google, bước Hoàn tất tài khoản và liên kết tài khoản |
| 39 | 2026-10-19 14:48 | [`267310b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/267310b) | Thanhdu14 | Merge | Merge branch 'feature/01-account-signup-server' into feature/01-account-auth-domain |
| 40 | 2026-10-19 23:23 | [`b587f94`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/b587f94) | Nguyen Thanh Du | Merge | Merge pull request #35 from ThanhDu14/feature/01-account-core |
| 41 | 2026-10-19 23:24 | [`52f2a8e`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/52f2a8e) | Nguyen Thanh Du | Merge | Merge pull request #37 from ThanhDu14/feature/120-admin-tasks |
| 42 | 2026-10-19 23:25 | [`680dd77`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/680dd77) | Nguyen Thanh Du | Merge | Merge pull request #36 from ThanhDu14/060-my-bookings |
| 43 | 2026-10-19 23:30 | [`0f11a11`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/0f11a11) | Thanhdu14 | Merge | Merge remote-tracking branch 'origin/main' into feature/01-account-auth-domain |
| 44 | 2026-10-19 23:46 | [`417b843`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/417b843) | Thanhdu14 | Commit | feat(auth): thêm đăng ký email, màn hình chờ khởi tạo và banner xác minh email |
| 45 | 2026-10-19 23:49 | [`933f589`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/933f589) | Thanhdu14 | Commit | feat(auth): thêm màn hình quên mật khẩu |
| 46 | 2026-10-19 23:57 | [`aecd299`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/aecd299) | Thanhdu14 | Commit | feat(auth): thêm đăng nhập bằng số điện thoại và mã OTP |
| 47 | 2026-10-20 00:06 | [`7ca49ca`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/7ca49ca) | Thanhdu14 | Commit | chore(auth): hoàn thiện spec 010 (tài liệu CSDL, README, Espresso, sửa layout) |
| 48 | 2026-10-20 00:07 | [`acb6b51`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/acb6b51) | Thanhdu14 | Commit | docs(ai-log): ghi log implement spec 010 (US1, US3, US5, Polish) |
| 49 | 2026-10-20 01:18 | [`6e8c8ea`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/6e8c8ea) | Thanhdu14 | Commit | fix(auth): dùng Sign in with Google để máy chưa có tài khoản Google vẫn đăng nhập được |
| 50 | 2026-10-23 08:32 | [`5a67404`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/5a67404) | Thanhdu14 | Commit | chore: bỏ qua file zip báo cáo tuần |
| 51 | 2026-10-23 08:32 | [`f4091d8`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/f4091d8) | Thanhdu14 | Commit | test(auth): chạy được Espresso đăng ký/đăng nhập trên Firebase Emulator |
| 52 | 2026-10-23 08:32 | [`0ea1a42`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/0ea1a42) | Thanhdu14 | Commit | docs(auth): ghi kết quả T005, T075, T076 và thêm ảnh chụp M1, M12, M18 |
| 53 | 2026-10-23 22:27 | [`eb6c918`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/eb6c918) | Thanhdu14 | Commit | docs(reports): thêm kế hoạch triển khai tuần 4 |
| 54 | 2026-10-25 13:29 | [`54d8412`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/54d8412) | Nguyen Thanh Du | Merge | Merge pull request #41 from ThanhDu14/feature/seed-demo-data |
| 55 | 2026-10-25 14:09 | [`74a2fba`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/74a2fba) | Thanhdu14 | Commit | docs(court-detail): lập plan, chia task và sửa theo phân tích chéo spec 030 |
| 56 | 2026-10-25 14:09 | [`feb212b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/feb212b) | Thanhdu14 | Commit | docs(ai-log): ghi log plan, tasks, analyze spec 030 |
| 57 | 2026-10-25 14:37 | [`67f678b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/67f678b) | Thanhdu14 | Commit | chore(core): mở rộng session cho spec 011 (AppMode, SignOutHook, StorageUrls) |
| 58 | 2026-10-25 15:31 | [`6c65d5c`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/6c65d5c) | Thanhdu14 | Commit | feat(account): trang Tài khoản, sửa hồ sơ và đăng xuất (spec 011 2C, US1, US2) |
| 59 | 2026-10-25 15:31 | [`a14f790`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/a14f790) | Thanhdu14 | Commit | docs(ai-log): ghi log hai lần /speckit-implement spec 011 (mục 24, 25) |
| 60 | 2026-10-27 10:16 | [`c2b7a94`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/c2b7a94) | Thanhdu14 | Commit | feat(account): mục chủ sân và đổi chế độ trên trang Tài khoản (spec 011 US3, US4) - OwnerSectionResolver (hàm thuần) chọn trạng thái mục chủ sân theo 6 dòng bảng R6:   đăng ký, đang chờ duyệt, bị từ chối, bị thu hồi quyền, đã là chủ sân - OwnerApplicationRepository: lắng nghe hồ sơ đăng ký gần nhất, chỉ mở listener khi   ownerStatus là PENDING hoặc REJECTED - SwitchModeUseCase bọc AppModeController.switchTo, ánh xạ OwnerRevokedException   thành AccountError.OwnerRevoked kèm lý do - Khối "Chế độ đang dùng" (Người chơi / Quản lý sân) trong fragment_account.xml - Test OwnerSectionResolver, SwitchModeUseCase, AccountViewModel (owner, mode);   ảnh Q13, Q15, Q16 vào docs/features/01-account/screenshots - Đánh dấu T057–T065, bổ sung quickstart |
| 61 | 2026-10-28 10:54 | [`15fa357`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/15fa357) | Nguyen Thanh Du | Merge | Merge pull request #43 from ThanhDu14/feature/040-booking-slot-grid |
| 62 | 2026-10-28 13:54 | [`3093edd`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/3093edd) | Thanhdu14 | Merge | Merge remote-tracking branch 'origin/main' into feature/01-account-profile |
| 63 | 2026-10-29 08:05 | [`3b24769`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/3b24769) | Thanhdu14 | Commit | docs(specs): add plan, research, data model, contracts and tasks for 021 court map and 022 AI court search |
| 64 | 2026-10-29 08:22 | [`97029f9`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/97029f9) | Thanhdu14 | Commit | feat(account): xác nhận lại danh tính dùng chung cho US5–US7 (spec 011 Phase 2B) |
| 65 | 2026-10-29 08:26 | [`92e0a00`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/92e0a00) | Thanhdu14 | Commit | feat(account): đổi mật khẩu trên trang Tài khoản (spec 011 US5) |
| 66 | 2026-10-30 23:11 | [`e93c96a`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/e93c96a) | Nguyen Thanh Du | Merge | Merge pull request #46 from ThanhDu14/docs/week4-report |
| 67 | 2026-10-30 23:13 | [`c54c73f`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/c54c73f) | Thanhdu14 | Merge | Merge remote-tracking branch 'origin/main' into feature/01-account-profile |
| 68 | 2026-10-30 23:13 | [`15158f9`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/15158f9) | Thanhdu14 | Merge | Merge remote-tracking branch 'origin/main' into feature/01-account-profile |
| 69 | 2026-10-30 23:43 | [`b8b0f9b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/b8b0f9b) | Thanhdu14 | Commit | fix(owner-venue): chủ sân đọc được danh sách cơ sở của mình (spec 111) |
| 70 | 2026-10-30 23:43 | [`cdcc7e4`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/cdcc7e4) | Thanhdu14 | Commit | feat(account): mục Sân yêu thích trên trang Tài khoản (spec 011, 070) |
| 71 | 2026-10-30 23:43 | [`d2017c8`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/d2017c8) | Thanhdu14 | Commit | feat(core): BottomNav người chơi, OwnerNav chủ sân và chuyển chế độ |
| 72 | 2026-11-04 12:17 | [`1cad656`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/1cad656) | Thanhdu14 | Commit | feat(account): đổi email đăng nhập và đồng bộ users.email (spec 011 US7) |
| 73 | 2026-11-04 12:40 | [`df7fb11`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/df7fb11) | Thanhdu14 | Commit | feat(account): khung xóa tài khoản dùng chung trong _shared (spec 011 US6) |
| 74 | 2026-11-04 12:40 | [`6df728b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/6df728b) | Thanhdu14 | Commit | feat(account): Edge Function delete-account và delete-account-sweeper (spec 011 US6) |
| 75 | 2026-11-04 12:46 | [`71b9cf2`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/71b9cf2) | Thanhdu14 | Commit | feat(account): màn hình Xóa tài khoản trên app (spec 011 US6) |
| 76 | 2026-11-04 12:52 | [`87f7b2e`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/87f7b2e) | Thanhdu14 | Commit | fix(account): bỏ dòng import mẫu trong comment helper xóa tài khoản (spec 011 US6) |
| 77 | 2026-11-04 12:52 | [`c84e3d9`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/c84e3d9) | Thanhdu14 | Commit | docs(account): cập nhật README database, checklist Q1–Q28 và mẫu SC-009 (spec 011 Polish) |
| 78 | 2026-11-04 14:57 | [`e45b067`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/e45b067) | Thanhdu14 | Commit | feat(court): thư viện, tài nguyên và phần core dùng chung cho chi tiết sân (spec 030 Foundational) |
| 79 | 2026-11-04 15:11 | [`22d93a4`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/22d93a4) | Thanhdu14 | Commit | feat(court): repository, model và nav graph chi tiết sân (spec 030 Foundational) |
| 80 | 2026-11-04 15:14 | [`4466398`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/4466398) | Thanhdu14 | Commit | feat(court): test Rules đọc chi tiết sân VD-1 → VD-10 và seed đánh giá demo-k3 (spec 030 Foundational) |
| 81 | 2026-11-04 15:25 | [`346919b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/346919b) | Thanhdu14 | Commit | feat(court): màn chi tiết sân – thông tin, ảnh, sân con, tiện ích và nút Đặt sân (spec 030 US1) |
| 82 | 2026-11-04 15:29 | [`d9d2adc`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/d9d2adc) | Thanhdu14 | Commit | feat(court): bảng giá theo nhóm ngày và giá khung bạn chọn (spec 030 US2) |
| 83 | 2026-11-06 09:03 | [`5e0c7f5`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/5e0c7f5) | Thanhdu14 | Commit | docs(account): bỏ tab Tài khoản, mở trang Tài khoản từ avatar ở header (spec 011 US8) |
| 84 | 2026-11-06 09:03 | [`d6b2993`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/d6b2993) | Thanhdu14 | Commit | feat(account): header dùng chung có avatar, bỏ tab Tài khoản ở thanh dưới người chơi (spec 011 US8) |
| 85 | 2026-11-06 09:03 | [`6a4f820`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/6a4f820) | Thanhdu14 | Merge | Merge branch 'feature/01-account-avatar-header' into feature/03-court-detail-impl |
| 86 | 2026-11-06 09:29 | [`2af80a1`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/2af80a1) | Thanhdu14 | Commit | feat(court): bản đồ, số điện thoại, khoảng cách và 3 đánh giá mới nhất (spec 030 US3, US4) |
| 87 | 2026-11-06 09:29 | [`a026a40`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/a026a40) | Thanhdu14 | Commit | docs(search): tách Trang chủ và Tìm kiếm thành 2 tab, thanh dưới 5 tab (spec 020, 2026-11-06) |
| 88 | 2026-11-06 09:29 | [`1d08923`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/1d08923) | Thanhdu14 | Commit | feat(nav): thêm tab Tìm kiếm, sắp lại thanh dưới người chơi (spec 020 FR-028) |
| 89 | 2026-11-06 09:29 | [`f2b4315`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/f2b4315) | Thanhdu14 | Commit | feat(search): Trang chủ hiện danh sách sân, bấm thẻ mở chi tiết sân rồi đặt sân (spec 020 US5) |
| 90 | 2026-11-06 14:37 | [`75d2463`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/75d2463) | Nguyen Thanh Du | Merge | Merge pull request #53 from ThanhDu14/feature/112-owner-operations-implement |
| 91 | 2026-11-06 14:44 | [`dc16d37`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/dc16d37) | Thanhdu14 | Merge | Merge branch 'main' into feature/03-court-detail-impl |
| 92 | 2026-11-06 14:44 | [`5847b9b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/5847b9b) | Thanhdu14 | Commit | test(home): bỏ HomeTempBookingEntryTest vì màn Trang chủ tạm đã thay bằng danh sách sân (spec 020 US5) |

### Thành viên 2 (B): 24120184 – Lê Quốc Hưng

Git username: `LqHung06`, `Lê Quốc Hưng` · 42 commit nội dung, 17 merge commit.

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
| 21 | 2026-10-19 18:07 | [`cad575e`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/cad575e) | Lê Quốc Hưng | Merge | Merge pull request #32 from ThanhDu14/feature/09-community-chat |
| 22 | 2026-10-19 18:07 | [`147d852`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/147d852) | Lê Quốc Hưng | Merge | Merge pull request #33 from ThanhDu14/feature/01-account-guest-mode |
| 23 | 2026-10-19 18:08 | [`e4ddadf`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/e4ddadf) | Lê Quốc Hưng | Merge | Merge pull request #34 from ThanhDu14/feature/02-court-search-plan |
| 24 | 2026-10-19 18:56 | [`cedb9f2`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/cedb9f2) | LqHung06 | Commit | docs(040): generate implementation tasks for booking slot grid |
| 25 | 2026-10-19 19:02 | [`698731f`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/698731f) | LqHung06 | Commit | docs(040): refine tasks and contracts after speckit-analyze |
| 26 | 2026-10-19 19:14 | [`e0db6d4`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/e0db6d4) | LqHung06 | Commit | docs(041): generate implementation tasks for weekly recurring booking |
| 27 | 2026-10-19 19:21 | [`9e7c055`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/9e7c055) | LqHung06 | Commit | docs(041): refine spec entities, standardize Safe Args, and update AI log |
| 28 | 2026-10-19 19:32 | [`137372d`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/137372d) | LqHung06 | Commit | docs(050): generate tasks.md and update AI log |
| 29 | 2026-10-19 19:39 | [`86fc56e`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/86fc56e) | LqHung06 | Commit | docs(050): standardize HoldToPaymentArgs across 050/060, refine voucher attributes and update AI log |
| 30 | 2026-10-19 19:48 | [`6227fa0`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/6227fa0) | LqHung06 | Commit | docs(060): generate tasks.md and update AI log |
| 31 | 2026-10-19 19:56 | [`f6a7802`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/f6a7802) | LqHung06 | Commit | docs(060): refine data-model and tasks after speckit-analyze, update AI log |
| 32 | 2026-10-23 22:31 | [`5786bb3`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/5786bb3) | Lê Quốc Hưng | Merge | Merge pull request #39 from ThanhDu14/feature/01-account-auth-domain |
| 33 | 2026-10-26 17:19 | [`4fdde1b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/4fdde1b) | Lê Quốc Hưng | Merge | Merge pull request #42 from ThanhDu14/feature/03-court-detail-plan |
| 34 | 2026-10-26 20:40 | [`e1fd1a0`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/e1fd1a0) | Lê Quốc Hưng | Commit | feat(040): implement domain and data layers for booking slot     ￹grid (T001-T022) |
| 35 | 2026-10-26 21:58 | [`42e7dd2`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/42e7dd2) | Lê Quốc Hưng | Commit | fix(040): review follow-ups — Locale warnings, missing tests, AppError.Conflict |
| 36 | 2026-10-26 23:50 | [`ec41041`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/ec41041) | Lê Quốc Hưng | Commit | feat(booking): implement Phase 4 UI and slot grid interaction (spec 040) |
| 37 | 2026-10-27 02:16 | [`379bfbc`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/379bfbc) | Lê Quốc Hưng | Commit | feat(booking): complete spec 040 matrix grid, confirmation screen and test     ￹integration |
| 38 | 2026-10-27 09:42 | [`0b9a41d`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/0b9a41d) | Lê Quốc Hưng | Commit | feat(booking): add display-only payment UI and per-court slot limits |
| 39 | 2026-10-27 11:28 | [`7034fbf`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/7034fbf) | Lê Quốc Hưng | Commit | feat(booking): connect feature 040 to real seed data and remove mocks |
| 40 | 2026-10-27 13:13 | [`9f1268c`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/9f1268c) | Lê Quốc Hưng | Commit | feat(booking): merge firestore rules, fix confirm bottom payment display and court header restore |
| 41 | 2026-11-02 21:06 | [`8db7e44`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/8db7e44) | Lê Quốc Hưng | Merge | Merge pull request #47 from ThanhDu14/feature/01-account-profile |
| 42 | 2026-11-02 23:34 | [`f8495cb`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/f8495cb) | Lê Quốc Hưng | Commit | feat(auth): add temporary entry button from Home to booking slot grid (040) |
| 43 | 2026-11-02 23:35 | [`6136cd0`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/6136cd0) | Lê Quốc Hưng | Commit | feat(booking): allow multi-block selection and single-slot gap resolution dialog (040) |
| 44 | 2026-11-02 23:35 | [`dafb561`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/dafb561) | Lê Quốc Hưng | Commit | feat(booking): implement domain and data layer for weekly recurring booking (041) |
| 45 | 2026-11-02 23:35 | [`783c8c7`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/783c8c7) | Lê Quốc Hưng | Commit | feat(booking): implement recurring booking UI with session summary, conflict resolution and dark mode (041) |
| 46 | 2026-11-02 23:35 | [`10abd51`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/10abd51) | Lê Quốc Hưng | Commit | docs(spec-041): update tasks checklist and dev logs for weekly recurring booking |
| 47 | 2026-11-03 00:57 | [`0829d40`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/0829d40) | Lê Quốc Hưng | Commit | feat(security): add firestore security rules and tests for recurringGroups and bookings (041) |
| 48 | 2026-11-03 00:57 | [`1ecb0fc`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/1ecb0fc) | Lê Quốc Hưng | Commit | feat(booking): set booking session status to HOLD in mapper and add T042 integration test |
| 49 | 2026-11-04 19:00 | [`af66060`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/af66060) | Lê Quốc Hưng | Commit | perf(booking): optimize data layer with metadata cache, busy slot filter, and server time sync |
| 50 | 2026-11-04 19:00 | [`5a60b15`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/5a60b15) | Lê Quốc Hưng | Commit | fix(booking): handle expired HELD slots and guard 500-write transaction limit |
| 51 | 2026-11-04 19:00 | [`3eb157f`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/3eb157f) | Lê Quốc Hưng | Commit | perf(booking): parallelize initial UI load and add stable requestId with expiry ticker |
| 52 | 2026-11-04 19:00 | [`c6983e7`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/c6983e7) | Lê Quốc Hưng | Commit | docs(ai-log): document P0 optimization and concurrency improvements in AI_log_2 |
| 53 | 2026-11-04 20:30 | [`0a49bd2`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/0a49bd2) | Lê Quốc Hưng | Commit | perf(booking): optimize 040 slot grid responsiveness (P1-2, P1-3, P1-1) |
| 54 | 2026-11-04 21:08 | [`95647d1`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/95647d1) | Lê Quốc Hưng | Commit | perf(040): toi uu phan hoi luoi slot, triet tieu lag doi ngay va cap nhat delta (P1) |
| 55 | 2026-11-04 22:32 | [`5723829`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/5723829) | Lê Quốc Hưng | Commit | perf(booking): tối ưu view cache và pre-warm màn lưới 040 mở tức thì |
| 56 | 2026-11-04 22:41 | [`c112062`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/c112062) | Lê Quốc Hưng | Merge | Merge pull request #48 from ThanhDu14/feature/041-weekly-recurring-booking |
| 57 | 2026-11-06 07:55 | [`d6f6acf`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/d6f6acf) | Lê Quốc Hưng | Merge | Merge pull request #49 from ThanhDu14/feature/01-account-profile |
| 58 | 2026-11-06 07:56 | [`936fd95`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/936fd95) | Lê Quốc Hưng | Merge | Merge pull request #50 from ThanhDu14/feature/070-review-us1 |
| 59 | 2026-11-06 10:03 | [`a41fdf3`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/a41fdf3) | Lê Quốc Hưng | Merge | Merge pull request #52 from ThanhDu14/feature/02-court-map-plan |

### Thành viên 3 (C): 24120294 – Nguyễn Đức Duy

Git username: `DucDuyNguyen15-IT`, `DuckDee` · 40 commit nội dung, 10 merge commit.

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
| 22 | 2026-10-16 10:10 | [`b68dae4`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/b68dae4) | DucDuyNguyen15-IT | Commit | docs(dropin): chia task triển khai spec 081 hàng chờ |
| 23 | 2026-10-16 10:10 | [`8e0cc9d`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/8e0cc9d) | DucDuyNguyen15-IT | Commit | docs(dropin): cập nhật đường dẫn test Rules theo firestore-tests trên main |
| 24 | 2026-10-16 10:13 | [`c2b4c07`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/c2b4c07) | DucDuyNguyen15-IT | Commit | docs(dropin): sửa tasks spec 081 theo kết quả speckit-analyze |
| 25 | 2026-10-16 10:15 | [`f2bf108`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/f2bf108) | DucDuyNguyen15-IT | Commit | docs(review): đồng bộ tasks 070, 080 với spec 010 và cấu hình Firebase, Supabase trên main |
| 26 | 2026-10-16 10:43 | [`baa60f7`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/baa60f7) | DucDuyNguyen15-IT | Commit | docs(community): plan kỹ thuật spec 090 nhóm/CLB và bảng tin (research, data-model, contracts, quickstart) |
| 27 | 2026-10-16 10:48 | [`28a7a8c`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/28a7a8c) | DucDuyNguyen15-IT | Commit | docs(community): chia task triển khai spec 090 |
| 28 | 2026-10-16 10:50 | [`538c24c`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/538c24c) | DucDuyNguyen15-IT | Commit | docs(community): sửa plan, tasks spec 090 theo kết quả speckit-analyze |
| 29 | 2026-10-16 10:59 | [`2aa2183`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/2aa2183) | DucDuyNguyen15-IT | Commit | docs(chat): plan kỹ thuật spec 091 chat nhóm và chat với chủ sân |
| 30 | 2026-10-16 11:03 | [`22b4a44`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/22b4a44) | DucDuyNguyen15-IT | Commit | docs(chat): chia task triển khai spec 091 |
| 31 | 2026-10-16 11:06 | [`9fd6479`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/9fd6479) | DucDuyNguyen15-IT | Commit | docs(chat): sửa plan, tasks spec 091 theo kết quả speckit-analyze |
| 32 | 2026-10-19 23:27 | [`33bc991`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/33bc991) | DuckDee | Merge | Merge pull request #38 from ThanhDu14/feature/01-account-guest-mode |
| 33 | 2026-10-23 22:30 | [`5d2650e`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/5d2650e) | DuckDee | Merge | Merge pull request #40 from ThanhDu14/docs/week4-plan |
| 34 | 2026-10-24 05:34 | [`ec047fc`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/ec047fc) | DucDuyNguyen15-IT | Commit | chore(seed): thêm package seed và danh mục quận, tiện ích |
| 35 | 2026-10-24 05:34 | [`c22f7dc`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/c22f7dc) | DucDuyNguyen15-IT | Commit | feat(seed): thêm dữ liệu 10 sân cầu lông |
| 36 | 2026-10-24 05:34 | [`5592316`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/5592316) | DucDuyNguyen15-IT | Commit | feat(seed): script nạp venues, courts, priceRules vào Firestore |
| 37 | 2026-10-24 05:34 | [`8e58c56`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/8e58c56) | DucDuyNguyen15-IT | Commit | docs(seed): hướng dẫn chạy seed và các điểm cần nhóm chốt |
| 38 | 2026-10-30 10:38 | [`be64262`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/be64262) | DucDuyNguyen15-IT | Commit | chore(core): thêm Coil, UiState/StateViews dùng chung và VenueSummary |
| 39 | 2026-10-30 10:38 | [`b1c76b0`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/b1c76b0) | DucDuyNguyen15-IT | Commit | feat(review): sân yêu thích – Rules, repository, màn danh sách và nút trái tim (spec 070 US3) |
| 40 | 2026-10-30 10:38 | [`27cdd60`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/27cdd60) | DucDuyNguyen15-IT | Commit | feat(review): gắn trái tim vào lưới đặt sân và nút tạm ở trang chủ để demo |
| 41 | 2026-10-30 16:27 | [`18db820`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/18db820) | DucDuyNguyen15-IT | Commit | feat(review): Rules đọc reviews và test R1–R9 (spec 070 T022, T023) |
| 42 | 2026-10-30 16:27 | [`a2b6528`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/a2b6528) | DucDuyNguyen15-IT | Commit | feat(review): thêm index Firestore cho danh sách và bộ lọc đánh giá (spec 070 T024) |
| 43 | 2026-10-30 16:29 | [`0f0e887`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/0f0e887) | DucDuyNguyen15-IT | Commit | feat(review): mã lỗi ReviewError và DTO gọi Edge Function review (spec 070 T013) |
| 44 | 2026-10-30 16:35 | [`ba70aaa`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/ba70aaa) | DucDuyNguyen15-IT | Commit | docs(ai-log): ghi log triển khai sân yêu thích, tài liệu test và phần nền đánh giá spec 070 |
| 45 | 2026-10-30 16:47 | [`001f97f`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/001f97f) | DucDuyNguyen15-IT | Commit | fix(core): khai báo ACCESS_LOCAL_NETWORK cho bản debug để gọi Firebase Emulator, Supabase local |
| 46 | 2026-10-30 19:35 | [`db4cfd1`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/db4cfd1) | DuckDee | Merge | Merge pull request #44 from ThanhDu14/feature/070-review-favorite |
| 47 | 2026-10-30 22:29 | [`d6c2875`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/d6c2875) | DucDuyNguyen15-IT | Commit | feat(core): thêm loading SmashNow ở màn khởi động |
| 48 | 2026-10-30 22:30 | [`65c31a9`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/65c31a9) | DucDuyNguyen15-IT | Commit | fix(review): hiện sân tạm ngừng khi Rules chặn đọc cơ sở không ACTIVE |
| 49 | 2026-11-06 00:41 | [`bb9fda1`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/bb9fda1) | DucDuyNguyen15-IT | Commit | feat(070): US1 viết đánh giá sân (Edge Function review + màn hình Android) |
| 50 | 2026-11-06 00:57 | [`48664b4`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/48664b4) | DucDuyNguyen15-IT | Commit | docs(ai-log): ghi mục 29 triển khai US1 spec 070 |

### Thành viên 4 (D): 24120211 – Lê Công Minh Nhựt

Git username: `Nhut`, `lecongminhnhut`, `Lê Công Minh Nhựt` · 36 commit nội dung, 5 merge commit.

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
| 17 | 2026-10-19 20:07 | [`5b920df`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/5b920df) | Nhut | Commit | feat(notification): refine notification implementation tasks |
| 18 | 2026-10-19 20:30 | [`190128a`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/190128a) | Nhut | Commit | feat(owner): add owner onboarding implementation tasks |
| 19 | 2026-10-19 21:11 | [`ec76893`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/ec76893) | Nhut | Commit | fix(owner): refine venue setup tasks after analysis |
| 20 | 2026-10-19 21:35 | [`5b74ed1`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/5b74ed1) | Nhut | Commit | feat(owner): add owner operations implementation tasks |
| 21 | 2026-10-19 21:57 | [`9037fc8`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/9037fc8) | Nhut | Commit | feat(admin): add admin implementation tasks |
| 22 | 2026-10-20 13:35 | [`cd385d1`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/cd385d1) | Nhut | Commit | fix(admin): correct requirement traceability matrix |
| 23 | 2026-10-29 20:03 | [`e9be5ec`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/e9be5ec) | Nhut | Commit | feat(owner-venue): implement venue management with pending write-contract safeguards |
| 24 | 2026-10-30 09:31 | [`a8812b4`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/a8812b4) | Nhut | Commit | feat(owner-venue): implement price rules management, minPricePerHour sync, and venue onboarding redirect |
| 25 | 2026-10-30 10:07 | [`5ce53f0`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/5ce53f0) | Nhut | Commit |  feat(owner-venue): implement atomic slot locking, unlock safeguards, and calendar grid UI |
| 26 | 2026-10-30 10:35 | [`f399499`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/f399499) | Nhut | Commit | feat(owner-venue): establish recurring integration contract and verify UI accessibility |
| 27 | 2026-10-30 19:37 | [`1b3968a`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/1b3968a) | Lê Công Minh Nhựt | Merge | Merge pull request #45 from ThanhDu14/feature/111-owner-venue-setup-implement |
| 28 | 2026-11-04 23:41 | [`2848b1a`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/2848b1a) | Nhut | Commit | chore: fix tests and configure debug role override for feature 111 |
| 29 | 2026-11-05 13:46 | [`60863f6`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/60863f6) | Nhut | Commit | feat(owner): refine Feature 111 UI to match design references |
| 30 | 2026-11-05 14:33 | [`b75a9a4`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/b75a9a4) | Nhut | Commit | feat(110-owner-onboarding): implement draft validation and record approved design decisions |
| 31 | 2026-11-05 16:05 | [`5806099`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/5806099) | Nhut | Commit | feat(110-owner-onboarding): implement owner onboarding and application workflow |
| 32 | 2026-11-05 17:04 | [`081c8c3`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/081c8c3) | Nhut | Commit | feat(110-owner-onboarding): hoàn thiện upload, theo dõi hồ sơ và kiểm thử lifecycle |
| 33 | 2026-11-05 17:58 | [`b6595a9`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/b6595a9) | Nhut | Commit | feat(110-owner-onboarding): add signed document downloads and verify local storage integration |
| 34 | 2026-11-05 21:29 | [`7c7562b`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/7c7562b) | Nhut | Commit | feat(owner): add Feature 112 dashboard and realtime calendar |
| 35 | 2026-11-05 23:04 | [`24ac081`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/24ac081) | Nhut | Commit | feat(owner): add Feature 112 operations screens and domain flows |
| 36 | 2026-11-06 09:30 | [`ea73618`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/ea73618) | Nhut | Commit | feat(owner): refine Feature 112 UI layouts to match wireframe designs |
| 37 | 2026-11-06 12:04 | [`f472614`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/f472614) | Nhut | Commit | feat(owner): implement Feature 112 backend edge functions, repositories, and unit tests |
| 38 | 2026-11-06 12:27 | [`4a3208d`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/4a3208d) | Nhut | Commit | test(owner): run connected UI layout tests on device and complete all 58 tasks |
| 39 | 2026-11-06 12:42 | [`51dda8e`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/51dda8e) | Nhut | Commit | test(owner-onboarding): fix status layout XML and verify connected UI tests on device |
| 40 | 2026-11-06 12:57 | [`82bc386`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/82bc386) | Nhut | Commit | fix(auth): remove temporary debug role override in FirebaseSessionManager |
| 41 | 2026-11-06 06:07 | [`a9d4b4f`](https://github.com/ThanhDu14/Mobile-Project-Booking/commit/a9d4b4f) | Lê Công Minh Nhựt | Merge | Merge branch 'main' into feature/112-owner-operations-implement |

