package com.orderflow.inventory.messaging;

import java.math.BigDecimal;

/** Messages inventory-service reads and sends. */
public final class EventTypes {

    private EventTypes() {
    }

    public record OrderCreated(String eventId, String orderId, String sku, Integer quantity, String customerEmail) {
    }

    public record InventoryReserved(String eventId, String orderId, String sku, int quantity, BigDecimal amount,
                                    String customerEmail) {
    }

    public record InventoryRejected(String eventId, String orderId, String reason) {
    }

    public record InventoryRelease(String eventId, String orderId) {
    }
}
