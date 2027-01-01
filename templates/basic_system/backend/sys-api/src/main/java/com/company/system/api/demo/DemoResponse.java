package com.company.system.api.demo;

import com.company.system.api.ApiResponse;

import java.time.Instant;
import java.util.UUID;

public record DemoResponse(UUID id, String name, String description, Instant updatedAt) implements ApiResponse {
}
