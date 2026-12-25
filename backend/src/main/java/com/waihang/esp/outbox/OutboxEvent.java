package com.waihang.esp.outbox;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "outbox_events")
public class OutboxEvent {
    @Id
    private UUID id;

    @Column(nullable = false, length = 100)
    private String aggregateType;

    @Column(nullable = false)
    private Long aggregateId;

    @Column(nullable = false, length = 150)
    private String eventType;

    @Column(nullable = false)
    private int eventVersion;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private String payload;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant publishedAt;

    @Column(nullable = false)
    private int attempts;

    @Column(length = 1000)
    private String lastError;

    private Instant nextAttemptAt;

    protected OutboxEvent() {}

    private OutboxEvent(String aggregateType, Long aggregateId, String eventType,
                        int eventVersion, String payload) {
        this.id = UUID.randomUUID();
        this.aggregateType = aggregateType;
        this.aggregateId = aggregateId;
        this.eventType = eventType;
        this.eventVersion = eventVersion;
        this.payload = payload;
        this.createdAt = Instant.now();
        this.attempts = 0;
    }

    public static OutboxEvent pending(String aggregateType, Long aggregateId,
                                      String eventType, int eventVersion, String payload) {
        return new OutboxEvent(aggregateType, aggregateId, eventType, eventVersion, payload);
    }

    public void markPublished(Instant publishedAt) {
        this.publishedAt = publishedAt;
        this.lastError = null;
        this.nextAttemptAt = null;
    }

    public void markFailed(Exception exception) {
        this.attempts++;
        // Exponential backoff: 5s, 10s, 20s ... capped at one hour.
        long delaySeconds = Math.min(3600L, 5L << Math.min(attempts - 1, 10));
        this.nextAttemptAt = Instant.now().plusSeconds(delaySeconds);
        String message = exception.getMessage() == null
                ? exception.getClass().getSimpleName() : exception.getMessage();
        this.lastError = message.substring(0, Math.min(message.length(), 1000));
    }

    public UUID getId() { return id; }
    public String getAggregateType() { return aggregateType; }
    public Long getAggregateId() { return aggregateId; }
    public String getEventType() { return eventType; }
    public int getEventVersion() { return eventVersion; }
    public String getPayload() { return payload; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getPublishedAt() { return publishedAt; }
    public int getAttempts() { return attempts; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public String getLastError() { return lastError; }
}
