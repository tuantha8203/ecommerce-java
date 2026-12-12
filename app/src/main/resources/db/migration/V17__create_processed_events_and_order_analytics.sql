-- P45: consumer idempotent. Một dòng = một message (event_id) đã được MỘT consumer group xử lý xong.
-- Khoá chính kép (consumer_group, event_id): mỗi group xử lý mỗi message đúng một lần,
-- và các group vẫn độc lập với nhau (cùng event_id có một dòng cho notification, một dòng cho analytics).
-- Ghi CÙNG transaction với công việc thật: công việc lỗi → rollback cả dấu "đã xử lý" → retry được.
CREATE TABLE processed_events
(
    consumer_group VARCHAR(100) NOT NULL,
    event_id       UUID         NOT NULL,
    processed_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_processed_events PRIMARY KEY (consumer_group, event_id)
);

-- P45: read model của analytics, dựng từ sự kiện OrderCreated: mỗi sự kiện xử lý xong là MỘT dòng.
-- Cố ý KHÔNG đặt khoá chính là order_id: nếu có, database sẽ tự chặn trùng và che mất tác dụng
-- của processed_events, test không còn chứng minh được gì.
CREATE TABLE order_analytics
(
    id          BIGSERIAL PRIMARY KEY,
    event_id    UUID          NOT NULL,
    order_id    BIGINT        NOT NULL,
    total       NUMERIC(19, 2) NOT NULL,
    currency    VARCHAR(3)    NOT NULL,
    occurred_at TIMESTAMPTZ   NOT NULL,
    recorded_at TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE INDEX idx_order_analytics_order_id ON order_analytics (order_id);