package com.company.crm.application.service.opportunity;

import com.company.crm.application.result.ApplicationResult;
import com.company.crm.domain.model.opportunity.Opportunity;

import java.util.UUID;

public record MoveOpportunityResult(UUID opportunityId, Opportunity.Stage stage) implements ApplicationResult {
}
