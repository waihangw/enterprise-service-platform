package com.waihang.esp.servicerequest;

import com.waihang.esp.customer.Customer;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "service_requests")
public class ServiceRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Keep the associated customer available while mapping API responses.
    // For a larger read-heavy workload, replace this with an explicit fetch-join query.
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(nullable = false, length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ServiceRequestStatus status = ServiceRequestStatus.OPEN;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected ServiceRequest() {}

    public ServiceRequest(Customer customer, String title, String description) {
        this.customer = customer;
        this.title = title;
        this.description = description;
    }

    public Long getId() { return id; }
    public Customer getCustomer() { return customer; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public ServiceRequestStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}
