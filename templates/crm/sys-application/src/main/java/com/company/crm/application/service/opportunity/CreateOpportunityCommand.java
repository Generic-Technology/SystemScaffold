package com.company.crm.application.service.opportunity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record CreateOpportunityCommand(UUID opportunityId, String code, UUID customerId,
                                       String name, BigDecimal expectedAmount,
                                       LocalDate expectedCloseDate) {
}
