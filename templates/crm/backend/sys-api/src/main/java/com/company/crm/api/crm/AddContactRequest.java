package com.company.crm.api.crm;

import com.company.crm.api.ApiRequest;

import java.util.UUID;

public record AddContactRequest(UUID customerId, UUID contactId, String name, String email, String phone)
        implements ApiRequest {
}
