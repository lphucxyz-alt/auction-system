# Module `common`

Chứa các lớp domain (Vai A) và lõi xử lý phiên đấu giá (Vai B).

## Sơ đồ lớp Vai A (Domain, Factory, Singleton, Views)

![Sơ đồ lớp Vai A](../docs/diagrams/01-vai-A-domain.png)

File draw.io: [`01-vai-A-domain.drawio`](../docs/diagrams/01-vai-A-domain.drawio)

* Cây kế thừa `Entity` (`Serializable`) -> `User` (`Bidder`, `Seller`, `Admin`) và `Item` (`Electronics`, `Art`, `Vehicle`).
* `ItemFactory` tạo các loại sản phẩm; `AuctionManager` dùng Singleton quản lý danh mục sản phẩm. Máy chủ quản lý các phiên qua `AuctionApplication`.
* `UserView`, `ItemView` dùng để trả dữ liệu ra ngoài mà không lộ `passwordHash`; `Money` kiểm tra giới hạn giá hợp lệ.

## Sơ đồ lớp Vai B (Auction, Concurrency, Observer)

![Sơ đồ lớp Vai B](../docs/diagrams/02-vai-B-auction.png)

File draw.io: [`02-vai-B-auction.drawio`](../docs/diagrams/02-vai-B-auction.drawio)

* `Auction` quản lý vòng đời phiên theo `AuctionStatus`, dùng `ReentrantLock` khi đặt giá (`placeBid`) và lưu lịch sử `BidTransaction`.
* Phát thông báo tới `BidListener` / `AuctionObserver` sau khi mở khóa; lỗi đặt giá ném `InvalidBidException` hoặc `AuctionClosedException`.
