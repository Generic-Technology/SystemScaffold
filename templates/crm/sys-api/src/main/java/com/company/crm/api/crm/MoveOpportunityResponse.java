package com.company.crm.api.crm;

import java.util.UUID;

public record MoveOpportunityResponse(UUID opportunityId, String stage) {
}
