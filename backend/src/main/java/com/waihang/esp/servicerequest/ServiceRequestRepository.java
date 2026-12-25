package com.waihang.esp.servicerequest;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ServiceRequestRepository extends JpaRepository<ServiceRequest, Long> {
    @EntityGraph(attributePaths = "customer")
    @Query("select request from ServiceRequest request")
    List<ServiceRequest> findAllWithCustomer();
}
