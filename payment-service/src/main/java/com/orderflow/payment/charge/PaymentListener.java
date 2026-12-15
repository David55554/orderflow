package com.orderflow.payment.charge;

import java.math.BigDecimal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.orderflow.payment.messaging.EventTypes.InventoryReserved;
import com.orderflow.payment.messaging.EventTypes.PaymentFailed;
import com.orderflow.payment.messaging.EventTypes.PaymentSucceeded;
import com.orderflow.payment.messaging.Events;
import com.orderflow.payment.messaging.Idempotency;

/**
 * Charges the customer once the stock is set aside. There is no real card processor: any amount over
 * the card limit is declined on purpose, so the failure path can be tested.
 */
@Component
public class PaymentListener {

    private static final Logger log = LoggerFactory.getLogger(PaymentListener.class);

    private final PaymentRepository payments;
    private final Events events;
    private final Idempotency idempotency;
    private final BigDecimal cardLimit;

    public PaymentListener(PaymentRepository payments, Events events, Idempotency idempotency,
                           @Value("${orderflow.payment.card-limit:1000.00}") BigDecimal cardLimit) {
        this.payments = payments;
        this.events = events;
        this.idempotency = idempotency;
        this.cardLimit = cardLimit;
    }

    @KafkaListener(topics = "inventory.reserved")
    @Transactional
    public void onInventoryReserved(String payload) {
        InventoryReserved e = events.read(payload, InventoryReserved.class, "eventId", "orderId", "amount");
        if (!idempotency.firstTime(e.eventId(), "inventory.reserved")) {
            return;
        }
        if (e.amount().compareTo(cardLimit) > 0) {
            payments.save(new Payment(e.orderId(), e.amount(), Payment.Status.DECLINED));
            String reason = "Card declined: $" + e.amount() + " is over the $" + cardLimit + " limit";
            log.info("Order {}: {}", e.orderId(), reason);
            events.publish("payment.failed", e.orderId(), new PaymentFailed(Events.newId(), e.orderId(), reason));
            return;
        }
        payments.save(new Payment(e.orderId(), e.amount(), Payment.Status.CHARGED));
        log.info("Charged ${} for order {}", e.amount(), e.orderId());
        events.publish("payment.succeeded", e.orderId(),
                new PaymentSucceeded(Events.newId(), e.orderId(), e.amount()));
    }
}
