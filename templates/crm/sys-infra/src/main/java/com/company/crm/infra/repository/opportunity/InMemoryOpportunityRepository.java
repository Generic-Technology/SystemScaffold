package com.company.crm.infra.repository.opportunity;

import com.company.crm.domain.model.opportunity.Opportunity;
import com.company.crm.domain.repository.opportunity.OpportunityRepository;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemoryOpportunityRepository implements OpportunityRepository {
    private final Map<UUID, Opportunity> opportunities = new ConcurrentHashMap<>();
    private final Map<String, UUID> opportunityCodes = new ConcurrentHashMap<>();

    @Override
    public Optional<Opportunity> findById(UUID id) {
        return Optional.ofNullable(opportunities.get(id));
    }

    @Override
    public Optional<Opportunity> findByCode(String code) {
        UUID opportunityId = opportunityCodes.get(code);
        return opportunityId == null ? Optional.empty() : Optional.ofNullable(opportunities.get(opportunityId));
    }

    @Override
    public void save(Opportunity opportunity) {
        opportunities.put(opportunity.id(), opportunity);
        opportunityCodes.put(opportunity.code(), opportunity.id());
    }
}
