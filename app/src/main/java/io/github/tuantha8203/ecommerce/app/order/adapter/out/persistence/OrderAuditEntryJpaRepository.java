package io.github.tuantha8203.ecommerce.app.order.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

interface OrderAuditEntryJpaRepository extends JpaRepository<OrderAuditEntryEntity, Long> {
}