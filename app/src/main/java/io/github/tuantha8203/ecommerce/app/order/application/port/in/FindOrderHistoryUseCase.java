package io.github.tuantha8203.ecommerce.app.order.application.port.in;

import io.github.tuantha8203.ecommerce.app.order.application.OrderHistoryView;
import java.util.List;

/** Port vào (P49): đọc lịch sử đơn từ read model – KHÔNG chạm PostgreSQL. */
public interface FindOrderHistoryUseCase {

    List<OrderHistoryView> historyOf(String customerEmail);
}
