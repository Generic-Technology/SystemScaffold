package com.company.crm.application.service.customer;

import java.util.UUID;

public record AddContactCommand(UUID customerId, UUID contactId, String name, String email, String phone) {
}
