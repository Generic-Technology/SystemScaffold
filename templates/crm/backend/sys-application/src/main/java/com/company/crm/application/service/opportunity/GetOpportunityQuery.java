package com.company.crm.application.service.opportunity;

import com.company.crm.application.query.Query;

import java.util.UUID;

public record GetOpportunityQuery(UUID opportunityId) implements Query {
}
