-- Sản phẩm giờ nằm ở MongoDB (ADR-002): order_items.product_id không còn khoá ngoại tới bảng products được nữa.
-- Đơn hàng dựa vào ảnh chụp sku, unit_price (P14).
-- Bước này KHÔNG làm mất dữ liệu nên đi cùng lúc với việc chuyển code.
-- Xoá bảng products/categories là bước riêng (V7), chỉ làm sau khi đã chép dữ liệu sang MongoDB.
alter table order_items drop constraint fk_order_items_product;