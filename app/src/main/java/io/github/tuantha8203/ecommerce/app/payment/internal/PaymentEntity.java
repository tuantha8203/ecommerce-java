package io.github.tuantha8203.ecommerce.app.payment.internal;

import io.github.tuantha8203.ecommerce.app.payment.PaymentStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "payments")
public class PaymentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(nullable = false, length = 32)
    private String method;

    @Column(nullable = false, precision = 14, scale = 0)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private PaymentStatus status;

    @Column(name = "provider_ref", length = 64)
    private String providerRef;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected PaymentEntity() {}

    PaymentEntity(
            Long orderId,
            String method,
            BigDecimal amount,
            String currency,
            PaymentStatus status,
            String providerRef,
            Instant createdAt) {
        this.orderId = orderId;
        this.method = method;
        this.amount = amount;
        this.currency = currency;
        this.status = status;
        this.providerRef = providerRef;
        this.createdAt = createdAt;
    }

    Long id() {
        return id;
    }
}
