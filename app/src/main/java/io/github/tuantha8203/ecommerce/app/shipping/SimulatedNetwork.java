package io.github.tuantha8203.ecommerce.app.shipping;

import java.time.Duration;

/**
 * Giả lập lời gọi mạng: chặn thread trong `latency`, đúng như chờ response HTTP.
 */
final class SimulatedNetwork {

    private SimulatedNetwork() {
    }

    static void call(Duration latency) {
        try {
            Thread.sleep(latency);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Bị ngắt khi đang chờ hãng vận chuyển", e);
        }
    }
}