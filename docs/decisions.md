# Quyet dinh ky thuat va Quy uoc nhom

## 1\. Quy uoc nhanh Tuan 1

* Viec 1: feature/maven-setup
* Viec 2: feature/domain-model, feature/patterns
* Viec 3: feature/auction-model
* Viec 4: spike/socket-echo
* Viec 5: feature/client-detail-ui

## 2\. Quy tac dat gia hop le

* Cho cap nhat.

## 3\. Dinh dang thong diep JSON qua Socket

* 
* 2\. Quy tac dat gia hop le
* Cho cap nhat.
* 3\. Dinh dang thong diep JSON qua Socket
* 
* \---
* 
* \## ADR-001: Định dạng thông điệp giữa Client và Server
* 
* \### Trạng thái
* Đề xuất (Proposed) – Việc 4
* 
* \### Bối cảnh
* Client và Server cần trao đổi thông tin với nhau qua Socket. Cần chọn định dạng
* thông điệp sao cho:
* \- Dễ đọc, dễ debug
* \- Dễ mở rộng thêm loại thông điệp mới
* \- Hỗ trợ tiếng Việt (UTF-8)
* \- Java có thể serialize/deserialize dễ dàng
* 
* \### Quyết định
* Sử dụng \*\*JSON\*\* làm định dạng thông điệp chính.
* Mỗi thông điệp có 2 phần:
* \- `type`: loại thông điệp (BID, LOGIN, GET\_AUCTIONS, ...)
* \- `payload`: dữ liệu cụ thể (tùy loại)

