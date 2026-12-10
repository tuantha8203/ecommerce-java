-- P33: job nhả hàng chạy mỗi phút với "status = 'PENDING' and created_at < :cutoff".
-- Không có index thì mỗi lượt quét cả bảng orders, và bảng này chỉ có lớn dần.
create index ix_orders_status_created_at on orders (status, created_at);