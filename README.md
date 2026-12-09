# Online Auction System — Nhánh Vai B (`feature/auction-model`)

Nhánh phát triển **lõi nghiệp vụ Đấu giá, Đa luồng (`ReentrantLock`), Observer Pattern & `AuctionApplication` Facade**.

### Sơ đồ lớp chi tiết — Vai B (Auction Core, Concurrency & Observer)

![Sơ đồ lớp chi tiết Vai B](docs/diagrams/02-vai-B-auction.png)

* **Nối từ sơ đồ tổng ([`BDN7.drawio.png`](BDN7.drawio.png) trên nhánh `main`):** Mở rộng chi tiết lớp `Auction` (kế thừa `Entity`, gắn `Item` từ Vai A) và được `AuctionApplication` quản lý.
* **Phạm vi chính:** Máy trạng thái `AuctionStatus` (`OPEN → RUNNING → FINISHED → PAID / CANCELED`), khóa đồng thời `ReentrantLock` trong `placeBid`, lịch sử bất biến `BidTransaction`, thông báo `BidListener` / `AuctionObserver` **sau khi nhả khóa**, ngoại lệ `AuctionException` (`InvalidBidException`, `AuctionClosedException`), cùng `AuctionApplication` + đồng hồ `tick()` và `AuctionService`.
* File nguồn vẽ bằng draw.io: [`docs/diagrams/02-vai-B-auction.drawio`](docs/diagrams/02-vai-B-auction.drawio) · Sơ đồ tổng quan hệ thống: [`BDN7.drawio.png`](BDN7.drawio.png).
