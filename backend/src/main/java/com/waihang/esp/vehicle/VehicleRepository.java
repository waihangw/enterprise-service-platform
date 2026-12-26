package com.waihang.esp.vehicle;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface VehicleRepository extends JpaRepository<Vehicle, Long> {
    boolean existsByPlateNumber(String plateNumber);

    @EntityGraph(attributePaths = "customer")
    @Query("select vehicle from Vehicle vehicle order by vehicle.plateNumber")
    List<Vehicle> findAllWithCustomer();

    @EntityGraph(attributePaths = "customer")
    @Query("select vehicle from Vehicle vehicle where vehicle.id = :id")
    Optional<Vehicle> findByIdWithCustomer(@Param("id") Long id);
}
