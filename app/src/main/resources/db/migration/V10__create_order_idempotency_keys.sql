-- P28: nhớ các Idempotency-Key đã xử lý thành công cho POST /orders.
-- Khoá chính (customer_email, idempotency_key) là chốt chặn cuối: hai request trùng khoá đến cùng lúc
-- thì chỉ một bên INSERT được, bên kia rollback toàn bộ (cả đơn lẫn tồn kho đã giữ).
-- ON DELETE CASCADE: xoá đơn thì xoá luôn khoá trỏ tới nó.
create table order_idempotency_keys (
    customer_email  varchar(254) not null,
    idempotency_key varchar(64)  not null,
    request_hash    char(64)     not null,
    order_id        bigint       not null references orders (id) on delete cascade,
    created_at      timestamptz  not null default now(),
    primary key (customer_email, idempotency_key)
);