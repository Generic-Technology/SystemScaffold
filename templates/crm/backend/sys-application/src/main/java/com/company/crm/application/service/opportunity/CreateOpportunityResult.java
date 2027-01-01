package com.company.crm.application.service.opportunity;

import com.company.crm.application.result.ApplicationResult;

import java.util.UUID;

public record CreateOpportunityResult(UUID opportunityId) implements ApplicationResult {
}
