package com.orderflow.notification.notify;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.orderflow.notification.messaging.EventTypes.OrderStatusChanged;
import com.orderflow.notification.messaging.Events;
import com.orderflow.notification.messaging.Idempotency;

/** Tells the customer how their order ended. The "email" is logged and saved, not actually sent. */
@Component
public class NotificationListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationListener.class);

    private final NotificationRepository notifications;
    private final Events events;
    private final Idempotency idempotency;

    public NotificationListener(NotificationRepository notifications, Events events, Idempotency idempotency) {
        this.notifications = notifications;
        this.events = events;
        this.idempotency = idempotency;
    }

    @KafkaListener(topics = "order.status.changed")
    @Transactional
    public void onStatusChanged(String payload) {
        OrderStatusChanged e = events.read(payload, OrderStatusChanged.class, "eventId", "orderId", "status");
        if (!idempotency.firstTime(e.eventId(), "order.status.changed")) {
            return;
        }
        String message = switch (e.status()) {
            case "CONFIRMED" -> "Your order is confirmed.";
            case "REJECTED" -> "Sorry, we couldn't take your order: " + e.reason() + ". You were not charged.";
            case "FAILED" -> "Your payment didn't go through (" + e.reason() + "). Your order was cancelled.";
            default -> "Your order is now " + e.status() + ".";
        };
        notifications.save(new Notification(e.orderId(), e.customerEmail(), message));
        log.info("EMAIL to {} about order {}: {}", e.customerEmail(), e.orderId(), message);
    }
}
