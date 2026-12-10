-- P33: đơn không huỷ tự động được (lỗi KHÔNG tự khỏi, ví dụ kho lệch với đơn) được đánh dấu ở đây.
-- Job bỏ qua đơn đã đánh dấu: một đơn "độc" không bị thử lại mỗi phút, và không chiếm chỗ đơn hợp lệ trong lô.
-- Người vận hành tìm bằng: select id, expiry_failed_at, expiry_error from orders where expiry_failed_at is not null;
alter table orders
    add column expiry_failed_at timestamptz,
    add column expiry_error     varchar(500);