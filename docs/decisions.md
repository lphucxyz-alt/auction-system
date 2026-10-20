# Quyet dinh ky thuat va Quy uoc nhom

## 1\. Quy uoc nhanh Tuan 1

* Viec 1: feature/maven-setup
* Viec 2: feature/domain-model, feature/patterns
* Viec 3: feature/auction-model
* Viec 4: spike/socket-echo
* Viec 5: feature/client-detail-ui

# Quyết định thiết kế: Định dạng thông điệp JSON

## 1. Mục đích

Thống nhất định dạng thông điệp trao đổi giữa Client và Server
cho chức năng đặt giá trong ứng dụng đấu giá.

## 2. Thông điệp đặt giá

Ví dụ:

{
  "type": "PLACE_BID",
  "requestId": "req-001",
  "auctionId": "auction-001",
  "userId": "user-001",
  "amount": 150000
}

## 3. Ý nghĩa các trường

- type: Loại thông điệp.
- requestId: Mã yêu cầu để đối chiếu phản hồi.
- auctionId: Mã phiên đấu giá.
- userId: Mã người đặt giá.
- amount: Số tiền đặt giá, tính bằng VND.

## 4. Phản hồi đề xuất

Ví dụ:

{
  "type": "BID_RESULT",
  "requestId": "req-001",
  "success": true,
  "message": "Dat gia thanh cong"
}

- type: Loại phản hồi.
- requestId: Mã yêu cầu tương ứng.
- success: Kết quả xử lý thành công hay thất bại.
- message: Nội dung phản hồi.

## 5. Quy ước truyền dữ liệu

Mỗi thông điệp JSON được truyền trên một dòng,
kết thúc bằng ký tự xuống dòng.

Cách này giúp Client và Server xác định điểm kết thúc
của từng thông điệp khi giao tiếp qua TCP.

Đây là định dạng đề xuất ban đầu và có thể được điều chỉnh
theo yêu cầu thực tế của dự án.