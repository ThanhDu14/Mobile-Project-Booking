# Chuyển khoản và phiếu đặt sân

Wireframe cho bản học tập. Số liệu minh họa đơn 175.000 đ áp dụng cọc 30%, làm tròn lên nghìn đồng. Khung QR chỉ là ký hiệu.

```text
 ╭────────────────────────────────────────╮
 │ ‹         Chuyển khoản                 │
 │          Còn giữ chỗ 14:59             │
 │                                        │
 │         ╭──────────────────╮           │
 │         │                  │           │
 │         │  QR thử nghiệm   │           │
 │         │                  │           │
 │         ╰──────────────────╯           │
 │                53.000 đ                │
 │                                        │
 │ Ngân hàng                    MBBank    │
 │ Số tài khoản          •••• 0123  [⧉]   │
 │ Chủ tài khoản               SAN DEMO   │
 │ Nội dung            SNPABCDEFGH  [⧉]   │
 │                                        │
 │       ◌ Đang chờ xác nhận              │
 │      [ Mô phỏng đã chuyển ]            │
 │  ╭──────────────────────────────────╮  │
 │  │   Đổi sang thanh toán tại sân    │  │
 │  ╰──────────────────────────────────╯  │
 ╰────────────────────────────────────────╯
```

- Đồng hồ dùng hạn của máy chủ. Mở lại ứng dụng giữ nguyên hạn.
- Hai nút sao chép lấy số tài khoản và nội dung chuyển khoản. TalkBack đọc số tiền, người nhận và mã.
- Nút mô phỏng chỉ dành cho môi trường thử có bật tính năng. Khi hết hạn, làm mờ QR và dừng chờ.
- Sau khi máy chủ xác nhận, [phiếu đặt sân](05_payment-promotion_buoc2_hoa-don-dien-tu.png) hiển thị tiền đã trả 53.000 đ và còn lại 122.000 đ. Đơn vẫn chờ chủ sân duyệt.
