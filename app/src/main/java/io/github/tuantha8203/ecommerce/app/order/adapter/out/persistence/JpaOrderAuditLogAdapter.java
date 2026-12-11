package io.github.tuantha8203.ecommerce.app.order.adapter.out.persistence;

import io.github.tuantha8203.ecommerce.app.order.application.port.out.OrderAuditLog;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cài đặt port OrderAuditLog. REQUIRES_NEW (P14): bản ghi còn lại kể cả khi đơn hàng rollback.
 */
@Component
class JpaOrderAuditLogAdapter implements OrderAuditLog {

    private final OrderAuditEntryJpaRepository repository;

    JpaOrderAuditLogAdapter(OrderAuditEntryJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String customerEmail, String event) {
        repository.save(new OrderAuditEntryEntity(customerEmail, event));
    }
}
