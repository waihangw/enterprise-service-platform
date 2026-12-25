package com.waihang.esp.customer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {
    @Mock CustomerRepository customers;
    @InjectMocks CustomerService service;

    @Test
    void createsCustomerWithTrimmedNameAndNormalisedEmail() {
        when(customers.existsByEmailIgnoreCase("alex@example.com")).thenReturn(false);
        when(customers.save(any(Customer.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Customer customer = service.create(" Alex Tan ", " Alex@Example.com ");

        assertEquals("Alex Tan", customer.getName());
        assertEquals("alex@example.com", customer.getEmail());
        verify(customers).save(any(Customer.class));
    }

    @Test
    void doesNotSaveDuplicateEmail() {
        when(customers.existsByEmailIgnoreCase("alex@example.com")).thenReturn(true);

        assertThrows(DuplicateResourceException.class,
                () -> service.create("Alex", "alex@example.com"));
        verify(customers, never()).save(any());
    }
}
