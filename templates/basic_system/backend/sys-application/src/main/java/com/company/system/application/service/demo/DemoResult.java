package com.company.system.application.service.demo;

import com.company.system.application.result.ApplicationResult;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record DemoResult(UUID id, UUID ownerId, UUID departmentId, String name, String description,
                         BigDecimal cost, BigDecimal profit, Instant updatedAt,
                         boolean editable, boolean deletable, boolean costVisible, boolean profitVisible)
        implements ApplicationResult {
}
