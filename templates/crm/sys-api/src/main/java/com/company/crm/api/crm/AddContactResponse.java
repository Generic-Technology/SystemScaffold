package com.company.crm.api.crm;

import com.company.crm.api.ApiResponse;

import java.util.UUID;

public record AddContactResponse(UUID customerId, UUID contactId) implements ApiResponse {
}
