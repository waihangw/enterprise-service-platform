package com.waihang.esp.consumer;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.UUID;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, UUID> {
    @Modifying
    @Query(value = """
            INSERT INTO processed_events
                (event_id, event_type, event_version, aggregate_type, aggregate_id, payload, processed_at)
            VALUES
                (:eventId, :eventType, :eventVersion, :aggregateType, :aggregateId,
                 CAST(:payload AS jsonb), :processedAt)
            ON CONFLICT (event_id) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(@Param("eventId") UUID eventId,
                       @Param("eventType") String eventType,
                       @Param("eventVersion") int eventVersion,
                       @Param("aggregateType") String aggregateType,
                       @Param("aggregateId") Long aggregateId,
                       @Param("payload") String payload,
                       @Param("processedAt") Instant processedAt);
}
