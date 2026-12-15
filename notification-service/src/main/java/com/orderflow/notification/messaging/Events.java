package com.orderflow.notification.messaging;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/** Turns events into JSON messages and back. Every message is keyed by its orderId. */
@Component
public class Events {

    private static final Logger log = LoggerFactory.getLogger(Events.class);

    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper json = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    public Events(KafkaTemplate<String, String> kafka) {
        this.kafka = kafka;
    }

    public static String newId() {
        return UUID.randomUUID().toString();
    }

    public void publish(String topic, String orderId, Object event) {
        kafka.send(topic, orderId, json.writeValueAsString(event));
        log.info("Sent {} for order {}", topic, orderId);
    }

    /** Reads a message. Throws if it is not valid JSON or a required field is missing. */
    public <T> T read(String payload, Class<T> type, String... required) {
        try {
            var tree = json.readTree(payload);
            for (String field : required) {
                if (tree.get(field) == null || tree.get(field).isNull()) {
                    throw new IllegalArgumentException("Malformed message: missing \"" + field + "\"");
                }
            }
            return json.treeToValue(tree, type);
        } catch (JacksonException e) {
            throw new IllegalArgumentException("Malformed message: not valid JSON", e);
        }
    }
}
