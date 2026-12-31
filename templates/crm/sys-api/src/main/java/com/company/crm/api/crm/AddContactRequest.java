package com.company.crm.api.crm;

import java.util.UUID;

public record AddContactRequest(UUID customerId, UUID contactId, String name, String email, String phone) {
}
