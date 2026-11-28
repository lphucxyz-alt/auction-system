# Module `server`

Chứa TCP Socket server, giao thức JSON Lines, tầng xử lý nghiệp vụ và lưu file trạng thái (Vai C và phần `AuctionApplication` của Vai B).

## Sơ đồ lớp Server & Giao thức

![Sơ đồ lớp Vai C và Server](../docs/diagrams/03-vai-C-server.png)

File draw.io: [`03-vai-C-server.drawio`](../docs/diagrams/03-vai-C-server.drawio)

* `ServerMain` khởi tạo `AuctionApplication` và chạy `AuctionServer` lắng nghe kết nối TCP.
* Mỗi client kết nối được xử lý bởi một `AuctionServer.Session` dùng hàng đợi ghi `BlockingQueue`, đọc/ghi gói tin qua `Message`, `JsonLines`, `MessageType`.
* `AuctionApplication` điều phối nghiệp vụ, gọi `UserService` (băm mật khẩu PBKDF2 qua `PasswordHasher`) và lưu/nạp trạng thái qua `FileStore` (`FileStore.State`).
