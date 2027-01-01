package com.company.crm.infra.repository.customer;

import com.company.crm.domain.model.customer.Customer;
import com.company.crm.domain.repository.customer.CustomerRepository;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemoryCustomerRepository implements CustomerRepository {
    private final Map<UUID, Customer> customers = new ConcurrentHashMap<>();
    private final Map<String, UUID> customerCodes = new ConcurrentHashMap<>();

    @Override
    public Optional<Customer> findById(UUID id) {
        return Optional.ofNullable(customers.get(id));
    }

    @Override
    public Optional<Customer> findByCode(String code) {
        UUID customerId = customerCodes.get(code);
        return customerId == null ? Optional.empty() : Optional.ofNullable(customers.get(customerId));
    }

    @Override
    public void save(Customer customer) {
        customers.put(customer.id(), customer);
        customerCodes.put(customer.code(), customer.id());
    }
}
