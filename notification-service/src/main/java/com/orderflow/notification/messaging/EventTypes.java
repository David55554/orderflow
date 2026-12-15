package com.orderflow.notification.messaging;

/** Messages notification-service reads. */
public final class EventTypes {

    private EventTypes() {
    }

    public record OrderStatusChanged(String eventId, String orderId, String status, String customerEmail,
                                     String reason) {
    }
}
