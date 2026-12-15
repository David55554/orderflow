package com.orderflow.order.order;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.orderflow.order.messaging.EventTypes.InventoryRejected;
import com.orderflow.order.messaging.EventTypes.InventoryRelease;
import com.orderflow.order.messaging.EventTypes.OrderStatusChanged;
import com.orderflow.order.messaging.EventTypes.PaymentFailed;
import com.orderflow.order.messaging.EventTypes.PaymentSucceeded;
import com.orderflow.order.messaging.Events;
import com.orderflow.order.messaging.Idempotency;

/**
 * Moves an order to its final state, and undoes the stock reservation when payment fails (the saga).
 */
@Component
public class OrderSaga {

    private static final Logger log = LoggerFactory.getLogger(OrderSaga.class);

    private final OrderRepository orders;
    private final Events events;
    private final Idempotency idempotency;

    public OrderSaga(OrderRepository orders, Events events, Idempotency idempotency) {
        this.orders = orders;
        this.events = events;
        this.idempotency = idempotency;
    }

    @KafkaListener(topics = "payment.succeeded")
    @Transactional
    public void onPaymentSucceeded(String payload) {
        PaymentSucceeded e = events.read(payload, PaymentSucceeded.class, "eventId", "orderId");
        if (idempotency.firstTime(e.eventId(), "payment.succeeded")) {
            finish(e.orderId(), OrderStatus.CONFIRMED, null);
        }
    }

    @KafkaListener(topics = "payment.failed")
    @Transactional
    public void onPaymentFailed(String payload) {
        PaymentFailed e = events.read(payload, PaymentFailed.class, "eventId", "orderId");
        if (idempotency.firstTime(e.eventId(), "payment.failed")
                && finish(e.orderId(), OrderStatus.FAILED, e.reason())) {
            // Compensation: the stock was already set aside, so ask inventory to put it back.
            events.publish("inventory.release", e.orderId(), new InventoryRelease(Events.newId(), e.orderId()));
        }
    }

    @KafkaListener(topics = "inventory.rejected")
    @Transactional
    public void onInventoryRejected(String payload) {
        InventoryRejected e = events.read(payload, InventoryRejected.class, "eventId", "orderId");
        if (idempotency.firstTime(e.eventId(), "inventory.rejected")) {
            finish(e.orderId(), OrderStatus.REJECTED, e.reason());
        }
    }

    private boolean finish(String orderId, OrderStatus next, String reason) {
        CustomerOrder order = orders.findById(orderId)
                .orElseThrow(() -> new IllegalStateException("Unknown order " + orderId));
        if (order.getStatus() != OrderStatus.PENDING) {
            log.warn("Order {} is already {}, ignoring {}", orderId, order.getStatus(), next);
            return false;
        }
        order.moveTo(next, reason);
        log.info("Order {} is now {}{}", orderId, next, reason == null ? "" : " (" + reason + ")");
        events.publish("order.status.changed", orderId, new OrderStatusChanged(Events.newId(), orderId,
                next.name(), order.getCustomerEmail(), reason));
        return true;
    }
}
