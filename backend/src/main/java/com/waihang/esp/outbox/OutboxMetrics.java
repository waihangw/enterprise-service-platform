package com.waihang.esp.outbox;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Outbox health, read from the database each time metrics are scraped. */
@Component
public class OutboxMetrics implements MeterBinder {
    private final OutboxEventRepository events;
    private final int maxAttempts;

    public OutboxMetrics(OutboxEventRepository events,
                         @Value("${app.outbox.publisher.max-attempts:20}") int maxAttempts) {
        this.events = events;
        this.maxAttempts = maxAttempts;
    }

    @Override
    public void bindTo(MeterRegistry registry) {
        Gauge.builder("outbox.events.pending", events,
                        repository -> repository.countByPublishedAtIsNullAndAttemptsLessThan(maxAttempts))
                .description("Events waiting to be published, including those waiting to retry")
                .register(registry);
        Gauge.builder("outbox.events.exhausted", events,
                        repository -> repository.countByPublishedAtIsNullAndAttemptsGreaterThanEqual(maxAttempts))
                .description("Unpublished events that have used all their attempts")
                .register(registry);
    }
}
