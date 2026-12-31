package com.company.crm.api.crm;

import java.util.UUID;

public record GetCustomerResponse(UUID customerId, String code, String name,
                                  String status, int contactCount) {
}
