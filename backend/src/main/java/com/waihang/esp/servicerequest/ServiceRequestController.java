package com.waihang.esp.servicerequest;

import com.waihang.esp.customer.Customer;
import com.waihang.esp.customer.CustomerRepository;
import com.waihang.esp.shared.ResourceNotFoundException;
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
    private final ServiceRequestRepository requests;
    private final CustomerRepository customers;

    public ServiceRequestController(ServiceRequestRepository requests, CustomerRepository customers) {
        this.requests = requests;
        this.customers = customers;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ServiceRequestResponse create(@Valid @RequestBody CreateServiceRequest request) {
        Customer customer = customers.findById(request.customerId())
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found: " + request.customerId()));
        ServiceRequest saved = requests.save(new ServiceRequest(customer, request.title().trim(), request.description().trim()));
        return ServiceRequestResponse.from(saved);
    }

    @GetMapping
    public List<ServiceRequestResponse> findAll() {
        return requests.findAll().stream().map(ServiceRequestResponse::from).toList();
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
