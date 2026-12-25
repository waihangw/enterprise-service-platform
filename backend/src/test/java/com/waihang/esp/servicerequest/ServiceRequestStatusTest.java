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
    void closedIsTerminalAndOpenCannotSkipWorkflow() {
        assertFalse(ServiceRequestStatus.CLOSED.canTransitionTo(ServiceRequestStatus.OPEN));
        assertFalse(ServiceRequestStatus.OPEN.canTransitionTo(ServiceRequestStatus.RESOLVED));
        assertFalse(ServiceRequestStatus.OPEN.canTransitionTo(ServiceRequestStatus.CLOSED));
    }
}
