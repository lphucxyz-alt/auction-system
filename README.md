# Online Auction System — Nhánh Vai D (`feature/client-detail-ui`)

Nhánh phát triển **Giao diện JavaFX MVC, Kết nối Socket bất đồng bộ & Biểu đồ đường giá realtime (`LineChart`)**.

### Sơ đồ lớp chi tiết — Vai D & E (Client JavaFX MVC & Kết nối Socket)

![Sơ đồ lớp chi tiết Vai D và E](docs/diagrams/04-vai-DE-client.png)

* **Nối từ sơ đồ tổng ([`BDN7.drawio.png`](BDN7.drawio.png) trên nhánh `main`):** Mở rộng cụm Client JavaFX (`App`, các `Controller`, `AuctionConnection`), gửi/nhận TCP/JSON sang `AuctionServer` (Vai C) và tách riêng hoàn toàn khỏi module `server`.
* **Phạm vi chính:** Điều hướng từ `App` sang `LoginController`, `MainController` (kèm biểu đồ đường giá realtime `LineChart`, nút thanh toán mô phỏng & `GET_HISTORY`), `AuctionViewModel`, `ClientSession`, `UiAlerts`, kết nối nền `AuctionConnection`, bộ giao thức `client.protocol` và `PriceChartRealtimeTest`.
* File nguồn vẽ bằng draw.io: [`docs/diagrams/04-vai-DE-client.drawio`](docs/diagrams/04-vai-DE-client.drawio) · Sơ đồ tổng quan hệ thống: [`BDN7.drawio.png`](BDN7.drawio.png).
