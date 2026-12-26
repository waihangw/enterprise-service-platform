package com.waihang.esp.servicerequest;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface ServiceRequestRepository extends JpaRepository<ServiceRequest, Long> {
    @EntityGraph(attributePaths = {"customer", "vehicle"})
    @Query("select request from ServiceRequest request")
    List<ServiceRequest> findAllWithCustomer();

    @EntityGraph(attributePaths = {"customer", "vehicle"})
    @Query("select request from ServiceRequest request where request.id = :id")
    Optional<ServiceRequest> findByIdWithCustomer(@Param("id") Long id);
}
