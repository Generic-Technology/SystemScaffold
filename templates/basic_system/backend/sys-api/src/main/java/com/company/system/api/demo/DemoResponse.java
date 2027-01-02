package com.company.system.api.demo;

import com.company.system.api.ApiResponse;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record DemoResponse(UUID id, UUID ownerId, UUID departmentId, String name, String description,
                           BigDecimal cost, BigDecimal profit, Instant updatedAt,
                           boolean editable, boolean deletable, boolean costVisible, boolean profitVisible)
        implements ApiResponse {
}
