package io.github.tuantha8203.ecommerce.app.order.adapter.out.persistence;

import io.github.tuantha8203.ecommerce.app.order.application.CheckoutSagaState;
import io.github.tuantha8203.ecommerce.app.order.application.port.out.CheckoutSagaStore;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** P47: trạng thái saga checkout trong bảng checkout_saga (V19). */
@Component
class JdbcCheckoutSagaStore implements CheckoutSagaStore {

    private final JdbcClient jdbc;

    JdbcCheckoutSagaStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void start(Long orderId, CheckoutSagaState state) {
        jdbc.sql("INSERT INTO checkout_saga (order_id, state) VALUES (:orderId, :state)")
                .param("orderId", orderId)
                .param("state", state.name())
                .update();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CheckoutSagaState> stateOf(Long orderId) {
        return jdbc.sql("SELECT state FROM checkout_saga WHERE order_id = :orderId")
                .param("orderId", orderId)
                .query(String.class)
                .optional()
                .map(CheckoutSagaState::valueOf);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean transition(Long orderId, CheckoutSagaState from, CheckoutSagaState to) {
        int updated = jdbc.sql("""
                        UPDATE checkout_saga
                           SET state = :to, version = version + 1, updated_at = now()
                         WHERE order_id = :orderId AND state = :from
                        """)
                .param("orderId", orderId)
                .param("from", from.name())
                .param("to", to.name())
                .update();
        return updated == 1;
    }
}
