package com.company.crm.application.service.opportunity;

import com.company.crm.application.result.ApplicationResult;
import com.company.crm.domain.model.opportunity.Opportunity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record GetOpportunityResult(UUID opportunityId, String code, UUID customerId, String name,
                                   BigDecimal expectedAmount, LocalDate expectedCloseDate,
                                   Opportunity.Stage stage) implements ApplicationResult {
}
