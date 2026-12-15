package com.orderflow.notification.messaging;

import java.util.ArrayList;
import java.util.List;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

/**
 * Topics and failure handling.
 *
 * A message that keeps failing is tried 3 times in total (1 second apart), then copied to
 * "<topic>.DLT" so it stops blocking the messages behind it and can be inspected later.
 */
@Configuration
public class KafkaConfig {

    private static final Logger log = LoggerFactory.getLogger(KafkaConfig.class);

    public static final List<String> TOPICS = List.of(
        "order.created",
        "inventory.reserved",
        "inventory.rejected",
        "inventory.release",
        "payment.succeeded",
        "payment.failed",
        "order.status.changed");

    @Bean
    public KafkaAdmin.NewTopics topics() {
        List<NewTopic> all = new ArrayList<>();
        for (String topic : TOPICS) {
            all.add(TopicBuilder.name(topic).partitions(3).replicas(1).build());
            all.add(TopicBuilder.name(topic + ".DLT").partitions(3).replicas(1).build());
        }
        return new KafkaAdmin.NewTopics(all.toArray(NewTopic[]::new));
    }

    @Bean
    public CommonErrorHandler errorHandler(KafkaTemplate<String, String> kafka) {
        // Failed messages go to "<topic>.DLT", same partition, so one order's messages stay together.
        DeadLetterPublishingRecoverer toDeadLetter = new DeadLetterPublishingRecoverer(kafka,
                (record, error) -> new TopicPartition(record.topic() + ".DLT", record.partition()));
        DefaultErrorHandler handler = new DefaultErrorHandler((record, error) -> {
            log.error("Giving up on {} after 3 attempts, moving it to {}.DLT: {}",
                    record.topic(), record.topic(), rootMessage(error));
            toDeadLetter.accept(record, error);
        }, new FixedBackOff(1000L, 2L));
        handler.setRetryListeners((record, error, attempt) ->
                log.warn("Attempt {} of 3 failed on {}: {}", attempt, record.topic(), rootMessage(error)));
        return handler;
    }

    private static String rootMessage(Throwable error) {
        Throwable t = error;
        while (t.getCause() != null) {
            t = t.getCause();
        }
        return t.getMessage();
    }
}
