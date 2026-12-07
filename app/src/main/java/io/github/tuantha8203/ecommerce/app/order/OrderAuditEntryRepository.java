package io.github.tuantha8203.ecommerce.app.order;

import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderAuditEntryRepository extends JpaRepository<OrderAuditEntry, Long> {
}