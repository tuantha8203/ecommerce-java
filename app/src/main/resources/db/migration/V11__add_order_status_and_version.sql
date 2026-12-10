-- P29: vòng đời đơn hàng. Đơn tạo trước P29 coi như PENDING.
-- Check constraint lặp lại danh sách trong enum OrderStatus: lưới an toàn khi có người sửa thẳng database.
-- version: optimistic locking cho đơn. Hai thao tác đổi trạng thái cùng lúc (ví dụ huỷ và giao) thì chỉ một bên commit được.
alter table orders
    add column status  varchar(16) not null default 'PENDING',
    add column version bigint      not null default 0,
    add constraint ck_orders_status check (status in ('PENDING', 'PAID', 'SHIPPED', 'DELIVERED', 'CANCELLED'));