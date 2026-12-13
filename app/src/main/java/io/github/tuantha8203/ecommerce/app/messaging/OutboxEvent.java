package io.github.tuantha8203.ecommerce.app.messaging;

import java.util.UUID;

/** P46: một dòng của bảng outbox chờ gửi. aggregateId là key Kafka. */
record OutboxEvent(long id, UUID eventId, String aggregateId, String eventType, String topic, String payload) {}
