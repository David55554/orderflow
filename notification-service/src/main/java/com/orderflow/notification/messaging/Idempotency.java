package com.orderflow.notification.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Kafka delivers messages at least once, so the same message can arrive twice.
 * Each message carries an eventId; we record it in the same database transaction as the work,
 * and skip any id we have already seen.
 */
@Component
public class Idempotency {

    private static final Logger log = LoggerFactory.getLogger(Idempotency.class);

    private final ProcessedEventRepository processed;
    private final boolean enabled;

    public Idempotency(ProcessedEventRepository processed,
                       @Value("${orderflow.idempotency.enabled:true}") boolean enabled) {
        this.processed = processed;
        this.enabled = enabled;
    }

    /** True the first time an eventId is seen. Call inside the listener's transaction. */
    public boolean firstTime(String eventId, String topic) {
        if (!enabled) {
            return true;
        }
        if (processed.existsById(eventId)) {
            log.info("Skipping duplicate {} (event {} was already handled)", topic, eventId);
            return false;
        }
        processed.save(new ProcessedEvent(eventId));
        return true;
    }
}
