# Usability evaluation — Feature 110

## Mục tiêu

Đánh giá SC-001: ít nhất 90% người tham gia thuộc nhóm người dùng mục tiêu hoàn tất biểu mẫu hợp lệ và gửi hồ sơ trong tối đa 5 phút, không được hướng dẫn trực tiếp.

## Trạng thái

Kịch bản và biểu mẫu đã chuẩn bị. Trong lượt triển khai 2026-11-05 không tổ chức phiên người dùng và không ghi nhận người tham gia; không có kết quả nào được suy diễn. T035 vẫn mở cho tới khi có tối thiểu 10 kết quả thực tế. Khi ghi phiên, nêu rõ map provider/pin tương tác còn phụ thuộc Feature 021 và phiên bản build được đánh giá.

## Lượt mô phỏng ngày 26/12/2026

Mười tài khoản PLAYER ảo, mỗi tài khoản có một hồ sơ riêng. Vivo V2247 Android 15 chạy APK `.adminlocal` 1.0 (1), SHA-256 `EE9034748788753EF70B526E3E82AF8585AAAD10558A9571A93DCB85DF6B7737`, với Firebase Emulator và Supabase Storage local. Instrumentation mở form, điền dữ liệu, dùng ảnh demo qua file picker, gửi và dừng đồng hồ khi UI hiện chờ duyệt. Ca kiểm tra tiếp tục đọc Firestore từ server để xác nhận `ownerStatus=PENDING`.

| Mẫu ảo | Thời gian đến PENDING (giây) | Mẫu ảo | Thời gian đến PENDING (giây) |
|---|---:|---|---:|
| 1 | 10,257 | 6 | 7,751 |
| 2 | 8,301 | 7 | 8,097 |
| 3 | 7,790 | 8 | 7,454 |
| 4 | 7,702 | 9 | 7,486 |
| 5 | 7,726 | 10 | 7,375 |

Kết quả mô phỏng là **10/10 trong 5 phút**. T035 vẫn mở cho khảo sát người dùng mục tiêu thực tế theo SC-001. [Log 10 lượt](validation/2026-12-26/virtual-onboarding.log) · [Ảnh PENDING](validation/2026-12-26/pending.png)

## Kịch bản điều phối

1. Dùng bản build được ghi lại ở biểu mẫu; chuẩn bị tài khoản PLAYER/NONE và dữ liệu demo, gồm ảnh cơ sở/giấy tờ JPEG, PNG hoặc WebP dưới 2 MB.
2. Đưa thiết bị cho người tham gia và chỉ đọc nguyên văn: “Bạn muốn đăng ký làm chủ sân cầu lông của mình. Hãy hoàn thành và gửi hồ sơ trong ứng dụng.”
3. Bắt đầu giờ khi người tham gia mở luồng đăng ký. Không gợi ý vị trí nút, trường cần điền, định dạng ảnh hay cách sửa lỗi.
4. Dừng giờ khi ứng dụng xác nhận gửi thành công và hiển thị PENDING. Nếu người tham gia bỏ cuộc hoặc hết 5 phút, ghi chưa hoàn tất.
5. Ghi lỗi quan sát được, câu hỏi người tham gia tự nêu và mọi lỗi kỹ thuật. Không thu ảnh giấy tờ thật, số điện thoại thật hoặc thông tin định danh.
6. Lặp lại với người tham gia tiếp theo; không dùng lại draft hoặc application trước đó.

## Bảng kết quả

| # | Mã người tham gia (ẩn danh) | Nhóm mục tiêu phù hợp? | Hoàn tất ≤5 phút? | Thời gian (giây) | Số lỗi/điểm vướng | Ghi chú quan sát | Build/thiết bị |
|---:|---|---|---|---:|---:|---|---|
| 1 |  |  |  |  |  |  |  |
| 2 |  |  |  |  |  |  |  |
| 3 |  |  |  |  |  |  |  |
| 4 |  |  |  |  |  |  |  |
| 5 |  |  |  |  |  |  |  |
| 6 |  |  |  |  |  |  |  |
| 7 |  |  |  |  |  |  |  |
| 8 |  |  |  |  |  |  |  |
| 9 |  |  |  |  |  |  |  |
| 10 |  |  |  |  |  |  |  |

## Tổng kết sau phiên thử

- Ngày/địa điểm và người điều phối:
- Build/commit ID:
- Thiết bị, kích thước và theme:
- Số người đủ điều kiện:
- Số người hoàn tất trong ≤5 phút:
- Tỷ lệ hoàn tất:
- T035 đạt ngưỡng ≥90%? (Có/Không):
- Các điểm vướng lặp lại và thay đổi đề xuất:
- Đường dẫn tới minh chứng đã ẩn danh (nếu có):

Chỉ đánh dấu T035 `[X]` khi đủ 10 dòng kết quả thực tế và tỷ lệ hoàn tất đạt ngưỡng của SC-001. Không điền kết quả giả định hoặc dữ liệu cá nhân thật vào repo.
