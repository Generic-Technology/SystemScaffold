package com.company.crm.domain.repository.opportunity;

import com.company.crm.domain.model.opportunity.Opportunity;
import com.company.crm.domain.repository.DomainRepository;

import java.util.Optional;
import java.util.UUID;

public interface OpportunityRepository extends DomainRepository {
    Optional<Opportunity> findById(UUID id);

    Optional<Opportunity> findByCode(String code);

    void save(Opportunity opportunity);
}
