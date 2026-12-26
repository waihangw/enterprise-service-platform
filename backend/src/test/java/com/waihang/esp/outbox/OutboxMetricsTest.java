package com.waihang.esp.outbox;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OutboxMetricsTest {
    @Test
    void reportsPendingAndExhaustedEvents() {
        OutboxEventRepository events = mock(OutboxEventRepository.class);
        when(events.countByPublishedAtIsNullAndAttemptsLessThan(20)).thenReturn(3L);
        when(events.countByPublishedAtIsNullAndAttemptsGreaterThanEqual(20)).thenReturn(1L);
        SimpleMeterRegistry registry = new SimpleMeterRegistry();

        new OutboxMetrics(events, 20).bindTo(registry);

        assertEquals(3, registry.get("outbox.events.pending").gauge().value());
        assertEquals(1, registry.get("outbox.events.exhausted").gauge().value());
    }
}
