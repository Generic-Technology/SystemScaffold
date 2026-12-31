package com.company.crm.api.crm;

import java.util.UUID;

public record AddContactResponse(UUID customerId, UUID contactId) {
}
