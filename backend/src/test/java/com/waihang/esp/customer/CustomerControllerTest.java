package com.waihang.esp.customer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomerControllerTest {
    @Mock CustomerService customerService;
    @InjectMocks CustomerController controller;

    @Test
    void delegatesCustomerCreationToApplicationService() {
        Customer customer = new Customer("Alex Tan", "alex@example.com");
        when(customerService.create("Alex Tan", "alex@example.com")).thenReturn(customer);

        var response = controller.create(new CustomerController.CreateCustomerRequest("Alex Tan", "alex@example.com"));

        assertEquals("Alex Tan", response.name());
        assertEquals("alex@example.com", response.email());
        verify(customerService).create("Alex Tan", "alex@example.com");
    }

    @Test
    void mapsCustomerListToResponses() {
        when(customerService.findAll()).thenReturn(List.of(new Customer("Alex Tan", "alex@example.com")));

        var responses = controller.findAll();

        assertEquals(1, responses.size());
        assertEquals("Alex Tan", responses.get(0).name());
    }
}
