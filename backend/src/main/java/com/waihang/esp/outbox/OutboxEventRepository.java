package com.waihang.esp.outbox;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {
    @Query(value = """
            SELECT * FROM outbox_events e
            WHERE e.published_at IS NULL
              AND e.attempts < :maxAttempts
              AND (e.next_attempt_at IS NULL OR e.next_attempt_at <= CURRENT_TIMESTAMP)
              AND NOT EXISTS (
                  SELECT 1 FROM outbox_events earlier
                  WHERE earlier.published_at IS NULL
                    AND earlier.aggregate_type = e.aggregate_type
                    AND earlier.aggregate_id = e.aggregate_id
                    AND (earlier.created_at, earlier.id) < (e.created_at, e.id))
            ORDER BY e.created_at
            LIMIT :batchSize
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<OutboxEvent> lockNextPendingBatch(@Param("batchSize") int batchSize,
                                           @Param("maxAttempts") int maxAttempts);

    long countByPublishedAtIsNull();
    long countByPublishedAtIsNullAndAttemptsLessThan(int attempts);

    long countByPublishedAtIsNullAndAttemptsGreaterThanEqual(int attempts);
}
