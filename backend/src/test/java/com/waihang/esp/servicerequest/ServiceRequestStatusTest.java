package com.waihang.esp.servicerequest;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ServiceRequestStatusTest {
    @Test
    void allowsOnlyDefinedLifecycleTransitions() {
        assertTrue(ServiceRequestStatus.OPEN.canTransitionTo(ServiceRequestStatus.IN_PROGRESS));
        assertTrue(ServiceRequestStatus.IN_PROGRESS.canTransitionTo(ServiceRequestStatus.RESOLVED));
        assertTrue(ServiceRequestStatus.RESOLVED.canTransitionTo(ServiceRequestStatus.IN_PROGRESS));
        assertTrue(ServiceRequestStatus.RESOLVED.canTransitionTo(ServiceRequestStatus.CLOSED));
    }

    @Test
    void rejectsEveryUndefinedLifecycleTransition() {
        for (ServiceRequestStatus source : ServiceRequestStatus.values()) {
            for (ServiceRequestStatus target : ServiceRequestStatus.values()) {
                boolean expected = (source == ServiceRequestStatus.OPEN && target == ServiceRequestStatus.IN_PROGRESS)
                        || (source == ServiceRequestStatus.IN_PROGRESS && target == ServiceRequestStatus.RESOLVED)
                        || (source == ServiceRequestStatus.RESOLVED
                            && (target == ServiceRequestStatus.IN_PROGRESS || target == ServiceRequestStatus.CLOSED));
                assertEquals(expected, source.canTransitionTo(target),
                        () -> source + " -> " + target + " should be " + expected);
            }
        }
    }
}
