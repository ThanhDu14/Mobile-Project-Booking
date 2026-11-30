package com.example.booking_app.core.format

/**
 * Bỏ dấu cách, chấm, gạch, ngoặc mà người dùng hay gõ trong số điện thoại (Postel: nhận rộng, lưu chuẩn):
 * `0901.234 567` → `0901234567`. Kiểm hợp lệ và gửi lên server đều dùng chuỗi đã gọn.
 */
fun compactPhone(raw: String): String = raw.filterNot { it.isWhitespace() || it in ".-()" }
