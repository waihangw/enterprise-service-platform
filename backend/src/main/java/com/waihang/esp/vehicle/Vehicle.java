package com.waihang.esp.vehicle;

import com.waihang.esp.customer.Customer;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.Locale;

@Entity
@Table(name = "vehicles")
public class Vehicle {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @Column(name = "plate_number", nullable = false, length = 16)
    private String plateNumber;
    @Column(nullable = false, length = 60)
    private String make;
    @Column(nullable = false, length = 60)
    private String model;
    @Column(name = "model_year", nullable = false)
    private int year;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Vehicle() {}

    public Vehicle(Customer customer, String plateNumber, String make, String model, int year) {
        this.customer = customer;
        this.plateNumber = normalisePlate(plateNumber);
        this.make = make.trim();
        this.model = model.trim();
        this.year = year;
    }

    /** "abc 1234" and "ABC1234" are the same vehicle. */
    public static String normalisePlate(String plateNumber) {
        return plateNumber.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
    }

    public Long getId() { return id; }
    public Customer getCustomer() { return customer; }
    public String getPlateNumber() { return plateNumber; }
    public String getMake() { return make; }
    public String getModel() { return model; }
    public int getYear() { return year; }
}
