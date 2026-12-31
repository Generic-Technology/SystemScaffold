package com.company.crm.api.crm;

import java.util.UUID;

public record MoveOpportunityRequest(UUID opportunityId, String stage) {
}
