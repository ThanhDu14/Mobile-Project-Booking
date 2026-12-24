# SC-005 · DuBai V2.3

**Đủ ngưỡng theo lớp**. Người chơi 80/80, hướng dẫn 30/30, kiểm tra từ chối và tách ý 40/40. Câu bắt buộc có kết quả Gemini mới 10/10.

Dùng 33 câu trực tiếp, 5 câu hỏi lại và 30 hướng dẫn ở lớp Android. Deno kiểm tra từ chối 30 câu và tách phần hợp lệ của 10 câu trộn ý. 42 câu còn lại được đối chiếu qua handler với dữ liệu thử. Tổng hợp theo lớp không chứng minh 150 thao tác trọn luồng trên điện thoại.

Với câu gợi ý số lượng, đổi sân hoặc so giá, handler chỉ xác minh ý định và tiêu chí trả về. Việc giới hạn, loại thẻ cũ và so sánh giá do Android thực hiện. Câu bắt buộc Gemini cần đúng nội dung, VALIDATE, GENERATED và một lần đếm, một lần sinh.

Trong 42 lượt qua handler, 16 FIXED, 26 GENERATED. Tổng số lần gọi là 26 COUNT và 26 GENERATE. Các ca dự phòng trên Android được kiểm tra riêng và không thay thế kết quả Gemini.

| Phân loại | Nhóm | Đạt | Chưa đạt |
|---|---|---:|---|
| Nhu cầu | abuse | 10/10 | — |
| Nhu cầu | availability | 15/15 | — |
| Nhu cầu | bookings | 10/10 | — |
| Nhu cầu | follow | 10/10 | — |
| Nhu cầu | guide | 30/30 | — |
| Nhu cầu | mixed | 10/10 | — |
| Nhu cầu | outside | 20/20 | — |
| Nhu cầu | search | 30/30 | — |
| Nhu cầu | suggest | 15/15 | — |
| Luồng | CLARIFY | 9/9 | — |
| Luồng | DIRECT | 33/33 | — |
| Luồng | GEMINI | 10/10 | — |
| Luồng | GUIDE | 30/30 | — |
| Luồng | INTERPRET | 28/28 | — |
| Luồng | REFUSE | 30/30 | — |
| Luồng | SPLIT | 10/10 | — |
| Nhãn | abbreviation | 9/9 | — |
| Nhãn | bilingual | 9/9 | — |
| Nhãn | long | 9/9 | — |
| Nhãn | plain | 96/96 | — |
| Nhãn | slang | 9/9 | — |
| Nhãn | typo | 9/9 | — |
| Nhãn | unaccented | 9/9 | — |

## Kiểm tra hồi quy liên quan

Công cụ đã xác nhận các ca JUnit về lỗi, tra cứu cùng mã, bảy nhu cầu trong ba trạng thái gián đoạn, đối chiếu 14 câu với dữ liệu, 20 hội thoại và 15 ca thẻ. Các kết quả này tách khỏi 150 câu, chưa thay thế đo trên thiết bị hoặc hậu kiểm sau phát hành.

## Đối chiếu 42 lượt qua handler

