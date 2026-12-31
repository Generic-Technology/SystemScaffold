package com.company.crm.application.service.opportunity.impl;

import com.company.crm.application.exception.ApplicationException;
import com.company.crm.application.service.opportunity.CreateOpportunityCommand;
import com.company.crm.application.service.opportunity.CreateOpportunityResult;
import com.company.crm.application.service.opportunity.GetOpportunityQuery;
import com.company.crm.application.service.opportunity.GetOpportunityResult;
import com.company.crm.application.service.opportunity.MoveOpportunityCommand;
import com.company.crm.application.service.opportunity.MoveOpportunityResult;
import com.company.crm.application.service.opportunity.OpportunityApplicationService;
import com.company.crm.domain.model.opportunity.Opportunity;
import com.company.crm.domain.repository.customer.CustomerRepository;
import com.company.crm.domain.repository.opportunity.OpportunityRepository;

public final class OpportunityApplicationServiceImpl implements OpportunityApplicationService {
    private final CustomerRepository customerRepository;
    private final OpportunityRepository opportunityRepository;

    public OpportunityApplicationServiceImpl(CustomerRepository customerRepository,
                                             OpportunityRepository opportunityRepository) {
        this.customerRepository = customerRepository;
        this.opportunityRepository = opportunityRepository;
    }

    @Override
    public CreateOpportunityResult create(CreateOpportunityCommand command) {
        if (customerRepository.findById(command.customerId()).isEmpty()) {
            throw new ApplicationException("customer not found: " + command.customerId());
        }
        Opportunity opportunity = Opportunity.create(command.opportunityId(), command.code(), command.customerId(),
                command.name(), command.expectedAmount(), command.expectedCloseDate());
        if (opportunityRepository.findByCode(opportunity.code()).isPresent()) {
            throw new ApplicationException("opportunity code already exists: " + opportunity.code());
        }
        opportunityRepository.save(opportunity);
        return new CreateOpportunityResult(opportunity.id());
    }

    @Override
    public MoveOpportunityResult move(MoveOpportunityCommand command) {
        Opportunity opportunity = opportunityRepository.findById(command.opportunityId())
                .orElseThrow(() -> new ApplicationException("opportunity not found: " + command.opportunityId()));
        opportunity.moveTo(command.stage());
        opportunityRepository.save(opportunity);
        return new MoveOpportunityResult(opportunity.id(), opportunity.stage());
    }

    @Override
    public GetOpportunityResult get(GetOpportunityQuery query) {
        Opportunity opportunity = opportunityRepository.findById(query.opportunityId())
                .orElseThrow(() -> new ApplicationException("opportunity not found: " + query.opportunityId()));
        return new GetOpportunityResult(opportunity.id(), opportunity.code(), opportunity.customerId(),
                opportunity.name(), opportunity.expectedAmount(), opportunity.expectedCloseDate(), opportunity.stage());
    }
}
