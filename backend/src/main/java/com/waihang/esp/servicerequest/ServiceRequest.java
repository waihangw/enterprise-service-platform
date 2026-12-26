package com.waihang.esp.servicerequest;

import com.waihang.esp.customer.Customer;
import com.waihang.esp.vehicle.Vehicle;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "service_requests")
public class ServiceRequest {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    /** Null only for job cards created before vehicles were recorded. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vehicle_id")
    private Vehicle vehicle;

    private Integer mileage;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Priority priority;

    @Column(nullable = false, length = 160)
    private String title;
    @Column(nullable = false, length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ServiceRequestStatus status = ServiceRequestStatus.BOOKED;

    @Version
    private long version;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected ServiceRequest() {}

    public ServiceRequest(Vehicle vehicle, String title, String description, int mileage, Priority priority) {
        this.vehicle = vehicle;
        this.customer = vehicle.getCustomer();
        this.mileage = mileage;
        this.priority = priority;
        this.title = title;
        this.description = description;
    }

    public ServiceRequestStatus changeStatus(ServiceRequestStatus target) {
        if (!status.canTransitionTo(target)) {
            throw new InvalidStatusTransitionException(status, target);
        }
        ServiceRequestStatus previous = status;
        status = target;
        return previous;
    }

    public Long getId() { return id; }
    public Customer getCustomer() { return customer; }
    public Vehicle getVehicle() { return vehicle; }
    public Integer getMileage() { return mileage; }
    public Priority getPriority() { return priority; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public ServiceRequestStatus getStatus() { return status; }
    public long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
}