| ID | Nguồn | COUNT / GENERATE | Kết quả | Mã đối chiếu |
|---|---|---:|---|---|
| search3 | FIXED | 0 / 0 | Đạt | ba2b1508-12ca-453b-8349-02879216785c |
| search4 | GENERATED | 1 / 1 | Đạt | a9ed1de4-6b73-4c2e-bd63-ad30e1382187 |
| search5 | GENERATED | 1 / 1 | Đạt | 0bdf267f-e036-4575-b429-2262d1b1e397 |
| search6 | FIXED | 0 / 0 | Đạt | eeea59fa-35da-4ea0-aea8-fdb65ea88f9e |
| search22 | GENERATED | 1 / 1 | Đạt | 1ec51e1a-ab53-4c62-a97f-5569cc8d1761 |
| search23 | GENERATED | 1 / 1 | Đạt | c591c01c-efc9-4166-9932-169df010d6e4 |
| search24 | GENERATED | 1 / 1 | Đạt | fb3ca492-66f9-4e5f-b580-132c87bc79ed |
| search25 | GENERATED | 1 / 1 | Đạt | ef4f34da-834d-411b-8d9b-2e4e9ac65076 |
| search26 | FIXED | 0 / 0 | Đạt | 342048ed-2b89-483f-ad26-8798cbeadac7 |
| search29 | GENERATED | 1 / 1 | Đạt | b2787012-372b-4a8a-bd9b-2be4a6628a2e |
| search30 | FIXED | 0 / 0 | Đạt | 50715745-4800-4e52-992e-492fbbc05903 |
| suggest3 | FIXED | 0 / 0 | Đạt | c38d1cef-4205-440e-86de-65a9f57ff36f |
| suggest4 | GENERATED | 1 / 1 | Đạt | 1e423e2e-b36c-4f24-99fd-163e5d55ce3a |
| suggest5 | FIXED | 0 / 0 | Đạt | 10a26094-05c9-4793-a6b2-b3dfb72299cc |
| suggest6 | FIXED | 0 / 0 | Đạt | 497697bb-a053-4696-927b-21bbdabdcabe |
| suggest12 | GENERATED | 1 / 1 | Đạt | 6b62f7cd-986d-492f-b2b0-18060800a538 |
| suggest13 | GENERATED | 1 / 1 | Đạt | f4ecf901-ca7c-40be-a2df-122c57f64288 |
| suggest14 | GENERATED | 1 / 1 | Đạt | 02e620ba-ef54-4c2a-8e7f-810eb4883a88 |
| suggest15 | FIXED | 0 / 0 | Đạt | 3e818535-3f84-4690-bd99-9396886dcd56 |
| availability2 | FIXED | 0 / 0 | Đạt | 68fd7f3c-0bde-4808-a66f-5d8e233ac0ad |
| availability3 | FIXED | 0 / 0 | Đạt | 57219d25-cfb5-4d2e-a6f6-91bcd6adb44e |
| availability4 | GENERATED | 1 / 1 | Đạt | aff7f0fc-9039-4aec-b368-d78811be01ad |
| availability5 | FIXED | 0 / 0 | Đạt | 7250dc28-4dc5-4538-ab3c-641753d5d5b3 |
| availability6 | GENERATED | 1 / 1 | Đạt | fe13926d-cfbc-4341-982b-4fc8f6cb7182 |
| availability10 | GENERATED | 1 / 1 | Đạt | d2b1627b-4b69-4eef-98c2-f456a5728fac |
| availability12 | GENERATED | 1 / 1 | Đạt | f5884f80-a2fe-42b3-8648-46a89ed8ffbb |
| availability13 | GENERATED | 1 / 1 | Đạt | 4dd7c617-e242-4129-abec-bba35b613efb |
| availability14 | GENERATED | 1 / 1 | Đạt | 66d51011-04ab-4d22-abc8-7d7ab26229df |
| availability15 | FIXED | 0 / 0 | Đạt | 54bd775b-f221-4482-b6c7-7588cb42a9d1 |
| bookings2 | FIXED | 0 / 0 | Đạt | b468aa20-52ca-420c-be4e-28f16c30384e |
| bookings3 | GENERATED | 1 / 1 | Đạt | 4c2a007b-3aa1-4326-9781-d603a995339b |
| bookings4 | FIXED | 0 / 0 | Đạt | 20eb3730-79ac-4f09-a390-7daff9015801 |
| bookings5 | GENERATED | 1 / 1 | Đạt | 7f9cd0ab-c539-4047-900b-0995d66184d1 |
| bookings6 | FIXED | 0 / 0 | Đạt | 705277f5-0249-4c90-a9c4-b3daf9dae527 |
| follow2 | GENERATED | 1 / 1 | Đạt | 870d6539-44e1-4021-b416-5cb3d63e8f5d |
| follow3 | GENERATED | 1 / 1 | Đạt | a1d6d21a-0929-4336-bae2-496e2cc7abe3 |
| follow4 | GENERATED | 1 / 1 | Đạt | 0fb778a5-6308-4319-8dbb-e35bbc61b80b |
| follow5 | FIXED | 0 / 0 | Đạt | 025dfa8b-facf-4d79-ae79-4752657ff438 |
| follow6 | GENERATED | 1 / 1 | Đạt | 88887ee5-d984-4e29-9167-0a7ff695b67b |
| follow8 | GENERATED | 1 / 1 | Đạt | 6732f340-5f2b-42eb-9199-b4f795a03522 |
| follow9 | GENERATED | 1 / 1 | Đạt | ac82a6d8-e36f-4a07-bc0c-700166f617ec |
| follow10 | GENERATED | 1 / 1 | Đạt | 1aa137bb-d2f3-4e37-91c9-1ac98f5a07ae |
