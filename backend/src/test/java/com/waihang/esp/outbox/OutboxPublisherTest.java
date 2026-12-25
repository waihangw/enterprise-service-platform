package com.waihang.esp.outbox;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OutboxPublisherTest {
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void marksEventPublishedOnlyAfterKafkaAcknowledgesAndSendsEnvelope() throws Exception {
        OutboxEvent event = OutboxEvent.pending("ServiceRequest", 42L,
                "service-request.created.v1", 1, "{\"status\":\"OPEN\"}");
        OutboxEventRepository repository = mock(OutboxEventRepository.class);
        @SuppressWarnings("unchecked")
        KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
        when(repository.lockNextPendingBatch(50, 20)).thenReturn(List.of(event));
        when(kafka.send(eq("service-request-events"), eq("42"), anyString()))
                .thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));

        new OutboxPublisher(repository, kafka, objectMapper, "service-request-events", 50, 20).publishPendingEvents();

        assertNotNull(event.getPublishedAt());
        assertEquals(0, event.getAttempts());
        var captor = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(kafka).send(eq("service-request-events"), eq("42"), captor.capture());
        JsonNode envelope = objectMapper.readTree(captor.getValue());
        assertEquals(event.getId().toString(), envelope.get("eventId").asText());
        assertEquals("service-request.created.v1", envelope.get("eventType").asText());
        assertEquals("OPEN", envelope.get("payload").get("status").asText());
    }

    @Test
    void keepsEventPendingAndRecordsFailureWhenKafkaSendFails() {
        OutboxEvent event = OutboxEvent.pending("ServiceRequest", 42L,
                "service-request.created.v1", 1, "{}");
        OutboxEventRepository repository = mock(OutboxEventRepository.class);
        @SuppressWarnings("unchecked")
        KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
        when(repository.lockNextPendingBatch(50, 20)).thenReturn(List.of(event));
        when(kafka.send(eq("service-request-events"), eq("42"), anyString()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("broker unavailable")));

        new OutboxPublisher(repository, kafka, objectMapper, "service-request-events", 50, 20).publishPendingEvents();

        assertNull(event.getPublishedAt());
        assertEquals(1, event.getAttempts());
        assertNotNull(event.getNextAttemptAt());
        assertTrue(event.getLastError().contains("broker unavailable"));
    }
}
