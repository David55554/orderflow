package com.orderflow.payment.messaging;

import java.math.BigDecimal;

/** Messages payment-service reads and sends. */
public final class EventTypes {

    private EventTypes() {
    }

    public record InventoryReserved(String eventId, String orderId, String sku, Integer quantity,
                                    BigDecimal amount, String customerEmail) {
    }

    public record PaymentSucceeded(String eventId, String orderId, BigDecimal amount) {
    }

    public record PaymentFailed(String eventId, String orderId, String reason) {
    }
}
