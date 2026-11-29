# Giao thức Socket JSON Lines (v1)

## 1. Quy ước truyền dẫn
- **Giao thức tầng vận chuyển:** TCP Socket, mặc định `127.0.0.1:5000` (cấu hình qua `-Dauction.host`, `-Dauction.port`).
- **Định dạng khung tin (Frame):** UTF-8 JSON Lines — mỗi thông điệp nằm trên **1 dòng kết thúc bằng `\n`** (tối đa `65536` byte cho yêu cầu gửi lên, kiểm soát bởi `JsonLines.MAX_FRAME_BYTES`).
- **Cấu trúc Envelope thống nhất (`Message`):**
  ```json
  {
    "type": "SUBSCRIBE",
    "requestId": "req-001",
    "payload": {
      "auctionId": "auc-100"
    }
  }
  ```
- **Phản hồi từ Server (`AuctionServer`):**
  - Thành công: `{"type":"RESULT","requestId":"req-001","payload":{...}}`
  - Thất bại: `{"type":"ERROR","requestId":"req-001","payload":{"code":"BAD_REQUEST","message":"..."}}`
  - Sự kiện đẩy Realtime (không có `requestId`): `NEW_BID`, `AUCTION_UPDATED`, `AUCTION_FINISHED`, `AUCTION_DELETED`, `KICKED_OUT`.

## 2. Mã lỗi chuẩn (`ErrorCode`)
| Mã lỗi | Ý nghĩa |
|---|---|
| `BAD_REQUEST` | Thông điệp JSON không hợp lệ hoặc thiếu `requestId` (tối đa 100 ký tự) |
| `AUTH_FAILED` | Sai tên đăng nhập hoặc mật khẩu |
| `NOT_LOGGED_IN` | Phiên kết nối chưa đăng nhập |
| `INVALID_BID` | Giá đặt không hợp lệ hoặc thấp hơn/bằng giá hiện tại |
| `AUCTION_CLOSED` | Phiên đấu giá chưa mở hoặc đã kết thúc |
| `INTERNAL` | Lỗi xử lý nội bộ trên Server |

## 3. Các loại thông điệp chính (`MessageType`)
| Loại (`type`) | Payload gửi lên | Kết quả / Sự kiện |
|---|---|---|
| `REGISTER` | `username`, `password`, `role` | Đăng ký tài khoản mới |
| `LOGIN` | `username`, `password` | Xác thực phiên; đá phiên cũ với `KICKED_OUT` nếu đăng nhập trùng |
| `LOGOUT` | `{}` | Xóa phiên và hủy các đăng ký theo dõi |
| `LIST_AUCTIONS` | `{}` | Trả về danh sách phiên đấu giá |
| `SUBSCRIBE` / `UNSUBSCRIBE` | `auctionId` | Đăng ký hoặc hủy nhận sự kiện đẩy realtime của phiên |
| `PLACE_BID` | `auctionId`, `amount` | Đặt giá hợp lệ và phát sự kiện `NEW_BID` / `AUCTION_UPDATED` |
| `AUCTION_FINISHED` | *(Sự kiện server)* | Phát tới các client khi phiên kết thúc |
