package io.github.tuantha8203.ecommerce.app.order.domain;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * Đơn hàng trong domain: Java thuần, bất biến, không annotation nào của framework.
 * Không lưu tổng tiền: tổng luôn được TÍNH từ các dòng, nên không thể lệch.
 * P22 sẽ biến nó thành aggregate đầy đủ (Money, trạng thái, bất biến nghiệp vụ).
 */
public final class Order {

    private final Long id;
    private final String customerEmail;
    private final List<OrderLine> lines;

    private Order(Long id, String customerEmail, List<OrderLine> lines) {
        if (customerEmail == null || customerEmail.isBlank()) {
            throw new IllegalArgumentException("Đơn hàng phải có email khách hàng");
        }
        if (lines == null || lines.isEmpty()) {
            throw new IllegalArgumentException("Đơn hàng phải có ít nhất một dòng hàng");
        }
        this.id = id;
        this.customerEmail = customerEmail;
        this.lines = List.copyOf(lines); // bản sao không sửa được: bên ngoài không đổi được dòng hàng
    }

    /**
     * Đơn mới, chưa lưu: chưa có id.
     */
    public static Order place(String customerEmail, List<OrderLine> lines) {
        return new Order(null, customerEmail, lines);
    }

    /**
     * Dựng lại đơn đã lưu (adapter persistence dùng khi đọc).
     */
    public static Order restore(Long id, String customerEmail, List<OrderLine> lines) {
        return new Order(Objects.requireNonNull(id, "id"), customerEmail, lines);
    }

    public BigDecimal total() {
        return lines.stream().map(OrderLine::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public Long id() {
        return id;
    }

    public String customerEmail() {
        return customerEmail;
    }

    public List<OrderLine> lines() {
        return lines;
    }
}