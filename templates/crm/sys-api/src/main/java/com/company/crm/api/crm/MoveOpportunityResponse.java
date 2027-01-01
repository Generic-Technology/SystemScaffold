package com.company.crm.api.crm;

import com.company.crm.api.ApiResponse;

import java.util.UUID;

public record MoveOpportunityResponse(UUID opportunityId, String stage) implements ApiResponse {
}
