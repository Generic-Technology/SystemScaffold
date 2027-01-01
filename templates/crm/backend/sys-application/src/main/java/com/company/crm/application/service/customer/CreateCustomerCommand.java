package com.company.crm.application.service.customer;

import com.company.crm.application.command.Command;

import java.util.UUID;

public record CreateCustomerCommand(UUID customerId, String code, String name) implements Command {
}
