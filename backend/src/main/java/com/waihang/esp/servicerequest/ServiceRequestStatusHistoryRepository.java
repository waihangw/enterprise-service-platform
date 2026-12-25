package com.waihang.esp.servicerequest;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ServiceRequestStatusHistoryRepository extends JpaRepository<ServiceRequestStatusHistory, Long> {
    @EntityGraph(attributePaths = "serviceRequest")
    List<ServiceRequestStatusHistory> findByServiceRequestIdOrderByChangedAtAsc(Long serviceRequestId);
}
