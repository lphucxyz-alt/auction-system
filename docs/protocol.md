# Giao thức Socket JSON v1

- **Định dạng:** UTF-8, mỗi thông điệp là một JSON object nằm trên một dòng (tối đa 64 KiB).
- **Cổng mặc định:** `127.0.0.1:5000`.
- **Cấu trúc:** `{"type":"LOGIN","requestId":"uuid","payload":{"username":"…"}}`
- **Phản hồi:** Server trả `RESULT` hoặc `ERROR` kèm theo `requestId`.

## Cơ chế xử lý mạng nâng cao (Tuần 11-12)
1. **Chống tràn RAM (Slow Client):** Mỗi Session có một hàng đợi (`BlockingQueue`) giới hạn 256 frame. Nếu Client nhận quá chậm, tổng dung lượng chờ vượt quá 8 MiB, Server sẽ chủ động ngắt kết nối (`disconnect()`).
2. **Xử lý ngắt kết nối đột ngột:** Mọi thao tác đọc/ghi đều nằm trong khối `try-catch`. Nếu Client rút mạng, `IOException` sẽ được ném ra và Server dọn dẹp Session.
3. **Timeout:** Nếu Client kết nối nhưng không gửi dữ liệu trong 5 phút, Socket sẽ tự động ném lỗi `SocketTimeoutException`.
4. **Bảo vệ dữ liệu (File Lock):** FileStore dùng `FileLock` để đảm bảo chỉ 1 tiến trình Server được ghi file. Dùng `ATOMIC_MOVE` để tránh hỏng file khi đang ghi.

## Tính năng bảo mật & Đấu giá nâng cao (Tuần 13-14)
1. **Kick-out (Single Active Session):** Mỗi tài khoản chỉ được phép đăng nhập ở 1 phiên. Nếu đăng nhập ở thiết bị mới, Server tự động gửi sự kiện `KICKED_OUT` xuống phiên cũ và ngắt kết nối phiên đó.
2. **Auto-Bidding:** Client có thể gửi lệnh `AUTO_BID` kèm `maxBid` và `increment`. Server sẽ tự động trả giá thay người dùng. (Trường `maxBid` được bảo mật, không bao giờ gửi xuống cho Client khác xem).

| Yêu cầu | Payload | Quyền / Kết quả |
|---|---|---|
| REGISTER | username, password, role | Công khai |
| LOGIN | username, password | Đăng nhập, kích hoạt Kick-out phiên cũ |
| LOGOUT | {} | Đăng xuất |
| LIST_AUCTIONS | afterId (cursor) | Tối đa 50 auctions |
| GET_AUCTION | auctionId | Xem chi tiết phiên |
| SUBSCRIBE | auctionId | Nhận thông báo realtime |
| CREATE_AUCTION | name, startingPrice, ... | Seller tạo phiên |
| START_AUCTION | auctionId | Bắt đầu phiên |
| PLACE_BID | auctionId, amount | Đặt giá thủ công |
| **AUTO_BID** | auctionId, maxBid, increment | **Bidder đăng ký đặt giá tự động** |
| **REMOVE_AUTO_BID** | auctionId | **Bidder hủy đặt giá tự động** |
| PAY_AUCTION | auctionId | Người thắng thanh toán |

Mã lỗi: BAD_REQUEST, AUTH_FAILED, NOT_LOGGED_IN, INVALID_BID, AUCTION_CLOSED, INTERNAL.
Sự kiện đẩy: `NEW_BID`, `AUCTION_FINISHED`, `KICKED_OUT`.