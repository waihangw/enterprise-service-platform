package com.waihang.esp.servicerequest;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.waihang.esp.outbox.OutboxEvent;
import com.waihang.esp.outbox.OutboxEventRepository;
import com.waihang.esp.shared.ResourceNotFoundException;
import com.waihang.esp.vehicle.Vehicle;
import com.waihang.esp.vehicle.VehicleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/** Application use cases and transaction boundaries for service requests. */
@Service
@Transactional
public class ServiceRequestService {
    private final ServiceRequestRepository requests;
    private final VehicleRepository vehicles;
    private final ServiceRequestStatusHistoryRepository history;
    private final OutboxEventRepository outboxEvents;
    private final ObjectMapper objectMapper;

    public ServiceRequestService(ServiceRequestRepository requests, VehicleRepository vehicles,
                                 ServiceRequestStatusHistoryRepository history,
                                 OutboxEventRepository outboxEvents, ObjectMapper objectMapper) {
        this.requests = requests;
        this.vehicles = vehicles;
        this.history = history;
        this.outboxEvents = outboxEvents;
        this.objectMapper = objectMapper;
    }

    public ServiceRequest create(Long vehicleId, String title, String description,
                                 int mileage, Priority priority) {
        Vehicle vehicle = vehicles.findByIdWithCustomer(vehicleId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found: " + vehicleId));
        ServiceRequest saved = requests.save(new ServiceRequest(vehicle, title.trim(), description.trim(),
                mileage, priority == null ? Priority.NORMAL : priority));
        history.save(new ServiceRequestStatusHistory(saved, null, ServiceRequestStatus.BOOKED, "Job card created"));
        appendEvent(saved, "service-request.created.v1");
        return saved;
    }

    public ServiceRequest changeStatus(Long requestId, ServiceRequestStatus target, String note) {
        ServiceRequest request = requests.findByIdWithCustomer(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Service request not found: " + requestId));
        ServiceRequestStatus previous = request.changeStatus(target);
        ServiceRequest saved = requests.save(request);
        history.save(new ServiceRequestStatusHistory(saved, previous, target, note == null ? null : note.trim()));
        appendEvent(saved, "service-request.status-changed.v1");
        return saved;
    }

    private void appendEvent(ServiceRequest request, String eventType) {
        ServiceRequestEvent event = new ServiceRequestEvent(
                request.getId(), request.getCustomer().getId(),
                request.getVehicle() == null ? null : request.getVehicle().getPlateNumber(), request.getTitle(),
                request.getStatus().name(), Instant.now());
        try {
            String payload = objectMapper.writeValueAsString(event);
            outboxEvents.save(OutboxEvent.pending(
                    "ServiceRequest", request.getId(), eventType, 1, payload));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize service-request event", exception);
        }
    }

    @Transactional(readOnly = true)
    public List<ServiceRequest> findAll() {
        return requests.findAllWithCustomer();
    }

    @Transactional(readOnly = true)
    public List<ServiceRequestStatusHistory> findHistory(Long requestId) {
        if (!requests.existsById(requestId)) {
            throw new ResourceNotFoundException("Service request not found: " + requestId);
        }
        return history.findByServiceRequestIdOrderByChangedAtAsc(requestId);
    }
}
