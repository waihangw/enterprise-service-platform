package com.waihang.esp.servicerequest;

import java.time.Instant;

/** Versioned integration-event payload; consumers should tolerate additive fields. */
public record ServiceRequestEvent(
        Long serviceRequestId,
        Long customerId,
        String plateNumber,
        String title,
        String status,
        Instant occurredAt
) {}
