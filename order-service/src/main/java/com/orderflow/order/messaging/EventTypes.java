package com.orderflow.order.messaging;

import java.math.BigDecimal;

/** Messages order-service sends and reads. */
public final class EventTypes {

    private EventTypes() {
    }

    public record OrderCreated(String eventId, String orderId, String sku, Integer quantity, String customerEmail) {
    }

    public record InventoryRejected(String eventId, String orderId, String reason) {
    }

    public record InventoryRelease(String eventId, String orderId) {
    }

    public record PaymentSucceeded(String eventId, String orderId, BigDecimal amount) {
    }

    public record PaymentFailed(String eventId, String orderId, String reason) {
    }

    public record OrderStatusChanged(String eventId, String orderId, String status, String customerEmail,
                                     String reason) {
    }
}
