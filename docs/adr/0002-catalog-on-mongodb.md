# ADR-002: Lưu Catalog trên MongoDB

- **Trạng thái:** Được chấp nhận
- **Ngày:** 2026-12-07
- **Liên quan:** ADR-001 (modular monolith), P18–P20, P40 (tách catalog-service)

## Bối cảnh

- Catalog gồm sản phẩm, danh mục và (sau này) đánh giá, ảnh. Mỗi loại hàng có thuộc tính khác nhau: áo có `size`,
  `color`; điện thoại có `ramGb`, `storageGb`. Bảng `products` hiện tại không lưu được các thuộc tính này.
- Catalog được đọc nhiều hơn ghi rất nhiều; một lần đọc thường cần "cả một sản phẩm" (thông tin, danh mục, thuộc tính,
  ảnh).
- Catalog không có giao dịch tiền bạc. Đơn hàng đã lưu ảnh chụp `sku` và `unit_price` (P14), không cần đọc lại sản phẩm.
- Sắp tới cần đếm theo nhóm (P19) và tìm kiếm toàn văn (P20); đến P40, catalog tách thành service riêng với database
  riêng.
- MongoDB nằm trong danh sách công nghệ dự án cần học.

## Các phương án

| Tiêu chí                   | A. MongoDB                                     | B. PostgreSQL + JSONB    |
|----------------------------|------------------------------------------------|--------------------------|
| Thuộc tính động            | Tự nhiên, mỗi document một hình dạng           | Cột `attributes jsonb`   |
| Đọc một sản phẩm đầy đủ    | Một document, không join                       | Join hoặc nhồi vào JSONB |
| Index trên thuộc tính động | Index theo đường dẫn, wildcard index           | GIN index, toán tử `@>`  |
| Aggregation, full-text     | Aggregation pipeline, text index               | SQL, `tsvector`          |
| Vận hành                   | Thêm một hệ thống (backup, giám sát, nâng cấp) | Không thêm gì            |
| Ràng buộc toàn vẹn         | Không có khoá ngoại; unique index vẫn có       | Đầy đủ                   |
| Transaction nhiều document | Có, nhưng cần replica set và tốn hơn           | Có sẵn                   |

## Quyết định

Chọn **A. MongoDB** cho toàn bộ Catalog (`products`, `categories`, sau này `reviews`). Order, Inventory, Payment vẫn ở
PostgreSQL.

Mô hình:

- `_id` kiểu số (`Long`) lấy từ collection `counters` bằng `findAndModify` + `$inc`, để giữ hợp đồng API và giữ được id
  khi chuyển dữ liệu.
- Mỗi sản phẩm **nhúng bản chụp** danh mục `{id, slug, name}` (extended reference). `categories` vẫn là nguồn sự thật.
- `attributes` là object tự do, giữ nguyên kiểu (chuỗi, số, boolean, mảng).
- Giá lưu dạng `Decimal128` (đặt tường minh, không dùng chuỗi).
- Index tạo tường minh khi khởi động: unique `sku`, unique `slug`, `{category._id: 1, price: 1}` (tương đương P17).

## Hệ quả

**Tích cực**

- Thêm loại hàng với thuộc tính mới không cần migration.
- Đọc một sản phẩm là một lần tìm theo `_id`, không join.
- Sẵn sàng cho P19 (aggregation), P20 (text index), P40 (catalog-service có database riêng).

**Tiêu cực / chấp nhận**

- Vận hành thêm một database.
- Mất khoá ngoại `order_items.product_id → products.id`; đơn hàng dựa vào ảnh chụp đã lưu (P14). Xoá sản phẩm không còn
  bị database chặn.
- Đổi tên danh mục phải cập nhật bản chụp trong mọi sản phẩm (`updateMany`); hai lần ghi không nằm trong một
  transaction, nên phải chạy lại được (idempotent).
- Không có schema do database kiểm tra: tính đúng của dữ liệu dựa vào validation ở tầng ứng dụng.
- PostgreSQL + JSONB là phương án thay thế hợp lệ; nếu chi phí vận hành MongoDB không xứng đáng, quay lại B là khả thi
  vì API không đổi.