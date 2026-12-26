ALTER TABLE outbox_events ADD COLUMN next_attempt_at TIMESTAMPTZ;
CREATE INDEX idx_outbox_events_pending_aggregate
    ON outbox_events (aggregate_type, aggregate_id, created_at)
    WHERE published_at IS NULL;
