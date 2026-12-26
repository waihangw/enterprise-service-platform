package com.waihang.esp.servicerequest;

import com.waihang.esp.customer.Customer;
import com.waihang.esp.vehicle.Vehicle;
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
        ServiceRequest request = new ServiceRequest(vehicle(customer), "Brake noise", "Squeals when stopping", 42000, Priority.NORMAL);
        when(serviceRequestService.create(7L, "Brake noise", "Squeals when stopping", 42000, Priority.URGENT)).thenReturn(request);

        var response = controller.create(new ServiceRequestController.CreateServiceRequest(
                7L, "Brake noise", "Squeals when stopping", 42000, Priority.URGENT));

        assertEquals("Brake noise", response.title());
        assertEquals("Alex Tan", response.customerName());
        assertEquals("DEMO101", response.plateNumber());
        assertEquals(ServiceRequestStatus.BOOKED, response.status());
        verify(serviceRequestService).create(7L, "Brake noise", "Squeals when stopping", 42000, Priority.URGENT);
    }

    @Test
    void mapsRequestListToResponses() {
        Customer customer = new Customer("Alex Tan", "alex@example.com");
        when(serviceRequestService.findAll()).thenReturn(List.of(
                new ServiceRequest(vehicle(customer), "Brake noise", "Squeals when stopping", 42000, Priority.NORMAL)));

        var responses = controller.findAll();

        assertEquals(1, responses.size());
        assertEquals("Alex Tan", responses.get(0).customerName());
    }

    private static Vehicle vehicle(Customer customer) {
        return new Vehicle(customer, "demo 101", "Perodua", "Myvi", 2020);
    }
}
