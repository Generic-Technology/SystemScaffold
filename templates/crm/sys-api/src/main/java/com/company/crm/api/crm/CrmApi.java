package com.company.crm.api.crm;

public interface CrmApi {
    CreateCustomerResponse createCustomer(CreateCustomerRequest request);

    AddContactResponse addContact(AddContactRequest request);

    GetCustomerResponse getCustomer(GetCustomerRequest request);

    CreateOpportunityResponse createOpportunity(CreateOpportunityRequest request);

    MoveOpportunityResponse moveOpportunity(MoveOpportunityRequest request);

    GetOpportunityResponse getOpportunity(GetOpportunityRequest request);
}
