package com.waihang.esp.outbox;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.concurrent.TimeUnit;

@Component
@ConditionalOnProperty(name = "app.outbox.publisher.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxPublisher {
    private final OutboxEventRepository events;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final String topic;
    private final int batchSize;

    public OutboxPublisher(OutboxEventRepository events,
                           KafkaTemplate<String, String> kafkaTemplate,
                           @Value("${app.kafka.service-request-topic:service-request-events}") String topic,
                           @Value("${app.outbox.publisher.batch-size:50}") int batchSize) {
        this.events = events;
        this.kafkaTemplate = kafkaTemplate;
        this.topic = topic;
        this.batchSize = batchSize;
    }

    /**
     * The database row lock is held until Kafka acknowledges the send and the published
     * timestamp commits. A crash after Kafka accepts the record but before DB commit can
     * cause a duplicate; event IDs are therefore the consumer idempotency key.
     */
    @Scheduled(fixedDelayString = "${app.outbox.publisher.fixed-delay:5000}")
    @Transactional
    public void publishPendingEvents() {
        for (OutboxEvent event : events.lockNextPendingBatch(batchSize)) {
            try {
                kafkaTemplate.send(topic, event.getId().toString(), event.getPayload())
                        .get(10, TimeUnit.SECONDS);
                event.markPublished(Instant.now());
            } catch (Exception exception) {
                if (exception instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                event.markFailed(exception);
            }
        }
    }
}
