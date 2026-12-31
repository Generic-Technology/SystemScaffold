package com.company.crm.api.crm;

import java.util.UUID;

public record CreateCustomerRequest(UUID customerId, String code, String name) {
}
