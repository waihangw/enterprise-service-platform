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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ServiceRequestServiceTest {
    @Mock ServiceRequestRepository requests;
    @Mock CustomerRepository customers;
    @InjectMocks ServiceRequestService service;

    @Test
    void createsRequestForExistingCustomer() {
        Customer customer = new Customer("Alex Tan", "alex@example.com");
        when(customers.findById(7L)).thenReturn(Optional.of(customer));
        when(requests.save(any(ServiceRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ServiceRequest request = service.create(7L, " Login issue ", " Cannot sign in ");

        assertEquals(customer, request.getCustomer());
        assertEquals("Login issue", request.getTitle());
        assertEquals("Cannot sign in", request.getDescription());
        assertEquals(ServiceRequestStatus.OPEN, request.getStatus());
    }

    @Test
    void rejectsRequestWhenCustomerDoesNotExist() {
        when(customers.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.create(99L, "Login issue", "Cannot sign in"));
        verifyNoInteractions(requests);
    }
}
