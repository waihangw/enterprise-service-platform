package com.waihang.esp.customer;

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
class CustomerControllerTest {
    @Mock CustomerRepository customers;
    @InjectMocks CustomerController controller;

    @Test
    void createsCustomerWithNormalisedEmail() {
        when(customers.existsByEmailIgnoreCase("alex@example.com")).thenReturn(false);
        when(customers.save(any(Customer.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = controller.create(new CustomerController.CreateCustomerRequest(" Alex Tan ", " Alex@Example.com "));

        assertEquals("Alex Tan", response.name());
        assertEquals("alex@example.com", response.email());
        verify(customers).save(any(Customer.class));
    }

    @Test
    void rejectsDuplicateEmail() {
        when(customers.existsByEmailIgnoreCase("alex@example.com")).thenReturn(true);

        assertThrows(DuplicateResourceException.class,
                () -> controller.create(new CustomerController.CreateCustomerRequest("Alex", "alex@example.com")));
        verify(customers, never()).save(any());
    }
}
