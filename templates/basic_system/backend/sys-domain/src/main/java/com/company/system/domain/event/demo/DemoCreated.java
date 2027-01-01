package com.company.system.domain.event.demo;

import com.company.system.domain.event.DomainEvent;

import java.util.UUID;

public record DemoCreated(UUID demoId) implements DomainEvent {
}
