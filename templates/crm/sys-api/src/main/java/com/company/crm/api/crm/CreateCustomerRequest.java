package com.company.crm.api.crm;

import com.company.crm.api.ApiRequest;

import java.util.UUID;

public record CreateCustomerRequest(UUID customerId, String code, String name) implements ApiRequest {
}
