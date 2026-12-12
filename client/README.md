# Module `client`

Ứng dụng giao diện desktop bằng JavaFX (FXML + MVC) và lớp kết nối mạng phía client (Vai D & Vai E). Module này tách riêng khỏi `server`, chỉ giao tiếp qua TCP JSON Lines.

## Sơ đồ lớp Client JavaFX & Protocol

![Sơ đồ lớp Vai D và E](../docs/diagrams/04-vai-DE-client.png)

File draw.io: [`04-vai-DE-client.drawio`](../docs/diagrams/04-vai-DE-client.drawio)

* `App` mở `login.fxml`. Sau khi đăng nhập, `LoginController` chọn màn hình theo vai. `ClientSession` giữ kết nối dùng chung.
* `AuctionViewModel` giữ dữ liệu hiển thị trên bảng và cập nhật theo `version`; `UiAlerts` hiển thị thông báo/hộp thoại xác nhận.
* `AuctionConnection` chạy luồng đọc nền trên `Socket` và dùng `JsonLines` cùng `Message` để nhận phản hồi và sự kiện. `MainController` cập nhật bảng lịch sử và `LineChart` trên luồng JavaFX.
