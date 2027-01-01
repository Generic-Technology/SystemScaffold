package com.company.crm.apiimpl.crm;

import com.company.crm.api.crm.AddContactRequest;
import com.company.crm.api.crm.AddContactResponse;
import com.company.crm.api.crm.CreateCustomerRequest;
import com.company.crm.api.crm.CreateCustomerResponse;
import com.company.crm.api.crm.CreateOpportunityRequest;
import com.company.crm.api.crm.CreateOpportunityResponse;
import com.company.crm.api.crm.CrmApi;
import com.company.crm.api.crm.GetCustomerRequest;
import com.company.crm.api.crm.GetCustomerResponse;
import com.company.crm.api.crm.GetOpportunityRequest;
import com.company.crm.api.crm.GetOpportunityResponse;
import com.company.crm.api.crm.MoveOpportunityRequest;
import com.company.crm.api.crm.MoveOpportunityResponse;
import com.company.crm.application.service.customer.AddContactCommand;
import com.company.crm.application.service.customer.CreateCustomerCommand;
import com.company.crm.application.service.customer.CustomerApplicationService;
import com.company.crm.application.service.customer.GetCustomerQuery;
import com.company.crm.application.service.opportunity.CreateOpportunityCommand;
import com.company.crm.application.service.opportunity.GetOpportunityQuery;
import com.company.crm.application.service.opportunity.MoveOpportunityCommand;
import com.company.crm.application.service.opportunity.OpportunityApplicationService;
import com.company.crm.domain.model.opportunity.Opportunity;

import java.util.Locale;

public final class CrmApiImpl implements CrmApi {
    private final CustomerApplicationService customerApplicationService;
    private final OpportunityApplicationService opportunityApplicationService;

    public CrmApiImpl(CustomerApplicationService customerApplicationService,
                      OpportunityApplicationService opportunityApplicationService) {
        this.customerApplicationService = customerApplicationService;
        this.opportunityApplicationService = opportunityApplicationService;
    }

    @Override
    public CreateCustomerResponse createCustomer(CreateCustomerRequest request) {
        var result = customerApplicationService.create(
                new CreateCustomerCommand(request.customerId(), request.code(), request.name()));
        return new CreateCustomerResponse(result.customerId());
    }

    @Override
    public AddContactResponse addContact(AddContactRequest request) {
        var result = customerApplicationService.addContact(new AddContactCommand(
                request.customerId(), request.contactId(), request.name(), request.email(), request.phone()));
        return new AddContactResponse(result.customerId(), result.contactId());
    }

    @Override
    public GetCustomerResponse getCustomer(GetCustomerRequest request) {
        var result = customerApplicationService.get(new GetCustomerQuery(request.customerId()));
        return new GetCustomerResponse(result.customerId(), result.code(), result.name(),
                result.status().name(), result.contactCount());
    }

    @Override
    public CreateOpportunityResponse createOpportunity(CreateOpportunityRequest request) {
        var result = opportunityApplicationService.create(new CreateOpportunityCommand(
                request.opportunityId(), request.code(), request.customerId(), request.name(),
                request.expectedAmount(), request.expectedCloseDate()));
        return new CreateOpportunityResponse(result.opportunityId());
    }

    @Override
    public MoveOpportunityResponse moveOpportunity(MoveOpportunityRequest request) {
        Opportunity.Stage stage = Opportunity.Stage.valueOf(request.stage().toUpperCase(Locale.ROOT));
        var result = opportunityApplicationService.move(new MoveOpportunityCommand(request.opportunityId(), stage));
        return new MoveOpportunityResponse(result.opportunityId(), result.stage().name());
    }

    @Override
    public GetOpportunityResponse getOpportunity(GetOpportunityRequest request) {
        var result = opportunityApplicationService.get(new GetOpportunityQuery(request.opportunityId()));
        return new GetOpportunityResponse(result.opportunityId(), result.code(), result.customerId(), result.name(),
                result.expectedAmount(), result.expectedCloseDate(), result.stage().name());
    }
}
