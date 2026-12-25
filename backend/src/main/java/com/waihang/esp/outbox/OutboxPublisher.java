package com.waihang.esp.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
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
    private final ObjectMapper objectMapper;
    private final String topic;
    private final int batchSize;
    private final int maxAttempts;

    public OutboxPublisher(OutboxEventRepository events,
                           KafkaTemplate<String, String> kafkaTemplate,
                           ObjectMapper objectMapper,
                           @Value("${app.kafka.service-request-topic:service-request-events}") String topic,
                           @Value("${app.outbox.publisher.batch-size:50}") int batchSize,
                           @Value("${app.outbox.publisher.max-attempts:20}") int maxAttempts) {
        this.events = events;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.topic = topic;
        this.batchSize = batchSize;
        this.maxAttempts = maxAttempts;
    }

    /**
     * The row lock is held until Kafka acknowledges and the published timestamp commits.
     * A crash between those operations can cause redelivery; consumers deduplicate by event ID.
     */
    @Scheduled(fixedDelayString = "${app.outbox.publisher.fixed-delay:5000}")
    @Transactional
    public void publishPendingEvents() {
        for (OutboxEvent event : events.lockNextPendingBatch(batchSize, maxAttempts)) {
            try {
                OutboxMessage message = new OutboxMessage(
                        event.getId(), event.getEventType(), event.getEventVersion(),
                        event.getAggregateType(), event.getAggregateId(),
                        objectMapper.readTree(event.getPayload()));
                String serialized = objectMapper.writeValueAsString(message);
                kafkaTemplate.send(topic, event.getAggregateId().toString(), serialized)
                        .get(10, TimeUnit.SECONDS);
                event.markPublished(Instant.now());
            } catch (Exception exception) {
                if (exception instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                event.markFailed(exception);
                // End the run so a broker outage cannot hold the transaction for the whole batch.
                break;
            }
        }
    }
}
