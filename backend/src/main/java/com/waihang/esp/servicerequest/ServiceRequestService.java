package com.waihang.esp.servicerequest;

import com.waihang.esp.customer.Customer;
import com.waihang.esp.customer.CustomerRepository;
import com.waihang.esp.shared.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Application use cases and transaction boundaries for service requests. */
@Service
@Transactional
public class ServiceRequestService {
    private final ServiceRequestRepository requests;
    private final CustomerRepository customers;
    private final ServiceRequestStatusHistoryRepository history;

    public ServiceRequestService(ServiceRequestRepository requests, CustomerRepository customers,
                                 ServiceRequestStatusHistoryRepository history) {
        this.requests = requests;
        this.customers = customers;
        this.history = history;
    }

    public ServiceRequest create(Long customerId, String title, String description) {
        Customer customer = customers.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found: " + customerId));
        ServiceRequest saved = requests.save(new ServiceRequest(customer, title.trim(), description.trim()));
        history.save(new ServiceRequestStatusHistory(saved, null, ServiceRequestStatus.OPEN, "Request created"));
        return saved;
    }

    public ServiceRequest changeStatus(Long requestId, ServiceRequestStatus target, String note) {
        ServiceRequest request = requests.findByIdWithCustomer(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Service request not found: " + requestId));
        ServiceRequestStatus previous = request.changeStatus(target);
        ServiceRequest saved = requests.save(request);
        history.save(new ServiceRequestStatusHistory(saved, previous, target, note == null ? null : note.trim()));
        return saved;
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
