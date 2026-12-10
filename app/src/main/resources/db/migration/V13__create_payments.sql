-- P30: module payment. Không FK sang orders: payment là module riêng, sau này là service riêng (P40+).
-- Mỗi LẦN THỬ thanh toán là một dòng, kể cả bị từ chối: cần cho đối soát và chống gian lận.
create table payments (
    id           bigint generated always as identity primary key,
    order_id     bigint         not null,
    method       varchar(32)    not null,
    amount       numeric(14, 0) not null check (amount >= 0),
    currency     varchar(3)     not null,
    status       varchar(24)    not null check (status in ('CAPTURED', 'PENDING_COLLECTION', 'DECLINED')),
    provider_ref varchar(64),
    created_at   timestamptz    not null default now()
);
create index ix_payments_order_id on payments (order_id);