package com.waihang.esp.servicerequest;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.waihang.esp.customer.Customer;
import com.waihang.esp.outbox.OutboxEvent;
import com.waihang.esp.outbox.OutboxEventRepository;
import com.waihang.esp.shared.ResourceNotFoundException;
import com.waihang.esp.vehicle.Vehicle;
import com.waihang.esp.vehicle.VehicleRepository;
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
    @Mock VehicleRepository vehicles;
    @Mock ServiceRequestStatusHistoryRepository history;
    @Mock OutboxEventRepository outboxEvents;
    @Mock ObjectMapper objectMapper;
    @InjectMocks ServiceRequestService service;

    @Test
    void createsRequestAndRecordsInitialStatusAndOutboxEvent() throws Exception {
        Customer customer = new Customer("Alex Tan", "alex@example.com");
        when(vehicles.findByIdWithCustomer(7L)).thenReturn(Optional.of(vehicle(customer)));
        when(requests.save(any(ServiceRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(objectMapper.writeValueAsString(any())).thenReturn("{}");

        ServiceRequest request = service.create(7L, " Brake noise ", " Squeals ", 42000, null);

        assertEquals(customer, request.getCustomer());
        assertEquals("Brake noise", request.getTitle());
        assertEquals("Squeals", request.getDescription());
        assertEquals(Priority.NORMAL, request.getPriority());
        assertEquals(42000, request.getMileage());
        assertEquals(ServiceRequestStatus.BOOKED, request.getStatus());
        verify(history).save(argThat(entry -> entry.getPreviousStatus() == null
                && entry.getNewStatus() == ServiceRequestStatus.BOOKED));
        verify(outboxEvents).save(argThat(event -> event.getEventType().equals("service-request.created.v1")
                && event.getEventVersion() == 1 && event.getAggregateType().equals("ServiceRequest")));
    }

    @Test
    void rejectsJobCardWhenVehicleDoesNotExist() {
        when(vehicles.findByIdWithCustomer(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class,
                () -> service.create(99L, "Brake noise", "Squeals", 42000, Priority.LOW));
        verifyNoInteractions(requests, history, outboxEvents);
    }

    @Test
    void changesStatusAndRecordsAuditAndOutboxEvents() throws Exception {
        Customer customer = new Customer("Alex Tan", "alex@example.com");
        ServiceRequest request = new ServiceRequest(vehicle(customer), "Brake noise", "Squeals", 42000, Priority.NORMAL);
        when(requests.findByIdWithCustomer(7L)).thenReturn(Optional.of(request));
        when(requests.save(request)).thenReturn(request);
        when(objectMapper.writeValueAsString(any())).thenReturn("{}");

        ServiceRequest changed = service.changeStatus(7L, ServiceRequestStatus.IN_WORKSHOP, "Assigned");

        assertEquals(ServiceRequestStatus.IN_WORKSHOP, changed.getStatus());
        verify(history).save(argThat(entry -> entry.getPreviousStatus() == ServiceRequestStatus.BOOKED
                && entry.getNewStatus() == ServiceRequestStatus.IN_WORKSHOP
                && "Assigned".equals(entry.getNote())));
        verify(outboxEvents).save(argThat(event -> event.getEventType().equals("service-request.status-changed.v1")
                && event.getPayload().equals("{}")));
    }

    private static Vehicle vehicle(Customer customer) {
        return new Vehicle(customer, "DEMO101", "Perodua", "Myvi", 2020);
    }
}
