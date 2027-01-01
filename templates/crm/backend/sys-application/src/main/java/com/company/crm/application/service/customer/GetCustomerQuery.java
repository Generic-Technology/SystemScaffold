package com.company.crm.application.service.customer;

import com.company.crm.application.query.Query;

import java.util.UUID;

public record GetCustomerQuery(UUID customerId) implements Query {
}
