package com.waihang.esp.servicerequest;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/service-requests")
public class ServiceRequestController {
    private final ServiceRequestService serviceRequestService;

    public ServiceRequestController(ServiceRequestService serviceRequestService) {
        this.serviceRequestService = serviceRequestService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ServiceRequestResponse create(@Valid @RequestBody CreateServiceRequest request) {
        return ServiceRequestResponse.from(serviceRequestService.create(
                request.vehicleId(), request.title(), request.description(),
                request.mileage(), request.priority()));
    }

    @GetMapping
    public List<ServiceRequestResponse> findAll() {
        return serviceRequestService.findAll().stream().map(ServiceRequestResponse::from).toList();
    }

    @PatchMapping("/{requestId}/status")
    public ServiceRequestResponse changeStatus(@PathVariable Long requestId,
                                               @Valid @RequestBody ChangeStatusRequest request) {
        return ServiceRequestResponse.from(serviceRequestService.changeStatus(
                requestId, request.status(), request.note()));
    }

    @GetMapping("/{requestId}/history")
    public List<StatusHistoryResponse> history(@PathVariable Long requestId) {
        return serviceRequestService.findHistory(requestId).stream().map(StatusHistoryResponse::from).toList();
    }

    public record CreateServiceRequest(
            @NotNull Long vehicleId,
            @NotBlank @Size(max = 160) String title,
            @NotBlank @Size(max = 2000) String description,
            @NotNull @Min(0) @Max(2_000_000) Integer mileage,
            Priority priority) {}

    public record ChangeStatusRequest(@NotNull ServiceRequestStatus status,
                                      @Size(max = 500) String note) {}

    public record ServiceRequestResponse(Long id, Long customerId, String customerName, Long vehicleId,
            String plateNumber, String vehicleName, Integer mileage, Priority priority, String title,
            String description, ServiceRequestStatus status, long version, Instant createdAt) {
        static ServiceRequestResponse from(ServiceRequest request) {
            var vehicle = request.getVehicle();
            return new ServiceRequestResponse(request.getId(), request.getCustomer().getId(),
                    request.getCustomer().getName(),
                    vehicle == null ? null : vehicle.getId(),
                    vehicle == null ? null : vehicle.getPlateNumber(),
                    vehicle == null ? null : vehicle.getMake() + " " + vehicle.getModel(),
                    request.getMileage(), request.getPriority(), request.getTitle(), request.getDescription(),
                    request.getStatus(), request.getVersion(), request.getCreatedAt());
        }
    }

    public record StatusHistoryResponse(Long id, ServiceRequestStatus previousStatus,
            ServiceRequestStatus newStatus, String note, Instant changedAt) {
        static StatusHistoryResponse from(ServiceRequestStatusHistory entry) {
            return new StatusHistoryResponse(entry.getId(), entry.getPreviousStatus(),
                    entry.getNewStatus(), entry.getNote(), entry.getChangedAt());
        }
    }
}
