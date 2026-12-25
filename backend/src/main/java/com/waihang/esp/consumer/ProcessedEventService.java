package com.waihang.esp.consumer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.waihang.esp.outbox.OutboxMessage;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class ProcessedEventService {
    private final ProcessedEventRepository processedEvents;
    private final ObjectMapper objectMapper;

    public ProcessedEventService(ProcessedEventRepository processedEvents, ObjectMapper objectMapper) {
        this.processedEvents = processedEvents;
        this.objectMapper = objectMapper;
    }

    /**
     * The primary key and INSERT ... ON CONFLICT make duplicate delivery safe,
     * including concurrent attempts by different consumer instances.
     */
    @Transactional
    public boolean recordIfNew(OutboxMessage event) {
        try {
            String payload = objectMapper.writeValueAsString(event.payload());
            return processedEvents.insertIfAbsent(
                    event.eventId(), event.eventType(), event.eventVersion(),
                    event.aggregateType(), event.aggregateId(), payload, Instant.now()) == 1;
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Could not serialize consumed event payload", exception);
        }
    }
}
