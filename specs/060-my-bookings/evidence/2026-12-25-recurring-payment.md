# Ca tái hiện độc lập cho 060 · Phân bổ tiền theo buổi

Ngày 25/12/2026, đối chiếu `origin/main` tại `724e78e7` với 041/T019, 060/T017, T021 và T045.

## Kiểm tra lại sau khi sửa, 26/12/2026

Hai ca dưới đây đã qua trên nhánh cục bộ. Bảng trượt bên dưới ghi kết quả trước khi sửa ở mốc audit. Mỗi buổi có hai ô 60.000đ, giá lấy từ bảng giá của cơ sở.

| Phương thức | Đã trả mỗi buổi | Còn lại mỗi buổi | Đã trả cả nhóm | Còn lại cả nhóm |
|---|---:|---:|---:|---:|
| Trả đủ | 120.000 | 0 | 480.000 | 0 |
| Đặt cọc | 36.000 | 84.000 | 144.000 | 336.000 |

- [Kiểm thử hai handler](../../../supabase/functions/booking-payment-transfer/recurring.test.ts) bắt đầu từ buổi chỉ có `price` như 041. Test kiểm tra cả giá khác nhau, voucher 10.001đ, thứ tự ngày đảo ngược, dữ liệu thiếu, mã đã đổi và callback lặp. [Hai mẫu dùng chung](../../050-payment-voucher/contracts/recurring-payment-sessions.json) khớp với bản ghi buổi đầu sau webhook. [Kiểm thử Kotlin](../../../app/src/test/java/com/example/booking_app/feature/booking_management/RecurringPaymentContractTest.kt) chuyển đúng kiểu thời gian và số nguyên rồi đưa hai mẫu vào mapper 060.
- [Firebase Emulator](../../../supabase/functions/booking-payment-transfer/recurring.emulator.test.ts) chạy chuyển khoản giả lập cho cả hai phương thức, xác minh bốn bản ghi và tám ô giờ. Chủ sân duyệt một buổi thành công, buổi kế tiếp vẫn chờ duyệt. [Kiểm thử Rules](../../../firestore-tests/test/recurringHoldTransaction.test.ts) kiểm tra giao dịch 12 tuần và rollback toàn bộ khi tuần thứ sáu trùng lịch giữ khác của cùng người.
- Khi webhook đến trong khoảng ân hạn [R4](../../050-payment-voucher/research.md#r4-webhook-sepay-tái-dùng-_sharedsepayts-đổi-đích-từ-ví-sang-đơn), mọi ô phải còn thuộc nhóm. Nếu nhóm thiếu số tiền từng buổi, máy chủ từ chối xác nhận và tạo một yêu cầu hoàn thủ công cho giao dịch. Chưa sửa hồi tố dữ liệu cũ, chưa nghiệm thu hủy từng phần hoặc hoàn voucher nhóm.

Chạy riêng phần hồi quy không cần mạng từ thư mục gốc dự án.

```bash
cd supabase/functions
deno test --cached-only --no-lock --deny-net --allow-env=FIREBASE_PROJECT_ID,SEPAY_WEBHOOK_SECRET booking-payment-transfer/recurring.test.ts
```

## Đầu vào và kết quả

Bốn buổi bằng giá, mỗi buổi hai ô 30 phút, 120.000 đồng. Tạo dữ liệu theo các trường nghiệp vụ mà `RecurringBookingMapper.toBookingSessionDto` ghi. Test dùng mã giả làm ID, gọi hai handler trực tiếp với FakeFirestore trong bộ nhớ, không truyền gói tin hoặc gọi ngân hàng. Mỗi dòng là một phép thử độc lập. Cả hai handler trả thành công nhưng hai kiểm tra phân bổ đều trượt.

| Phương thức | Đã trả mong đợi mỗi buổi | Thực tế theo thứ tự fixture | Còn lại thực tế | Kết quả |
|---|---:|---|---|---|
| Trả đủ | 120.000 | 0, 0, 0, 480.000 | 0, 0, 0, −480.000 | Trượt |
| Đặt cọc | 36.000 | 0, 0, 0, 144.000 | 0, 0, 0, −144.000 | Trượt |

- [Tạo buổi ở 041](https://github.com/ThanhDu14/Mobile-Project-Booking/blob/724e78e77e2f915f5ebae310c58c97b48b418083/app/src/main/java/com/example/booking_app/feature/booking/data/mapper/RecurringBookingMapper.kt#L57-L80) ghi `price`. [Khởi tạo chuyển khoản](https://github.com/ThanhDu14/Mobile-Project-Booking/blob/724e78e77e2f915f5ebae310c58c97b48b418083/supabase/functions/booking-payment-transfer/handler.ts#L342-L352) không điền `total` cho từng buổi.
- [Webhook](https://github.com/ThanhDu14/Mobile-Project-Booking/blob/724e78e77e2f915f5ebae310c58c97b48b418083/supabase/functions/sepay-webhook/handler.ts#L124-L136) tính tỷ lệ dựa vào `s.data.total`. Khi thiếu, các buổi đầu được phân bổ 0, buổi cuối nhận toàn bộ số còn lại. Cả bốn bản ghi đều thiếu `items`. Cần kiểm tra thêm luồng đọc trên 060 sau khi thống nhất schema.
- Điều kiện nghiệm thu đề xuất gồm tổng tiền bảo toàn, từng số dư không âm, từng buổi có thông tin thời gian và giá để 060 đọc được. Thử thêm buổi khác giá, làm tròn, callback lặp và hủy một phần.

## Tái hiện tại máy

Lưu đoạn TypeScript sau thành `booking-chain.test.ts` trong bản sao tạm `supabase/functions` của commit trên. Dùng Deno có thư viện đã cache. Không cần bất kỳ khóa thật nào.

```bash
deno test --no-check --cached-only --no-lock --deny-net --allow-env=FIREBASE_PROJECT_ID,SEPAY_WEBHOOK_SECRET booking-chain.test.ts
```


```ts
import { assertEquals } from "jsr:@std/assert@1.0.19";
import { FakeFirestore } from "./_shared/fake-firestore.ts";
import { handleBookingPaymentTransfer } from "./booking-payment-transfer/handler.ts";
import { handleSepayWebhook } from "./sepay-webhook/handler.ts";
import { hmacSha256Hex } from "./_shared/sepay.ts";
Deno.env.set("FIREBASE_PROJECT_ID","demo-smashnow");
for(const option of ["TRANSFER_FULL","TRANSFER_DEPOSIT"]) Deno.test("041 → 050 → 060 " + option, async () => {
const now=new Date("2026-11-20T03:00:00Z"), until=new Date(+now+240000), uid="p1", id="9a8b7c6d-0000-4111-8222-333344445555", code="SNPAAAA2222";
const fs=new FakeFirestore(()=>now);
fs.seed("users/owner1",{role:"OWNER",ownerStatus:"APPROVED",accountStatus:"ACTIVE"});
fs.seed("venues/v1",{ownerId:"owner1",name:"Sân giả",address:"Mẫu",status:"ACTIVE",payoutAccount:{bankBin:"970422",bankShortName:"MBBank",accountNumber:"0123456789",accountHolderName:"TEST"}});
fs.seed("venues/v1/courts/c1",{name:"Sân 1",surfaceType:"PU"});
fs.seed("venues/v1/priceRules/r1",{daysOfWeek:[1,2,3,4,5,6,7],startTime:"0600",endTime:"2200",pricePerHour:120000});
fs.seed("recurringGroups/"+id,{userId:uid,venueId:"v1",status:"HOLD",holdExpiresAt:until,total:480000,subtotal:480000,depositAmount:144000,paymentStatus:"PENDING",totalSessions:4});
const dates=["20261127","20261204","20261211","20261218"];
for(const date of dates) {
 const slotIds=["1800","1830"].map(t=>"c1_"+date+"_"+t);
 for(const s of slotIds)fs.seed("slots/"+s,{venueId:"v1",courtId:"c1",date,status:"HELD",holdBy:uid,holdExpiresAt:until,bookingId:id});
 fs.seed("bookings/"+date,{userId:uid,recurringGroupId:id,venueId:"v1",courtId:"c1",courtName:"Sân 1",date,startTime:"1800",endTime:"1900",slotIds,status:"HOLD",price:120000,depositAmount:36000});
}
const api=new Request("http://localhost/functions/v1/booking-payment-transfer",{method:"POST",headers:{"Content-Type":"application/json"},body:JSON.stringify({requestId:id,recurringGroupId:id,venueId:"v1",slotIds:[],option,expectedTotal:480000})});
const result=await handleBookingPaymentTransfer(api,{firestore:fs,now:()=>now,newCode:()=>code,sleep:()=>Promise.resolve(),authenticate:async()=>({uid})});
const reply=await result.json();assertEquals(result.status,200);assertEquals(reply.amountDue,option==="TRANSFER_FULL"?480000:144000);
const secret="fake", ts=String(+now/1000), raw=JSON.stringify({id:2,gateway:"MBBank",transactionDate:"2026-11-20 10:00:00",accountNumber:"0123456789",code,content:code+" dat san",transferType:"in",transferAmount:reply.amountDue,accumulated:0,referenceCode:"FAKE"});
const signature="sha256="+await hmacSha256Hex(secret,ts+"."+raw);
const hook=new Request("http://localhost/sepay-webhook",{method:"POST",headers:{"Content-Type":"application/json","x-sepay-signature":signature,"x-sepay-timestamp":ts},body:raw});
const res=await handleSepayWebhook(hook,{firestore:fs,secret,now:()=>now,nowSeconds:()=>+now/1000});
const body=await res.json();assertEquals(body.outcome,"CONFIRMED");
const sessions=dates.map(d=>fs.read("bookings/"+d)!);
const paid=reply.amountDue/4;
console.log(option,body.outcome,"paid",sessions.map(s=>s.paidAmount),"remaining",sessions.map(s=>s.remainingAmount),"items",sessions.map(s=>Array.isArray(s.items)));
assertEquals(sessions.map(s=>[s.paidAmount,s.remainingAmount]),dates.map(()=>[paid,120000-paid]));
});
```
