package com.company.crm.api.crm;

import com.company.crm.api.ApiResponse;

import java.util.UUID;

public record CreateOpportunityResponse(UUID opportunityId) implements ApiResponse {
}
