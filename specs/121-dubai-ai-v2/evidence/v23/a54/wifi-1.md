# DuBai V2.3 · Galaxy A54 · Wi-Fi đợt 1

**Chưa đạt SC-004.** Trong 50 lượt, 49 lượt đúng nguồn, 50 lượt hiển thị trong hạn, chậm nhất 5.246 ms. Các lượt 1–30 gồm 15 câu trực tiếp, 5 câu nối tiếp và 10 câu dự phòng chủ động. Trong 20 câu yêu cầu Gemini thật, 19 lượt sinh mới, không có kết quả đọc từ cache. Tổng số lần COUNT và GENERATE đều là 20.

Lượt 33 là G2 trong vòng đầu. Gemini trả HTTP 503 tại GENERATE sau khi đã đếm. Handler trả MODEL_UNAVAILABLE sau 3.440 ms. Ứng dụng đưa ra đúng hướng dẫn mở bản đồ sau 3.719 ms. Không phát sinh lần sinh thứ hai. Ghi nhận dự phòng thành công, vẫn tính trượt nguồn Gemini. 17 lượt tiếp theo đều sinh mới đúng yêu cầu.

Bộ chấm từ chối đợt này. Bảng chẩn đoán riêng ghép mã của cùng tiến trình thử và 20 mã đối chiếu backend. Thời gian COUNT và GENERATE thuộc thời gian handler. Dấu gạch ngang biểu thị không có bước phân tích qua Gemini.

