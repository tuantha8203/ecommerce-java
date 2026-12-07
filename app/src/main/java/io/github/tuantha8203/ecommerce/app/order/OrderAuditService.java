package io.github.tuantha8203.ecommerce.app.order;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderAuditService {

    private final OrderAuditEntryRepository repository;

    public OrderAuditService(OrderAuditEntryRepository repository) {
        this.repository = repository;
    }

    /**
     * REQUIRES_NEW: tạm dừng transaction đang có (của đơn hàng), mở transaction MỚI trên connection khác,
     * commit ngay khi method xong. Đơn hàng rollback sau đó cũng không xoá được bản ghi này.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String customerEmail, String event) {
        repository.save(new OrderAuditEntry(customerEmail, event));
    }
}