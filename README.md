# Online Auction System — Nhánh Vai A (`feature/domain-model`)

Nhánh phát triển tầng **Domain Model, OOP, Factory Method, Singleton & Public Views** trong module `common/`.

### Sơ đồ lớp chi tiết — Vai A (Domain Model, Factory, Singleton & Views)

![Sơ đồ lớp chi tiết Vai A](docs/diagrams/01-vai-A-domain.png)

* **Nối từ sơ đồ tổng ([`BDN7.drawio.png`](BDN7.drawio.png) trên nhánh `main`):** Mở rộng trực tiếp từ nhánh `Entity` → `User` / `Item` và `AuctionManager` (các ô được đánh dấu `...` trên sơ đồ tổng).
* **Phạm vi chính:** Cây kế thừa `Entity` (`Serializable`) → `User` (`Bidder`, `Seller`, `Admin`, `Role`) và `Item` (`Electronics`, `Art`, `Vehicle`), `ItemFactory`, Singleton `AuctionManager` & `AppConfig`, cùng DTO bảo mật `UserView`/`ItemView` (ẩn `passwordHash`), `PasswordHasher` và `Money`.
* File nguồn vẽ bằng draw.io: [`docs/diagrams/01-vai-A-domain.drawio`](docs/diagrams/01-vai-A-domain.drawio) · Sơ đồ tổng quan hệ thống: [`BDN7.drawio.png`](BDN7.drawio.png).