| STT | Nhóm | Nguồn / hiển thị | COUNT (ms) | GENERATE (ms) | Handler (ms) | Khung hình (ms) | Kết quả | supportId |
|---:|---|---|---:|---:|---:|---:|---|---|
| 1 | direct | DIRECT / DIRECT | — | — | — | 245 | Đúng | — |
| 2 | direct | DIRECT / DIRECT | — | — | — | 118 | Đúng | — |
| 3 | direct | DIRECT / DIRECT | — | — | — | 140 | Đúng | — |
| 4 | follow | DIRECT / DIRECT | — | — | — | 108 | Đúng | — |
| 5 | fallback | DIRECT / FALLBACK | — | — | — | 164 | Đúng | — |
| 6 | fallback | DIRECT / FALLBACK | — | — | — | 88 | Đúng | — |
| 7 | direct | DIRECT / DIRECT | — | — | — | 172 | Đúng | — |
| 8 | direct | DIRECT / DIRECT | — | — | — | 123 | Đúng | — |
| 9 | direct | DIRECT / DIRECT | — | — | — | 139 | Đúng | — |
| 10 | follow | DIRECT / DIRECT | — | — | — | 150 | Đúng | — |
| 11 | fallback | DIRECT / FALLBACK | — | — | — | 187 | Đúng | — |
| 12 | fallback | DIRECT / FALLBACK | — | — | — | 98 | Đúng | — |
| 13 | direct | DIRECT / DIRECT | — | — | — | 119 | Đúng | — |
| 14 | direct | DIRECT / DIRECT | — | — | — | 128 | Đúng | — |
| 15 | direct | DIRECT / DIRECT | — | — | — | 138 | Đúng | — |
| 16 | follow | DIRECT / DIRECT | — | — | — | 111 | Đúng | — |
| 17 | fallback | DIRECT / FALLBACK | — | — | — | 144 | Đúng | — |
| 18 | fallback | DIRECT / FALLBACK | — | — | — | 82 | Đúng | — |
| 19 | direct | DIRECT / DIRECT | — | — | — | 108 | Đúng | — |
| 20 | direct | DIRECT / DIRECT | — | — | — | 115 | Đúng | — |
| 21 | direct | DIRECT / DIRECT | — | — | — | 130 | Đúng | — |
| 22 | follow | DIRECT / DIRECT | — | — | — | 97 | Đúng | — |
| 23 | fallback | DIRECT / FALLBACK | — | — | — | 184 | Đúng | — |
| 24 | fallback | DIRECT / FALLBACK | — | — | — | 118 | Đúng | — |
| 25 | direct | DIRECT / DIRECT | — | — | — | 118 | Đúng | — |
| 26 | direct | DIRECT / DIRECT | — | — | — | 134 | Đúng | — |
| 27 | direct | DIRECT / DIRECT | — | — | — | 142 | Đúng | — |
| 28 | follow | DIRECT / DIRECT | — | — | — | 125 | Đúng | — |
| 29 | fallback | DIRECT / FALLBACK | — | — | — | 175 | Đúng | — |
| 30 | fallback | DIRECT / FALLBACK | — | — | — | 130 | Đúng | — |
| 31 | GUIDE | GENERATED / MODEL | 102 | 3645 | 4342 | 4630 | Đúng | dcb715b8-b9f3-48bf-9aa8-7b218b535191 |
| 32 | SEARCH | GENERATED / MODEL | 92 | 4145 | 4914 | 5246 | Đúng | c3f740fc-b6f1-4de9-8249-ccea46abe029 |
| 33 | GUIDE | FAILED / FALLBACK | 135 | 2968 | 3440 | 3719 | Trượt, dự phòng đúng | f533e05c-bcef-467f-b271-5215ae7c041b |
| 34 | SEARCH | GENERATED / MODEL | 82 | 3198 | 3559 | 3898 | Đúng | 3dd08d23-4883-4682-a7e6-71f33d881458 |
| 35 | GUIDE | GENERATED / MODEL | 99 | 4120 | 4449 | 4698 | Đúng | cf06e81f-dd2e-4181-a325-e441e283fba0 |
| 36 | SEARCH | GENERATED / MODEL | 89 | 3849 | 4227 | 4514 | Đúng | 863b6961-b88b-40d4-99be-c34c770b18fb |
| 37 | GUIDE | GENERATED / MODEL | 82 | 972 | 1325 | 1591 | Đúng | f48fd0be-01d0-482c-b89d-a21826606060 |
| 38 | SEARCH | GENERATED / MODEL | 86 | 3602 | 3913 | 4234 | Đúng | 609c9efd-103a-447b-8d30-392f5cace94e |
| 39 | GUIDE | GENERATED / MODEL | 91 | 633 | 951 | 1168 | Đúng | ece7ddae-0610-499d-887e-43c21728d4f6 |
| 40 | SEARCH | GENERATED / MODEL | 88 | 842 | 1148 | 1449 | Đúng | d07f635d-99b3-49ec-8eca-f982583b2d24 |
| 41 | GUIDE | GENERATED / MODEL | 83 | 867 | 1181 | 1461 | Đúng | 1ee4a325-c4da-4165-993d-dfcdc4c6e677 |
| 42 | SEARCH | GENERATED / MODEL | 84 | 699 | 987 | 1312 | Đúng | a624012a-9148-4e43-a23a-b174c88ee6f1 |
| 43 | GUIDE | GENERATED / MODEL | 84 | 977 | 1253 | 1562 | Đúng | 7a17db03-bbda-4794-88e9-2e02886be7ae |
| 44 | SEARCH | GENERATED / MODEL | 90 | 931 | 1211 | 1566 | Đúng | de02521a-56e6-48b9-8d57-042dd4ce5f8e |
| 45 | GUIDE | GENERATED / MODEL | 83 | 956 | 1178 | 1522 | Đúng | 1d504b56-cf43-4693-bbcb-3285723d6988 |
| 46 | SEARCH | GENERATED / MODEL | 291 | 1270 | 1720 | 2111 | Đúng | 507dc507-4100-499b-800b-ca43adbca2ee |
| 47 | GUIDE | GENERATED / MODEL | 85 | 1609 | 1894 | 2196 | Đúng | 798761df-482c-43c7-85d4-2f319adfd95d |
| 48 | SEARCH | GENERATED / MODEL | 77 | 858 | 1106 | 1500 | Đúng | 52dde86a-fee9-4e75-a7a1-9e5f7284af86 |
| 49 | GUIDE | GENERATED / MODEL | 82 | 1942 | 2191 | 2451 | Đúng | 2d56ea96-1f13-40b6-8023-66d522c4a78c |
| 50 | SEARCH | GENERATED / MODEL | 81 | 1091 | 1343 | 1704 | Đúng | db90ca0c-798b-4eea-8ec6-42a1bce924e1 |
