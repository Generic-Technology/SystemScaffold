package com.company.wms.domain.event.wms;

import com.company.wms.domain.event.DomainEvent;

import java.util.UUID;

public record OutboundShipped(UUID outboundId) implements DomainEvent {
}
