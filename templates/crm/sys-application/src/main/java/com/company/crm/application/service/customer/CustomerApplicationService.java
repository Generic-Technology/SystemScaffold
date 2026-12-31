package com.company.crm.application.service.customer;

public interface CustomerApplicationService {
    CreateCustomerResult create(CreateCustomerCommand command);

    AddContactResult addContact(AddContactCommand command);

    GetCustomerResult get(GetCustomerQuery query);
}
