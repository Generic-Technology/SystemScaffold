package com.company.crm.application.service.customer;

import java.util.UUID;

public record CreateCustomerCommand(UUID customerId, String code, String name) {
}
