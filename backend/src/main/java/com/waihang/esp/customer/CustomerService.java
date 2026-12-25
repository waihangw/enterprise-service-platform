package com.waihang.esp.customer;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/**
 * Application use cases for customer management.
 * HTTP concerns stay in CustomerController; persistence stays in CustomerRepository.
 */
@Service
@Transactional
public class CustomerService {
    private final CustomerRepository customers;

    public CustomerService(CustomerRepository customers) {
        this.customers = customers;
    }

    public Customer create(String name, String email) {
        String normalisedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (customers.existsByEmailIgnoreCase(normalisedEmail)) {
            throw new DuplicateResourceException("A customer with this email already exists.");
        }
        return customers.save(new Customer(name.trim(), normalisedEmail));
    }

    @Transactional(readOnly = true)
    public List<Customer> findAll() {
        return customers.findAll();
    }
}
