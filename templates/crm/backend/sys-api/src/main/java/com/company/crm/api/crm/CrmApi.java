package com.company.crm.api.crm;

import com.company.crm.api.Api;

public interface CrmApi extends Api {
    CreateCustomerResponse createCustomer(CreateCustomerRequest request);

    AddContactResponse addContact(AddContactRequest request);

    GetCustomerResponse getCustomer(GetCustomerRequest request);

    CreateOpportunityResponse createOpportunity(CreateOpportunityRequest request);

    MoveOpportunityResponse moveOpportunity(MoveOpportunityRequest request);

    GetOpportunityResponse getOpportunity(GetOpportunityRequest request);
}
