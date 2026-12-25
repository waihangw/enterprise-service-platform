package com.waihang.esp.servicerequest;

/** Explicit lifecycle rules for service requests. CLOSED is terminal. */
public enum ServiceRequestStatus {
    OPEN, IN_PROGRESS, RESOLVED, CLOSED;

    public boolean canTransitionTo(ServiceRequestStatus target) {
        return switch (this) {
            case OPEN -> target == IN_PROGRESS;
            case IN_PROGRESS -> target == RESOLVED;
            case RESOLVED -> target == IN_PROGRESS || target == CLOSED;
            case CLOSED -> false;
        };
    }
}
