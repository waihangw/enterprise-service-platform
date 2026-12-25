package com.waihang.esp.servicerequest;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "service_request_status_history")
public class ServiceRequestStatusHistory {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "service_request_id", nullable = false)
    private ServiceRequest serviceRequest;
    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", length = 30)
    private ServiceRequestStatus previousStatus;
    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false, length = 30)
    private ServiceRequestStatus newStatus;
    @Column(length = 500)
    private String note;
    @Column(nullable = false, updatable = false)
    private Instant changedAt = Instant.now();

    protected ServiceRequestStatusHistory() {}

    public ServiceRequestStatusHistory(ServiceRequest serviceRequest, ServiceRequestStatus previousStatus,
                                       ServiceRequestStatus newStatus, String note) {
        this.serviceRequest = serviceRequest;
        this.previousStatus = previousStatus;
        this.newStatus = newStatus;
        this.note = note;
    }
    public Long getId() { return id; }
    public ServiceRequest getServiceRequest() { return serviceRequest; }
    public ServiceRequestStatus getPreviousStatus() { return previousStatus; }
    public ServiceRequestStatus getNewStatus() { return newStatus; }
    public String getNote() { return note; }
    public Instant getChangedAt() { return changedAt; }
}
