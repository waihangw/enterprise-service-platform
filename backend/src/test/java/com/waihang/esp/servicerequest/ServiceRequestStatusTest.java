package com.waihang.esp.servicerequest;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ServiceRequestStatusTest {
    @Test
    void allowsOnlyDefinedLifecycleTransitions() {
        assertTrue(ServiceRequestStatus.BOOKED.canTransitionTo(ServiceRequestStatus.IN_WORKSHOP));
        assertTrue(ServiceRequestStatus.IN_WORKSHOP.canTransitionTo(ServiceRequestStatus.READY));
        assertTrue(ServiceRequestStatus.READY.canTransitionTo(ServiceRequestStatus.IN_WORKSHOP));
        assertTrue(ServiceRequestStatus.READY.canTransitionTo(ServiceRequestStatus.COLLECTED));
    }

    @Test
    void rejectsEveryUndefinedLifecycleTransition() {
        for (ServiceRequestStatus source : ServiceRequestStatus.values()) {
            for (ServiceRequestStatus target : ServiceRequestStatus.values()) {
                boolean expected = (source == ServiceRequestStatus.BOOKED && target == ServiceRequestStatus.IN_WORKSHOP)
                        || (source == ServiceRequestStatus.IN_WORKSHOP && target == ServiceRequestStatus.READY)
                        || (source == ServiceRequestStatus.READY
                            && (target == ServiceRequestStatus.IN_WORKSHOP || target == ServiceRequestStatus.COLLECTED));
                assertEquals(expected, source.canTransitionTo(target),
                        () -> source + " -> " + target + " should be " + expected);
            }
        }
    }
}
