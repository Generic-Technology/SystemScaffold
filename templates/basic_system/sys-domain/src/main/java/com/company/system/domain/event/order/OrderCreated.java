package com.company.system.domain.event.order;

import com.company.system.domain.event.DomainEvent;

import java.util.UUID;

public record OrderCreated(UUID orderId) implements DomainEvent {
}
