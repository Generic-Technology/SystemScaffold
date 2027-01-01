package com.company.crm.domain.event.customer;

import com.company.crm.domain.event.DomainEvent;

import java.util.UUID;

public record CustomerCreated(UUID customerId) implements DomainEvent {
}
