-- P47: trạng thái saga checkout (orchestration). Một đơn = một saga. Orchestrator ở module order đọc/ghi bảng này
-- mỗi khi gửi lệnh hoặc nhận trả lời, CÙNG transaction với việc ghi lệnh tiếp theo vào outbox.
-- Trạng thái (P47a): RESERVING_STOCK → STOCK_RESERVED | CANCELLED
--            (P47b): STOCK_RESERVED → PAYMENT_REQUESTED → COMPLETED | RELEASING_STOCK → CANCELLED
CREATE TABLE checkout_saga
(
    order_id   BIGINT      PRIMARY KEY REFERENCES orders (id) ON DELETE CASCADE,
    state      VARCHAR(30) NOT NULL,
    -- Khoá lạc quan: hai trả lời cho cùng một saga xử lý song song → một bên thua, retry (P45) đọc lại trạng thái mới
    version    BIGINT      NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Tìm saga kẹt lâu ở một trạng thái (vd. RESERVING_STOCK quá 5 phút: lệnh hoặc trả lời bị mất ở đâu đó)
CREATE INDEX idx_checkout_saga_state_updated_at ON checkout_saga (state, updated_at);