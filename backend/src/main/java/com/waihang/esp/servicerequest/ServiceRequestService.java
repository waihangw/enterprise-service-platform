package com.waihang.esp.servicerequest;

import com.waihang.esp.customer.Customer;
import com.waihang.esp.customer.CustomerRepository;
import com.waihang.esp.shared.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Application use cases for service requests. */
@Service
@Transactional
public class ServiceRequestService {
    private final ServiceRequestRepository requests;
    private final CustomerRepository customers;

    public ServiceRequestService(ServiceRequestRepository requests, CustomerRepository customers) {
        this.requests = requests;
        this.customers = customers;
    }

    public ServiceRequest create(Long customerId, String title, String description) {
        Customer customer = customers.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found: " + customerId));

        return requests.save(new ServiceRequest(customer, title.trim(), description.trim()));
    }

    @Transactional(readOnly = true)
    public List<ServiceRequest> findAll() {
        return requests.findAllWithCustomer();
    }
}
