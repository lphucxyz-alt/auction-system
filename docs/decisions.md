# Quyet dinh ky thuat va Quy uoc nhom

## 1. Quy uoc nhanh Tuan 1
- Viec 1: feature/maven-setup
- Viec 2: feature/domain-model, feature/patterns
- Viec 3: feature/auction-model
- Viec 4: spike/socket-echo
- Viec 5: feature/client-detail-ui

## 2. Quy tac dat gia hop le

**Trạng thái hợp lệ:**
- Người dùng chỉ được phép đặt giá khi phiên đấu giá ở trạng thái RUNNING.
- Bất kỳ truy cập đặt giá nào khi trạng thái là OPEN, FINISHED, PAID, hoặc CANCELED sẽ bị từ chối và hệ thống ném ra AuctionClosedException.

**Mức giá hợp lệ:**
- Giá đặt (bid amount) bắt buộc phải lớn hơn hẳn (strictly greater than) giá hiện tại (current price) hoặc giá khởi điểm.
- Không chấp nhận giá bằng với giá hiện tại. Hệ thống ném ra InvalidBidException nếu vi phạm.

**An toàn đa luồng:**
- Thao tác placeBid được đồng bộ hóa bằng ReentrantLock thay vì hàm synchronized thông thường để tối ưu.
- Giúp đảm bảo khi nhiều client gửi lệnh đặt giá tới server cùng một thời điểm, các request sẽ được xếp hàng xử lý tuần tự, ngăn chặn hoàn toàn lỗi "lost update" hoặc trường hợp hai người cùng thắng (race condition).

**Kết thúc tự động:**
- Nếu thời điểm đặt giá (LocalDateTime.now()) vượt quá endTime, hệ thống sẽ từ chối giá đó và tự động gọi phương thức finish() để chuyển phiên đấu giá sang FINISHED.

## 3. Dinh dang thong diep JSON qua Socket

### 3.1. Mục đích
Thống nhất định dạng thông điệp trao đổi giữa Client và Server cho chức năng đặt giá trong ứng dụng đấu giá.

### 3.2. Thông điệp đặt giá
Ví dụ:

{
  "type": "PLACE_BID",
  "requestId": "req-001",
  "auctionId": "auction-001",
  "userId": "user-001",
  "amount": 150000
}

### 3.3. Ý nghĩa các trường
- type: Loại thông điệp.
- requestId: Mã yêu cầu để đối chiếu phản hồi.
- auctionId: Mã phiên đấu giá.
- userId: Mã người đặt giá.
- amount: Số tiền đặt giá, tính bằng VND.

### 3.4. Phản hồi đề xuất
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

### 3.5. Quy ước truyền dữ liệu
Mỗi thông điệp JSON được truyền trên một dòng, kết thúc bằng ký tự xuống dòng.
Cách này giúp Client và Server xác định điểm kết thúc của từng thông điệp khi giao tiếp qua TCP.
