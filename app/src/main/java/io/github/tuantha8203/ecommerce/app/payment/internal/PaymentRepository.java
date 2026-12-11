package io.github.tuantha8203.ecommerce.app.payment.internal;

import org.springframework.data.jpa.repository.JpaRepository;

interface PaymentRepository extends JpaRepository<PaymentEntity, Long> {}
