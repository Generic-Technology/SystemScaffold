package com.company.crm.application.service.opportunity;

public interface OpportunityApplicationService {
    CreateOpportunityResult create(CreateOpportunityCommand command);

    MoveOpportunityResult move(MoveOpportunityCommand command);

    GetOpportunityResult get(GetOpportunityQuery query);
}
