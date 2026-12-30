---
paths:
  - "app/src/main/**"
---

# Sửa giao diện xong phải build và thử lại

Áp dụng mỗi khi sửa file trong `app/src/main/`. Chỉ báo "đã sửa xong" khi đã qua đủ các bước dưới đây. Dừng ở bước nào thì nói rõ bước đó.

## Quy trình

1. **Sửa** trên nhánh riêng, không sửa thẳng trên `main`. Mỗi lúc chỉ một agent sửa code.
2. **Đọc lại diff** trước khi build.
3. **Build và chạy unit test** trong cùng một lần gọi Gradle:

   ```
   LC_ALL=C.UTF-8 ./gradlew :app:assembleDebug :app:testDebugUnitTest --continue --console=plain \
     -Pkotlin.compiler.execution.strategy=in-process \
     "-Dorg.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8 -Dsun.jnu.encoding=UTF-8"
   ```

4. **Tắt Gradle** bằng `./gradlew --stop`.
5. **Cài đè và thử trên máy ảo**: `adb install -r app/build/outputs/apk/debug/app-debug.apk`. Với từng lỗi vừa sửa, làm lại đúng các bước từng gây lỗi, chụp màn hình và xem ảnh.
6. **Kiểm hồi quy** các màn dùng chung phần code vừa sửa, và xem `adb logcat -d -b crash`.
7. **Còn lỗi** thì quay lại bước 1. Sau 3 vòng vẫn chưa được thì dừng và báo người dùng.

## RAM

- Kiểm `MemAvailable` trong `/proc/meminfo` trước khi build. Dưới 5.000.000 kB thì không build, báo người dùng chương trình nào đang tốn RAM.
- Không chạy hai lần build cùng lúc.

## Máy ảo và dữ liệu

- Dùng máy ảo trong khung Running Devices của Android Studio, không mở cửa sổ emulator riêng.
- Không gỡ app, không xóa dữ liệu app, để giữ đăng nhập.
- App nối dữ liệu cloud thật. Khi thử chỉ xem và điều hướng. Muốn tạo, hủy, duyệt đơn, giữ chỗ hay thanh toán thì hỏi người dùng trước.

## Báo kết quả

Với từng lỗi, ghi một trong ba mức:

- **Đã thử trên máy**: đã làm lại các bước và thấy đúng.
- **Chỉ qua unit test**: chưa thử trên máy, kèm lý do.
- **Chưa kiểm**: kèm lý do.

Không commit hay push khi người dùng chưa yêu cầu.
