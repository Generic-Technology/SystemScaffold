package com.company.crm.api.crm;

import com.company.crm.api.ApiResponse;

import java.util.UUID;

public record GetCustomerResponse(UUID customerId, String code, String name,
                                  String status, int contactCount) implements ApiResponse {
}
