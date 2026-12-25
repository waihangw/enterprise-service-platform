package com.waihang.esp.consumer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.waihang.esp.outbox.OutboxMessage;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProcessedEventServiceTest {
    @Test
    void returnsTrueWhenEventIsRecordedForFirstTime() {
        ProcessedEventRepository repository = mock(ProcessedEventRepository.class);
        ObjectMapper mapper = new ObjectMapper();
        ProcessedEventService service = new ProcessedEventService(repository, mapper);
        UUID id = UUID.randomUUID();
        ObjectNode payload = mapper.createObjectNode().put("status", "OPEN");
        OutboxMessage event = new OutboxMessage(id, "service-request.created.v1",
                1, "ServiceRequest", 42L, payload);
        when(repository.insertIfAbsent(eq(id), eq(event.eventType()), eq(1),
                eq("ServiceRequest"), eq(42L), anyString(), any()))
                .thenReturn(1);

        assertTrue(service.recordIfNew(event));
        verify(repository).insertIfAbsent(eq(id), eq(event.eventType()), eq(1),
                eq("ServiceRequest"), eq(42L), eq("{\"status\":\"OPEN\"}"), any());
    }

    @Test
    void returnsFalseWhenEventWasAlreadyProcessed() {
        ProcessedEventRepository repository = mock(ProcessedEventRepository.class);
        ObjectMapper mapper = new ObjectMapper();
        ProcessedEventService service = new ProcessedEventService(repository, mapper);
        UUID id = UUID.randomUUID();
        OutboxMessage event = new OutboxMessage(id, "service-request.status-changed.v1",
                1, "ServiceRequest", 42L, mapper.createObjectNode().put("status", "RESOLVED"));
        when(repository.insertIfAbsent(eq(id), anyString(), eq(1), anyString(),
                eq(42L), anyString(), any())).thenReturn(0);

        assertFalse(service.recordIfNew(event));
    }
}
