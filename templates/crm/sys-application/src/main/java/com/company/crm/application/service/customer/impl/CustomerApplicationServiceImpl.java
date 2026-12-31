package com.company.crm.application.service.customer.impl;

import com.company.crm.application.exception.ApplicationException;
import com.company.crm.application.service.customer.AddContactCommand;
import com.company.crm.application.service.customer.AddContactResult;
import com.company.crm.application.service.customer.CreateCustomerCommand;
import com.company.crm.application.service.customer.CreateCustomerResult;
import com.company.crm.application.service.customer.CustomerApplicationService;
import com.company.crm.application.service.customer.GetCustomerQuery;
import com.company.crm.application.service.customer.GetCustomerResult;
import com.company.crm.domain.model.customer.Contact;
import com.company.crm.domain.model.customer.Customer;
import com.company.crm.domain.repository.customer.CustomerRepository;

public final class CustomerApplicationServiceImpl implements CustomerApplicationService {
    private final CustomerRepository customerRepository;

    public CustomerApplicationServiceImpl(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    @Override
    public CreateCustomerResult create(CreateCustomerCommand command) {
        Customer customer = Customer.create(command.customerId(), command.code(), command.name());
        if (customerRepository.findByCode(customer.code()).isPresent()) {
            throw new ApplicationException("customer code already exists: " + customer.code());
        }
        customerRepository.save(customer);
        return new CreateCustomerResult(customer.id());
    }

    @Override
    public AddContactResult addContact(AddContactCommand command) {
        Customer customer = customerRepository.findById(command.customerId())
                .orElseThrow(() -> new ApplicationException("customer not found: " + command.customerId()));
        Contact contact = customer.addContact(command.contactId(), command.name(), command.email(), command.phone());
        customerRepository.save(customer);
        return new AddContactResult(customer.id(), contact.id());
    }

    @Override
    public GetCustomerResult get(GetCustomerQuery query) {
        Customer customer = customerRepository.findById(query.customerId())
                .orElseThrow(() -> new ApplicationException("customer not found: " + query.customerId()));
        return new GetCustomerResult(customer.id(), customer.code(), customer.name(),
                customer.status(), customer.contacts().size());
    }
}
