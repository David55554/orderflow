package com.orderflow.inventory.stock;

import java.math.BigDecimal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.orderflow.inventory.messaging.EventTypes.InventoryRejected;
import com.orderflow.inventory.messaging.EventTypes.InventoryRelease;
import com.orderflow.inventory.messaging.EventTypes.InventoryReserved;
import com.orderflow.inventory.messaging.EventTypes.OrderCreated;
import com.orderflow.inventory.messaging.Events;
import com.orderflow.inventory.messaging.Idempotency;

@Component
public class StockListener {

    private static final Logger log = LoggerFactory.getLogger(StockListener.class);

    private final ProductRepository products;
    private final ReservationRepository reservations;
    private final Events events;
    private final Idempotency idempotency;

    public StockListener(ProductRepository products, ReservationRepository reservations, Events events,
                         Idempotency idempotency) {
        this.products = products;
        this.reservations = reservations;
        this.events = events;
        this.idempotency = idempotency;
    }

    /** Sets the items aside, or rejects the order if there isn't enough stock. */
    @KafkaListener(topics = "order.created")
    @Transactional
    public void onOrderCreated(String payload) {
        OrderCreated e = events.read(payload, OrderCreated.class, "eventId", "orderId", "sku", "quantity");
        if (e.quantity() < 1) {
            throw new IllegalArgumentException("Malformed message: quantity must be at least 1");
        }
        if (!idempotency.firstTime(e.eventId(), "order.created")) {
            return;
        }
        Product product = products.findForUpdate(e.sku()).orElse(null);
        if (product == null || product.getAvailable() < e.quantity()) {
            String reason = product == null ? "Unknown product " + e.sku()
                    : "Only " + product.getAvailable() + " " + product.getName() + " left";
            log.info("Rejecting order {}: {}", e.orderId(), reason);
            events.publish("inventory.rejected", e.orderId(),
                    new InventoryRejected(Events.newId(), e.orderId(), reason));
            return;
        }
        product.take(e.quantity());
        reservations.save(new Reservation(e.orderId(), e.sku(), e.quantity()));
        BigDecimal amount = product.getPrice().multiply(BigDecimal.valueOf(e.quantity()));
        log.info("Reserved {} x {} for order {}", e.quantity(), e.sku(), e.orderId());
        events.publish("inventory.reserved", e.orderId(), new InventoryReserved(Events.newId(), e.orderId(),
                e.sku(), e.quantity(), amount, e.customerEmail()));
    }

    /** Compensation: payment failed, so put the reserved items back. */
    @KafkaListener(topics = "inventory.release")
    @Transactional
    public void onRelease(String payload) {
        InventoryRelease e = events.read(payload, InventoryRelease.class, "eventId", "orderId");
        if (!idempotency.firstTime(e.eventId(), "inventory.release")) {
            return;
        }
        Reservation reservation = reservations.findById(e.orderId()).orElse(null);
        if (reservation == null || reservation.getStatus() != Reservation.Status.RESERVED) {
            log.warn("Nothing to release for order {}", e.orderId());
            return;
        }
        products.findForUpdate(reservation.getSku()).orElseThrow().putBack(reservation.getQuantity());
        reservation.release();
        log.info("Released {} x {} for order {}", reservation.getQuantity(), reservation.getSku(), e.orderId());
    }
}
