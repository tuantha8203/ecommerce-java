package io.github.tuantha8203.ecommerce.app.order.adapter.out.messaging;

import java.util.UUID;

/** P49: mọi message trên order.events đều có eventId (idempotency ở consumer) và type (consumer chọn loại cần đọc). */
interface OrderEventsMessage {

    UUID eventId();

    String type();
}
