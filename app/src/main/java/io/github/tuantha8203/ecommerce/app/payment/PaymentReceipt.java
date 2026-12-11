package io.github.tuantha8203.ecommerce.app.payment;

public record PaymentReceipt(Long paymentId, String method, PaymentStatus status, String providerRef, String message) {}
