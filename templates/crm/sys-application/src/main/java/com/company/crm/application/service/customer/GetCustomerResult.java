package com.company.crm.application.service.customer;

import com.company.crm.application.result.ApplicationResult;
import com.company.crm.domain.model.customer.Customer;

import java.util.UUID;

public record GetCustomerResult(UUID customerId, String code, String name,
                                Customer.Status status, int contactCount) implements ApplicationResult {
}
