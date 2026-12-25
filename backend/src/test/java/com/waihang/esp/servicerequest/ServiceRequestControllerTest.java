package com.waihang.esp.servicerequest;

import com.waihang.esp.customer.Customer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ServiceRequestControllerTest {
    @Mock ServiceRequestService serviceRequestService;
    @InjectMocks ServiceRequestController controller;

    @Test
    void delegatesRequestCreationAndMapsResponse() {
        Customer customer = new Customer("Alex Tan", "alex@example.com");
        ServiceRequest request = new ServiceRequest(customer, "Login issue", "Cannot sign in");
        when(serviceRequestService.create(7L, "Login issue", "Cannot sign in")).thenReturn(request);

        var response = controller.create(new ServiceRequestController.CreateServiceRequest(
                7L, "Login issue", "Cannot sign in"));

        assertEquals("Login issue", response.title());
        assertEquals("Alex Tan", response.customerName());
        assertEquals(ServiceRequestStatus.OPEN, response.status());
        verify(serviceRequestService).create(7L, "Login issue", "Cannot sign in");
    }

    @Test
    void mapsRequestListToResponses() {
        Customer customer = new Customer("Alex Tan", "alex@example.com");
        when(serviceRequestService.findAll()).thenReturn(List.of(
                new ServiceRequest(customer, "Login issue", "Cannot sign in")));

        var responses = controller.findAll();

        assertEquals(1, responses.size());
        assertEquals("Alex Tan", responses.get(0).customerName());
    }
}
