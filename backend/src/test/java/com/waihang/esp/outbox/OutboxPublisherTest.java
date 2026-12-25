package com.waihang.esp.outbox;

import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OutboxPublisherTest {
    @Test
    void marksEventPublishedOnlyAfterKafkaAcknowledges() {
        OutboxEvent event = OutboxEvent.pending("ServiceRequest", 42L,
                "service-request.created.v1", 1, "{}");
        OutboxEventRepository repository = mock(OutboxEventRepository.class);
        @SuppressWarnings("unchecked")
        KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
        when(repository.lockNextPendingBatch(50)).thenReturn(List.of(event));
        when(kafka.send("service-request-events", event.getId().toString(), "{}"))
                .thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));

        new OutboxPublisher(repository, kafka, "service-request-events", 50).publishPendingEvents();

        assertNotNull(event.getPublishedAt());
        assertEquals(0, event.getAttempts());
        verify(kafka).send("service-request-events", event.getId().toString(), "{}");
    }

    @Test
    void keepsEventPendingAndRecordsFailureWhenKafkaSendFails() {
        OutboxEvent event = OutboxEvent.pending("ServiceRequest", 42L,
                "service-request.created.v1", 1, "{}");
        OutboxEventRepository repository = mock(OutboxEventRepository.class);
        @SuppressWarnings("unchecked")
        KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
        when(repository.lockNextPendingBatch(50)).thenReturn(List.of(event));
        when(kafka.send("service-request-events", event.getId().toString(), "{}"))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("broker unavailable")));

        new OutboxPublisher(repository, kafka, "service-request-events", 50).publishPendingEvents();

        assertNull(event.getPublishedAt());
        assertEquals(1, event.getAttempts());
        assertTrue(event.getLastError().contains("broker unavailable"));
    }
}
