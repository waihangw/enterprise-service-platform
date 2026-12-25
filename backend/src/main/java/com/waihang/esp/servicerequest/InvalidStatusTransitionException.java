package com.waihang.esp.servicerequest;

public class InvalidStatusTransitionException extends RuntimeException {
    public InvalidStatusTransitionException(ServiceRequestStatus current, ServiceRequestStatus target) {
        super("Cannot transition service request from " + current + " to " + target + ".");
    }
}
