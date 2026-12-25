package com.waihang.esp.outbox;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.UUID;

/** Stable Kafka envelope shared by producers and consumers. */
public record OutboxMessage(
        UUID eventId,
        String eventType,
        int eventVersion,
        String aggregateType,
        Long aggregateId,
        JsonNode payload
) {}
