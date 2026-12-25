package com.waihang.esp.servicerequest;

import com.waihang.esp.customer.Customer;
import com.waihang.esp.customer.CustomerRepository;
import com.waihang.esp.shared.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ServiceRequestControllerTest {
    @Mock ServiceRequestRepository requests;
    @Mock CustomerRepository customers;
    @InjectMocks ServiceRequestController controller;

    @Test
    void createsRequestForExistingCustomer() {
        Customer customer = new Customer("Alex Tan", "alex@example.com");
        when(customers.findById(7L)).thenReturn(Optional.of(customer));
        when(requests.save(any(ServiceRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = controller.create(new ServiceRequestController.CreateServiceRequest(
                7L, " Login issue ", " Cannot sign in "));

        assertEquals("Login issue", response.title());
        assertEquals("Cannot sign in", response.description());
        assertEquals("Alex Tan", response.customerName());
        assertEquals(ServiceRequestStatus.OPEN, response.status());
    }

    @Test
    void rejectsRequestForUnknownCustomer() {
        when(customers.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> controller.create(new ServiceRequestController.CreateServiceRequest(
                        99L, "Login issue", "Cannot sign in")));
        verifyNoInteractions(requests);
    }
}
