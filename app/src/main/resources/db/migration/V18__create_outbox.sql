-- P46: Transactional Outbox. Sự kiện được INSERT vào đây TRONG CÙNG transaction với đơn hàng:
-- đơn commit thì sự kiện chắc chắn có; đơn rollback thì sự kiện cũng không có. Không còn "dual write".
-- OutboxRelay đọc các dòng chưa gửi (published_at IS NULL), gửi lên Kafka, chờ broker xác nhận rồi mới đánh dấu.
CREATE TABLE outbox
(
    id             BIGSERIAL PRIMARY KEY,           -- thứ tự gửi = thứ tự ghi
    event_id       UUID         NOT NULL UNIQUE,    -- sinh MỘT lần lúc ghi: gửi lại bao nhiêu lần cũng cùng eventId (P45)
    aggregate_type VARCHAR(50)  NOT NULL,           -- 'Order'
    aggregate_id   VARCHAR(100) NOT NULL,           -- orderId = key Kafka (giữ thứ tự theo đơn)
    event_type     VARCHAR(100) NOT NULL,           -- 'OrderCreated'
    topic          VARCHAR(200) NOT NULL,           -- 'order.events'
    payload        TEXT         NOT NULL,           -- JSON đúng từng byte sẽ gửi (TEXT, không JSONB: JSONB sắp lại khoá và khoảng trắng)
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    published_at   TIMESTAMPTZ                       -- NULL = chưa gửi
);

-- Relay chỉ quét dòng CHƯA gửi. Partial index: chỉ chứa các dòng đó, nhỏ dù bảng có hàng triệu dòng đã gửi.
CREATE INDEX idx_outbox_unpublished ON outbox (id) WHERE published_at IS NULL;