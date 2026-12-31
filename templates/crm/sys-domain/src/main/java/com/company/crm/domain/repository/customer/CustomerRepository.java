package com.company.crm.domain.repository.customer;

import com.company.crm.domain.model.customer.Customer;
import com.company.crm.domain.repository.DomainRepository;

import java.util.Optional;
import java.util.UUID;

public interface CustomerRepository extends DomainRepository {
    Optional<Customer> findById(UUID id);

    Optional<Customer> findByCode(String code);

    void save(Customer customer);
}
