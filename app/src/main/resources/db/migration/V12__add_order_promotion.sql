-- P30: khuyến mãi áp lúc đặt hàng. Từ nay total_amount là số PHẢI TRẢ = tạm tính − giảm giá.
-- Đơn cũ: không giảm giá, không mã.
alter table orders
    add column discount_amount numeric(14, 0) not null default 0,
    add column promo_code      varchar(32),
    add constraint ck_orders_discount check (discount_amount >= 0);