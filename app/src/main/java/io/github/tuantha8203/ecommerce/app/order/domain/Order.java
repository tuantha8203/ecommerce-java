package io.github.tuantha8203.ecommerce.app.order.domain;

import java.util.Currency;
import java.util.List;
import java.util.Objects;

/**
 * Aggregate root của đơn hàng. Mọi cách tạo Order đều đi qua constructor private, nơi kiểm tra bất biến,
 * nên từ bên ngoài không thể có một Order sai.
 * <p>
 * Bất biến cấu trúc (luôn đúng, kiểm tra cả khi đặt lẫn khi đọc lại):
 * có email; 1–50 dòng; mọi dòng cùng tiền tệ; subtotal = tổng các dòng;
 * 0 ≤ discount ≤ subtotal; có giảm giá thì phải có mã; total = subtotal − discount; luôn có trạng thái.
 * Chính sách khi đặt (chỉ kiểm tra ở place): tạm tính ≤ MAX_TOTAL_ON_PLACE.
 * Vòng đời (P29): chỉ đổi trạng thái qua pay/ship/deliver/cancel, theo bảng của OrderStatus.
 * Khuyến mãi (P30): tối đa một mã, chỉ khi PENDING.
 * Bất biến (immutable): mỗi thay đổi trả về một Order MỚI.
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
    private final Money subtotal;
    private final Money discount;
    private final String promoCode;
    private final Money total;
    private final OrderStatus status;

    private Order(
            Long id,
            String customerEmail,
            List<OrderLine> lines,
            OrderStatus status,
            Money discount,
            String promoCode) {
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
        Money computedSubtotal = copy.stream().map(OrderLine::lineTotal).reduce(Money.zero(currency), Money::plus);
        Money appliedDiscount = discount == null ? Money.zero(currency) : discount;
        if (!appliedDiscount.currency().equals(currency)) {
            throw new IllegalArgumentException("Giảm giá phải cùng loại tiền với đơn");
        }
        if (appliedDiscount.isGreaterThan(computedSubtotal)) {
            throw new OrderRuleViolationException(
                    "Giảm giá %s vượt quá tạm tính %s".formatted(appliedDiscount, computedSubtotal));
        }
        if (!appliedDiscount.isZero() && (promoCode == null || promoCode.isBlank())) {
            throw new IllegalArgumentException("Giảm giá phải đi kèm mã khuyến mãi");
        }
        this.id = id;
        this.customerEmail = customerEmail;
        this.lines = copy;
        this.subtotal = computedSubtotal;
        this.discount = appliedDiscount;
        this.promoCode = promoCode;
        this.total = computedSubtotal.minus(appliedDiscount);
        this.status = Objects.requireNonNull(status, "status");
    }

    /**
     * Đặt đơn mới: bất biến cấu trúc + chính sách khi đặt. Chưa có id, trạng thái PENDING, chưa có mã.
     */
    public static Order place(String customerEmail, List<OrderLine> lines) {
        Order order = new Order(null, customerEmail, lines, OrderStatus.PENDING, null, null);
        if (order.subtotal.isGreaterThan(MAX_TOTAL_ON_PLACE)) {
            throw new OrderRuleViolationException(
                    "Tổng giá trị đơn hàng %s vượt hạn mức %s".formatted(order.subtotal, MAX_TOTAL_ON_PLACE));
        }
        return order;
    }

    /**
     * Dựng lại đơn đã lưu, không có khuyến mãi.
     */
    public static Order restore(Long id, String customerEmail, List<OrderLine> lines, OrderStatus status) {
        return restore(id, customerEmail, lines, status, null, null);
    }

    /**
     * Dựng lại đơn đã lưu: CHỈ bất biến cấu trúc. Không áp chính sách khi đặt,
     * để đổi hạn mức sau này không làm đơn cũ "không đọc lên được".
     */
    public static Order restore(
            Long id,
            String customerEmail,
            List<OrderLine> lines,
            OrderStatus status,
            Money discount,
            String promoCode) {
        return new Order(Objects.requireNonNull(id, "id"), customerEmail, lines, status, discount, promoCode);
    }

    /**
     * Áp một mã khuyến mãi. Số giảm do Promotion (strategy) tính; Order chỉ kiểm tra bất biến.
     */
    public Order applyPromotion(String code, Money discountAmount) {
        if (status != OrderStatus.PENDING) {
            throw new OrderRuleViolationException("Chỉ áp mã khuyến mãi cho đơn chưa thanh toán");
        }
        if (promoCode != null) {
            throw new OrderRuleViolationException("Đơn đã áp mã " + promoCode + ", mỗi đơn chỉ một mã");
        }
        return new Order(id, customerEmail, lines, status, discountAmount, Objects.requireNonNull(code, "code"));
    }

    /**
     * Thanh toán đã được bảo đảm (đã trừ tiền, hoặc COD được chấp nhận).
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
     * Huỷ được khi chưa giao (PENDING, PAID). Huỷ đơn đã thanh toán cần hoàn tiền (chưa làm).
     */
    public Order cancel() {
        return transitionTo(OrderStatus.CANCELLED);
    }

    private Order transitionTo(OrderStatus target) {
        if (!status.canTransitionTo(target)) {
            throw new IllegalOrderStatusTransitionException(id, status, target);
        }
        return new Order(id, customerEmail, lines, target, discount, promoCode);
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

    /**
     * Tổng các dòng, trước giảm giá.
     */
    public Money subtotal() {
        return subtotal;
    }

    public Money discount() {
        return discount;
    }

    /**
     * null nếu không dùng mã.
     */
    public String promoCode() {
        return promoCode;
    }

    /**
     * Số phải trả = subtotal − discount.
     */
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
