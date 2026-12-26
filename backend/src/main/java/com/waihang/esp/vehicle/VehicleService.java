package com.waihang.esp.vehicle;

import com.waihang.esp.customer.Customer;
import com.waihang.esp.customer.CustomerRepository;
import com.waihang.esp.customer.DuplicateResourceException;
import com.waihang.esp.shared.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class VehicleService {
    private final VehicleRepository vehicles;
    private final CustomerRepository customers;

    public VehicleService(VehicleRepository vehicles, CustomerRepository customers) {
        this.vehicles = vehicles;
        this.customers = customers;
    }

    public Vehicle create(Long customerId, String plateNumber, String make, String model, int year) {
        Customer customer = customers.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found: " + customerId));
        if (vehicles.existsByPlateNumber(Vehicle.normalisePlate(plateNumber))) {
            throw new DuplicateResourceException("A vehicle with this plate number already exists.");
        }
        return vehicles.save(new Vehicle(customer, plateNumber, make, model, year));
    }

    @Transactional(readOnly = true)
    public List<Vehicle> findAll() {
        return vehicles.findAllWithCustomer();
    }
}
