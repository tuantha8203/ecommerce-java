package io.github.tuantha8203.ecommerce.app.payment.internal;

import io.github.tuantha8203.ecommerce.app.payment.PaymentGatewayException;
import io.github.tuantha8203.ecommerce.app.payment.PaymentReceipt;
import io.github.tuantha8203.ecommerce.app.payment.PaymentRequest;
import io.github.tuantha8203.ecommerce.app.payment.Payments;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class PaymentService implements Payments {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentMethodRegistry registry;
    private final PaymentRepository payments;
    private final Clock clock;

    PaymentService(PaymentMethodRegistry registry, PaymentRepository payments, Clock clock) {
        this.registry = registry;
        this.payments = payments;
        this.clock = clock;
    }

    /**
     * Không biết có những phương thức nào: chỉ hỏi registry rồi gọi strategy.
     */
    @Override
    @Transactional(noRollbackFor = PaymentGatewayException.class) // P48: retry cần transaction còn dùng được
    public PaymentReceipt pay(PaymentRequest request) {
        PaymentMethod method = registry.get(request.method());
        ChargeResult result = method.charge(
                new ChargeRequest(request.orderId(), request.amount(), request.currency(), request.token()));
        PaymentEntity saved = payments.save(new PaymentEntity(
                request.orderId(),
                method.code(),
                request.amount(),
                request.currency(),
                result.status(),
                result.providerRef(),
                clock.instant()));
        log.info("Thanh toán đơn {} bằng {}: {}", request.orderId(), method.code(), result.status()); // không log token
        return new PaymentReceipt(saved.id(), method.code(), result.status(), result.providerRef(), result.message());
    }
}
