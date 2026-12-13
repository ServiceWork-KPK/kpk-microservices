package ru.kpk.payment_service.patterns.adapter;

import java.math.BigDecimal;
import java.util.UUID;

public interface PaymentProcessor {
    Checkout create(UUID id, BigDecimal amount);
    ProviderStatus status(String reference);
    String refund(String reference, UUID id, BigDecimal amount);
    boolean authentic(UUID id, String signature);
    boolean sandbox();

    record Checkout(String reference, String url) {}
    record ProviderStatus(BigDecimal amount, String currency, String state) {}
}
