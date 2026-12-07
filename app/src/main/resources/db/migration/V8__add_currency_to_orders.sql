-- P22: Money = số tiền + tiền tệ, nên DB phải lưu cả hai.
-- Mọi đơn cũ là VND: DEFAULT điền sẵn cho chúng. PostgreSQL 11+ thêm cột có DEFAULT hằng số
-- mà không ghi lại cả bảng, nên migration này chạy tức thì kể cả khi bảng lớn.
-- Dùng varchar(3) thay vì char(3) để khớp kiểu String mà Hibernate kỳ vọng.
alter table orders
    add column currency varchar(3) not null default 'VND',
    add constraint ck_orders_currency check (currency ~ '^[A-Z]{3}$');