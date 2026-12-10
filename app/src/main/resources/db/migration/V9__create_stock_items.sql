-- P26: tồn kho của module inventory. Không có FK sang products: sản phẩm nằm ở MongoDB (P18).
-- version: cột của optimistic locking. Mỗi UPDATE tăng 1, và chỉ thành công khi version chưa bị ai đổi.
create table stock_items (
    product_id  bigint      primary key,
    available   integer     not null,
    reserved    integer     not null default 0,
    version     bigint      not null default 0,
    updated_at  timestamptz not null default now(),
    -- Lưới an toàn cuối cùng: kể cả khi code sai, database không cho tồn kho âm
    constraint ck_stock_items_available check (available >= 0),
    constraint ck_stock_items_reserved  check (reserved >= 0)
);