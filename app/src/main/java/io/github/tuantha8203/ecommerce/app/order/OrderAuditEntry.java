package io.github.tuantha8203.ecommerce.app.order;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "order_audit_log")
public class OrderAuditEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "customer_email", nullable = false, length = 254)
    private String customerEmail;

    @Column(nullable = false, length = 50)
    private String event;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    protected OrderAuditEntry() {
    }

    public OrderAuditEntry(String customerEmail, String event) {
        this.customerEmail = customerEmail;
        this.event = event;
    }

    public Long getId() {
        return id;
    }

    public String getEvent() {
        return event;
    }
}