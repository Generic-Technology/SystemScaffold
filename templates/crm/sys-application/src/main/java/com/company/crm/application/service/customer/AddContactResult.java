package com.company.crm.application.service.customer;

import java.util.UUID;

public record AddContactResult(UUID customerId, UUID contactId) {
}
