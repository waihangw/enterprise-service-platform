package com.waihang.esp.servicerequest;

import jakarta.validation.Valid;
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
                request.customerId(), request.title(), request.description()));
    }

    @GetMapping
    public List<ServiceRequestResponse> findAll() {
        return serviceRequestService.findAll().stream().map(ServiceRequestResponse::from).toList();
    }

    public record CreateServiceRequest(
            @NotNull Long customerId,
            @NotBlank @Size(max = 160) String title,
            @NotBlank @Size(max = 2000) String description) {}

    public record ServiceRequestResponse(
            Long id, Long customerId, String customerName, String title,
            String description, ServiceRequestStatus status, Instant createdAt) {
        static ServiceRequestResponse from(ServiceRequest request) {
            return new ServiceRequestResponse(
                    request.getId(), request.getCustomer().getId(), request.getCustomer().getName(),
                    request.getTitle(), request.getDescription(), request.getStatus(), request.getCreatedAt());
        }
    }
}
