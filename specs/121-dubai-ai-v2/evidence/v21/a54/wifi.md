# Mẫu Wi-Fi ngày 19/12/2026

Galaxy A54, 19:56–19:58 giờ Việt Nam. Đo thời gian từ sự kiện Gửi đến xác nhận khung hình bằng đồng hồ đơn điệu. Cột đúng yêu cầu cả nội dung, nguồn dự kiến và thời gian tối đa 10.000 ms. Mã server chỉ có ở 20 lượt yêu cầu Gemini. Cột handler là thời gian ở server, không cộng vào số đo khung hình.

Lượt 31 hết hạn COUNT. Android ghi nhận FALLBACK và bài thử báo lỗi vì thiếu phản hồi từ mô hình trước khi ghi thời gian khung hình. Giữ trống số đo đó. Các lượt dự phòng chủ đích được kiểm tra riêng, không đổi nhãn lượt 31.

| STT | Nhóm | Nguồn / hiển thị | Handler (ms) | Khung hình (ms) | Đúng | Mã server |
|---:|---|---|---:|---:|---|---|
| 1 | direct | DIRECT / DIRECT | — | 305 | Có | — |
| 2 | direct | DIRECT / DIRECT | — | 71 | Có | — |
| 3 | direct | DIRECT / DIRECT | — | 81 | Có | — |
| 4 | follow | DIRECT / DIRECT | — | 74 | Có | — |
| 5 | fallback | DIRECT / FALLBACK | — | 107 | Có | — |
| 6 | fallback | DIRECT / FALLBACK | — | 94 | Có | — |
| 7 | direct | DIRECT / DIRECT | — | 59 | Có | — |
| 8 | direct | DIRECT / DIRECT | — | 47 | Có | — |
| 9 | direct | DIRECT / DIRECT | — | 67 | Có | — |
| 10 | follow | DIRECT / DIRECT | — | 67 | Có | — |
| 11 | fallback | DIRECT / FALLBACK | — | 89 | Có | — |
| 12 | fallback | DIRECT / FALLBACK | — | 79 | Có | — |
| 13 | direct | DIRECT / DIRECT | — | 117 | Có | — |
| 14 | direct | DIRECT / DIRECT | — | 180 | Có | — |
| 15 | direct | DIRECT / DIRECT | — | 150 | Có | — |
| 16 | follow | DIRECT / DIRECT | — | 78 | Có | — |
| 17 | fallback | DIRECT / FALLBACK | — | 95 | Có | — |
| 18 | fallback | DIRECT / FALLBACK | — | 108 | Có | — |
| 19 | direct | DIRECT / DIRECT | — | 184 | Có | — |
| 20 | direct | DIRECT / DIRECT | — | 62 | Có | — |
| 21 | direct | DIRECT / DIRECT | — | 64 | Có | — |
| 22 | follow | DIRECT / DIRECT | — | 80 | Có | — |
| 23 | fallback | DIRECT / FALLBACK | — | 72 | Có | — |
| 24 | fallback | DIRECT / FALLBACK | — | 79 | Có | — |
| 25 | direct | DIRECT / DIRECT | — | 149 | Có | — |
| 26 | direct | DIRECT / DIRECT | — | 114 | Có | — |
| 27 | direct | DIRECT / DIRECT | — | 84 | Có | — |
| 28 | follow | DIRECT / DIRECT | — | 83 | Có | — |
| 29 | fallback | DIRECT / FALLBACK | — | 112 | Có | — |
| 30 | fallback | DIRECT / FALLBACK | — | 108 | Có | — |
| 31 | GUIDE | FAILED / FALLBACK | 2352 | — | Không | cf94cf51-bd74-4e4b-b341-ed4d7db3d92e |
| 32 | SEARCH | GENERATED / MODEL | 2538 | 2756 | Có | 4a716721-328d-488b-9f5b-c930fbbfa3f6 |
| 33 | GUIDE | GENERATED / MODEL | 2473 | 2631 | Có | 8e07bfda-0f77-44d8-8ae3-c952d9d26f34 |
| 34 | SEARCH | GENERATED / MODEL | 2714 | 2940 | Có | 50118281-fa9a-488c-bcd6-4746312fe1ca |
| 35 | GUIDE | GENERATED / MODEL | 2128 | 2275 | Có | 08bd3909-15a1-4c06-930e-9bfacfe83279 |
| 36 | SEARCH | GENERATED / MODEL | 1964 | 2253 | Có | 24e8b020-7e05-4124-a271-33c31c706d91 |
| 37 | GUIDE | GENERATED / MODEL | 2565 | 2707 | Có | ca37d85b-dce3-4015-beab-aae92605aa47 |
| 38 | SEARCH | GENERATED / MODEL | 2827 | 3075 | Có | f8268b18-e1f2-4486-90e8-850520d4f047 |
| 39 | GUIDE | GENERATED / MODEL | 2279 | 2473 | Có | 27728815-18f8-4aaf-9f2a-490e2dc495ba |
| 40 | SEARCH | GENERATED / MODEL | 2976 | 3206 | Có | 98bbae31-5bde-4eca-b79e-ae2a93b88559 |
| 41 | GUIDE | GENERATED / MODEL | 2574 | 2748 | Có | eece0934-d03a-4303-b4b8-c887656378dd |
| 42 | SEARCH | GENERATED / MODEL | 2897 | 3179 | Có | cf8a5fe7-940c-4dff-9ca5-3211463cc347 |
| 43 | GUIDE | GENERATED / MODEL | 2002 | 2216 | Có | 4984bb63-f681-439e-9881-d7ecd9fa9015 |
| 44 | SEARCH | GENERATED / MODEL | 2570 | 2753 | Có | 78cc1126-3f27-4355-8ac9-81ff97cf8c6e |
| 45 | GUIDE | GENERATED / MODEL | 2341 | 2522 | Có | 14697996-8528-43cd-b473-bbd2d98e4291 |
| 46 | SEARCH | GENERATED / MODEL | 2524 | 2763 | Có | 3316f695-8bb3-48ef-9e5f-dd9bba02e212 |
| 47 | GUIDE | GENERATED / MODEL | 2558 | 2739 | Có | 9e474aa2-217e-441b-9073-836843747f23 |
| 48 | SEARCH | GENERATED / MODEL | 2141 | 2394 | Có | 046bc3c7-2500-4b27-8d6a-56b5d6c29cc6 |
| 49 | GUIDE | GENERATED / MODEL | 2285 | 2427 | Có | 5ae04c36-b25f-4e45-bdde-b4d5b020684c |
| 50 | SEARCH | GENERATED / MODEL | 2571 | 2806 | Có | cbd6699e-3b02-4a7c-976e-be2170832f94 |
