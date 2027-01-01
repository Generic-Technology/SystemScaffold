package com.company.crm.api.crm;

import com.company.crm.api.ApiRequest;

import java.util.UUID;

public record GetOpportunityRequest(UUID opportunityId) implements ApiRequest {
}
