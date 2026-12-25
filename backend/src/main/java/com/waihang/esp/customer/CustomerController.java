package com.waihang.esp.customer;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {
    private final CustomerRepository customers;

    public CustomerController(CustomerRepository customers) {
        this.customers = customers;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CustomerResponse create(@Valid @RequestBody CreateCustomerRequest request) {
        if (customers.existsByEmailIgnoreCase(request.email())) {
            throw new DuplicateResourceException("A customer with this email already exists.");
        }
        Customer saved = customers.save(new Customer(request.name().trim(), request.email().trim().toLowerCase()));
        return CustomerResponse.from(saved);
    }

    @GetMapping
    public List<CustomerResponse> findAll() {
        return customers.findAll().stream().map(CustomerResponse::from).toList();
    }

    public record CreateCustomerRequest(
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Email @Size(max = 180) String email) {}

    public record CustomerResponse(Long id, String name, String email, Instant createdAt) {
        static CustomerResponse from(Customer customer) {
            return new CustomerResponse(customer.getId(), customer.getName(), customer.getEmail(), customer.getCreatedAt());
        }
    }
}
