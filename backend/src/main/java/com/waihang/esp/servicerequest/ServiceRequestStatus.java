package com.waihang.esp.servicerequest;

/** Workshop lifecycle of a job card. A ready car can go back for rework; COLLECTED is terminal. */
public enum ServiceRequestStatus {
    BOOKED, IN_WORKSHOP, READY, COLLECTED;

    public boolean canTransitionTo(ServiceRequestStatus target) {
        return switch (this) {
            case BOOKED -> target == IN_WORKSHOP;
            case IN_WORKSHOP -> target == READY;
            case READY -> target == IN_WORKSHOP || target == COLLECTED;
            case COLLECTED -> false;
        };
    }
}
