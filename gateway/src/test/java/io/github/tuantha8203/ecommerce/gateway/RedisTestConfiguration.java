package io.github.tuantha8203.ecommerce.gateway;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * P43: Redis thật cho test của gateway (RedisRateLimiter chạy Lua script trên Redis, không mock được).
 * Cùng image với docker-compose. Redis không có module Testcontainers riêng:
 * GenericContainer + @ServiceConnection(name = "redis") để Boot tự trỏ spring.data.redis.* (host, port) vào container.
 * Container là một bean: Spring khởi động nó trước khi dựng context và dừng khi context đóng.
 */
@TestConfiguration(proxyBeanMethods = false)
class RedisTestConfiguration {

    @Bean
    @ServiceConnection(name = "redis")
    GenericContainer<?> redis() {
        return new GenericContainer<>(DockerImageName.parse("redis:8-alpine")).withExposedPorts(6379);
    }
}
