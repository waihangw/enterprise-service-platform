package com.waihang.esp.consumer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.waihang.esp.outbox.OutboxMessage;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class ServiceRequestEventConsumerTest {
    private final ObjectMapper objectMapper = new ObjectMapper();
    private ProcessedEventService processedEvents;
    private ServiceRequestEventConsumer consumer;

    @BeforeEach
    void setUp() {
        processedEvents = mock(ProcessedEventService.class);
        consumer = new ServiceRequestEventConsumer(objectMapper, processedEvents);
    }

    @Test
    void rejectsNonUuidKafkaKey() {
        assertThrows(IllegalArgumentException.class,
                () -> consumer.consume(new ConsumerRecord<>("events", 0, 0L, "not-a-uuid", "{}")));
        verify(processedEvents, never()).recordIfNew(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void rejectsMalformedJsonEnvelope() {
        assertThrows(IllegalArgumentException.class,
                () -> consumer.consume(record(UUID.randomUUID(), "not-json")));
        verify(processedEvents, never()).recordIfNew(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void rejectsEnvelopeWithoutEventId() throws Exception {
        OutboxMessage event = new OutboxMessage(null, "service-request.created.v1",
                1, "ServiceRequest", 42L, JsonNodeFactory.instance.objectNode());
        assertThrows(IllegalArgumentException.class, () -> consumer.consume(record(UUID.randomUUID(), event)));
        verify(processedEvents, never()).recordIfNew(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void rejectsEnvelopeWithEventIdDifferentFromKafkaKey() throws Exception {
        OutboxMessage event = validEvent(UUID.randomUUID());
        assertThrows(IllegalArgumentException.class, () -> consumer.consume(record(UUID.randomUUID(), event)));
        verify(processedEvents, never()).recordIfNew(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void rejectsEnvelopeWithoutEventType() throws Exception {
        OutboxMessage event = new OutboxMessage(UUID.randomUUID(), null,
                1, "ServiceRequest", 42L, JsonNodeFactory.instance.objectNode());
        assertThrows(IllegalArgumentException.class, () -> consumer.consume(record(event.eventId(), event)));
        verify(processedEvents, never()).recordIfNew(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void rejectsEnvelopeWithUnsupportedEventVersion() throws Exception {
        OutboxMessage event = new OutboxMessage(UUID.randomUUID(), "service-request.created.v1",
                0, "ServiceRequest", 42L, JsonNodeFactory.instance.objectNode());
        assertThrows(IllegalArgumentException.class, () -> consumer.consume(record(event.eventId(), event)));
        verify(processedEvents, never()).recordIfNew(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void rejectsEnvelopeWithoutAggregateType() throws Exception {
        OutboxMessage event = new OutboxMessage(UUID.randomUUID(), "service-request.created.v1",
                1, null, 42L, JsonNodeFactory.instance.objectNode());
        assertThrows(IllegalArgumentException.class, () -> consumer.consume(record(event.eventId(), event)));
        verify(processedEvents, never()).recordIfNew(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void rejectsEnvelopeWithoutAggregateId() throws Exception {
        OutboxMessage event = new OutboxMessage(UUID.randomUUID(), "service-request.created.v1",
                1, "ServiceRequest", null, JsonNodeFactory.instance.objectNode());
        assertThrows(IllegalArgumentException.class, () -> consumer.consume(record(event.eventId(), event)));
        verify(processedEvents, never()).recordIfNew(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void rejectsEnvelopeWithoutPayload() throws Exception {
        UUID eventId = UUID.randomUUID();
        String jsonWithoutPayload = objectMapper.writeValueAsString(
                java.util.Map.of("eventId", eventId, "eventType", "service-request.created.v1",
                        "eventVersion", 1, "aggregateType", "ServiceRequest", "aggregateId", 42L));
        assertThrows(IllegalArgumentException.class,
                () -> consumer.consume(record(eventId, jsonWithoutPayload)));
        verify(processedEvents, never()).recordIfNew(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void acceptsValidEnvelopeAndDelegatesIdempotentPersistence() throws Exception {
        OutboxMessage event = validEvent(UUID.randomUUID());
        assertDoesNotThrow(() -> consumer.consume(record(event.eventId(), event)));
        verify(processedEvents).recordIfNew(event);
    }

    private OutboxMessage validEvent(UUID eventId) {
        return new OutboxMessage(eventId, "service-request.created.v1",
                1, "ServiceRequest", 42L, JsonNodeFactory.instance.objectNode());
    }

    private ConsumerRecord<String, String> record(UUID key, OutboxMessage event) throws Exception {
        return record(key, objectMapper.writeValueAsString(event));
    }

    private ConsumerRecord<String, String> record(UUID key, String value) {
        return new ConsumerRecord<>("events", 0, 0L, key.toString(), value);
    }
}
