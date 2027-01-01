package com.company.system.application.service.demo;

import com.company.system.application.result.ApplicationResult;

import java.time.Instant;
import java.util.UUID;

public record DemoResult(UUID id, String name, String description, Instant updatedAt) implements ApplicationResult {
}
