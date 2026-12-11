package io.github.tuantha8203.ecommerce.common.web;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Import;

/**
 * Service nào có jar common thì có GlobalExceptionHandler: mọi lỗi cùng một khung Problem Details.
 * Nạp SAU mọi bean do service tự quét: handler riêng của module (CartExceptionHandler…) được xét trước
 * handler bắt-tất-cả Exception.class ở đây.
 */
@AutoConfiguration
@Import(GlobalExceptionHandler.class)
public class ProblemDetailsAutoConfiguration {}
