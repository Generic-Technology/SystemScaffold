package com.company.crm.application.service.opportunity;

import com.company.crm.application.command.Command;
import com.company.crm.domain.model.opportunity.Opportunity;

import java.util.UUID;

public record MoveOpportunityCommand(UUID opportunityId, Opportunity.Stage stage) implements Command {
}
