package com.waihang.esp.servicerequest;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.waihang.esp.customer.Customer;
import com.waihang.esp.customer.CustomerRepository;
import com.waihang.esp.outbox.OutboxEvent;
import com.waihang.esp.outbox.OutboxEventRepository;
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
    @Mock ServiceRequestStatusHistoryRepository history;
    @Mock OutboxEventRepository outboxEvents;
    @Mock ObjectMapper objectMapper;
    @InjectMocks ServiceRequestService service;

    @Test
    void createsRequestAndRecordsInitialStatusAndOutboxEvent() throws Exception {
        Customer customer = new Customer("Alex Tan", "alex@example.com");
        when(customers.findById(7L)).thenReturn(Optional.of(customer));
        when(requests.save(any(ServiceRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(objectMapper.writeValueAsString(any())).thenReturn("{}");

        ServiceRequest request = service.create(7L, " Login issue ", " Cannot sign in ");

        assertEquals(customer, request.getCustomer());
        assertEquals("Login issue", request.getTitle());
        assertEquals("Cannot sign in", request.getDescription());
        assertEquals(ServiceRequestStatus.OPEN, request.getStatus());
        verify(history).save(argThat(entry -> entry.getPreviousStatus() == null
                && entry.getNewStatus() == ServiceRequestStatus.OPEN));
        verify(outboxEvents).save(argThat(event -> event.getEventType().equals("service-request.created.v1")
                && event.getEventVersion() == 1 && event.getAggregateType().equals("ServiceRequest")));
    }

    @Test
    void rejectsRequestWhenCustomerDoesNotExist() {
        when(customers.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class,
                () -> service.create(99L, "Login issue", "Cannot sign in"));
        verifyNoInteractions(requests, history, outboxEvents);
    }

    @Test
    void changesStatusAndRecordsAuditAndOutboxEvents() throws Exception {
        Customer customer = new Customer("Alex Tan", "alex@example.com");
        ServiceRequest request = new ServiceRequest(customer, "Login issue", "Cannot sign in");
        when(requests.findByIdWithCustomer(7L)).thenReturn(Optional.of(request));
        when(requests.save(request)).thenReturn(request);
        when(objectMapper.writeValueAsString(any())).thenReturn("{}");

        ServiceRequest changed = service.changeStatus(7L, ServiceRequestStatus.IN_PROGRESS, "Assigned");

        assertEquals(ServiceRequestStatus.IN_PROGRESS, changed.getStatus());
        verify(history).save(argThat(entry -> entry.getPreviousStatus() == ServiceRequestStatus.OPEN
                && entry.getNewStatus() == ServiceRequestStatus.IN_PROGRESS
                && "Assigned".equals(entry.getNote())));
        verify(outboxEvents).save(argThat(event -> event.getEventType().equals("service-request.status-changed.v1")
                && event.getPayload().equals("{}")));
    }
}
