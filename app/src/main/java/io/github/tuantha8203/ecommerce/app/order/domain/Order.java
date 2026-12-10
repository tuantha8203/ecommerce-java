package io.github.tuantha8203.ecommerce.app.order.domain;

import java.util.Currency;
import java.util.List;
import java.util.Objects;

/**
 * Aggregate root của đơn hàng. Mọi cách tạo Order đều đi qua constructor private, nơi kiểm tra bất biến,
 * nên từ bên ngoài không thể có một Order sai.
 * <p>
 * Bất biến cấu trúc (luôn đúng, kiểm tra cả khi đặt lẫn khi đọc lại):
 * có email; 1–50 dòng; mọi dòng cùng tiền tệ; total = tổng các dòng; luôn có trạng thái.
 * Chính sách khi đặt (chỉ kiểm tra ở place): tổng ≤ MAX_TOTAL_ON_PLACE.
 * Vòng đời (P29): chỉ đổi trạng thái qua pay/ship/deliver/cancel, theo bảng của OrderStatus.
 * Bất biến (immutable): mỗi bước chuyển trả về một Order MỚI.
 */
public final class Order {

    public static final int MAX_LINES = 50;

    /**
     * Trên mức này cần quy trình duyệt riêng (chống gian lận). Hiện chỉ định nghĩa cho VND.
     */
    public static final Money MAX_TOTAL_ON_PLACE = Money.vnd(500_000_000);

    private final Long id;
    private final String customerEmail;
    private final List<OrderLine> lines;
    private final Money total;
    private final OrderStatus status;

    private Order(Long id, String customerEmail, List<OrderLine> lines, OrderStatus status) {
        if (customerEmail == null || customerEmail.isBlank()) {
            throw new OrderRuleViolationException("Đơn hàng phải có email khách hàng");
        }
        if (lines == null || lines.isEmpty()) {
            throw new OrderRuleViolationException("Đơn hàng phải có ít nhất một dòng hàng");
        }
        if (lines.size() > MAX_LINES) {
            throw new OrderRuleViolationException("Đơn hàng có tối đa " + MAX_LINES + " dòng hàng");
        }
        // Chụp bản sao KHÔNG sửa được trước khi kiểm tra và tính tổng:
        // bên ngoài sửa list đã truyền vào cũng không làm lệch lines với total.
        List<OrderLine> copy = List.copyOf(lines);
        Currency currency = copy.getFirst().unitPrice().currency();
        for (OrderLine line : copy) {
            if (!line.unitPrice().currency().equals(currency)) {
                throw new IllegalArgumentException("Mọi dòng hàng phải cùng một loại tiền");
            }
        }
        this.id = id;
        this.customerEmail = customerEmail;
        this.lines = copy;
        this.total = copy.stream().map(OrderLine::lineTotal).reduce(Money.zero(currency), Money::plus);
        this.status = Objects.requireNonNull(status, "status");
    }

    /**
     * Đặt đơn mới: bất biến cấu trúc + chính sách khi đặt. Chưa có id, trạng thái PENDING.
     */
    public static Order place(String customerEmail, List<OrderLine> lines) {
        Order order = new Order(null, customerEmail, lines, OrderStatus.PENDING);
        if (order.total.isGreaterThan(MAX_TOTAL_ON_PLACE)) {
            throw new OrderRuleViolationException("Tổng giá trị đơn hàng %s vượt hạn mức %s".formatted(order.total, MAX_TOTAL_ON_PLACE));
        }
        return order;
    }

    /**
     * Dựng lại đơn đã lưu: CHỈ bất biến cấu trúc. Không áp chính sách khi đặt,
     * để đổi hạn mức sau này không làm đơn cũ "không đọc lên được".
     */
    public static Order restore(Long id, String customerEmail, List<OrderLine> lines, OrderStatus status) {
        return new Order(Objects.requireNonNull(id, "id"), customerEmail, lines, status);
    }

    /**
     * Đã thanh toán. P30 (thanh toán) sẽ gọi bước này.
     */
    public Order pay() {
        return transitionTo(OrderStatus.PAID);
    }

    public Order ship() {
        return transitionTo(OrderStatus.SHIPPED);
    }

    public Order deliver() {
        return transitionTo(OrderStatus.DELIVERED);
    }

    /**
     * Huỷ được khi chưa giao (PENDING, PAID). Huỷ đơn đã thanh toán cần hoàn tiền (P30).
     */
    public Order cancel() {
        return transitionTo(OrderStatus.CANCELLED);
    }

    private Order transitionTo(OrderStatus target) {
        if (!status.canTransitionTo(target)) {
            throw new IllegalOrderStatusTransitionException(id, status, target);
        }
        return new Order(id, customerEmail, lines, target);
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

    public Money total() {
        return total;
    }

    public Currency currency() {
        return total.currency();
    }

    public OrderStatus status() {
        return status;
    }
}