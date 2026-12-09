# Online Auction System — Nhánh Vai C (`spike/socket-echo`)

Nhánh phát triển **TCP Socket Server, Giao thức JSON Lines v1, Xác thực PBKDF2 & Lưu trữ bền vững (`FileStore`)**.

### Sơ đồ lớp chi tiết — Vai C & Tầng Server (TCP Socket, Giao thức & Lưu trữ)

![Sơ đồ lớp chi tiết Vai C](docs/diagrams/03-vai-C-server.png)

* **Nối từ sơ đồ tổng ([`BDN7.drawio.png`](BDN7.drawio.png) trên nhánh `main`):** Mở rộng cụm Server (`ServerMain`, `AuctionServer`, `AuctionApplication`, `UserService`, `FileStore`), nhận kết nối TCP/JSON từ `AuctionConnection` (Vai D) và thao tác trên `User` / `Auction` (Vai A, B).
* **Phạm vi chính:** `AuctionServer.Session` (mỗi client 1 hàng đợi gửi `BlockingQueue` chống slow-client, đá phiên trùng `KICKED_OUT`), khung gói tin JSON Lines (`Message`, `JsonLines`, `MessageType`, `ErrorCode` — xem [`docs/protocol.md`](docs/protocol.md)), `UserService` với băm mật khẩu PBKDF2, `ApiException` và lưu trữ nguyên tử qua `FileStore` (`FileLock`, `ObjectInputFilter`, `fsync` + `ATOMIC_MOVE`).
* File nguồn vẽ bằng draw.io: [`docs/diagrams/03-vai-C-server.drawio`](docs/diagrams/03-vai-C-server.drawio) · Sơ đồ tổng quan hệ thống: [`BDN7.drawio.png`](BDN7.drawio.png).
