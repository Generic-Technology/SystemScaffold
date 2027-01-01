package com.company.crm.domain.event.opportunity;

import com.company.crm.domain.event.DomainEvent;
import com.company.crm.domain.model.opportunity.Opportunity;

import java.util.UUID;

public record OpportunityStageChanged(UUID opportunityId, Opportunity.Stage stage) implements DomainEvent {
}
