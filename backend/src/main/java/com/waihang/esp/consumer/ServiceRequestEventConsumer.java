package com.waihang.esp.consumer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.waihang.esp.outbox.OutboxMessage;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@ConditionalOnProperty(name = "app.kafka.consumer.enabled", havingValue = "true", matchIfMissing = true)
public class ServiceRequestEventConsumer {
    private final ObjectMapper objectMapper;
    private final ProcessedEventService processedEvents;

    public ServiceRequestEventConsumer(ObjectMapper objectMapper, ProcessedEventService processedEvents) {
        this.objectMapper = objectMapper;
        this.processedEvents = processedEvents;
    }

    @KafkaListener(topics = "${app.kafka.service-request-topic}")
    public void consume(ConsumerRecord<String, String> record) {
        final UUID key;
        try {
            key = UUID.fromString(record.key());
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException("Kafka event key must be a UUID", exception);
        }

        final OutboxMessage event;
        try {
            event = objectMapper.readValue(record.value(), OutboxMessage.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Kafka event envelope is invalid", exception);
        }

        if (event.eventId() == null || !key.equals(event.eventId())) {
            throw new IllegalArgumentException("Kafka key does not match event ID");
        }
        if (event.eventType() == null || event.eventVersion() < 1
                || event.aggregateType() == null || event.aggregateId() == null
                || event.payload() == null) {
            throw new IllegalArgumentException("Kafka event envelope is missing required fields");
        }

        // Returning successfully allows Kafka to commit the record offset.
        // The database insert is committed by the proxied transactional service first.
        processedEvents.recordIfNew(event);
    }
}
