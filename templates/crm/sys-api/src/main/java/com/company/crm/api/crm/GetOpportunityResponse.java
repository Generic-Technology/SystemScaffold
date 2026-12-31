package com.company.crm.api.crm;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record GetOpportunityResponse(UUID opportunityId, String code, UUID customerId, String name,
                                     BigDecimal expectedAmount, LocalDate expectedCloseDate,
                                     String stage) {
}
