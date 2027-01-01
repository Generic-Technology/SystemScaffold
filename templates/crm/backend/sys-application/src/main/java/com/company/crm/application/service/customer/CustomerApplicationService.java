package com.company.crm.application.service.customer;

import com.company.crm.application.service.ApplicationService;

public interface CustomerApplicationService extends ApplicationService {
    CreateCustomerResult create(CreateCustomerCommand command);

    AddContactResult addContact(AddContactCommand command);

    GetCustomerResult get(GetCustomerQuery query);
}
