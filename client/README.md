# Module `client`

Ứng dụng giao diện desktop bằng JavaFX (FXML + MVC) và lớp kết nối mạng phía client (Vai D & Vai E). Module này tách riêng khỏi `server`, chỉ giao tiếp qua TCP JSON Lines.

## Sơ đồ lớp Client JavaFX & Protocol

![Sơ đồ lớp Vai D và E](../docs/diagrams/04-vai-DE-client.png)

File draw.io: [`04-vai-DE-client.drawio`](../docs/diagrams/04-vai-DE-client.drawio)

* `App` quản lý `Stage` và chuyển màn hình giữa `LoginController`, `MainController`, `SellerController` và `AdminController`.
* `AuctionRow / ViewModel` giữ dữ liệu hiển thị trên bảng và cập nhật theo `version`; `UiAlerts` hiển thị thông báo/hộp thoại xác nhận.
* `AuctionConnection` chạy luồng đọc nền trên `Socket` và sử dụng các lớp giao thức trong `client.protocol` (`Message`, `JsonLines`, `MessageType`, `ErrorCode`).
