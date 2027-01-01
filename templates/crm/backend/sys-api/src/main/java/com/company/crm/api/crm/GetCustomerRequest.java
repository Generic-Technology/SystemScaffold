package com.company.crm.api.crm;

import com.company.crm.api.ApiRequest;

import java.util.UUID;

public record GetCustomerRequest(UUID customerId) implements ApiRequest {
}
