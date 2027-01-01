package com.company.crm.application.service.opportunity;

import com.company.crm.application.service.ApplicationService;

public interface OpportunityApplicationService extends ApplicationService {
    CreateOpportunityResult create(CreateOpportunityCommand command);

    MoveOpportunityResult move(MoveOpportunityCommand command);

    GetOpportunityResult get(GetOpportunityQuery query);
}
