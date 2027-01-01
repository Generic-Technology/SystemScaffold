package com.company.crm.application.service.customer;

import com.company.crm.application.result.ApplicationResult;

import java.util.UUID;

public record AddContactResult(UUID customerId, UUID contactId) implements ApplicationResult {
}
