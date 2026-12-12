package io.github.tuantha8203.ecommerce.app.order.application;

/**
 * P47: thao tác trên đơn khi saga còn ở RESERVING_STOCK (chưa biết kho có giữ được hàng không) → 409, thử lại sau.
 */
public class CheckoutInProgressException extends RuntimeException {

    private final Long orderId;

    public CheckoutInProgressException(Long orderId) {
        super("Đơn " + orderId + " đang chờ kho xác nhận giữ hàng, thử lại sau");
        this.orderId = orderId;
    }

    public Long orderId() {
        return orderId;
    }
}
