package io.github.tuantha8203.ecommerce.app.shipping;

import java.math.BigDecimal;

/**
 * Kết quả hỏi MỘT hãng. Lỗi hay chậm của một hãng thành dữ liệu, không thành exception của cả request.
 */
public record QuoteOutcome(String carrier, Status status, BigDecimal fee, Integer etaDays, String message) {

    public enum Status {
        OK,
        TIMEOUT,
        ERROR
    }

    static QuoteOutcome ok(CarrierQuote quote) {
        return new QuoteOutcome(quote.carrier(), Status.OK, quote.fee(), quote.etaDays(), null);
    }

    static QuoteOutcome timeout(String carrier, long timeoutMillis) {
        return new QuoteOutcome(carrier, Status.TIMEOUT, null, null, "Không trả lời trong " + timeoutMillis + " ms");
    }

    static QuoteOutcome error(String carrier, String message) {
        return new QuoteOutcome(carrier, Status.ERROR, null, null, message);
    }
}
